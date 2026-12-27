package com.vision.tv.data.remote

import okhttp3.Interceptor
import okhttp3.Response

class TmdbAuthInterceptor(private val apiKey: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val originalUrl = original.url
        
        val url = originalUrl.newBuilder()
            .addQueryParameter("api_key", apiKey)
            .addQueryParameter("language", "es-ES")
            .build()
            
        val request = original.newBuilder()
            .url(url)
            .header("Accept", "application/json")
            .build()
            
        return chain.proceed(request)
    }
}
