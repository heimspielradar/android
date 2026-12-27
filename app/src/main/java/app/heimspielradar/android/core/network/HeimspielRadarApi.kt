package app.heimspielradar.android.core.network

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface HeimspielRadarApi {

    @GET("matches")
    suspend fun getMatches(
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("radiusKm") radiusKm: Double? = null,
        @Query("dateFrom") dateFrom: String? = null,
        @Query("dateTo") dateTo: String? = null,
        @Query("teamQuery") teamQuery: String? = null,
        @Query("teamIds") teamIds: String? = null,
        @Query("onlyUpcoming") onlyUpcoming: Boolean? = null,
    ): List<MatchDto>

    @GET("matches/{id}")
    suspend fun getMatchById(
        @Path("id") id: Int,
    ): MatchDto

    @GET("matches/teams")
    suspend fun getTeamSuggestions(
        @Query("q") query: String,
    ): List<TeamSuggestionDto>

    @GET("leagues")
    suspend fun getLeagues(
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("radiusKm") radiusKm: Double? = null,
        @Query("q") query: String? = null,
    ): List<LeagueDto>

    @GET("health")
    suspend fun getHealth(): HealthDto
}
