package com.vision.tv.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApi {

    @GET("/3/discover/movie")
    suspend fun discoverMovies(
        @Query("api_key") apiKey: String,
        @Query("watch_region") watchRegion: String = DEFAULT_REGION,
        @Query("with_watch_providers") withWatchProviders: String = DEFAULT_PROVIDERS,
        @Query("with_watch_monetization_types") monetizationTypes: String = DEFAULT_MONETIZATION,
        @Query("language") language: String = DEFAULT_LANGUAGE,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1
    ): TmdbResponse

    @GET("/3/discover/tv")
    suspend fun discoverTv(
        @Query("api_key") apiKey: String,
        @Query("watch_region") watchRegion: String = DEFAULT_REGION,
        @Query("with_watch_providers") withWatchProviders: String = DEFAULT_PROVIDERS,
        @Query("with_watch_monetization_types") monetizationTypes: String = DEFAULT_MONETIZATION,
        @Query("language") language: String = DEFAULT_LANGUAGE,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1
    ): TmdbResponse

    @GET("/3/movie/popular")
    suspend fun getPopularMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = DEFAULT_LANGUAGE,
        @Query("region") region: String = DEFAULT_REGION,
        @Query("page") page: Int = 1
    ): TmdbResponse

    @GET("/3/movie/now_playing")
    suspend fun getNowPlayingMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = DEFAULT_LANGUAGE,
        @Query("region") region: String = DEFAULT_REGION,
        @Query("page") page: Int = 1
    ): TmdbResponse

    @GET("/3/movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = DEFAULT_LANGUAGE,
        @Query("region") region: String = DEFAULT_REGION,
        @Query("page") page: Int = 1
    ): TmdbResponse

    @GET("/3/tv/popular")
    suspend fun getPopularTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = DEFAULT_LANGUAGE,
        @Query("page") page: Int = 1
    ): TmdbResponse

    @GET("/3/tv/top_rated")
    suspend fun getTopRatedTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = DEFAULT_LANGUAGE,
        @Query("page") page: Int = 1
    ): TmdbResponse

    @GET("/3/search/multi")
    suspend fun searchMulti(
        @Query("api_key") apiKey: String,
        @Query("query") query: String,
        @Query("language") language: String = DEFAULT_LANGUAGE,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1
    ): TmdbResponse

    @GET("/3/movie/{movie_id}/watch/providers")
    suspend fun getMovieProviders(
        @Path("movie_id") movieId: Long,
        @Query("api_key") apiKey: String
    ): ProvidersResponse

    @GET("/3/tv/{tv_id}/watch/providers")
    suspend fun getTvProviders(
        @Path("tv_id") tvId: Long,
        @Query("api_key") apiKey: String
    ): ProvidersResponse

    @GET("/3/movie/{movie_id}/videos")
    suspend fun getMovieVideos(
        @Path("movie_id") movieId: Long,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = DEFAULT_LANGUAGE
    ): TmdbVideosResponse

    @GET("/3/tv/{tv_id}/videos")
    suspend fun getTvVideos(
        @Path("tv_id") tvId: Long,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = DEFAULT_LANGUAGE
    ): TmdbVideosResponse

    companion object {
        const val BASE_URL = "https://api.themoviedb.org/"
        const val DEFAULT_REGION = "AR"
        const val DEFAULT_PROVIDERS = "8|9|337|1899|531|350"
        const val DEFAULT_MONETIZATION = "flatrate"
        const val DEFAULT_LANGUAGE = "es-AR"
    }
}
