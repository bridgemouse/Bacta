package io.github.bridgemouse.bacta.data.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Streaming
import retrofit2.http.Path
import retrofit2.http.Query

interface BactaApi {
    @GET("api/version")
    suspend fun version(): VersionDto

    @GET("api/auth/status")
    suspend fun authStatus(): AuthStatusDto

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<OkDto>

    @POST("api/auth/logout")
    suspend fun logout(): OkDto

    @POST("api/garmin/sync")
    suspend fun startSync(): SyncStateDto

    @GET("api/garmin/sync/status")
    suspend fun syncStatus(): SyncStateDto

    @GET("api/garmin/summary")
    suspend fun summary(): SummaryDto

    @GET("api/garmin/sleep-hypno")
    suspend fun sleepHypno(): HypnoDto

    @GET("api/garmin/activities")
    suspend fun activities(@Query("days") days: Int): ActivitiesDto

    @GET("api/garmin/weekly-volume")
    suspend fun weeklyVolume(@Query("weeks") weeks: Int): WeeksDto

    @GET("api/garmin/weekly-avg-hr")
    suspend fun weeklyAvgHr(@Query("weeks") weeks: Int): WeeksDto

    @GET("api/garmin/weekly-intensity")
    suspend fun weeklyIntensity(): IntensityDto

    @GET("api/garmin/{metric}")
    suspend fun trend(
        @Path("metric") metric: String,
        @Query("from") from: String,
        @Query("to") to: String,
    ): TrendDto

    @GET("api/insights/{section}")
    suspend fun briefing(@Path("section") section: String): BriefingDto

    /** The models each provider offers: the one list the web and Android pickers share. */
    @GET("api/settings/models")
    suspend fun models(): Map<String, List<String>>

    @GET("api/settings")
    suspend fun settings(): Map<String, String>

    /** A [Response] so a 400 `{error}` can be read as the server's validation message instead of an exception. */
    @PUT("api/settings/{key}")
    suspend fun putSetting(@Path("key") key: String, @Body body: SettingValueRequest): Response<OkDto>

    @POST("api/settings/test-connection")
    suspend fun testConnection(): TestConnectionDto

    @POST("api/auth/set-pin")
    suspend fun setPin(@Body request: SetPinRequest): Response<OkDto>

    @GET("api/logs")
    suspend fun logs(@Query("source") source: String?, @Query("limit") limit: Int): LogsDto

    @GET("api/logs/sources")
    suspend fun logSources(): LogSourcesDto

    @GET("api/mx4/chat/{sessionId}")
    suspend fun chatHistory(@Path("sessionId") sessionId: String): List<ChatMessageDto>

    /** Streams server-sent events; a [Response] so a non-2xx status is read as a status, and [Streaming] so the body is read as it arrives. */
    @Streaming
    @POST("api/mx4/chat")
    suspend fun chat(@Body request: ChatRequest): Response<ResponseBody>

    @GET("api/settings/custom-skills")
    suspend fun customSkills(): SkillsDto
}
