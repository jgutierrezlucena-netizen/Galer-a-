package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GalleryDao {
    @Query("SELECT mediaId FROM favorites")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaId = :mediaId")
    suspend fun deleteFavorite(mediaId: String)

    @Query("SELECT * FROM trashed_items ORDER BY trashedAtMillis DESC")
    fun observeTrashedItems(): Flow<List<TrashedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrashed(entities: List<TrashedEntity>)

    @Query("DELETE FROM trashed_items WHERE mediaId IN (:mediaIds)")
    suspend fun restoreTrashed(mediaIds: List<String>)

    @Query("DELETE FROM trashed_items WHERE mediaId = :mediaId")
    suspend fun removeTrashedById(mediaId: String)

    @Query("DELETE FROM trashed_items")
    suspend fun clearAllTrashed()
}
