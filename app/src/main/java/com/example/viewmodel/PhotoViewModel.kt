package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.content.ContentValues
import android.provider.MediaStore
import android.os.Build
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.InputStream
import java.net.URL
import java.util.*

class PhotoViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = PhotoRepository(db)

    // DB flows
    val allProjects = repository.allProjects
    val favoriteProjects = repository.favoriteProjects
    val allPresets: StateFlow<List<CustomPreset>> = repository.allPresets.map { dbPresets ->
        builtInPresets + dbPresets
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), builtInPresets)
    val communityFeed = repository.communityFeed
    val allAlbums = repository.allAlbums

    // Selected album for sorting
    private val _selectedAlbum = MutableStateFlow("All")
    val selectedAlbum = _selectedAlbum.asStateFlow()

    // Filter projects by album
    val filteredProjects: StateFlow<List<EditingProject>> = combine(
        allProjects,
        _selectedAlbum
    ) { projects, album ->
        if (album == "All") projects
        else if (album == "Favorites") projects.filter { it.isFavorite }
        else projects.filter { it.albumName == album }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active project editing states
    private val _activeProject = MutableStateFlow<EditingProject?>(null)
    val activeProject = _activeProject.asStateFlow()

    private val _currentAdjustments = MutableStateFlow(PhotoAdjustments())
    val currentAdjustments = _currentAdjustments.asStateFlow()

    // Comprehensive Operational History Stack
    data class HistoryEntry(
        val id: String = java.util.UUID.randomUUID().toString(),
        val description: String,
        val adjustments: PhotoAdjustments
    )

    private val _historyList = MutableStateFlow<List<HistoryEntry>>(listOf(HistoryEntry(description = "Imported", adjustments = PhotoAdjustments())))
    val historyList = _historyList.asStateFlow()

    private val _activeHistoryIndex = MutableStateFlow(0)
    val activeHistoryIndex = _activeHistoryIndex.asStateFlow()

    // Undo & Redo lists (kept for absolute backwards compatibility with interfaces or unit tests check)
    private val undoList = ArrayList<PhotoAdjustments>()
    private val redoList = ArrayList<PhotoAdjustments>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo = _canRedo.asStateFlow()

    // Bitmap processing states
    private val _sourceBitmap = MutableStateFlow<Bitmap?>(null)
    val sourceBitmap = _sourceBitmap.asStateFlow()

    private val _processedBitmap = MutableStateFlow<Bitmap?>(null)
    val processedBitmap = _processedBitmap.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing = _isProcessing.asStateFlow()

    private var processingJob: Job? = null

    // For Batch presets
    private val _batchSelectedProjectIds = MutableStateFlow<Set<Int>>(emptySet())
    val batchSelectedProjectIds = _batchSelectedProjectIds.asStateFlow()

    // Camera features & overlays
    val cameraFlashMode = MutableStateFlow("OFF") // "OFF", "ON", "AUTO"
    val cameraGridVisible = MutableStateFlow(true)
    val cameraRatioSpec = MutableStateFlow("4:3") // "4:3", "16:9", "1:1"
    val cameraRAWMode = MutableStateFlow(false)

    // User Subscriptions & Account states
    val artistName = FirebaseSyncService.artistName
    val userPlan = FirebaseSyncService.artistPlan
    val cloudUsagePercent = MutableStateFlow(0.12f) // 12% space used
    val communitySharedCount = FirebaseSyncService.artistSharedCount

    // Firebase Cloud Sync states
    val isFirebaseInitialized = FirebaseSyncService.isInitialized
    val isFirebaseSyncing = FirebaseSyncService.isSyncing
    val firebaseSyncStatus = FirebaseSyncService.syncStatusText
    val isCloudUserSignedIn = FirebaseSyncService.isUserSignedIn
    val cloudUserEmail = FirebaseSyncService.currentUserEmail

    init {
        // Initialize Firebase programmatic config smoothly
        FirebaseSyncService.checkAndInitialize(application)
        viewModelScope.launch {
            repository.seedMockDataIfEmpty()
            // Pull the latest custom shared style recipes from Firestore
            FirebaseSyncService.syncDiscoveryFeedFromCloud(repository)
            refreshTrendingFeed()
        }
    }

    fun backupProjectsToCloud(onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val projectList = allProjects.first()
                FirebaseSyncService.backupProjectsToCloud(projectList) { success, msg ->
                    if (success) {
                        cloudUsagePercent.value = ((projectList.size * 0.03f) + 0.05f).coerceIn(0.01f, 1.0f)
                    }
                    onComplete(success, msg)
                }
            } catch (e: Exception) {
                onComplete(false, "Sync failed: ${e.message}")
            }
        }
    }

    fun authenticateCloudArtist(email: String, pin: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        FirebaseSyncService.authenticateUser(email, pin, onSuccess, onFailure)
    }

    fun disconnectCloudAccount() {
        FirebaseSyncService.disconnectAccount()
    }

    fun selectAlbum(album: String) {
        _selectedAlbum.value = album
    }

    /**
     * Start editing a photo from a custom sample url, loaded resource or photo raw data file.
     */
    fun startEditingWithSample(imageUrl: String, title: String, initialAdjustments: PhotoAdjustments = PhotoAdjustments()) {
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                // Initialize clean active project in Db
                val newProj = EditingProject(
                    title = title,
                    originalUri = imageUrl,
                    lastModified = System.currentTimeMillis(),
                    adjustments = initialAdjustments
                )
                val idLong = repository.insertProject(newProj)
                val insertedProj = newProj.copy(id = idLong.toInt())
                
                _activeProject.value = insertedProj
                _currentAdjustments.value = initialAdjustments
                undoList.clear()
                redoList.clear()
                _historyList.value = listOf(HistoryEntry(description = "Imported (with Style Recipe)", adjustments = initialAdjustments))
                _activeHistoryIndex.value = 0
                updateUndoRedoStates()

                // Load sample bitmap on background thread
                val bitmap = loadSampleBitmap(imageUrl)
                _sourceBitmap.value = bitmap
                _processedBitmap.value = bitmap
                
                // Trigger full rendering pipeline
                triggerImageProcessingPipeline()
            } catch (e: Exception) {
                Log.e("PhotoViewModel", "Error loading sample bitmap: ${e.message}", e)
            } finally {
                _isProcessing.value = false
            }
        }
    }

    /**
     * Load an Android photo Uri using ContentResolver.
     */
    fun startEditingWithUri(context: Context, uri: Uri, initialAdjustments: PhotoAdjustments = PhotoAdjustments()) {
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                // Read descriptor name
                val name = "Import_${System.currentTimeMillis() % 10000}"
                val newProj = EditingProject(
                    title = name,
                    originalUri = uri.toString(),
                    lastModified = System.currentTimeMillis(),
                    adjustments = initialAdjustments
                )
                val idLong = repository.insertProject(newProj)
                val insertedProj = newProj.copy(id = idLong.toInt())
                
                _activeProject.value = insertedProj
                _currentAdjustments.value = initialAdjustments
                undoList.clear()
                redoList.clear()
                _historyList.value = listOf(HistoryEntry(description = "Imported (with Style Recipe)", adjustments = initialAdjustments))
                _activeHistoryIndex.value = 0
                updateUndoRedoStates()

                // Open Stream and decode scaled safe bitmap
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                val fullBitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()

                if (fullBitmap != null) {
                    // Scale it so user can edit instantly with zero lag
                    val resized = ImageProcessor.getResizedBitmap(fullBitmap, 1024)
                    _sourceBitmap.value = resized
                    _processedBitmap.value = resized
                    triggerImageProcessingPipeline()
                }
            } catch (e: Exception) {
                Log.e("PhotoViewModel", "Error importing photo Uri: ${e.message}", e)
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun loadSelectedProject(project: EditingProject) {
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                _activeProject.value = project
                _currentAdjustments.value = project.adjustments
                undoList.clear()
                redoList.clear()
                _historyList.value = listOf(HistoryEntry(description = "Load Project State", adjustments = project.adjustments))
                _activeHistoryIndex.value = 0
                updateUndoRedoStates()

                // Load source bitmap
                val bitmap = if (project.originalUri.startsWith("http")) {
                    loadSampleBitmap(project.originalUri)
                } else {
                    // Real local or fallback
                    loadSampleBitmap(SAMPLE_1)
                }
                _sourceBitmap.value = bitmap
                _processedBitmap.value = bitmap
                triggerImageProcessingPipeline()
            } catch (e: Exception) {
                Log.e("PhotoViewModel", "Error loading project: ${e.message}", e)
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun updateAdjustment(updateBlock: (PhotoAdjustments) -> PhotoAdjustments) {
        updateAdjustment(description = "Adjustment", updateBlock = updateBlock)
    }

    fun updateAdjustment(description: String, updateBlock: (PhotoAdjustments) -> PhotoAdjustments) {
        val current = _currentAdjustments.value
        val next = updateBlock(current)
        if (current != next) {
            // Push previous state onto undo list (for absolute legacy compatibility)
            undoList.add(current)
            redoList.clear()

            val currentHistory = _historyList.value
            val currentIndex = _activeHistoryIndex.value
            
            // Discard "redo" entries after active index
            val cleanHistory = currentHistory.subList(0, currentIndex + 1).toMutableList()
            
            // Check if the last action in cleanHistory has the same description (continuous dragging of the same slider)
            if (cleanHistory.isNotEmpty() && cleanHistory.last().description == description && description != "Brush Stroke" && description != "Eraser Stroke" && !description.startsWith("Add")) {
                val lastEntry = cleanHistory.last()
                cleanHistory[cleanHistory.lastIndex] = lastEntry.copy(adjustments = next)
            } else {
                cleanHistory.add(HistoryEntry(description = description, adjustments = next))
            }
            
            _historyList.value = cleanHistory
            _activeHistoryIndex.value = cleanHistory.lastIndex
            updateUndoRedoStates()
            _currentAdjustments.value = next
            triggerImageProcessingPipeline()
        }
    }

    fun applyPreset(preset: CustomPreset) {
        updateAdjustment { preset.adjustments }
    }

    fun saveCustomPreset(name: String, category: String = "User") {
        viewModelScope.launch {
            val preset = CustomPreset(
                name = name,
                category = category,
                adjustments = _currentAdjustments.value
            )
            repository.insertPreset(preset)
        }
    }

    fun toggleFavorite(project: EditingProject) {
        viewModelScope.launch {
            val updated = project.copy(isFavorite = !project.isFavorite)
            repository.updateProject(updated)
            if (_activeProject.value?.id == project.id) {
                _activeProject.value = updated
            }
        }
    }

    fun saveProjectChanges() {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            val updated = proj.copy(
                adjustments = _currentAdjustments.value,
                lastModified = System.currentTimeMillis()
            )
            repository.updateProject(updated)
            _activeProject.value = updated
        }
    }

    fun moveProjectToAlbum(project: EditingProject, albumName: String) {
        viewModelScope.launch {
            // Create album in DB first
            repository.insertAlbum(Album(name = albumName))
            val updated = project.copy(albumName = albumName)
            repository.updateProject(updated)
            if (_activeProject.value?.id == project.id) {
                _activeProject.value = updated
            }
        }
    }

    fun createNewAlbum(name: String) {
        viewModelScope.launch {
            repository.insertAlbum(Album(name = name))
        }
    }

    fun deleteAlbum(albumName: String) {
        viewModelScope.launch {
            // First revert all projects inside this album to "All"
            val projectsInAlbum = repository.getProjectsInAlbum(albumName).first()
            projectsInAlbum.forEach { project ->
                repository.updateProject(project.copy(albumName = "All"))
            }
            repository.deleteAlbum(Album(name = albumName))
            // If the deleted album was the currently selected one, fall back to "All"
            if (_selectedAlbum.value == albumName) {
                _selectedAlbum.value = "All"
            }
        }
    }

    fun deleteProject(project: EditingProject) {
        viewModelScope.launch {
            repository.deleteProject(project)
        }
    }

    fun deleteCustomPreset(preset: CustomPreset) {
        viewModelScope.launch {
            repository.deletePreset(preset)
        }
    }

    // Undo / Redo Architecture
    fun undo() {
        val currentIndex = _activeHistoryIndex.value
        if (currentIndex > 0) {
            val prevIndex = currentIndex - 1
            _activeHistoryIndex.value = prevIndex
            _currentAdjustments.value = _historyList.value[prevIndex].adjustments
            
            // Legacy lists support
            if (undoList.isNotEmpty()) {
                val current = _currentAdjustments.value
                redoList.add(current)
                undoList.removeAt(undoList.size - 1)
            }
            
            updateUndoRedoStates()
            triggerImageProcessingPipeline()
        }
    }

    fun redo() {
        val currentIndex = _activeHistoryIndex.value
        val history = _historyList.value
        if (currentIndex < history.lastIndex) {
            val nextIndex = currentIndex + 1
            _activeHistoryIndex.value = nextIndex
            _currentAdjustments.value = history[nextIndex].adjustments
            
            // Legacy lists support
            if (redoList.isNotEmpty()) {
                val current = _currentAdjustments.value
                undoList.add(current)
                redoList.removeAt(redoList.size - 1)
            }
            
            updateUndoRedoStates()
            triggerImageProcessingPipeline()
        }
    }

    fun jumpToHistoryIndex(index: Int) {
        val history = _historyList.value
        if (index in history.indices) {
            _activeHistoryIndex.value = index
            _currentAdjustments.value = history[index].adjustments
            
            // Rebuild legacy lists to represent current position for legacy observers
            undoList.clear()
            for (i in 0 until index) {
                undoList.add(history[i].adjustments)
            }
            redoList.clear()
            for (i in history.lastIndex downTo index + 1) {
                redoList.add(history[i].adjustments)
            }
            
            updateUndoRedoStates()
            triggerImageProcessingPipeline()
        }
    }

    private fun updateUndoRedoStates() {
        _canUndo.value = _activeHistoryIndex.value > 0
        _canRedo.value = _activeHistoryIndex.value < _historyList.value.lastIndex
    }

    // High performance debounced async rendering
    private fun triggerImageProcessingPipeline() {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            _isProcessing.value = true
            // Small lag debounce (100ms) to bundle slider events and keep slider interaction responsive
            delay(100)
            val src = _sourceBitmap.value
            val adjustments = _currentAdjustments.value
            if (src != null) {
                val processed = ImageProcessor.applyAdjustments(src, adjustments, bakeTexts = false)
                _processedBitmap.value = processed
            }
            _isProcessing.value = false
        }
    }

    private suspend fun loadSampleBitmap(urlPath: String): Bitmap {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val url = URL(urlPath)
                val conn = url.openConnection()
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                val input: InputStream = conn.getInputStream()
                val full = BitmapFactory.decodeStream(input)
                input.close()
                if (full != null) {
                    ImageProcessor.getResizedBitmap(full, 1024)
                } else {
                    getFallbackSampleBitmap()
                }
            } catch (e: Exception) {
                Log.e("PhotoViewModel", "Failed to load remote image, supplying fallback: ${e.message}", e)
                getFallbackSampleBitmap()
            }
        }
    }

    private fun getFallbackSampleBitmap(): Bitmap {
        // Fallback: local colorful test drawing matrix
        val b = Bitmap.createBitmap(800, 800, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(b)
        val paint = android.graphics.Paint()

        // Background nice dark radial pattern representation
        paint.shader = android.graphics.RadialGradient(
            400f, 400f, 600f,
            intArrayOf(android.graphics.Color.DKGRAY, android.graphics.Color.BLACK),
            floatArrayOf(0f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, 800f, 800f, paint)

        // Draw some aesthetic overlays
        paint.reset()
        paint.style = android.graphics.Paint.Style.FILL
        paint.color = android.graphics.Color.argb(160, 255, 100, 100)
        canvas.drawCircle(300f, 350f, 180f, paint)

        paint.color = android.graphics.Color.argb(160, 100, 200, 255)
        canvas.drawCircle(500f, 450f, 180f, paint)

        paint.color = android.graphics.Color.argb(140, 255, 230, 100)
        canvas.drawCircle(400f, 550f, 150f, paint)

        // Draw grid lines to suggest detailed photo analysis space
        paint.reset()
        paint.color = android.graphics.Color.argb(60, 255, 255, 255)
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = 3f
        canvas.drawLine(266f, 0f, 266f, 800f, paint)
        canvas.drawLine(533f, 0f, 533f, 800f, paint)
        canvas.drawLine(0f, 266f, 800f, 266f, paint)
        canvas.drawLine(0f, 533f, 800f, 533f, paint)

        return b
    }

    // Community feed methods
    private val _activePostComments = MutableStateFlow<List<String>>(emptyList())
    val activePostComments = _activePostComments.asStateFlow()

    private var commentsRegistration: com.google.firebase.firestore.ListenerRegistration? = null

    fun observeCommentsForPost(post: CommunityPost) {
        commentsRegistration?.remove()
        val docId = FirebaseSyncService.getGlobalPostId(post)
        val fs = FirebaseSyncService.getFirestore()
        if (fs == null) {
            _activePostComments.value = emptyList()
            return
        }
        
        commentsRegistration = fs.collection("discovery_posts")
            .document(docId)
            .collection("comments")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    android.util.Log.w("PhotoViewModel", "Listen to comments failed.", e)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val list = snapshot.documents.mapNotNull { doc ->
                        val author = doc.getString("author")?.substringBefore("@") ?: "LuminaArtist"
                        val text = doc.getString("commentText") ?: ""
                        if (text.isNotBlank()) "$author: $text" else null
                    }
                    _activePostComments.value = list
                }
            }
    }

    fun stopObservingComments() {
        commentsRegistration?.remove()
        commentsRegistration = null
        _activePostComments.value = emptyList()
    }

    fun toggleLikePost(post: CommunityPost) {
        viewModelScope.launch {
            val updated = post.copy(
                isLiked = !post.isLiked,
                likesCount = if (post.isLiked) post.likesCount - 1 else post.likesCount + 1
            )
            repository.updatePost(updated)
            FirebaseSyncService.toggleLikeOnCloud(updated)
        }
    }

    fun addCommentToPost(post: CommunityPost, text: String) {
         viewModelScope.launch {
             val updated = post.copy(commentsCount = post.commentsCount + 1)
             repository.updatePost(updated)
             FirebaseSyncService.addCommentToCloud(updated, text)
         }
    }

    fun refreshDiscoveryFeed() {
        FirebaseSyncService.syncDiscoveryFeedFromCloud(repository)
        refreshTrendingFeed()
    }

    private val _trendingFeed = MutableStateFlow<List<CommunityPost>>(emptyList())
    val trendingFeed = _trendingFeed.asStateFlow()

    private val _isTrendingLoading = MutableStateFlow(false)
    val isTrendingLoading = _isTrendingLoading.asStateFlow()

    fun refreshTrendingFeed() {
        _isTrendingLoading.value = true
        FirebaseSyncService.fetchTrendingStylesFromCloud { posts ->
            _trendingFeed.value = posts
            _isTrendingLoading.value = false
        }
    }

    // Batch Presets
    fun toggleBatchProjectSelect(projectId: Int) {
        val current = _batchSelectedProjectIds.value
        if (current.contains(projectId)) {
            _batchSelectedProjectIds.value = current - projectId
        } else {
            _batchSelectedProjectIds.value = current + projectId
        }
    }

    fun applyPresetToBatchSelected(preset: CustomPreset) {
        viewModelScope.launch {
            val ids = _batchSelectedProjectIds.value
            for (id in ids) {
                val proj = repository.getProjectById(id)
                if (proj != null) {
                    val updated = proj.copy(
                        adjustments = preset.adjustments,
                        lastModified = System.currentTimeMillis()
                    )
                    repository.updateProject(updated)
                }
            }
            _batchSelectedProjectIds.value = emptySet()
        }
    }

    // Subscriptions
    fun subscribePro() {
        FirebaseSyncService.saveProfileToCloud(artistName.value, "PRO", communitySharedCount.value)
    }

    fun updateArtistName(newName: String) {
        FirebaseSyncService.saveProfileToCloud(newName, userPlan.value, communitySharedCount.value)
    }

    fun shareProjectToCommunity(project: EditingProject, desc: String, adjustments: PhotoAdjustments) {
        viewModelScope.launch {
            val user = artistName.value.ifBlank { "Creator_" + (System.currentTimeMillis() % 1000) }
            val newPost = CommunityPost(
                username = user,
                presetNameUsed = if (adjustments.frameType != "NONE") adjustments.frameTitle.ifBlank { "Creative Frame" } else "Lumina Custom Recipe",
                originalImageUrl = project.originalUri,
                editedImageUrl = project.originalUri,
                description = desc,
                likesCount = 1,
                commentsCount = 0,
                isLiked = false,
                adjustments = adjustments
            )
            repository.insertPost(newPost)
            FirebaseSyncService.sharePostToCloud(newPost)
            FirebaseSyncService.saveProfileToCloud(artistName.value, userPlan.value, communitySharedCount.value + 1)
        }
    }

    fun exportImage(
        format: String,
        quality: Int,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val src = _sourceBitmap.value
            val adjustments = _currentAdjustments.value
            if (src == null) {
                onError("No image available to export")
                return@launch
            }
            val bitmap = ImageProcessor.applyAdjustments(src, adjustments, bakeTexts = true)

            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val context = getApplication<Application>()
                    val filename = "Lumina_Export_${System.currentTimeMillis()}"
                    val mimeType = if (format.uppercase() == "PNG") "image/png" else "image/jpeg"
                    val extension = if (format.uppercase() == "PNG") "png" else "jpg"
                    
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, "$filename.$extension")
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Lumina")
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                    }

                    val resolver = context.contentResolver
                    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else {
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    }

                    val uri = resolver.insert(collection, contentValues)
                    if (uri == null) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            onError("Failed to create MediaStore entry")
                        }
                        return@withContext
                    }

                    resolver.openOutputStream(uri).use { outputStream ->
                        if (outputStream == null) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                onError("Failed to open output stream")
                            }
                            return@withContext
                        }

                        val compressFormat = if (format.uppercase() == "PNG") {
                            Bitmap.CompressFormat.PNG
                        } else {
                            Bitmap.CompressFormat.JPEG
                        }

                        val success = bitmap.compress(compressFormat, quality, outputStream)
                        if (!success) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                onError("Failed to compress and write bitmap")
                            }
                            return@withContext
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        contentValues.clear()
                        contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        resolver.update(uri, contentValues, null, null)
                    }

                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onSuccess("Exported successfully to Pictures/Lumina/$filename.$extension")
                    }
                } catch (e: Exception) {
                    Log.e("PhotoViewModel", "Export failed", e)
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onError(e.localizedMessage ?: "Unknown error occurred during export")
                    }
                }
            }
        }
    }

    companion object {
        // High fidelity copyright-free sample photos that will fetch stably
        const val SAMPLE_1 = "https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=600&auto=format&fit=crop&q=80" // Tokyo Neon Shoes
        const val SAMPLE_2 = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=600&auto=format&fit=crop&q=80" // Portrait studio female
        const val SAMPLE_3 = "https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=600&auto=format&fit=crop&q=80" // Yosemite valley epic dawn
        const val SAMPLE_4 = "https://images.unsplash.com/photo-1527631746610-bca00a040d60?w=600&auto=format&fit=crop&q=80" // Travel lakeside

        val builtInPresets = listOf(
            CustomPreset(
                name = "Cyberpunk Neon 2077",
                category = "Creative",
                adjustments = PhotoAdjustments(
                    exposure = 0.05f,
                    contrast = 0.15f,
                    vibrance = 0.45f,
                    temperature = -0.25f,
                    tint = 0.35f,
                    vignette = -0.15f,
                    hslS = listOf(0.3f, 0.1f, -0.1f, -0.2f, 0.2f, 0.4f, 0.5f, 0.4f)
                )
            ),
            CustomPreset(
                name = "Moody Pine Forest",
                category = "Landscape",
                adjustments = PhotoAdjustments(
                    exposure = -0.12f,
                    contrast = 0.3f,
                    vibrance = -0.1f,
                    saturation = -0.05f,
                    temperature = -0.15f,
                    tint = -0.25f,
                    shadows = -0.15f,
                    highlights = -0.1f,
                    hslS = listOf(-0.1f, -0.2f, -0.3f, 0.35f, 0.1f, -0.2f, -0.2f, -0.1f)
                )
            ),
            CustomPreset(
                name = "Warm Golden Vintage",
                category = "Vintage",
                adjustments = PhotoAdjustments(
                    exposure = 0.05f,
                    contrast = 0.08f,
                    temperature = 0.35f,
                    tint = 0.05f,
                    fade = 0.22f,
                    vignette = -0.3f,
                    hslS = listOf(0.15f, 0.2f, 0.1f, -0.2f, -0.1f, -0.3f, -0.2f, -0.1f)
                )
            ),
            CustomPreset(
                name = "Bleach Bypass Cold",
                category = "Cinematic",
                adjustments = PhotoAdjustments(
                    exposure = -0.05f,
                    contrast = 0.45f,
                    saturation = -0.4f,
                    whites = 0.15f,
                    blacks = -0.15f,
                    temperature = -0.1f,
                    vignette = -0.25f
                )
            ),
            CustomPreset(
                name = "Aesthetic Retro Lomo",
                category = "Creative",
                adjustments = PhotoAdjustments(
                    exposure = 0.08f,
                    contrast = 0.25f,
                    saturation = 0.25f,
                    vibrance = 0.2f,
                    temperature = 0.15f,
                    vignette = -0.5f,
                    whites = 0.1f,
                    blacks = -0.12f
                )
            ),
            CustomPreset(
                name = "Pastel Dreamy Glow",
                category = "Creative",
                adjustments = PhotoAdjustments(
                    exposure = 0.18f,
                    contrast = -0.12f,
                    shadows = 0.25f,
                    highlights = -0.1f,
                    vibrance = 0.15f,
                    saturation = 0.05f,
                    tint = 0.12f,
                    hslS = listOf(0.1f, 0.1f, 0.05f, 0.1f, 0.15f, 0.1f, 0.1f, 0.1f)
                )
            )
        )
    }
}
