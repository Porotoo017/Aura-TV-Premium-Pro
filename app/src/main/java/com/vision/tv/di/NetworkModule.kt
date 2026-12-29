package com.vision.tv.di

import com.vision.tv.data.ApiService
import com.vision.tv.data.remote.ArchiveApi
import com.vision.tv.data.remote.IptvApi
import com.vision.tv.data.remote.OMDbApi
import com.vision.tv.data.remote.SportsApi
import com.vision.tv.data.remote.TmdbApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                )
                .build()
            chain.proceed(req)
        }
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl("https://iptv-org.github.io/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    @Provides
    @Singleton
    fun provideApiService(retrofit: Retrofit): ApiService =
        retrofit.create(ApiService::class.java)

    @Provides
    @Singleton
    @Named("iptv")
    fun provideIptvRetrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(IptvApi.BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    @Provides
    @Singleton
    fun provideIptvApi(@Named("iptv") retrofit: Retrofit): IptvApi =
        retrofit.create(IptvApi::class.java)

    @Provides
    @Singleton
    @Named("tmdb")
    fun provideTmdbRetrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(TmdbApi.BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    @Provides
    @Singleton
    fun provideTmdbApi(@Named("tmdb") retrofit: Retrofit): TmdbApi =
        retrofit.create(TmdbApi::class.java)

    @Provides
    @Singleton
    @Named("omdb")
    fun provideOmdbRetrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(OMDbApi.BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    @Provides
    @Singleton
    fun provideOmdbApi(@Named("omdb") retrofit: Retrofit): OMDbApi =
        retrofit.create(OMDbApi::class.java)

    @Provides
    @Singleton
    @Named("archive")
    fun provideArchiveRetrofit(client: OkHttpClient): Retrofit {
        val archiveClient = client.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(ArchiveApi.BASE_URL)
            .client(archiveClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideArchiveApi(@Named("archive") retrofit: Retrofit): ArchiveApi =
        retrofit.create(ArchiveApi::class.java)

    @Provides
    @Singleton
    @Named("sports")
    fun provideSportsRetrofit(client: OkHttpClient): Retrofit {
        val sportsClient = client.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(SportsApi.BASE_URL)
            .client(sportsClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideSportsApi(@Named("sports") retrofit: Retrofit): SportsApi =
        retrofit.create(SportsApi::class.java)
}
