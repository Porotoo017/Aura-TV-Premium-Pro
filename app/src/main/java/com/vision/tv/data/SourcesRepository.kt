package com.vision.tv.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.vision.tv.data.dao.ChannelDao
import com.vision.tv.data.model.Channel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class SourcesPayload(
    @SerializedName("source") val source: String? = null,
    @SerializedName("mode") val mode: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("channels") val channels: List<SourceChannel> = emptyList()
)

data class SourceChannel(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("country") val country: String? = null,
    @SerializedName("logoUrl") val logoUrl: String? = null,
    @SerializedName("url") val url: String,
    @SerializedName("backup_url") val backupUrl: String? = null,
    @SerializedName("youtube_url") val youtubeUrl: String? = null,
    @SerializedName("source_type") val sourceType: String? = "hls",
    @SerializedName("category") val category: String? = null,
    @SerializedName("quality") val quality: String? = null,
    @SerializedName("status") val status: String? = "unknown",
    @SerializedName("last_check") val lastCheck: String? = null
)

@Singleton
class SourcesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val channelDao: ChannelDao
) {
    private val gson = Gson()
    private val cacheFile = File(context.filesDir, CACHE_FILE_NAME)
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    suspend fun loadChannels(forceRefresh: Boolean = false): List<Channel> =
        withContext(Dispatchers.IO) {
            val payload = loadPayload(forceRefresh)
            payload.channels
                .filter { ch ->
                    val hasValidUrl = ch.url.startsWith("http://") || ch.url.startsWith("https://")
                    val hasPlayableFallback = !ch.youtubeUrl.isNullOrBlank() || !ch.backupUrl.isNullOrBlank()
                    val isOnline = ch.status.equals("online", ignoreCase = true) || ch.status.equals("unknown", ignoreCase = true)
                    hasValidUrl && (isOnline || hasPlayableFallback)
                }
                .map { ch ->
                    val isHlsDead = ch.status.equals("offline", ignoreCase = true)
                    val resolvedUrl = if (isHlsDead && !ch.youtubeUrl.isNullOrBlank()) {
                        ch.youtubeUrl
                    } else {
                        ch.url
                    }
                    val resolvedType = if (
                        resolvedUrl.contains("youtube.com", ignoreCase = true) ||
                        resolvedUrl.contains("youtu.be", ignoreCase = true)
                    ) {
                        "youtube"
                    } else {
                        ch.sourceType ?: "hls"
                    }
                    Channel(
                        id = ch.id,
                        name = ch.name,
                        url = resolvedUrl,
                        logoUrl = ch.logoUrl,
                        group = ch.category ?: "Aire Nacional",
                        backupUrl = ch.backupUrl?.takeIf { it != resolvedUrl },
                        youtubeUrl = ch.youtubeUrl,
                        sourceType = resolvedType
                    )
                }
        }

    suspend fun syncIntoDatabase(forceRefresh: Boolean = false): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                val channels = loadChannels(forceRefresh)
                if (channels.isNotEmpty()) {
                    // Limpiar canales provinciales viejos antes de insertar la grilla nacional curada
                    channelDao.deleteAll()
                    channelDao.insertAll(channels)
                }
                Result.success(channels.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error guardando canales nacionales de sources.json en Room")
                Result.failure(e)
            }
        }

    private fun loadPayload(forceRefresh: Boolean): SourcesPayload {
        val lastFetch = prefs.getLong(KEY_LAST_FETCH, 0L)
        val isCacheFresh = cacheFile.exists() && (System.currentTimeMillis() - lastFetch) < CACHE_TTL_MS

        if (!forceRefresh && isCacheFresh) {
            readCacheOrNull()?.let { return it }
        }

        fetchRemoteJson()?.let { json ->
            parsePayloadOrNull(json)?.let { parsed ->
                if (parsed.channels.isNotEmpty() && parsed.mode == "national_ar_only") {
                    writeCache(json)
                    return parsed
                }
            }
        }

        readCacheOrNull()?.takeIf { it.mode == "national_ar_only" }?.let { return it }

        return readBundledAsset()
    }

    private fun fetchRemoteJson(): String? = try {
        val request = Request.Builder()
            .url(REMOTE_SOURCES_URL)
            .header("Accept", "application/json")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }
    } catch (e: Exception) {
        Timber.w(e, "No se pudo descargar sources.json remoto; usando fallback local")
        null
    }

    private fun readCacheOrNull(): SourcesPayload? {
        if (!cacheFile.exists()) return null
        return try {
            parsePayloadOrNull(cacheFile.readText(Charsets.UTF_8))
                ?.takeIf { it.channels.isNotEmpty() }
        } catch (e: Exception) {
            Timber.w(e, "Error leyendo caché de sources.json")
            null
        }
    }

    private fun writeCache(json: String) {
        try {
            cacheFile.writeText(json, Charsets.UTF_8)
            prefs.edit().putLong(KEY_LAST_FETCH, System.currentTimeMillis()).apply()
        } catch (e: Exception) {
            Timber.w(e, "Error escribiendo caché de sources.json")
        }
    }

    private fun readBundledAsset(): SourcesPayload = try {
        val json = context.assets.open(ASSET_FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        parsePayloadOrNull(json) ?: SourcesPayload()
    } catch (e: Exception) {
        Timber.e(e, "Error leyendo %s local del APK", ASSET_FILE_NAME)
        SourcesPayload()
    }

    private fun parsePayloadOrNull(json: String): SourcesPayload? = try {
        gson.fromJson(json, SourcesPayload::class.java)
    } catch (e: Exception) {
        Timber.w(e, "JSON inválido en sources.json")
        null
    }

    companion object {
        const val REMOTE_SOURCES_URL =
            "https://raw.githubusercontent.com/Porotoo017/Aura-TV-Premium-Pro/main/app/src/main/assets/sources.json"
        const val CACHE_TTL_MS = 60L * 60L * 1000L
        private const val ASSET_FILE_NAME = "sources.json"
        private const val CACHE_FILE_NAME = "sources_national_cache.json"
        private const val PREFS_NAME = "sources_cache_prefs"
        private const val KEY_LAST_FETCH = "last_fetch_national_ms"
    }
}
