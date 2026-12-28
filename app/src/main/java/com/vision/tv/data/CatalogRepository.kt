package com.vision.tv.data

import com.vision.tv.BuildConfig
import com.vision.tv.data.dao.ChannelDao
import com.vision.tv.data.dao.TmdbCatalogDao
import com.vision.tv.data.model.Channel
import com.vision.tv.data.model.TmdbCatalogEntity
import com.vision.tv.data.remote.IptvApi
import com.vision.tv.data.remote.OMDbApi
import com.vision.tv.data.remote.TmdbApi
import com.vision.tv.data.remote.TmdbItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogRepository @Inject constructor(
    private val tmdbApi: TmdbApi,
    private val iptvApi: IptvApi,
    private val omdbApi: OMDbApi,
    private val tmdbCatalogDao: TmdbCatalogDao,
    private val channelDao: ChannelDao
) {

    fun getMovies(region: String = TmdbApi.DEFAULT_REGION): Flow<List<TmdbCatalogEntity>> =
        tmdbCatalogDao.getAllMovies().onStart {
            syncMovies(region)
        }

    fun getSeries(region: String = TmdbApi.DEFAULT_REGION): Flow<List<TmdbCatalogEntity>> =
        tmdbCatalogDao.getAllSeries().onStart {
            syncSeries(region)
        }

    fun getLiveChannels(): Flow<List<Channel>> = channelDao.getAll()

    suspend fun syncMovies(
        region: String = TmdbApi.DEFAULT_REGION,
        page: Int = 1
    ) = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.TMDB_API_KEY
        if (apiKey.isBlank()) {
            Timber.w("TMDB_API_KEY no configurada; omitiendo syncMovies.")
            return@withContext
        }
        try {
            val response = tmdbApi.discoverMovies(
                apiKey = apiKey,
                watchRegion = region,
                page = page
            )
            val now = System.currentTimeMillis()
            val entities = response.results
                .filter { it.displayTitle.isNotBlank() }
                .mapIndexed { index, item ->
                    val imdbRating = if (index < OMDB_ENRICH_LIMIT) {
                        fetchImdbRatingOrNull(item.displayTitle)
                    } else {
                        null
                    }
                    item.toEntity(mediaType = "movie", region = region, updatedAt = now, imdbRating = imdbRating)
                }
            if (entities.isNotEmpty()) {
                tmdbCatalogDao.upsertAll(entities)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error sincronizando películas desde TMDB (region=%s)", region)
        }
    }

    suspend fun syncSeries(
        region: String = TmdbApi.DEFAULT_REGION,
        page: Int = 1
    ) = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.TMDB_API_KEY
        if (apiKey.isBlank()) {
            Timber.w("TMDB_API_KEY no configurada; omitiendo syncSeries.")
            return@withContext
        }
        try {
            val response = tmdbApi.discoverTv(
                apiKey = apiKey,
                watchRegion = region,
                page = page
            )
            val now = System.currentTimeMillis()
            val entities = response.results
                .filter { it.displayTitle.isNotBlank() }
                .mapIndexed { index, item ->
                    val imdbRating = if (index < OMDB_ENRICH_LIMIT) {
                        fetchImdbRatingOrNull(item.displayTitle)
                    } else {
                        null
                    }
                    item.toEntity(mediaType = "tv", region = region, updatedAt = now, imdbRating = imdbRating)
                }
            if (entities.isNotEmpty()) {
                tmdbCatalogDao.upsertAll(entities)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error sincronizando series desde TMDB (region=%s)", region)
        }
    }

    suspend fun syncLiveChannels(country: String = "AR"): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val channels = iptvApi.getChannels()
            val streams = iptvApi.getStreams()

            val streamsByChannel = streams
                .filter { !it.channel.isNullOrBlank() && it.url.startsWith("http") }
                .groupBy { it.channel!! }

            val arEntities = channels
                .filter { it.country.equals(country, ignoreCase = true) && !it.isNsfw }
                .mapNotNull { ch ->
                    val candidates = streamsByChannel[ch.id].orEmpty()
                    val bestStream = candidates.maxByOrNull { stream ->
                        val httpsScore = if (stream.url.startsWith("https://")) 10000 else 0
                        val qualityDigits = stream.quality.orEmpty().lowercase().replace("p", "").toIntOrNull() ?: 0
                        httpsScore + qualityDigits
                    } ?: return@mapNotNull null

                    val cleanUrl = bestStream.url.trim()
                    if (BLOCKED_DOMAINS.any { cleanUrl.contains(it, ignoreCase = true) }) {
                        return@mapNotNull null
                    }
                    Channel(
                        id = ch.id,
                        name = ch.name,
                        url = cleanUrl,
                        logoUrl = ch.logo,
                        group = ch.categories.firstOrNull() ?: "General"
                    )
                }
                .sortedBy { it.name.lowercase() }

            if (arEntities.isNotEmpty()) {
                channelDao.insertAll(arEntities)
            }
            Result.success(arEntities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error sincronizando canales en vivo desde iptv-org")
            Result.failure(e)
        }
    }

    private suspend fun fetchImdbRatingOrNull(title: String): String? {
        val omdbKey = BuildConfig.OMDB_API_KEY
        if (omdbKey.isBlank() || title.isBlank()) return null
        return try {
            val res = omdbApi.getMovie(key = omdbKey, title = title)
            if (res.isSuccess) res.imdbRating?.takeUnless { it == "N/A" } else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "No se pudo consultar OMDb para '%s'", title)
            null
        }
    }

    private fun TmdbItem.toEntity(
        mediaType: String,
        region: String,
        updatedAt: Long,
        imdbRating: String?
    ): TmdbCatalogEntity = TmdbCatalogEntity(
        id = id,
        mediaType = mediaType,
        title = displayTitle,
        overview = overview.orEmpty(),
        posterUrl = fullPosterUrl,
        backdropUrl = fullBackdropUrl,
        voteAverage = voteAverage ?: 0.0,
        releaseDate = displayDate,
        imdbRating = imdbRating,
        region = region,
        updatedAt = updatedAt
    )

    companion object {
        private const val OMDB_ENRICH_LIMIT = 10
        private val BLOCKED_DOMAINS = listOf(
            "telefe-live.com",
            "tn-live.com",
            "premium-cdn.com",
            "edge-hls.telefe.com",
            "live-hls.tn.com.ar",
            "live-hls.eltrecetv.com.ar"
        )
    }
}
