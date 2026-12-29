package com.vision.tv.data

import android.content.Context
import com.vision.tv.data.model.Channel
import com.vision.tv.data.remote.EspnCompetition
import com.vision.tv.data.remote.EspnEvent
import com.vision.tv.data.remote.EspnStatus
import com.vision.tv.data.remote.SportCategory
import com.vision.tv.data.remote.SportEvent
import com.vision.tv.data.remote.SportEventStatus
import com.vision.tv.data.remote.SportsApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SportsRepository @Inject constructor(
    private val sportsApi: SportsApi,
    private val apiService: ApiService,
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CACHE_TTL_MS = 5 * 60 * 1000L // 5 minutos
        private const val PREFS_NAME = "aura_sports_prefs"
        private const val KEY_DISCLAIMER_ACCEPTED = "legal_disclaimer_accepted"
        private const val KEY_CUSTOM_M3U_URL = "custom_sports_m3u_url"

        private val SOCCER_LEAGUE_IDS = mapOf(
            "700" to "Premier League",
            "740" to "LaLiga",
            "730" to "Serie A",
            "720" to "Bundesliga",
            "710" to "Ligue 1",
            "715" to "Primeira Liga",
            "725" to "Eredivisie",
            "745" to "Liga Profesional AR",
            "3903" to "Primera Nacional AR",
            "8107" to "Copa Argentina",
            "8346" to "Supercopa Argentina",
            "3914" to "Championship",
            "3918" to "FA Cup",
            "3920" to "EFL Cup",
            "3951" to "Copa del Rey",
            "3956" to "Coppa Italia",
            "3954" to "DFB-Pokal",
            "3952" to "Coupe de France",
            "775" to "UEFA Champions League",
            "776" to "UEFA Europa League",
            "20296" to "Conference League",
            "630" to "Brasileirão",
            "760" to "Liga MX",
            "770" to "MLS",
            "3946" to "Süper Lig",
            "3901" to "Pro League Bélgica",
            "735" to "Premiership Escocia",
            "21231" to "Saudi Pro League"
        )
        private val LEAGUE_ID_REGEX = Regex("""~l:(\d+)~""")
    }

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val mutex = Mutex()
    private var cachedEvents: List<SportEvent> = emptyList()
    private var cachedAtMs: Long = 0L

    private var cachedCustomChannels: List<Channel> = emptyList()
    private var cachedCustomUrl: String = ""
    private var cachedCustomAtMs: Long = 0L

    fun isLegalDisclaimerAccepted(): Boolean =
        prefs.getBoolean(KEY_DISCLAIMER_ACCEPTED, false)

    fun acceptLegalDisclaimer() {
        prefs.edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, true).apply()
    }

    fun getCustomSportsM3uUrl(): String =
        prefs.getString(KEY_CUSTOM_M3U_URL, "").orEmpty().trim()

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
                val soccerJob = async { safeFetch("Fútbol") { mapSoccer(sportsApi.getSoccerScoreboard(50).events.orEmpty()) } }
                val nbaJob = async { safeFetch("Básquet") { mapStandard(sportsApi.getBasketballScoreboard().events.orEmpty(), "NBA", SportCategory.BASKETBALL) } }
                val tennisJob = async { safeFetch("Tenis") { mapTennis(sportsApi.getTennisScoreboard().events.orEmpty()) } }
                val combatJob = async { safeFetch("Boxeo / MMA") { mapStandard(sportsApi.getCombatScoreboard().events.orEmpty(), "UFC / Combate", SportCategory.BOXING) } }
                val nhlJob = async { safeFetch("Hockey NHL") { mapStandard(sportsApi.getHockeyScoreboard().events.orEmpty(), "NHL", SportCategory.OTHER) } }
                val f1Job = async { safeFetch("Fórmula 1") { mapF1(sportsApi.getF1Scoreboard().events.orEmpty()) } }

                (soccerJob.await() + nbaJob.await() + tennisJob.await() + combatJob.await() + nhlJob.await() + f1Job.await())
                    .distinctBy { "${it.sportCategory.name}_${it.id}" }
                    .sortedWith(
                        compareBy<SportEvent> {
                            when (it.status) {
                                SportEventStatus.LIVE -> 0
                                SportEventStatus.UPCOMING -> 1
                                SportEventStatus.FINISHED -> 2
                            }
                        }.thenBy { it.sportCategory.ordinal }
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
                val parsed = M3UParser.parse(body)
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
        return (preferred + generalSports).distinctBy { it.id }.take(10)
    }

    private suspend fun safeFetch(tag: String, block: suspend () -> List<SportEvent>): List<SportEvent> {
        return try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Timber.e(e, "Error consultando API deportiva (%s)", tag)
            emptyList()
        }
    }

    private fun mapSoccer(events: List<EspnEvent>): List<SportEvent> = events.mapNotNull { ev ->
        val comp = ev.competitions?.firstOrNull() ?: return@mapNotNull null
        val comps = comp.competitors.orEmpty()
        val home = comps.firstOrNull { it.homeAway == "home" } ?: comps.getOrNull(0) ?: return@mapNotNull null
        val away = comps.firstOrNull { it.homeAway == "away" } ?: comps.getOrNull(1) ?: return@mapNotNull null
        val status = parseStatus(comp.status ?: ev.status)
        val score = formatScore(home.score, away.score, status)
        val leagueName = resolveSoccerLeague(ev)
        SportEvent(
            id = ev.id ?: return@mapNotNull null,
            league = leagueName,
            homeTeam = home.team?.displayName ?: home.team?.shortDisplayName ?: "Local",
            awayTeam = away.team?.displayName ?: away.team?.shortDisplayName ?: "Visitante",
            homeLogo = home.team?.logo,
            awayLogo = away.team?.logo,
            status = status,
            time = formatEventTime(comp.date ?: ev.date, comp.status ?: ev.status, status),
            score = score,
            sportCategory = SportCategory.FOOTBALL,
            broadcasts = extractBroadcasts(comp),
            eventUrl = ev.links?.firstOrNull { it.href?.startsWith("https://") == true }?.href
        )
    }

    private fun mapStandard(
        events: List<EspnEvent>,
        leagueLabel: String,
        category: SportCategory
    ): List<SportEvent> = events.mapNotNull { ev ->
        val comp = ev.competitions?.firstOrNull() ?: return@mapNotNull null
        val comps = comp.competitors.orEmpty()
        val home = comps.firstOrNull { it.homeAway == "home" } ?: comps.getOrNull(0) ?: return@mapNotNull null
        val away = comps.firstOrNull { it.homeAway == "away" } ?: comps.getOrNull(1) ?: return@mapNotNull null
        val status = parseStatus(comp.status ?: ev.status)
        val homeName = home.team?.displayName ?: home.athlete?.displayName ?: ev.shortName ?: "Competidor 1"
        val awayName = away.team?.displayName ?: away.athlete?.displayName ?: "Competidor 2"
        val homeLogo = home.team?.logo ?: home.athlete?.flag?.href
        val awayLogo = away.team?.logo ?: away.athlete?.flag?.href
        SportEvent(
            id = ev.id ?: return@mapNotNull null,
            league = leagueLabel,
            homeTeam = homeName,
            awayTeam = awayName,
            homeLogo = homeLogo,
            awayLogo = awayLogo,
            status = status,
            time = formatEventTime(comp.date ?: ev.date, comp.status ?: ev.status, status),
            score = formatScore(home.score, away.score, status),
            sportCategory = category,
            broadcasts = extractBroadcasts(comp),
            eventUrl = ev.links?.firstOrNull { it.href?.startsWith("https://") == true }?.href
        )
    }

    private fun mapTennis(events: List<EspnEvent>): List<SportEvent> {
        val out = mutableListOf<SportEvent>()
        events.forEach { ev ->
            val tournament = ev.name ?: ev.shortName ?: "ATP Tour"
            ev.groupings.orEmpty().forEach { grouping ->
                grouping.competitions.orEmpty().take(12).forEach { comp ->
                    val comps = comp.competitors.orEmpty()
                    val p1 = comps.getOrNull(0) ?: return@forEach
                    val p2 = comps.getOrNull(1) ?: return@forEach
                    val status = parseStatus(comp.status ?: ev.status)
                    out += SportEvent(
                        id = comp.id ?: "${ev.id}_${p1.id}_${p2.id}",
                        league = tournament,
                        homeTeam = p1.athlete?.displayName ?: p1.athlete?.shortName ?: "Jugador 1",
                        awayTeam = p2.athlete?.displayName ?: p2.athlete?.shortName ?: "Jugador 2",
                        homeLogo = p1.athlete?.flag?.href,
                        awayLogo = p2.athlete?.flag?.href,
                        status = status,
                        time = formatEventTime(comp.date ?: ev.date, comp.status ?: ev.status, status),
                        score = formatScore(p1.score, p2.score, status),
                        sportCategory = SportCategory.TENNIS,
                        broadcasts = extractBroadcasts(comp),
                        eventUrl = ev.links?.firstOrNull { it.href?.startsWith("https://") == true }?.href
                    )
                }
            }
        }
        return out
    }

    private fun mapF1(events: List<EspnEvent>): List<SportEvent> = events.mapNotNull { ev ->
        val comp = ev.competitions?.firstOrNull()
        val comps = comp?.competitors.orEmpty()
        val top1 = comps.getOrNull(0)?.athlete?.displayName ?: "Clasificación"
        val top2 = comps.getOrNull(1)?.athlete?.displayName ?: "Fórmula 1"
        val status = parseStatus(comp?.status ?: ev.status)
        SportEvent(
            id = ev.id ?: return@mapNotNull null,
            league = "Fórmula 1",
            homeTeam = ev.name ?: "Gran Premio",
            awayTeam = if (comps.size >= 2) "$top1 / $top2" else "Grilla completa",
            homeLogo = comps.getOrNull(0)?.athlete?.flag?.href,
            awayLogo = comps.getOrNull(1)?.athlete?.flag?.href,
            status = status,
            time = formatEventTime(comp?.date ?: ev.date, comp?.status ?: ev.status, status),
            score = null,
            sportCategory = SportCategory.OTHER,
            broadcasts = if (comp != null) extractBroadcasts(comp) else emptyList(),
            eventUrl = ev.links?.firstOrNull { it.href?.startsWith("https://") == true }?.href
        )
    }

    private fun resolveSoccerLeague(ev: EspnEvent): String {
        val uid = ev.uid.orEmpty()
        val leagueId = LEAGUE_ID_REGEX.find(uid)?.groupValues?.getOrNull(1)
        if (leagueId != null && SOCCER_LEAGUE_IDS.containsKey(leagueId)) {
            return SOCCER_LEAGUE_IDS.getValue(leagueId)
        }
        val slug = ev.season?.slug.orEmpty()
        return if (slug.isNotBlank() && slug != "regular-season") {
            slug.replace('-', ' ')
                .replace(Regex("""^\d{4}(\s\d{2})?\s*"""), "")
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        } else {
            "Fútbol Internacional"
        }
    }

    private fun parseStatus(status: EspnStatus?): SportEventStatus {
        val state = status?.type?.state?.lowercase().orEmpty()
        val completed = status?.type?.completed == true
        return when {
            state == "in" -> SportEventStatus.LIVE
            state == "post" || completed -> SportEventStatus.FINISHED
            else -> SportEventStatus.UPCOMING
        }
    }

    private fun formatScore(homeScore: String?, awayScore: String?, status: SportEventStatus): String? {
        if (status == SportEventStatus.UPCOMING) return null
        val h = homeScore?.takeIf { it.isNotBlank() } ?: return null
        val a = awayScore?.takeIf { it.isNotBlank() } ?: return null
        return "$h - $a"
    }

    private fun formatEventTime(isoUtc: String?, status: EspnStatus?, parsed: SportEventStatus): String {
        if (parsed == SportEventStatus.LIVE) {
            return status?.type?.shortDetail?.takeIf { it.isNotBlank() }
                ?: status?.displayClock?.takeIf { it.isNotBlank() }
                ?: "EN VIVO"
        }
        if (parsed == SportEventStatus.FINISHED) {
            return status?.type?.shortDetail?.takeIf { it.isNotBlank() } ?: "Finalizado"
        }
        if (isoUtc.isNullOrBlank()) return "Próximo"
        return try {
            val pattern = if (isoUtc.length == 17) "yyyy-MM-dd'T'HH:mm'Z'" else "yyyy-MM-dd'T'HH:mm:ss'Z'"
            val inFmt = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val date = inFmt.parse(isoUtc) ?: return isoUtc.take(16)
            val outFmt = SimpleDateFormat("dd/MM HH:mm", Locale("es", "AR")).apply {
                timeZone = TimeZone.getDefault()
            }
            outFmt.format(date)
        } catch (_: Exception) {
            isoUtc.take(16).replace('T', ' ')
        }
    }

    private fun extractBroadcasts(comp: EspnCompetition): List<String> =
        comp.broadcasts.orEmpty()
            .flatMap { it.names.orEmpty() }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)
}
