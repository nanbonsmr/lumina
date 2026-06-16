package com.example.data

import androidx.room.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@Entity(tableName = "editing_projects")
data class EditingProject(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val originalUri: String, // Path or Uri of original image
    val lastModified: Long,
    val isFavorite: Boolean = false,
    val albumName: String = "All", // "All", "Portrait", "Landscape", "Travel", etc.
    val adjustments: PhotoAdjustments = PhotoAdjustments()
)

@Entity(tableName = "custom_presets")
data class CustomPreset(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val category: String = "User", // "User", "Cinematic", "Vintage", "Black & White"
    val adjustments: PhotoAdjustments = PhotoAdjustments()
)

@Entity(tableName = "community_posts")
data class CommunityPost(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val username: String,
    val userAvatarUrl: String = "",
    val originalImageUrl: String = "",
    val editedImageUrl: String = "",
    val presetNameUsed: String = "Classic Chrome",
    val description: String,
    val likesCount: Int = 24,
    val commentsCount: Int = 3,
    val isLiked: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val adjustments: PhotoAdjustments = PhotoAdjustments()
)

@Entity(tableName = "albums")
data class Album(
    @PrimaryKey val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

class AppTypeConverters {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val photoAdjustmentsAdapter = moshi.adapter(PhotoAdjustments::class.java)

    @TypeConverter
    fun fromPhotoAdjustments(adj: PhotoAdjustments?): String {
        return adj?.let { photoAdjustmentsAdapter.toJson(it) } ?: ""
    }

    @TypeConverter
    fun toPhotoAdjustments(json: String): PhotoAdjustments {
        if (json.isEmpty()) return PhotoAdjustments()
        return try {
            photoAdjustmentsAdapter.fromJson(json) ?: PhotoAdjustments()
        } catch (e: Exception) {
            PhotoAdjustments()
        }
    }
}
