package ca.betterteleqc.tv.core.player.brightcove

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

/** Raw bodies: success and error payloads have different shapes, [PlaybackResolver] parses both. */
interface BrightcovePlaybackApi {
    @GET("playback/v1/accounts/{account}/videos/{videoId}")
    suspend fun video(
        @Path("account") account: String,
        @Path("videoId", encoded = true) videoId: String,
        @Header("Accept") accept: String,
        @Query("ad_config_id") adConfigId: String?,
    ): Response<ResponseBody>
}

/** Public values shipped in the official app's `quick-brick-player-brightcove` plugin config. */
object BrightcoveConfig {
    const val BASE_URL = "https://edge.api.brightcove.com/"
    const val ACCOUNT_ID = "6150020952001"
    const val POLICY_KEY =
        "BCpkADawqM0w1m1ufE5W6Q3Wo4UPv0K45kK08VQTxOj08O2nLlz5-FayhFfHfoY2GM4pw_draCIuou9k9K14w2tK01Hr0z57S" +
            "YcBR3qkHYLoOPXnsogaz0rhKr4jrXkpAXtkjWEa33-tFXUxt9Yv-dfgdhGvY2MaoNfqBQ"
    const val ACCEPT = "application/json;pk=$POLICY_KEY"
}
