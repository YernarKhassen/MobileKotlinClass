package kz.khasen.skyspotter.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface OpenSkyApi {
    @GET("states/all")
    suspend fun getStates(
        @Query("lamin") minLat: Double,
        @Query("lomin") minLon: Double,
        @Query("lamax") maxLat: Double,
        @Query("lomax") maxLon: Double,
        @Query("extended") extended: Int = 1
    ): OpenSkyStatesResponse
}
