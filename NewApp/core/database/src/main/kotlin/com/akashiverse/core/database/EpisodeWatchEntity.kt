package com.akashiverse.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity

@Entity(
    tableName = "episode_watch",
    primaryKeys = ["mediaId", "episodeId"],
)
data class EpisodeWatchEntity(
    val mediaId: String,
    val episodeId: String,
    val completed: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
