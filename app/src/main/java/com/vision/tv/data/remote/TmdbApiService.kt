package com.vision.tv.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Endpoints complementarios de TMDB reutilizando TmdbResponse/TmdbItem de TmdbModels.kt
 * para evitar redeclaraciones en el mismo paquete.
 */
interface TmdbApiService {
    @GET("/3/trending/all/day")
    suspend fun getTrending(@Query("api_key") apiKey: String, @Query("language") language: String = "es-AR"): TmdbResponse

    @GET("/3/movie/now_playing")
    suspend fun getNowPlaying(
        @Query("api_key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("region") region: String = "AR",
        @Query("language") language: String = "es-AR"
    ): TmdbResponse

    @GET("/3/tv/on_the_air")
    suspend fun getOnTheAir(
        @Query("api_key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("language") language: String = "es-AR"
    ): TmdbResponse

    @GET("/3/movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("api_key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("language") language: String = "es-AR"
    ): TmdbResponse

    @GET("/3/search/multi")
    suspend fun searchMulti(
        @Query("api_key") apiKey: String,
        @Query("query") query: String,
        @Query("language") language: String = "es-AR"
    ): TmdbResponse
}
