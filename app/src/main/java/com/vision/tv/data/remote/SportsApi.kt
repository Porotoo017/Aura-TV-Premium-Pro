package com.vision.tv.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Cliente Retrofit para la API pública y gratuita de ESPN Scoreboard (sin API key).
 *
 * Notas de verificación (29/12/2026):
 * - https://live2sport.com/ devuelve únicamente HTML (sin API JSON pública; /api/matches -> 404).
 * - https://www.thesportsdb.com/api/v1/json/3/... devuelve HTTP 403 Forbidden.
 * - https://site.api.espn.com/apis/site/v2/sports/boxing/boxing/scoreboard devuelve HTTP 400.
 * - Todos los endpoints declarados abajo fueron verificados con HTTP 200 OK y JSON estructurado.
 */
interface SportsApi {

    companion object {
        const val BASE_URL = "https://site.api.espn.com/"
    }

    @GET("apis/site/v2/sports/soccer/all/scoreboard")
    suspend fun getSoccerScoreboard(
        @Query("limit") limit: Int = 50
    ): EspnScoreboardResponse

    @GET("apis/site/v2/sports/basketball/nba/scoreboard")
    suspend fun getBasketballScoreboard(): EspnScoreboardResponse

    @GET("apis/site/v2/sports/tennis/atp/scoreboard")
    suspend fun getTennisScoreboard(): EspnScoreboardResponse

    @GET("apis/site/v2/sports/mma/ufc/scoreboard")
    suspend fun getCombatScoreboard(): EspnScoreboardResponse

    @GET("apis/site/v2/sports/hockey/nhl/scoreboard")
    suspend fun getHockeyScoreboard(): EspnScoreboardResponse

    @GET("apis/site/v2/sports/racing/f1/scoreboard")
    suspend fun getF1Scoreboard(): EspnScoreboardResponse
}

data class EspnScoreboardResponse(
    @SerializedName("leagues") val leagues: List<EspnLeague>? = null,
    @SerializedName("events") val events: List<EspnEvent>? = null
)

data class EspnLeague(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("abbreviation") val abbreviation: String? = null,
    @SerializedName("slug") val slug: String? = null
)

data class EspnEvent(
    @SerializedName("id") val id: String? = null,
    @SerializedName("uid") val uid: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("shortName") val shortName: String? = null,
    @SerializedName("season") val season: EspnSeason? = null,
    @SerializedName("status") val status: EspnStatus? = null,
    @SerializedName("competitions") val competitions: List<EspnCompetition>? = null,
    @SerializedName("groupings") val groupings: List<EspnGrouping>? = null,
    @SerializedName("links") val links: List<EspnLink>? = null
)

data class EspnSeason(
    @SerializedName("slug") val slug: String? = null
)

data class EspnStatus(
    @SerializedName("displayClock") val displayClock: String? = null,
    @SerializedName("type") val type: EspnStatusType? = null
)

data class EspnStatusType(
    @SerializedName("name") val name: String? = null,
    @SerializedName("state") val state: String? = null,
    @SerializedName("completed") val completed: Boolean? = null,
    @SerializedName("shortDetail") val shortDetail: String? = null,
    @SerializedName("detail") val detail: String? = null
)

data class EspnGrouping(
    @SerializedName("grouping") val grouping: EspnGroupingInfo? = null,
    @SerializedName("competitions") val competitions: List<EspnCompetition>? = null
)

data class EspnGroupingInfo(
    @SerializedName("displayName") val displayName: String? = null
)

data class EspnCompetition(
    @SerializedName("id") val id: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("status") val status: EspnStatus? = null,
    @SerializedName("competitors") val competitors: List<EspnCompetitor>? = null,
    @SerializedName("broadcasts") val broadcasts: List<EspnBroadcast>? = null
)

data class EspnCompetitor(
    @SerializedName("id") val id: String? = null,
    @SerializedName("homeAway") val homeAway: String? = null,
    @SerializedName("score") val score: String? = null,
    @SerializedName("team") val team: EspnTeam? = null,
    @SerializedName("athlete") val athlete: EspnAthlete? = null
)

data class EspnTeam(
    @SerializedName("id") val id: String? = null,
    @SerializedName("displayName") val displayName: String? = null,
    @SerializedName("shortDisplayName") val shortDisplayName: String? = null,
    @SerializedName("logo") val logo: String? = null
)

data class EspnAthlete(
    @SerializedName("displayName") val displayName: String? = null,
    @SerializedName("shortName") val shortName: String? = null,
    @SerializedName("flag") val flag: EspnFlag? = null
)

data class EspnFlag(
    @SerializedName("href") val href: String? = null
)

data class EspnBroadcast(
    @SerializedName("market") val market: String? = null,
    @SerializedName("names") val names: List<String>? = null
)

data class EspnLink(
    @SerializedName("href") val href: String? = null,
    @SerializedName("rel") val rel: List<String>? = null
)
