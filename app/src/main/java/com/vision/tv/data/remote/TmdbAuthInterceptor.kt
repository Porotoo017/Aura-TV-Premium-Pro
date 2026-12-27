package com.vision.tv.data.remote

import okhttp3.Interceptor
import okhttp3.Response

class TmdbAuthInterceptor(private val apiKey: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val originalUrl = originalRequest.url

        val urlWithKey = originalUrl.newBuilder()
            .addQueryParameter("api_key", apiKey)
            .addQueryParameter("language", "es-AR")
            .build()

        val request = originalRequest.newBuilder()
            .url(urlWithKey)
            .header("Accept", "application/json")
            .build()

        return chain.proceed(request)
    }
}
