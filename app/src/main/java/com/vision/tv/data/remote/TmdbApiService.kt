package com.vision.tv.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {
    @GET("trending/all/day")
    suspend fun getTrending(): TmdbResponse

    @GET("movie/popular")
    suspend fun getPopularMovies(): TmdbResponse

    @GET("tv/popular")
    suspend fun getPopularSeries(): TmdbResponse

    @GET("search/multi")
    suspend fun searchMulti(@Query("query") query: String): TmdbResponse

    companion object {
        const val BASE_URL = "https://api.themoviedb.org/3/"
        const val IMAGE_BASE_URL = "https://image.tmdb.org/t/p/w500"
        const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/original"
    }
}
