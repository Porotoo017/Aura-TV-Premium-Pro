package com.vision.tv.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.vision.tv.data.model.Channel
import com.vision.tv.data.remote.SportCategory
import com.vision.tv.data.remote.SportEvent
import com.vision.tv.data.remote.ServerHealth
import com.vision.tv.data.remote.SportEventStatus
import com.vision.tv.data.remote.SportSource
import com.vision.tv.data.remote.StreamHeadersRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositorio 24/7 para la pestaña Deportes.
 *
 * Estado de verificación de las 4 URLs (29/12/2026):
 * 1) https://iqbal8846.github.io/sports-iptv/output/matches.json -> HTTP 200 OK (154 eventos)
 * 2) https://raw.githubusercontent.com/tvstreamindonesia/AutoUpdate/main/live_only.m3u -> HTTP 200 OK
 * 3) https://raw.githubusercontent.com/xr3ed/xr3ed-tv/main/xr3edtv-liveevent.m3u -> HTTP 404 Not Found (se captura sin romper)
 * 4) https://iptv-org.github.io/iptv/categories/sports.m3u -> HTTP 200 OK (canales deportivos 24/7 con #EXTVLCOPT)
 */
@Singleton
class SportsRepository @Inject constructor(
    private val apiService: ApiService,
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CACHE_TTL_MS = 5 * 60 * 1000L // 5 minutos

        const val MATCHES_JSON_URL =
            "https://iqbal8846.github.io/sports-iptv/output/matches.json"
        const val LIVE_ONLY_M3U_URL =
            "https://raw.githubusercontent.com/tvstreamindonesia/AutoUpdate/main/live_only.m3u"
        const val XR3ED_M3U_URL =
            "https://raw.githubusercontent.com/xr3ed/xr3ed-tv/main/xr3edtv-liveevent.m3u"
        const val IPTV_ORG_SPORTS_M3U_URL =
            "https://iptv-org.github.io/iptv/categories/sports.m3u"

        private const val PREFS_NAME = "aura_sports_prefs"
        private const val KEY_DISCLAIMER_ACCEPTED = "copyright_alert_accepted"
        private const val KEY_CUSTOM_M3U_URL = "custom_sports_m3u_url"
        private const val KEY_LAST_OK_URL_PREFIX = "last_ok_url_"
        private const val KEY_LAST_OK_NAME_PREFIX = "last_ok_name_"
        private const val KEY_FAILED_URLS_PREFIX = "failed_urls_"
        private val UNSUPPORTED_SCHEMES = listOf("rtmp://", "rtmps://", "mms://", "mmsh://", "udp://", "rtsp://")
        // Dominios verificados con cartel ruso de pago/QR vencido (29/12/2026)
        private val BLOCKED_EXPIRED_HOSTS = listOf(
            "akciatv.ru",
            "ottclub.xyz"
        )
        // Red privada BDIX (solo accesible desde proveedores internos de Bangladesh; timeout en Argentina)
        private val BLOCKED_REGION_LOCKED_HOSTS = listOf(
            "ftpbdlive.com",
            "103.135.253.32"
        )
        // Rutas placeholder rotas que devuelven HTTP 404
        private val BLOCKED_BROKEN_PATHS = listOf(
            "/asdfadsf/"
        )

        private val LOGO_REGEX = Regex("""tvg-logo="([^"]*)"""")
        private val GROUP_REGEX = Regex("""group-title="([^"]*)"""")
        private val INLINE_REF_REGEX = Regex("""http-referrer="([^"]*)"""", RegexOption.IGNORE_CASE)
        private val INLINE_UA_REGEX = Regex("""http-user-agent="([^"]*)"""", RegexOption.IGNORE_CASE)
        private val MATCH_LIVE_WINDOW_MS = 150 * 60 * 1000L // 2h 30m
        private val SCORE_PATTERN = Regex("""\d+\s*[-:]\s*\d+|\d+/\d+""")
    }

    private val gson = Gson()
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val mutex = Mutex()
    private var cachedEvents: List<SportEvent> = emptyList()
    private var cachedAtMs: Long = 0L

    private var cachedCustomChannels: List<Channel> = emptyList()
    private var cachedCustomUrl: String = ""
    private var cachedCustomAtMs: Long = 0L

    private val _serverHealthVersion = MutableStateFlow(0)
    val serverHealthVersion: StateFlow<Int> = _serverHealthVersion.asStateFlow()

    fun isLegalDisclaimerAccepted(): Boolean =
        prefs.getBoolean(KEY_DISCLAIMER_ACCEPTED, false)

    fun acceptLegalDisclaimer() {
        prefs.edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, true).apply()
    }

    fun getCustomSportsM3uUrl(): String =
        prefs.getString(KEY_CUSTOM_M3U_URL, "").orEmpty().trim()

    fun isBlockedUnplayableSource(url: String, serverName: String = ""): Boolean {
        val cleanUrl = url.trim().lowercase(Locale.US)
        val cleanName = serverName.trim().lowercase(Locale.US)
        if (BLOCKED_EXPIRED_HOSTS.any { cleanUrl.contains(it) }) return true
        if (BLOCKED_REGION_LOCKED_HOSTS.any { cleanUrl.contains(it) }) return true
        if (BLOCKED_BROKEN_PATHS.any { cleanUrl.contains(it) }) return true
        if (cleanName.contains("(bdix)") || cleanName.contains(" bdix") || cleanUrl.contains(".bdix.")) return true
        return false
    }

    fun isSupportedStreamUrl(url: String): Boolean {
        val clean = url.trim().lowercase(Locale.US)
        if (clean.isEmpty()) return false
        if (UNSUPPORTED_SCHEMES.any { clean.startsWith(it) }) return false
        if (isBlockedUnplayableSource(clean)) return false
        return clean.startsWith("http://") || clean.startsWith("https://")
    }

    private fun serverQualityRank(serverName: String): Int {
        val n = serverName.lowercase(Locale.US)
        return if (n.contains("1080p") || n.contains("fhd") || n.contains("hd") || n.contains("live")) 0 else 1
    }

    fun getLastWorkingServerUrl(eventId: String): String? =
        prefs.getString("$KEY_LAST_OK_URL_PREFIX$eventId", null)?.takeIf { it.isNotBlank() }

    fun getLastWorkingServerName(eventId: String): String? =
        prefs.getString("$KEY_LAST_OK_NAME_PREFIX$eventId", null)?.takeIf { it.isNotBlank() }

    private fun getFailedServerUrls(eventId: String): Set<String> =
        prefs.getStringSet("$KEY_FAILED_URLS_PREFIX$eventId", emptySet())?.toSet().orEmpty()

    fun getServerHealth(eventId: String, streamUrl: String): ServerHealth {
        val failed = getFailedServerUrls(eventId)
        if (streamUrl in failed) return ServerHealth.FAILED
        if (streamUrl == getLastWorkingServerUrl(eventId)) return ServerHealth.WORKED
        return ServerHealth.UNKNOWN
    }

    fun markServerSuccess(eventId: String, serverName: String, streamUrl: String) {
        if (eventId.isBlank() || streamUrl.isBlank()) return
        val updatedFailed = getFailedServerUrls(eventId).toMutableSet().apply { remove(streamUrl) }
        prefs.edit()
            .putString("$KEY_LAST_OK_URL_PREFIX$eventId", streamUrl)
            .putString("$KEY_LAST_OK_NAME_PREFIX$eventId", serverName)
            .putStringSet("$KEY_FAILED_URLS_PREFIX$eventId", updatedFailed)
            .apply()
        _serverHealthVersion.value = _serverHealthVersion.value + 1
    }

    fun markServerFailed(eventId: String, streamUrl: String) {
        if (eventId.isBlank() || streamUrl.isBlank()) return
        val updatedFailed = getFailedServerUrls(eventId).toMutableSet().apply { add(streamUrl) }
        val editor = prefs.edit().putStringSet("$KEY_FAILED_URLS_PREFIX$eventId", updatedFailed)
        if (getLastWorkingServerUrl(eventId) == streamUrl) {
            editor.remove("$KEY_LAST_OK_URL_PREFIX$eventId")
            editor.remove("$KEY_LAST_OK_NAME_PREFIX$eventId")
        }
        editor.apply()
        _serverHealthVersion.value = _serverHealthVersion.value + 1
    }

    fun getOrderedSources(event: SportEvent): List<SportSource> {
        val lastOk = getLastWorkingServerUrl(event.id)
        val failed = getFailedServerUrls(event.id)
        return event.sources
            .filter { isSupportedStreamUrl(it.streamUrl) && !isBlockedUnplayableSource(it.streamUrl, it.serverName) }
            .sortedWith(
                compareBy<SportSource> { src ->
                    when {
                        src.streamUrl == lastOk && src.streamUrl !in failed -> 0
                        src.streamUrl !in failed -> 1
                        else -> 2
                    }
                }.thenBy { serverQualityRank(it.serverName) }
            )
    }

    fun areAllServersFailed(event: SportEvent): Boolean {
        val supported = event.sources.filter { isSupportedStreamUrl(it.streamUrl) && !isBlockedUnplayableSource(it.streamUrl, it.serverName) }
        if (supported.isEmpty()) return false
        val failed = getFailedServerUrls(event.id)
        return supported.all { it.streamUrl in failed }
    }

    fun setCustomSportsM3uUrl(url: String) {
        val clean = url.trim()
        prefs.edit().putString(KEY_CUSTOM_M3U_URL, clean).apply()
        if (clean != cachedCustomUrl) {
            cachedCustomChannels = emptyList()
            cachedCustomAtMs = 0L
        }
    }

    suspend fun getEvents(forceRefresh: Boolean = false): List<SportEvent> = mutex.withLock {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedEvents.isNotEmpty() && (now - cachedAtMs) < CACHE_TTL_MS) {
            return@withLock cachedEvents
        }

        val fetched = withContext(Dispatchers.IO) {
            coroutineScope {
                val jsonJob = async { fetchIqbalMatches(now) }
                val liveOnlyJob = async { fetchM3uEvents(LIVE_ONLY_M3U_URL, "Live24h") }
                val xr3edJob = async { fetchM3uEvents(XR3ED_M3U_URL, "XR3ED") }
                val iptvSportsJob = async { fetchM3uEvents(IPTV_ORG_SPORTS_M3U_URL, "IPTV Sports 24/7", maxItems = 60, defaultStatus = SportEventStatus.LIVE) }

                val combined = jsonJob.await() + liveOnlyJob.await() + xr3edJob.await() + iptvSportsJob.await()
                combined
                    .distinctBy { "${it.id}_${it.homeTeam}_${it.awayTeam}" }
                    .sortedWith(
                        compareBy<SportEvent> {
                            when (it.status) {
                                SportEventStatus.LIVE -> 0
                                SportEventStatus.UPCOMING -> 1
                                SportEventStatus.FINISHED -> 2
                            }
                        }.thenBy { if (it.sources.isNotEmpty()) 0 else 1 }
                            .thenBy { it.category.ordinal }
                    )
            }
        }

        if (fetched.isNotEmpty()) {
            cachedEvents = fetched
            cachedAtMs = System.currentTimeMillis()
            return@withLock fetched
        }
        if (cachedEvents.isNotEmpty()) {
            return@withLock cachedEvents
        }
        emptyList()
    }

    suspend fun getCustomSportsM3uChannels(forceRefresh: Boolean = false): List<Channel> {
        val url = getCustomSportsM3uUrl()
        if (url.isBlank() || (!url.startsWith("http://", true) && !url.startsWith("https://", true))) {
            return emptyList()
        }
        val now = System.currentTimeMillis()
        if (!forceRefresh && url == cachedCustomUrl && cachedCustomChannels.isNotEmpty() && (now - cachedCustomAtMs) < CACHE_TTL_MS) {
            return cachedCustomChannels
        }
        return withContext(Dispatchers.IO) {
            try {
                val body = apiService.getPlaylist(url).use { it.string() }
                val parsed = parseSportsM3u(body, "M3U Usuario", maxItems = 120)
                    .flatMap { it.toPlayableChannels() }
                cachedCustomUrl = url
                cachedCustomChannels = parsed
                cachedCustomAtMs = System.currentTimeMillis()
                parsed
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Timber.e(e, "Error cargando M3U deportiva configurada por el usuario")
                cachedCustomChannels
            }
        }
    }

    fun findMatchingLiveChannels(event: SportEvent, allChannels: List<Channel>): List<Channel> {
        if (allChannels.isEmpty()) return emptyList()
        val broadcastTokens = event.broadcasts.map { it.lowercase() }
        val preferred = mutableListOf<Channel>()
        val generalSports = mutableListOf<Channel>()

        allChannels.forEach { ch ->
            val n = ch.name.lowercase()
            val g = ch.group.orEmpty().lowercase()
            val matchesBroadcast = broadcastTokens.any { token ->
                token.length >= 3 && (n.contains(token) || (token.contains("espn") && n.contains("espn")))
            }
            val isSportChannel = g.contains("sport") || g.contains("deporte") ||
                n.contains("espn") || n.contains("tyc") || n.contains("tnt sports") ||
                n.contains("fox sports") || n.contains("dsports") || n.contains("deportv")
            when {
                matchesBroadcast -> preferred += ch
                isSportChannel -> generalSports += ch
            }
        }
        return (preferred + generalSports).distinctBy { it.id }.take(8)
    }

    private suspend fun fetchIqbalMatches(nowMs: Long): List<SportEvent> {
        return try {
            val raw = apiService.getPlaylist(MATCHES_JSON_URL).use { it.string() }
            val listType = object : TypeToken<List<IqbalMatchDto>>() {}.type
            val items: List<IqbalMatchDto> = gson.fromJson(raw, listType) ?: emptyList()
            items.mapNotNull { dto -> mapIqbalMatch(dto, nowMs) }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Timber.e(e, "Error descargando matches.json de iqbal8846")
            emptyList()
        }
    }

    private fun mapIqbalMatch(dto: IqbalMatchDto, nowMs: Long): SportEvent? {
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return null
        val team1 = dto.team1?.takeIf { it.isNotBlank() } ?: return null
        val team2 = dto.team2?.takeIf { it.isNotBlank() } ?: ""
        val status = resolveStatus(dto.metaKeywords, dto.startTimestampMs, nowMs)
        val sources = dto.streamAds.orEmpty()
            .mapNotNull { ad ->
                val title = buildString {
                    append(ad.title?.takeIf { it.isNotBlank() } ?: "Servidor")
                    ad.quality?.takeIf { it.isNotBlank() }?.let { append(" ($it)") }
                }
                val url = ad.url?.trim()?.takeIf { isSupportedStreamUrl(it) && !isBlockedUnplayableSource(it, title) }
                    ?: return@mapNotNull null
                StreamHeadersRegistry.register(url, ad.referer, ad.userAgent, eventId = id, serverName = title)
                SportSource(
                    serverName = title,
                    streamUrl = url,
                    referer = ad.referer?.trim()?.takeIf { it.isNotBlank() },
                    userAgent = ad.userAgent?.trim()?.takeIf { it.isNotBlank() }
                )
            }
            .distinctBy { it.streamUrl }
            .sortedBy { serverQualityRank(it.serverName) }

        val timeText = formatLocalTime(dto.startTimestampMs, dto.date, dto.time, status)
        val desc = dto.description?.trim().orEmpty()
        val score = if (status != SportEventStatus.UPCOMING && desc.isNotBlank() && SCORE_PATTERN.containsMatchIn(desc)) {
            desc.substringBefore("|").trim().take(28)
        } else {
            null
        }

        return SportEvent(
            id = id,
            league = dto.eventName?.takeIf { it.isNotBlank() } ?: (dto.category ?: "Deportes"),
            homeTeam = team1,
            awayTeam = team2,
            homeLogo = dto.logo1?.takeIf { it.startsWith("http") },
            awayLogo = dto.logo2?.takeIf { it.startsWith("http") },
            status = status,
            time = timeText,
            score = score,
            category = mapCategory(dto.category, dto.eventName),
            sources = sources,
            broadcasts = dto.officialTv.orEmpty().filter { it.isNotBlank() }.distinct().take(4)
        )
    }

    private suspend fun fetchM3uEvents(
        url: String,
        serverTag: String,
        maxItems: Int = 50,
        defaultStatus: SportEventStatus = SportEventStatus.LIVE
    ): List<SportEvent> {
        return try {
            val raw = apiService.getPlaylist(url).use { it.string() }
            parseSportsM3u(raw, serverTag, maxItems, defaultStatus)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            // xr3edtv-liveevent.m3u devuelve 404 actualmente; se registra y no frena el resto
            Timber.e(e, "No se pudo leer lista M3U (%s)", url)
            emptyList()
        }
    }

    internal fun parseSportsM3u(
        content: String,
        serverTag: String,
        maxItems: Int = 50,
        defaultStatus: SportEventStatus = SportEventStatus.LIVE
    ): List<SportEvent> {
        val events = mutableListOf<SportEvent>()
        var pendingTitle: String? = null
        var pendingLogo: String? = null
        var pendingGroup: String? = null
        var pendingReferer: String? = null
        var pendingUserAgent: String? = null

        content.lineSequence().forEach { rawLine ->
            if (events.size >= maxItems) return@forEach
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingTitle = line.substringAfter(",", "").trim()
                    pendingLogo = LOGO_REGEX.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    pendingGroup = GROUP_REGEX.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    pendingReferer = INLINE_REF_REGEX.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    pendingUserAgent = INLINE_UA_REGEX.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter("#EXTVLCOPT:", "").trim()
                    when {
                        opt.startsWith("http-referrer=", ignoreCase = true) -> {
                            pendingReferer = opt.substringAfter("=").trim().takeIf { it.isNotBlank() }
                        }
                        opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                            pendingUserAgent = opt.substringAfter("=").trim().takeIf { it.isNotBlank() }
                        }
                    }
                }
                line.startsWith("#") -> Unit
                isSupportedStreamUrl(line) -> {
                    val title = pendingTitle.orEmpty().trim()
                    val isStandby = title.contains("standby", ignoreCase = true) ||
                        title.contains("belum ada siaran", ignoreCase = true)
                    if (title.isNotBlank() && !isStandby && !isBlockedUnplayableSource(line, title)) {
                        val parts = title.split(Regex("""\s+(?:vs\.?|VS\.?|-)\s+"""), limit = 2)
                        val home = parts[0].trim()
                        val away = parts.getOrNull(1)?.trim().orEmpty()
                        val evId = "m3u_${serverTag.hashCode()}_${line.hashCode()}"
                        StreamHeadersRegistry.register(line, pendingReferer, pendingUserAgent, eventId = evId, serverName = serverTag)
                        events += SportEvent(
                            id = evId,
                            league = pendingGroup ?: serverTag,
                            homeTeam = home,
                            awayTeam = away,
                            homeLogo = pendingLogo,
                            awayLogo = null,
                            status = defaultStatus,
                            time = if (defaultStatus == SportEventStatus.LIVE) "24/7" else "Próximo",
                            score = null,
                            category = mapCategory(pendingGroup, title),
                            sources = listOf(
                                SportSource(
                                    serverName = serverTag,
                                    streamUrl = line,
                                    referer = pendingReferer,
                                    userAgent = pendingUserAgent
                                )
                            )
                        )
                    }
                    pendingTitle = null
                    pendingLogo = null
                    pendingGroup = null
                    pendingReferer = null
                    pendingUserAgent = null
                }
            }
        }
        return events
    }

    private fun resolveStatus(metaKeywords: String?, startTsMs: Long?, nowMs: Long): SportEventStatus {
        val kw = metaKeywords.orEmpty().uppercase(Locale.US)
        if ("LIVE" in kw || "IN PROGRESS" in kw || "EN VIVO" in kw) return SportEventStatus.LIVE
        if ("FINISHED" in kw || "ENDED" in kw || "FINAL" in kw || "FT" in kw) return SportEventStatus.FINISHED
        if (startTsMs != null && startTsMs > 0L) {
            val delta = nowMs - startTsMs
            return when {
                delta < 0L -> SportEventStatus.UPCOMING
                delta <= MATCH_LIVE_WINDOW_MS -> SportEventStatus.LIVE
                else -> SportEventStatus.FINISHED
            }
        }
        return SportEventStatus.UPCOMING
    }

    private fun mapCategory(rawCategory: String?, titleOrLeague: String?): SportCategory {
        val hay = "${rawCategory.orEmpty()} ${titleOrLeague.orEmpty()}".lowercase(Locale.US)
        return when {
            hay.contains("football") || hay.contains("soccer") || hay.contains("sepak bola") ||
                hay.contains("futbol") || hay.contains("fútbol") || hay.contains("liga") ||
                hay.contains("premier") || hay.contains("champions") -> SportCategory.FOOTBALL
            hay.contains("basket") || hay.contains("nba") -> SportCategory.BASKETBALL
            hay.contains("tennis") || hay.contains("tenis") || hay.contains("atp") || hay.contains("wta") -> SportCategory.TENNIS
            hay.contains("box") || hay.contains("ufc") || hay.contains("mma") || hay.contains("fight") -> SportCategory.BOXING
            else -> SportCategory.OTHER
        }
    }

    private fun formatLocalTime(
        startTsMs: Long?,
        dateFallback: String?,
        timeFallback: String?,
        status: SportEventStatus
    ): String {
        if (status == SportEventStatus.LIVE) return "EN VIVO"
        if (status == SportEventStatus.FINISHED) return "Finalizado"
        if (startTsMs != null && startTsMs > 0L) {
            return try {
                val outFmt = SimpleDateFormat("dd/MM HH:mm", Locale("es", "AR")).apply {
                    timeZone = TimeZone.getDefault()
                }
                outFmt.format(Date(startTsMs))
            } catch (_: Exception) {
                "${dateFallback.orEmpty()} ${timeFallback.orEmpty()}".trim().ifBlank { "Próximo" }
            }
        }
        return "${dateFallback.orEmpty()} ${timeFallback.orEmpty()}".trim().ifBlank { "Próximo" }
    }
}

private data class IqbalMatchDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("event_name") val eventName: String? = null,
    @SerializedName("team1") val team1: String? = null,
    @SerializedName("team2") val team2: String? = null,
    @SerializedName("logo1") val logo1: String? = null,
    @SerializedName("logo2") val logo2: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("time") val time: String? = null,
    @SerializedName("start_timestamp_ms") val startTimestampMs: Long? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("meta_keywords") val metaKeywords: String? = null,
    @SerializedName("official_tv") val officialTv: List<String>? = null,
    @SerializedName("stream_ads") val streamAds: List<IqbalStreamAdDto>? = null
)

private data class IqbalStreamAdDto(
    @SerializedName("title") val title: String? = null,
    @SerializedName("quality") val quality: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("referer") val referer: String? = null,
    @SerializedName("user_agent") val userAgent: String? = null
)
