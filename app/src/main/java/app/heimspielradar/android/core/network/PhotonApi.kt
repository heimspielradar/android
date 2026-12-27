package app.heimspielradar.android.core.network

import retrofit2.http.GET
import retrofit2.http.Query

interface PhotonApi {

    @GET("api")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int = 5,
        @Query("lat") lat: Double? = null,
        @Query("lon") lon: Double? = null,
    ): PhotonResponseDto
}
