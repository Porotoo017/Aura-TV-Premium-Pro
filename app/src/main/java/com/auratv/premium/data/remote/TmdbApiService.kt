package com.auratv.premium.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

data class TmdbMovie(
    val id: Int,
    val title: String?,
    val name: String?,
    val overview: String?,
    val poster_path: String?,
    val backdrop_path: String?,
    val release_date: String?,
    val first_air_date: String?,
    val vote_average: Double?
)

data class TmdbResponse(
    val page: Int,
    val results: List<TmdbMovie>,
    val total_pages: Int
)

interface TmdbApiService {
    @GET("trending/all/day")
    suspend fun getTrending(): TmdbResponse

    @GET("movie/popular")
    suspend fun getPopularMovies(): TmdbResponse

    @GET("tv/popular")
    suspend fun getPopularSeries(): TmdbResponse

    @GET("search/multi")
    suspend fun search(@Query("query") query: String): TmdbResponse
}
