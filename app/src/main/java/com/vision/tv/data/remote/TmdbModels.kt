package com.vision.tv.data.remote

import com.google.gson.annotations.SerializedName

data class TmdbResponse(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<TmdbItem> = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("total_results") val totalResults: Int = 0
)

data class TmdbItem(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("media_type") val mediaType: String? = null,
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("genre_ids") val genreIds: List<Int> = emptyList()
) {
    val displayTitle: String
        get() = title ?: name ?: ""

    val displayDate: String?
        get() = releaseDate ?: firstAirDate

    val fullPosterUrl: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val fullBackdropUrl: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }
}

data class ProvidersResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("results") val results: Map<String, CountryProviders> = emptyMap()
)

data class CountryProviders(
    @SerializedName("link") val link: String? = null,
    @SerializedName("flatrate") val flatrate: List<WatchProvider> = emptyList(),
    @SerializedName("rent") val rent: List<WatchProvider> = emptyList(),
    @SerializedName("buy") val buy: List<WatchProvider> = emptyList()
)

data class WatchProvider(
    @SerializedName("provider_id") val providerId: Int,
    @SerializedName("provider_name") val providerName: String,
    @SerializedName("logo_path") val logoPath: String? = null,
    @SerializedName("display_priority") val displayPriority: Int = 0
) {
    val fullLogoUrl: String?
        get() = logoPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w154$it" }
}

data class TmdbVideosResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("results") val results: List<TmdbVideo> = emptyList()
)

data class TmdbVideo(
    @SerializedName("key") val key: String,
    @SerializedName("site") val site: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("official") val official: Boolean = false,
    @SerializedName("iso_639_1") val language: String? = null
)
