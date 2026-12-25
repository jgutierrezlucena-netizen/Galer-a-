package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaId: String,
    val addedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "trashed_items")
data class TrashedEntity(
    @PrimaryKey val mediaId: String,
    val trashedAtMillis: Long = System.currentTimeMillis(),
)
