package com.akashiverse.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val title: String,
    @ColumnInfo(name = "image_url") val imageUrl: String? = null,
    @ColumnInfo(name = "target_url") val targetUrl: String? = null,
    @ColumnInfo(name = "group_title") val group: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0L,
)
