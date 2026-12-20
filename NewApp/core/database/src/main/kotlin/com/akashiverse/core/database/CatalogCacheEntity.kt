package com.akashiverse.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** Caché ligera del catálogo para arranque offline. */
@Entity(tableName = "catalog_cache")
data class CatalogCacheEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "media_id") val mediaId: String,
    @ColumnInfo(name = "section_id") val sectionId: String,
    @ColumnInfo(name = "section_title") val sectionTitle: String,
    val title: String,
    @ColumnInfo(name = "poster_url") val posterUrl: String? = null,
    @ColumnInfo(name = "backdrop_url") val backdropUrl: String? = null,
    val overview: String? = null,
    val rating: Double? = null,
    val year: Int? = null,
    val type: String,
    @ColumnInfo(name = "provider_id") val providerId: String? = null,
    val position: Int = 0,
)
