package com.vision.tv.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET

data class IptvChannel(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("country") val country: String? = null,
    @SerializedName("categories") val categories: List<String> = emptyList(),
    @SerializedName("logo") val logo: String? = null,
    @SerializedName("is_nsfw") val isNsfw: Boolean = false
)

data class IptvStream(
    @SerializedName("channel") val channel: String? = null,
    @SerializedName("url") val url: String,
    @SerializedName("quality") val quality: String? = null
)

interface IptvApi {
    @GET("channels.json")
    suspend fun getChannels(): List<IptvChannel>

    @GET("streams.json")
    suspend fun getStreams(): List<IptvStream>

    companion object {
        const val BASE_URL = "https://iptv-org.github.io/api/"
        const val FALLBACK_AR_URL = "https://dearbulut.github.io/iptv/api/v1/by-country/ar.json"
        const val M3U_AR_URL = "https://iptv-org.github.io/iptv/countries/ar.m3u"
    }
}
