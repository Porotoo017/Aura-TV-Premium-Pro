package com.vision.tv.data

import com.vision.tv.data.remote.ArchiveApi
import com.vision.tv.data.remote.ArchiveItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArchiveRepository @Inject constructor(
    private val archiveApi: ArchiveApi
) {
    private data class CacheEntry<T>(
        val value: T,
        val timestampMs: Long
    )

    private val searchCache = ConcurrentHashMap<String, CacheEntry<List<ArchiveItem>>>()
    private val streamCache = ConcurrentHashMap<String, CacheEntry<String>>()

    suspend fun searchMovies(
        query: String = ArchiveApi.DEFAULT_MOVIES_QUERY,
        page: Int = 1,
        rows: Int = 50
    ): List<ArchiveItem> = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(1)
        val safeRows = rows.coerceIn(1, 100)
        val cacheKey = "${query.trim()}|p=$safePage|r=$safeRows"
        val now = System.currentTimeMillis()

        searchCache[cacheKey]?.let { entry ->
            if (now - entry.timestampMs < CACHE_TTL_MS) {
                return@withContext entry.value
            }
        }

        try {
            val response = archiveApi.searchMovies(
                query = query,
                page = safePage,
                rows = safeRows
            )
            val items = response.response?.docs
                .orEmpty()
                .filter { it.identifier.isNotBlank() }
                .distinctBy { it.identifier }

            if (items.isNotEmpty()) {
                searchCache[cacheKey] = CacheEntry(items, now)
            }
            items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error buscando en Internet Archive (query=%s, page=%d)", query, safePage)
            searchCache[cacheKey]?.value.orEmpty()
        }
    }

    suspend fun searchSeries(
        query: String = ArchiveApi.DEFAULT_SERIES_QUERY,
        page: Int = 1,
        rows: Int = 50
    ): List<ArchiveItem> = searchMovies(query = query, page = page, rows = rows)

    suspend fun resolveStreamUrl(identifier: String): String? = withContext(Dispatchers.IO) {
        val cleanId = identifier.trim()
        if (cleanId.isBlank()) return@withContext null

        val now = System.currentTimeMillis()
        streamCache[cleanId]?.let { entry ->
            if (now - entry.timestampMs < CACHE_TTL_MS) {
                return@withContext entry.value
            }
        }

        try {
            val metadata = archiveApi.getMetadata(cleanId)
            val url = metadata.resolveMp4Url(cleanId)
            if (!url.isNullOrBlank()) {
                streamCache[cleanId] = CacheEntry(url, now)
            } else {
                Timber.w("Internet Archive sin archivo MP4 reproducible para %s", cleanId)
            }
            url
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error obteniendo metadata de Internet Archive (id=%s)", cleanId)
            null
        }
    }

    fun buildFreeSearchQuery(
        rawQuery: String,
        seriesOnly: Boolean = false,
        year: String? = null
    ): String {
        val sanitized = rawQuery.trim().replace("\"", "").replace(Regex("[()]+"), " ")
        if (sanitized.isBlank()) {
            return if (seriesOnly) ArchiveApi.DEFAULT_SERIES_QUERY else ArchiveApi.DEFAULT_MOVIES_QUERY
        }
        val scope = if (seriesOnly) {
            "(collection:classic_tv OR collection:television)"
        } else {
            "(collection:feature_films OR subject:movie OR subject:pelicula)"
        }
        val cleanYear = year?.trim()?.takeIf { it.length == 4 && it.all(Char::isDigit) }
        val yearClause = if (cleanYear != null) " AND year:$cleanYear" else ""
        return "mediatype:movies AND $scope AND (title:(\"$sanitized\") OR description:(\"$sanitized\"))$yearClause"
    }

    companion object {
        const val CACHE_TTL_MS = 60L * 60L * 1000L // 1 hora
    }
}
