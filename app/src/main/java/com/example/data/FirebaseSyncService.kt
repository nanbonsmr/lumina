package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object FirebaseSyncService {
    private const val TAG = "FirebaseSyncService"
    
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized = _isInitialized.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()

    private val _syncStatusText = MutableStateFlow("Unsynchronized")
    val syncStatusText = _syncStatusText.asStateFlow()

    private val _isUserSignedIn = MutableStateFlow(false)
    val isUserSignedIn = _isUserSignedIn.asStateFlow()

    private val _currentUserEmail = MutableStateFlow<String?>(null)
    val currentUserEmail = _currentUserEmail.asStateFlow()

    private val _artistName = MutableStateFlow("NANBON SMR")
    val artistName = _artistName.asStateFlow()

    private val _artistPlan = MutableStateFlow("FREE")
    val artistPlan = _artistPlan.asStateFlow()

    private val _artistSharedCount = MutableStateFlow(2)
    val artistSharedCount = _artistSharedCount.asStateFlow()

    private var auth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adjustmentsAdapter = moshi.adapter(PhotoAdjustments::class.java)

    /**
     * Lazy check and programmatic initialization.
     * Uses keys from build configuration if available.
     */
    fun checkAndInitialize(context: Context) {
        if (_isInitialized.value) return

        try {
            // Check if Default FirebaseApp is already initialized by system properties
            var app: FirebaseApp? = try {
                FirebaseApp.getInstance()
            } catch (e: Exception) {
                null
            }

            if (app == null) {
                Log.d(TAG, "No default app initialized automatically. Initializing programmatically...")

                // Retrieve credentials injected via BuildConfig (Secrets panel) or fallback defaults
                val apiKey = try { BuildConfig.GEMINI_API_KEY } catch (e: Exception) { "AIzaSyFakeKey_NoProductionErrorsMatched" }
                val projectId = "pro-photo-editor-pxzlfk"
                val appId = "1:100200300400:android:abcd5678efgh9012"
                val storageBucket = "$projectId.appspot.com"

                val options = FirebaseOptions.Builder()
                    .setApiKey(apiKey)
                    .setApplicationId(appId)
                    .setProjectId(projectId)
                    .setStorageBucket(storageBucket)
                    .build()

                app = FirebaseApp.initializeApp(context.applicationContext, options)
                Log.d(TAG, "Programmatic FirebaseApp initialization successful.")
            } else {
                Log.d(TAG, "Automatic FirebaseApp initialization detected.")
            }

            auth = FirebaseAuth.getInstance()
            firestore = FirebaseFirestore.getInstance()
            _isInitialized.value = true
            
            // Auto sign in user anonymously to secure database operations
            checkOrCreateUser()

        } catch (e: Exception) {
            Log.e(TAG, "Firebase programmatic initialization failed: ${e.message}", e)
            _syncStatusText.value = "Fallback Mode active (Offline Sync)"
        }
    }

    private fun checkOrCreateUser() {
        val currentAuth = auth ?: return
        val user = currentAuth.currentUser
        if (user != null) {
            _isUserSignedIn.value = true
            _currentUserEmail.value = user.email ?: "Anonymous Studio Artist"
            _syncStatusText.value = "Connected as ${user.uid.take(8)}"
            Log.d(TAG, "Existing user authenticated: ${user.uid}")
            fetchProfileFromCloud()
        } else {
            _syncStatusText.value = "Logging in to Creative-Cloud..."
            currentAuth.signInAnonymously()
                .addOnSuccessListener { result ->
                    val newUser = result.user
                    _isUserSignedIn.value = true
                    _currentUserEmail.value = "Anonymous Studio Artist"
                    _syncStatusText.value = "Connected Cloud Workspace"
                    Log.d(TAG, "Anonymous user signed in successfully: ${newUser?.uid}")
                    fetchProfileFromCloud()
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Anonymous sign-in failed: ${e.message}")
                    _syncStatusText.value = "Cloud Sandbox disconnected"
                }
        }
    }

    /**
     * Fetch user profile from Cloud firestore collection "cloud_workspaces"
     */
    fun fetchProfileFromCloud() {
        val fs = firestore ?: return
        val userId = auth?.currentUser?.uid ?: return

        fs.collection("cloud_workspaces")
            .document(userId)
            .get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val name = doc.getString("artistName") ?: "NANBON SMR"
                    val plan = doc.getString("artistPlan") ?: "FREE"
                    val sharedCount = doc.getLong("artistSharedCount")?.toInt() ?: 2
                    
                    _artistName.value = name
                    _artistPlan.value = plan
                    _artistSharedCount.value = sharedCount
                    Log.d(TAG, "Profile synchronized from cloud: $name, $plan, $sharedCount")
                } else {
                    // Seed initial default values on Cloud
                    saveProfileToCloud("NANBON SMR", "FREE", 2)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Cloud profile fetch failed: ${e.message}")
            }
    }

    /**
     * Persist user profile options to Cloud Firestore collection "cloud_workspaces"
     */
    fun saveProfileToCloud(name: String, plan: String, sharedCount: Int, onComplete: ((Boolean) -> Unit)? = null) {
        val fs = firestore
        val userId = auth?.currentUser?.uid
        if (fs == null || userId == null) {
            onComplete?.invoke(false)
            return
        }

        val profileData = hashMapOf(
            "artistName" to name,
            "artistPlan" to plan,
            "artistSharedCount" to sharedCount,
            "updatedAt" to System.currentTimeMillis()
        )

        fs.collection("cloud_workspaces")
            .document(userId)
            .set(profileData, com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener {
                _artistName.value = name
                _artistPlan.value = plan
                _artistSharedCount.value = sharedCount
                Log.d(TAG, "Profile saved to cloud: name=$name plan=$plan sharedCount=$sharedCount")
                onComplete?.invoke(true)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to save profile: ${e.message}")
                onComplete?.invoke(false)
            }
    }

    /**
     * Sign in with standard email credentials to tie work to individual accounts.
     */
    fun authenticateUser(email: String, pin: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val currentAuth = auth
        if (currentAuth == null) {
            onFailure("Firebase database layer not initialized.")
            return
        }

        _syncStatusText.value = "Authenticating artist..."
        currentAuth.signInWithEmailAndPassword(email, pin)
            .addOnSuccessListener { result ->
                _isUserSignedIn.value = true
                _currentUserEmail.value = email
                _syncStatusText.value = "Studio Cloud Active: $email"
                checkOrCreateUser()
                onSuccess()
            }
            .addOnFailureListener { e ->
                // Account might not exist, auto-create it for pristine user onboarding
                currentAuth.createUserWithEmailAndPassword(email, pin)
                    .addOnSuccessListener { result ->
                        _isUserSignedIn.value = true
                        _currentUserEmail.value = email
                        _syncStatusText.value = "Studio Account Created: $email"
                        onSuccess()
                    }
                    .addOnFailureListener { createError ->
                        _syncStatusText.value = "Auth failed: ${createError.localizedMessage}"
                        onFailure(createError.localizedMessage ?: "Auth failure")
                    }
            }
    }

    /**
     * Log out back to anonymous credentials or clean state.
     */
    fun disconnectAccount() {
        auth?.signOut()
        _isUserSignedIn.value = false
        _currentUserEmail.value = null
        _syncStatusText.value = "Cloud disconnected"
        
        // Reset local flow states back to standard defaults to protect session privacy
        _artistName.value = "NANBON SMR"
        _artistPlan.value = "FREE"
        _artistSharedCount.value = 2
        
        auth?.signInAnonymously()
    }

    /**
     * Backup whole projects database list to Firestore.
     */
    fun backupProjectsToCloud(
        projects: List<EditingProject>,
        onComplete: (Boolean, String) -> Unit
    ) {
        val fs = firestore
        val currentAuth = auth
        if (fs == null || currentAuth == null) {
            onComplete(false, "Firebase service database layer is currently unavailable (Offline fallback).")
            return
        }

        val userId = currentAuth.currentUser?.uid ?: "anonymous_user"
        _isSyncing.value = true
        _syncStatusText.value = "Synchronizing layers parameters..."

        var successCount = 0
        var totalToSync = projects.size

        if (totalToSync == 0) {
            _isSyncing.value = false
            _syncStatusText.value = "Creative Cloud up-to-date"
            onComplete(true, "All projects synced successfully (0 items).")
            return
        }

        projects.forEach { project ->
            // Serialize PhotoAdjustments to map/JSON
            val adjustmentsJson = try {
                adjustmentsAdapter.toJson(project.adjustments)
            } catch (e: Exception) {
                "{}"
            }

            val projectData = hashMapOf(
                "projectId" to project.id,
                "title" to project.title,
                "originalUri" to project.originalUri,
                "lastModified" to project.lastModified,
                "isFavorite" to project.isFavorite,
                "albumName" to project.albumName,
                "adjustmentsJson" to adjustmentsJson,
                "syncedAt" to System.currentTimeMillis()
            )

            fs.collection("cloud_workspaces")
                .document(userId)
                .collection("projects")
                .document(project.id.toString())
                .set(projectData)
                .addOnSuccessListener {
                    successCount++
                    if (successCount == totalToSync) {
                        _isSyncing.value = false
                        _syncStatusText.value = "Cloud Sync Live"
                        onComplete(true, "Successfully saved $successCount projects online!")
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Error syncing project ${project.id}: ${e.message}")
                    totalToSync--
                    if (totalToSync == 0 || successCount == totalToSync) {
                        _isSyncing.value = false
                        _syncStatusText.value = "Cloud Sync Completed with warning"
                        onComplete(successCount > 0, "Saved $successCount projects. Error message: ${e.message}")
                    }
                }
        }
    }
}
