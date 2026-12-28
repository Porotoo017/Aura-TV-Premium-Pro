package com.vision.tv.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

data class OmdbResponse(
    @SerializedName("Title") val title: String? = null,
    @SerializedName("Year") val year: String? = null,
    @SerializedName("imdbRating") val imdbRating: String? = null,
    @SerializedName("imdbID") val imdbId: String? = null,
    @SerializedName("Plot") val plot: String? = null,
    @SerializedName("Poster") val poster: String? = null,
    @SerializedName("Response") val response: String? = null,
    @SerializedName("Error") val error: String? = null
) {
    val isSuccess: Boolean
        get() = response.equals("True", ignoreCase = true)
}

interface OMDbApi {
    @GET("/")
    suspend fun getMovie(
        @Query("apikey") key: String,
        @Query("t") title: String
    ): OmdbResponse

    companion object {
        const val BASE_URL = "https://www.omdbapi.com/"
    }
}
