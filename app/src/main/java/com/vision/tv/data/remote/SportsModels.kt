package com.vision.tv.data.remote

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
    val sportCategory: SportCategory,
    val broadcasts: List<String> = emptyList(),
    val eventUrl: String? = null
)

data class OfficialPlatformOption(
    val name: String,
    val url: String,
    val packageName: String? = null
)

object OfficialSportsPlatforms {
    fun optionsFor(event: SportEvent): List<OfficialPlatformOption> {
        val list = mutableListOf<OfficialPlatformOption>()
        when (event.sportCategory) {
            SportCategory.FOOTBALL -> {
                list += OfficialPlatformOption("Disney+ (ESPN)", "https://www.disneyplus.com/", "com.disney.disneyplus")
                list += OfficialPlatformOption("ESPN", "https://www.espn.com.ar/", "com.espn.score_center")
                list += OfficialPlatformOption("TyC Sports Play", "https://play.tycsports.com/", "com.tycsports.play")
                list += OfficialPlatformOption("Max (TNT Sports)", "https://www.max.com/", "com.wbd.stream")
                list += OfficialPlatformOption("DGO", "https://www.directvgo.com/", "com.directv.directvgo")
            }
            SportCategory.BASKETBALL -> {
                list += OfficialPlatformOption("NBA League Pass", "https://www.nba.com/watch", "com.nbaimd.gametime.nba2011")
                list += OfficialPlatformOption("Disney+ (ESPN)", "https://www.disneyplus.com/", "com.disney.disneyplus")
                list += OfficialPlatformOption("ESPN", "https://www.espn.com.ar/", "com.espn.score_center")
            }
            SportCategory.TENNIS -> {
                list += OfficialPlatformOption("Disney+ (ESPN)", "https://www.disneyplus.com/", "com.disney.disneyplus")
                list += OfficialPlatformOption("ESPN", "https://www.espn.com.ar/", "com.espn.score_center")
                list += OfficialPlatformOption("DGO", "https://www.directvgo.com/", "com.directv.directvgo")
            }
            SportCategory.BOXING -> {
                list += OfficialPlatformOption("Disney+ (ESPN)", "https://www.disneyplus.com/", "com.disney.disneyplus")
                list += OfficialPlatformOption("ESPN", "https://www.espn.com.ar/", "com.espn.score_center")
                list += OfficialPlatformOption("UFC", "https://www.ufc.com/", "com.ufc.mobile")
            }
            SportCategory.OTHER -> {
                list += OfficialPlatformOption("Disney+ (ESPN)", "https://www.disneyplus.com/", "com.disney.disneyplus")
                list += OfficialPlatformOption("ESPN", "https://www.espn.com.ar/", "com.espn.score_center")
            }
        }
        event.eventUrl?.takeIf { it.startsWith("https://") }?.let { url ->
            list += OfficialPlatformOption("Ficha del evento en ESPN", url, "com.espn.score_center")
        }
        return list.distinctBy { it.name }
    }
}
