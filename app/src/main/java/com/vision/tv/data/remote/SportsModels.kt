package com.vision.tv.data.remote

import com.vision.tv.data.model.Channel
import java.util.concurrent.ConcurrentHashMap

enum class SportEventStatus(val label: String) {
    LIVE("En Vivo"),
    UPCOMING("Próximos"),
    FINISHED("Finalizados")
}

enum class SportCategory(val label: String) {
    FOOTBALL("Fútbol"),
    BASKETBALL("Básquet"),
    TENNIS("Tenis"),
    BOXING("Boxeo"),
    OTHER("Otros")
}

data class SportSource(
    val serverName: String,
    val streamUrl: String,
    val referer: String? = null,
    val userAgent: String? = null
)

data class SportEvent(
    val id: String,
    val league: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeLogo: String? = null,
    val awayLogo: String? = null,
    val status: SportEventStatus,
    val time: String,
    val score: String? = null,
    val category: SportCategory,
    val sources: List<SportSource> = emptyList(),
    val broadcasts: List<String> = emptyList(),
    val eventUrl: String? = null
) {
    fun toPlayableChannels(): List<Channel> {
        val label = if (awayTeam.isNotBlank()) "$homeTeam vs $awayTeam" else homeTeam
        return sources.mapIndexed { idx, src ->
            StreamHeadersRegistry.register(src.streamUrl, src.referer, src.userAgent)
            Channel(
                id = "sport_${id}_$idx",
                name = "$label · ${src.serverName}",
                url = src.streamUrl,
                logoUrl = homeLogo ?: awayLogo,
                group = league,
                backupUrl = sources.getOrNull((idx + 1) % sources.size)
                    ?.streamUrl
                    ?.takeIf { it != src.streamUrl },
                sourceType = "sport"
            )
        }
    }
}

/**
 * Registro en memoria de headers HTTP (Referer / User-Agent) por URL de stream deportivo.
 * Evita modificar el esquema Room (sin migraciones destructivas) y se lee desde PlayerScreen.
 */
object StreamHeadersRegistry {
    data class HttpHeaders(val referer: String? = null, val userAgent: String? = null)

    private val map = ConcurrentHashMap<String, HttpHeaders>()

    fun register(url: String, referer: String?, userAgent: String?) {
        if (url.isBlank()) return
        val cleanRef = referer?.trim()?.takeIf { it.isNotBlank() }
        val cleanUa = userAgent?.trim()?.takeIf { it.isNotBlank() }
        if (cleanRef != null || cleanUa != null) {
            map[url] = HttpHeaders(referer = cleanRef, userAgent = cleanUa)
        }
    }

    fun get(url: String): HttpHeaders? = map[url]
}

data class OfficialPlatformOption(
    val name: String,
    val url: String,
    val packageName: String? = null
)

object OfficialSportsPlatforms {
    fun optionsFor(event: SportEvent): List<OfficialPlatformOption> {
        val list = mutableListOf(
            OfficialPlatformOption("Disney+ (ESPN)", "https://www.disneyplus.com/", "com.disney.disneyplus"),
            OfficialPlatformOption("ESPN", "https://www.espn.com.ar/", "com.espn.score_center")
        )
        when (event.category) {
            SportCategory.FOOTBALL -> {
                list += OfficialPlatformOption("TyC Sports Play", "https://play.tycsports.com/", "com.tycsports.play")
                list += OfficialPlatformOption("Max (TNT Sports)", "https://www.max.com/", "com.wbd.stream")
                list += OfficialPlatformOption("DGO", "https://www.directvgo.com/", "com.directv.directvgo")
            }
            SportCategory.BASKETBALL -> {
                list += OfficialPlatformOption("NBA League Pass", "https://www.nba.com/watch", "com.nbaimd.gametime.nba2011")
            }
            SportCategory.BOXING -> {
                list += OfficialPlatformOption("UFC", "https://www.ufc.com/", "com.ufc.mobile")
            }
            else -> Unit
        }
        return list.distinctBy { it.name }
    }
}
