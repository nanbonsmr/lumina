package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM editing_projects ORDER BY lastModified DESC")
    fun getAllProjects(): Flow<List<EditingProject>>

    @Query("SELECT * FROM editing_projects WHERE isFavorite = 1 ORDER BY lastModified DESC")
    fun getFavoriteProjects(): Flow<List<EditingProject>>

    @Query("SELECT * FROM editing_projects WHERE albumName = :albumName ORDER BY lastModified DESC")
    fun getProjectsInAlbum(albumName: String): Flow<List<EditingProject>>

    @Query("SELECT * FROM editing_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: Int): EditingProject?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: EditingProject): Long

    @Update
    suspend fun updateProject(project: EditingProject)

    @Delete
    suspend fun deleteProject(project: EditingProject)

    @Query("SELECT DISTINCT albumName FROM editing_projects WHERE albumName != 'All'")
    fun getAlbumsInUse(): Flow<List<String>>
}

@Dao
interface PresetDao {
    @Query("SELECT * FROM custom_presets ORDER BY name ASC")
    fun getAllPresets(): Flow<List<CustomPreset>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: CustomPreset)

    @Delete
    suspend fun deletePreset(preset: CustomPreset)
}

@Dao
interface CommunityDao {
    @Query("SELECT * FROM community_posts ORDER BY timestamp DESC")
    fun getFeed(): Flow<List<CommunityPost>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: CommunityPost)

    @Update
    suspend fun updatePost(post: CommunityPost)

    @Query("SELECT * FROM community_posts WHERE id = :id LIMIT 1")
    suspend fun getPostById(id: Int): CommunityPost?
}

@Dao
interface AlbumDao {
    @Query("SELECT * FROM albums ORDER BY name ASC")
    fun getAllAlbums(): Flow<List<Album>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbum(album: Album)

    @Delete
    suspend fun deleteAlbum(album: Album)
}
