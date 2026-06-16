package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class PhotoRepository(private val db: AppDatabase) {

    val allProjects: Flow<List<EditingProject>> = db.projectDao().getAllProjects()
    val favoriteProjects: Flow<List<EditingProject>> = db.projectDao().getFavoriteProjects()
    val allPresets: Flow<List<CustomPreset>> = db.presetDao().getAllPresets()
    val communityFeed: Flow<List<CommunityPost>> = db.communityDao().getFeed()
    val allAlbums: Flow<List<Album>> = db.albumDao().getAllAlbums()

    fun getProjectsInAlbum(album: String): Flow<List<EditingProject>> {
        return db.projectDao().getProjectsInAlbum(album)
    }

    suspend fun getProjectById(id: Int): EditingProject? {
        return db.projectDao().getProjectById(id)
    }

    suspend fun insertProject(project: EditingProject): Long {
        return db.projectDao().insertProject(project)
    }

    suspend fun updateProject(project: EditingProject) {
        db.projectDao().updateProject(project)
    }

    suspend fun deleteProject(project: EditingProject) {
        db.projectDao().deleteProject(project)
    }

    suspend fun insertPreset(preset: CustomPreset) {
        db.presetDao().insertPreset(preset)
    }

    suspend fun deletePreset(preset: CustomPreset) {
        db.presetDao().deletePreset(preset)
    }

    suspend fun insertPost(post: CommunityPost) {
        db.communityDao().insertPost(post)
    }

    suspend fun updatePost(post: CommunityPost) {
        db.communityDao().updatePost(post)
    }

    suspend fun insertAlbum(album: Album) {
        db.albumDao().insertAlbum(album)
    }

    suspend fun deleteAlbum(album: Album) {
        db.albumDao().deleteAlbum(album)
    }

    /**
     * Seeds initial static database content if database is empty to guarantee a gorgeous,
     * Lightroom-like visual experience upon application start.
     */
    suspend fun seedMockDataIfEmpty() {
        // 1. Seed Albums
        val existingAlbums = allAlbums.first()
        if (existingAlbums.isEmpty()) {
            val albums = listOf("All", "Favorites", "Travel", "Portraits", "Cinematic", "Landscape", "Vintage")
            for (name in albums) {
                db.albumDao().insertAlbum(Album(name = name))
            }
        }

        // 2. Seed Default Presets
        val presets = db.presetDao().getAllPresets().first()
        if (presets.isEmpty()) {
            val defaultPresets = listOf(
                CustomPreset(
                    name = "Cinematic Orange & Teal",
                    category = "Cinematic",
                    adjustments = PhotoAdjustments(
                        exposure = 0.1f,
                        contrast = 0.25f,
                        vibrance = 0.3f,
                        temperature = 0.2f, // warmer
                        tint = -0.1f, // greenish
                        mixerRed = 1.1f,
                        mixerGreen = 0.9f,
                        mixerBlue = 1.3f, // boosts teal/blues
                        hslS = listOf(0.2f, 0.1f, -0.1f, -0.3f, 0.4f, 0.5f, -0.2f, -0.2f),
                        hslL = listOf(0.0f, -0.1f, 0.0f, -0.1f, 0.1f, -0.1f, 0.0f, 0.0f)
                    )
                ),
                CustomPreset(
                    name = "Vibrant Portrait",
                    category = "Portrait",
                    adjustments = PhotoAdjustments(
                        brightness = 0.05f,
                        contrast = 0.1f,
                        vibrance = 0.25f,
                        highlights = -0.15f, // protect skin highlights
                        shadows = 0.1f, // open shadows
                        skinSmoothing = 0.4f,
                        hslS = listOf(0.1f, 0.15f, 0.05f, -0.1f, 0.0f, 0.1f, 0.0f, 0.0f)
                    )
                ),
                CustomPreset(
                    name = "Classic Film Grain",
                    category = "Film",
                    adjustments = PhotoAdjustments(
                        contrast = 0.15f,
                        fade = 0.25f,
                        grain = 0.4f,
                        vignette = -0.3f,
                        temperature = 0.1f,
                        tint = 0.05f
                    )
                ),
                CustomPreset(
                    name = "Dramatic Black & White",
                    category = "Black & White",
                    adjustments = PhotoAdjustments(
                        contrast = 0.4f,
                        exposure = -0.05f,
                        saturation = -1f, // complete desaturate
                        vibrance = -1f,
                        highlights = 0.2f,
                        shadows = -0.2f,
                        vignette = -0.4f
                    )
                ),
                CustomPreset(
                    name = "Landscape Peak",
                    category = "Landscape",
                    adjustments = PhotoAdjustments(
                        contrast = 0.2f,
                        shadows = 0.15f,
                        whites = 0.1f,
                        vibrance = 0.35f,
                        hslS = listOf(0.1f, 0.1f, 0.2f, 0.4f, 0.3f, 0.4f, 0.0f, 0.0f),
                        hslL = listOf(0.0f, 0.0f, -0.05f, -0.1f, 0.05f, -0.1f, 0.0f, 0.0f)
                    )
                )
            )
            for (p in defaultPresets) {
                db.presetDao().insertPreset(p)
            }
        }

        // 3. Seed Feed Creators
        val posts = db.communityDao().getFeed().first()
        if (posts.isEmpty()) {
            val seedPosts = listOf(
                CommunityPost(
                    username = "Alex.Vanguard.Capture",
                    presetNameUsed = "Cinematic Orange & Teal",
                    originalImageUrl = "https://images.unsplash.com/photo-1542291026-7eec264c27ff",
                    editedImageUrl = "https://images.unsplash.com/photo-1542291026-7eec264c27ff",
                    description = "Chasing neon highlights and warm asphalt in high-contrast urban twilight. Applied Cinematic Orange & Teal overlay.",
                    likesCount = 342,
                    commentsCount = 18,
                    isLiked = false
                ),
                CommunityPost(
                    username = "Sophie_Lumiere",
                    presetNameUsed = "Vibrant Portrait",
                    originalImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb",
                    editedImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb",
                    description = "Soft studio lighting combined with warm dynamic skin tones. Retouched and boosted saturation slightly.",
                    likesCount = 789,
                    commentsCount = 52,
                    isLiked = true
                ),
                CommunityPost(
                    username = "RoamWithJared",
                    presetNameUsed = "Classic Film Grain",
                    originalImageUrl = "https://images.unsplash.com/photo-1506744038136-46273834b3fb",
                    editedImageUrl = "https://images.unsplash.com/photo-1506744038136-46273834b3fb",
                    description = "Glacier national park at dawn with analog grain and faded shadows. Gives that retro disposable camera vibe.",
                    likesCount = 512,
                    commentsCount = 31,
                    isLiked = false
                )
            )
            for (ps in seedPosts) {
                db.communityDao().insertPost(ps)
            }
        }
    }
}
