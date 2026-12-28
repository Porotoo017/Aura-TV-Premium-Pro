package com.vision.tv.data

import com.vision.tv.BuildConfig
import com.vision.tv.data.dao.ChannelDao
import com.vision.tv.data.dao.TmdbCatalogDao
import com.vision.tv.data.model.Channel
import com.vision.tv.data.model.TmdbCatalogEntity
import com.vision.tv.data.remote.CountryProviders
import com.vision.tv.data.remote.IptvApi
import okhttp3.OkHttpClient
import okhttp3.Request
import com.vision.tv.data.remote.OMDbApi
import com.vision.tv.data.remote.TmdbApi
import com.vision.tv.data.remote.TmdbItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
    private val channelDao: ChannelDao,
    private val okHttpClient: OkHttpClient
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
        pages: IntRange = 1..INITIAL_PAGES
    ) = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.TMDB_API_KEY
        if (apiKey.isBlank()) {
            Timber.w("TMDB_API_KEY no configurada; omitiendo syncMovies.")
            return@withContext
        }
        try {
            val now = System.currentTimeMillis()
            val items = coroutineScope {
                val discoverJobs = pages.map { p ->
                    async {
                        runCatching { tmdbApi.discoverMovies(apiKey = apiKey, watchRegion = region, page = p).results }
                            .getOrDefault(emptyList())
                    }
                }
                val extraJobs = listOf(
                    async {
                        runCatching { tmdbApi.getNowPlayingMovies(apiKey = apiKey, region = region, page = 1).results }
                            .getOrDefault(emptyList())
                    },
                    async {
                        runCatching { tmdbApi.getPopularMovies(apiKey = apiKey, region = region, page = 1).results }
                            .getOrDefault(emptyList())
                    },
                    async {
                        runCatching { tmdbApi.getTopRatedMovies(apiKey = apiKey, region = region, page = 1).results }
                            .getOrDefault(emptyList())
                    }
                )
                (discoverJobs + extraJobs).awaitAll().flatten()
            }

            val entities = items
                .filter { it.displayTitle.isNotBlank() }
                .distinctBy { it.id }
                .map { it.toEntity(mediaType = "movie", region = region, updatedAt = now) }

            if (entities.isNotEmpty()) {
                tmdbCatalogDao.upsertAll(entities)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error sincronizando películas desde TMDB (region=%s)", region)
        }
    }

    suspend fun loadMoreMovies(page: Int, region: String = TmdbApi.DEFAULT_REGION): Int =
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.TMDB_API_KEY
            if (apiKey.isBlank()) return@withContext 0
            try {
                val now = System.currentTimeMillis()
                val res = coroutineScope {
                    val d = async {
                        runCatching { tmdbApi.discoverMovies(apiKey = apiKey, watchRegion = region, page = page).results }
                            .getOrDefault(emptyList())
                    }
                    val p = async {
                        runCatching { tmdbApi.getPopularMovies(apiKey = apiKey, region = region, page = page).results }
                            .getOrDefault(emptyList())
                    }
                    d.await() + p.await()
                }
                val entities = res
                    .filter { it.displayTitle.isNotBlank() }
                    .distinctBy { it.id }
                    .map { it.toEntity(mediaType = "movie", region = region, updatedAt = now) }
                if (entities.isNotEmpty()) {
                    tmdbCatalogDao.upsertAll(entities)
                }
                entities.size
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Error cargando página %d de películas", page)
                0
            }
        }

    suspend fun syncSeries(
        region: String = TmdbApi.DEFAULT_REGION,
        pages: IntRange = 1..INITIAL_PAGES
    ) = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.TMDB_API_KEY
        if (apiKey.isBlank()) {
            Timber.w("TMDB_API_KEY no configurada; omitiendo syncSeries.")
            return@withContext
        }
        try {
            val now = System.currentTimeMillis()
            val items = coroutineScope {
                val discoverJobs = pages.map { p ->
                    async {
                        runCatching { tmdbApi.discoverTv(apiKey = apiKey, watchRegion = region, page = p).results }
                            .getOrDefault(emptyList())
                    }
                }
                val extraJobs = listOf(
                    async {
                        runCatching { tmdbApi.getPopularTv(apiKey = apiKey, page = 1).results }
                            .getOrDefault(emptyList())
                    },
                    async {
                        runCatching { tmdbApi.getTopRatedTv(apiKey = apiKey, page = 1).results }
                            .getOrDefault(emptyList())
                    }
                )
                (discoverJobs + extraJobs).awaitAll().flatten()
            }

            val entities = items
                .filter { it.displayTitle.isNotBlank() }
                .distinctBy { it.id }
                .map { it.toEntity(mediaType = "tv", region = region, updatedAt = now) }

            if (entities.isNotEmpty()) {
                tmdbCatalogDao.upsertAll(entities)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error sincronizando series desde TMDB (region=%s)", region)
        }
    }

    suspend fun loadMoreSeries(page: Int, region: String = TmdbApi.DEFAULT_REGION): Int =
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.TMDB_API_KEY
            if (apiKey.isBlank()) return@withContext 0
            try {
                val now = System.currentTimeMillis()
                val res = coroutineScope {
                    val d = async {
                        runCatching { tmdbApi.discoverTv(apiKey = apiKey, watchRegion = region, page = page).results }
                            .getOrDefault(emptyList())
                    }
                    val p = async {
                        runCatching { tmdbApi.getPopularTv(apiKey = apiKey, page = page).results }
                            .getOrDefault(emptyList())
                    }
                    d.await() + p.await()
                }
                val entities = res
                    .filter { it.displayTitle.isNotBlank() }
                    .distinctBy { it.id }
                    .map { it.toEntity(mediaType = "tv", region = region, updatedAt = now) }
                if (entities.isNotEmpty()) {
                    tmdbCatalogDao.upsertAll(entities)
                }
                entities.size
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Error cargando página %d de series", page)
                0
            }
        }

    /**
     * Búsqueda global en TODO TMDB (películas y series reales, páginas 1 y 2).
     * Excluye personas y guarda resultados en Room para que queden disponibles offline.
     */
    suspend fun searchAll(query: String, region: String = TmdbApi.DEFAULT_REGION): List<TmdbCatalogEntity> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            val apiKey = BuildConfig.TMDB_API_KEY
            if (clean.length < 2 || apiKey.isBlank()) return@withContext emptyList()
            try {
                val now = System.currentTimeMillis()
                val rawItems = coroutineScope {
                    (1..2).map { page ->
                        async {
                            runCatching {
                                tmdbApi.searchMulti(
                                    apiKey = apiKey,
                                    query = clean,
                                    page = page
                                ).results
                            }.getOrDefault(emptyList())
                        }
                    }.awaitAll().flatten()
                }

                val entities = rawItems
                    .filter { (it.mediaType == "movie" || it.mediaType == "tv") && it.displayTitle.isNotBlank() }
                    .distinctBy { "${it.mediaType}_${it.id}" }
                    .map { item ->
                        item.toEntity(
                            mediaType = item.mediaType ?: "movie",
                            region = region,
                            updatedAt = now
                        )
                    }

                if (entities.isNotEmpty()) {
                    tmdbCatalogDao.upsertAll(entities)
                }
                entities
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Error buscando %s en TMDB", clean)
                emptyList()
            }
        }

    /**
     * Enriquece el rating IMDb en vivo desde OMDb al abrir el detalle de un título.
     */
    suspend fun fetchImdbRating(item: TmdbCatalogEntity): String? = withContext(Dispatchers.IO) {
        if (!item.imdbRating.isNullOrBlank()) return@withContext item.imdbRating
        val omdbKey = BuildConfig.OMDB_API_KEY
        if (omdbKey.isBlank() || item.title.isBlank()) return@withContext null
        try {
            val res = omdbApi.getMovie(key = omdbKey, title = item.title)
            val rating = if (res.isSuccess) res.imdbRating?.takeUnless { it == "N/A" } else null
            if (!rating.isNullOrBlank()) {
                tmdbCatalogDao.upsertAll(listOf(item.copy(imdbRating = rating)))
            }
            rating
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "No se pudo consultar OMDb para %s", item.title)
            null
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

    private fun TmdbItem.toEntity(
        mediaType: String,
        region: String,
        updatedAt: Long
    ): TmdbCatalogEntity = TmdbCatalogEntity(
        id = id,
        mediaType = mediaType,
        title = displayTitle,
        overview = overview.orEmpty(),
        posterUrl = fullPosterUrl,
        backdropUrl = fullBackdropUrl,
        voteAverage = voteAverage ?: 0.0,
        releaseDate = displayDate,
        imdbRating = null,
        region = region,
        updatedAt = updatedAt
    )

    suspend fun fetchTrailerUrl(item: TmdbCatalogEntity): String? = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.TMDB_API_KEY
        if (apiKey.isBlank()) return@withContext null
        try {
            val esList = if (item.mediaType == "tv") {
                runCatching { tmdbApi.getTvVideos(item.id, apiKey, "es-AR").results }.getOrDefault(emptyList())
            } else {
                runCatching { tmdbApi.getMovieVideos(item.id, apiKey, "es-AR").results }.getOrDefault(emptyList())
            }
            val list = if (esList.any { it.site.equals("YouTube", true) }) esList else {
                if (item.mediaType == "tv") {
                    runCatching { tmdbApi.getTvVideos(item.id, apiKey, "en-US").results }.getOrDefault(emptyList())
                } else {
                    runCatching { tmdbApi.getMovieVideos(item.id, apiKey, "en-US").results }.getOrDefault(emptyList())
                }
            }
            val best = list
                .filter { it.site.equals("YouTube", ignoreCase = true) && it.key.isNotBlank() }
                .sortedWith(
                    compareByDescending<com.vision.tv.data.remote.TmdbVideo> { it.type.equals("Trailer", true) }
                        .thenByDescending { it.official }
                        .thenByDescending { it.language.equals("es", true) }
                )
                .firstOrNull()
            best?.let { "https://www.youtube.com/watch?v=${it.key}" }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Error obteniendo tráiler TMDB para %s", item.title)
            null
        }
    }

    suspend fun fetchWatchProvidersAr(item: TmdbCatalogEntity): CountryProviders? = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.TMDB_API_KEY
        if (apiKey.isBlank()) return@withContext null
        try {
            val res = if (item.mediaType == "tv") {
                tmdbApi.getTvProviders(item.id, apiKey)
            } else {
                tmdbApi.getMovieProviders(item.id, apiKey)
            }
            res.results["AR"] ?: res.results["US"]
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Error obteniendo plataformas AR para %s", item.title)
            null
        }
    }

    /**
     * Descarga películas, series, documentales y animé COMPLETOS, gratis y legales
     * desde los feeds RSS oficiales de YouTube en español (100% reproducibles dentro de la app).
     */
    suspend fun fetchFreeFullVod(): List<Channel> = withContext(Dispatchers.IO) {
        try {
            coroutineScope {
                FREE_VOD_FEEDS.map { (feedUrl, category) ->
                    async { parseYouTubeFeed(feedUrl, category) }
                }.awaitAll().flatten()
            }.distinctBy { it.url }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Error cargando películas/series gratis legales")
            emptyList()
        }
    }

    private fun parseYouTubeFeed(feedUrl: String, category: String): List<Channel> {
        return try {
        val req = Request.Builder().url(feedUrl).build()
        val xml = okHttpClient.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
        }
        if (xml.isBlank()) return emptyList()
        val entryRegex = Regex("<entry>([\\s\\S]*?)</entry>")
        val idRegex = Regex("<yt:videoId>([^<]+)</yt:videoId>")
        val titleRegex = Regex("<title>([^<]+)</title>")
        entryRegex.findAll(xml).mapNotNull { match ->
            val block = match.groupValues[1]
            val vid = idRegex.find(block)?.groupValues?.getOrNull(1)?.trim() ?: return@mapNotNull null
            val rawTitle = titleRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val cleanTitle = rawTitle
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
            if (cleanTitle.isBlank()) return@mapNotNull null
            Channel(
                id = "ytvod_$vid",
                name = cleanTitle,
                url = "https://www.youtube.com/watch?v=$vid",
                logoUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                group = category,
                youtubeUrl = "https://www.youtube.com/watch?v=$vid",
                sourceType = "youtube"
            )
        }.toList()
        } catch (e: Exception) {
            Timber.w(e, "Feed gratis no disponible: %s", feedUrl)
            emptyList()
        }
    }

    companion object {
        private val FREE_VOD_FEEDS = listOf(
            "https://www.youtube.com/feeds/videos.xml?channel_id=UCRAFplJ4UGiN86otx8BS7EA" to "Cine Gratis",
            "https://www.youtube.com/feeds/videos.xml?channel_id=UCQJZ7iNyu1wBhwmkfB9lS5g" to "Cine Gratis",
            "https://www.youtube.com/feeds/videos.xml?channel_id=UC_Mju3Zurggt849hYA_y2yQ" to "Cine Gratis",
            "https://www.youtube.com/feeds/videos.xml?channel_id=UCAuabZuJSlRsvZl6Sq_FueA" to "Cine Gratis",
            "https://www.youtube.com/feeds/videos.xml?channel_id=UC4AkHVCqx5f_N4AABvPxRiQ" to "Series Gratis",
            "https://www.youtube.com/feeds/videos.xml?playlist_id=PLuVQHfAY44hY9N_dLO4Yl3JmSGHyqrhxD" to "Documentales",
            "https://www.youtube.com/feeds/videos.xml?playlist_id=PLZ6TIj4tHEIuRptThLWBRv97xry6gt2We" to "Documentales",
            "https://www.youtube.com/feeds/videos.xml?playlist_id=PLeb5KurR3ZBC_JkBC821g_hc5WJV0qrrv" to "Infantil",
            "https://www.youtube.com/feeds/videos.xml?playlist_id=PLhLIuhReJ4cdIcf5nP50LRagF8tO1dX8P" to "Animé"
        )
        private const val INITIAL_PAGES = 5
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
