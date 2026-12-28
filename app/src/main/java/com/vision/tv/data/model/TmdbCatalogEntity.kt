package com.vision.tv.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tmdb_catalog")
data class TmdbCatalogEntity(
    @PrimaryKey val id: Long,
    val mediaType: String,
    val title: String,
    val overview: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val voteAverage: Double = 0.0,
    val releaseDate: String? = null,
    val imdbRating: String? = null,
    val region: String = "AR",
    val updatedAt: Long = System.currentTimeMillis()
)
