package com.vision.tv.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

data class TmdbMediaDto(
    val id: Long,
    val title: String?,
    val name: String?,
    val overview: String?,
    val poster_path: String?,
    val backdrop_path: String?,
    val vote_average: Double?,
    val release_date: String?,
    val first_air_date: String?,
    val media_type: String?
)

data class TmdbResponse(
    val page: Int,
    val results: List<TmdbMediaDto>,
    val total_pages: Int
)

interface TmdbApiService {
    @GET("trending/all/day")
    suspend fun getTrending(): TmdbResponse

    @GET("movie/popular")
    suspend fun getPopularMovies(@Query("page") page: Int = 1): TmdbResponse

    @GET("tv/popular")
    suspend fun getPopularShows(@Query("page") page: Int = 1): TmdbResponse

    @GET("search/multi")
    suspend fun searchMulti(@Query("query") query: String): TmdbResponse
}
