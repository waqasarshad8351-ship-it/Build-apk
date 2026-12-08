package com.example.data.youtube

import android.app.Activity
import android.content.Intent
import androidx.activity.result.IntentSenderRequest
import com.example.data.model.DailyTrendPoint
import com.example.data.model.YouTubeAnalyticsReport
import com.example.data.model.YouTubeVideoMetric
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class YouTubeApiService {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val requiredScopes = listOf(
        Scope("https://www.googleapis.com/auth/youtube.readonly"),
        Scope("https://www.googleapis.com/auth/yt-analytics.readonly")
    )

    sealed interface AuthStepResult {
        data class Authorized(val accessToken: String) : AuthStepResult
        data class NeedsConsent(val intentSenderRequest: IntentSenderRequest) : AuthStepResult
        data class Error(val message: String) : AuthStepResult
    }

    suspend fun requestYouTubeAuthorization(activity: Activity): AuthStepResult {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(requiredScopes)
                .build()
            val result: AuthorizationResult = Identity.getAuthorizationClient(activity)
                .authorize(request)
                .await()

            val pending = result.pendingIntent
            if (result.hasResolution() && pending != null) {
                AuthStepResult.NeedsConsent(
                    IntentSenderRequest.Builder(pending.intentSender).build()
                )
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    AuthStepResult.Authorized(token)
                } else {
                    AuthStepResult.Error("Google OAuth did not return a YouTube access token.")
                }
            }
        } catch (e: Exception) {
            AuthStepResult.Error(
                "YouTube OAuth failed (${e.localizedMessage ?: "unknown error"}). " +
                    "Ensure YouTube Data API v3 and YouTube Analytics API are enabled with OAuth consent scopes in Google Cloud Console."
            )
        }
    }

    fun extractTokenFromConsentResult(activity: Activity, data: Intent?): String? {
        if (data == null) return null
        return try {
            val result = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(data)
            result.accessToken
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchChannelReport(accessToken: String): YouTubeAnalyticsReport = withContext(Dispatchers.IO) {
        val channelJson = executeGet(
            "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics,contentDetails&mine=true",
            accessToken
        )
        val items = channelJson.optJSONArray("items")
        if (items == null || items.length() == 0) {
            return@withContext YouTubeAnalyticsReport(
                isConnected = true,
                statusMessage = "Connected Google account has no YouTube channel."
            )
        }
        val channel = items.getJSONObject(0)
        val channelId = channel.optString("id", "")
        val snippet = channel.optJSONObject("snippet")
        val stats = channel.optJSONObject("statistics")
        val contentDetails = channel.optJSONObject("contentDetails")
        val uploadsPlaylistId = contentDetails
            ?.optJSONObject("relatedPlaylists")
            ?.optString("uploads", "")
            .orEmpty()

        val channelTitle = snippet?.optString("title", "Connected Channel") ?: "Connected Channel"
        val subs = stats?.optString("subscriberCount")?.toLongOrNull()
        val totalViews = stats?.optString("viewCount")?.toLongOrNull()
        val videoCount = stats?.optString("videoCount")?.toLongOrNull()

        val topVideos = if (uploadsPlaylistId.isNotBlank()) {
            fetchRecentVideos(uploadsPlaylistId, accessToken)
        } else {
            emptyList()
        }

        // Query YouTube Analytics API v2 (last 28 days)
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val endDate = dateFormat.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -28)
        val startDate = dateFormat.format(cal.time)

        var views28: Long? = null
        var watchMinutes28: Long? = null
        var avgDurationSec: Long? = null
        var avgViewPct: Double? = null
        var subsGained: Long? = null
        val dailyTrends = mutableListOf<DailyTrendPoint>()
        var analyticsMessage = "Channel connected via official YouTube Data API v3 & Analytics API v2."

        try {
            val analyticsUrl = "https://youtubeanalytics.googleapis.com/v2/reports" +
                "?ids=channel==MINE" +
                "&startDate=$startDate&endDate=$endDate" +
                "&metrics=views,estimatedMinutesWatched,averageViewDuration,averageViewPercentage,subscribersGained" +
                "&dimensions=day&sort=day"
            val analyticsJson = executeGet(analyticsUrl, accessToken)
            val rows = analyticsJson.optJSONArray("rows")
            if (rows != null && rows.length() > 0) {
                var totalV = 0L
                var totalM = 0L
                var totalDur = 0L
                var totalPct = 0.0
                var totalSubs = 0L
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONArray(i)
                    val day = row.optString(0, "")
                    val v = row.optLong(1, 0L)
                    val m = row.optLong(2, 0L)
                    val dur = row.optLong(3, 0L)
                    val pct = row.optDouble(4, 0.0)
                    val sg = row.optLong(5, 0L)
                    totalV += v
                    totalM += m
                    totalDur += dur
                    totalPct += pct
                    totalSubs += sg
                    dailyTrends.add(DailyTrendPoint(day, v, m))
                }
                views28 = totalV
                watchMinutes28 = totalM
                avgDurationSec = totalDur / rows.length()
                avgViewPct = totalPct / rows.length()
                subsGained = totalSubs
            } else {
                analyticsMessage = "Connected to YouTube Data API v3. No Analytics v2 rows returned for the last 28 days."
            }
        } catch (e: Exception) {
            analyticsMessage = "YouTube Data API v3 loaded. Analytics API v2 unavailable: ${e.localizedMessage ?: "Permission or API not enabled"}"
        }

        YouTubeAnalyticsReport(
            isConnected = true,
            channelTitle = channelTitle,
            channelId = channelId,
            subscriberCount = subs,
            totalChannelViews = totalViews,
            totalVideoCount = videoCount,
            last28DaysViews = views28,
            last28DaysWatchMinutes = watchMinutes28,
            averageViewDurationSeconds = avgDurationSec,
            averageViewPercentage = avgViewPct,
            subscribersGained = subsGained,
            topVideos = topVideos,
            dailyTrends = dailyTrends,
            statusMessage = analyticsMessage
        )
    }

    private fun fetchRecentVideos(uploadsPlaylistId: String, accessToken: String): List<YouTubeVideoMetric> {
        val playlistJson = executeGet(
            "https://www.googleapis.com/youtube/v3/playlistItems?part=contentDetails&playlistId=$uploadsPlaylistId&maxResults=10",
            accessToken
        )
        val playlistItems = playlistJson.optJSONArray("items") ?: return emptyList()
        val ids = buildList {
            for (i in 0 until playlistItems.length()) {
                val vid = playlistItems.getJSONObject(i)
                    .optJSONObject("contentDetails")
                    ?.optString("videoId")
                if (!vid.isNullOrBlank()) add(vid)
            }
        }
        if (ids.isEmpty()) return emptyList()

        val videosJson = executeGet(
            "https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics,contentDetails&id=${ids.joinToString(",")}",
            accessToken
        )
        val vItems = videosJson.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until vItems.length()) {
                val v = vItems.getJSONObject(i)
                val snippet = v.optJSONObject("snippet")
                val stats = v.optJSONObject("statistics")
                val details = v.optJSONObject("contentDetails")
                add(
                    YouTubeVideoMetric(
                        videoId = v.optString("id", ""),
                        title = snippet?.optString("title", "Untitled Video") ?: "Untitled Video",
                        publishedAt = snippet?.optString("publishedAt", "")?.take(10) ?: "",
                        views = stats?.optString("viewCount")?.toLongOrNull() ?: 0L,
                        likes = stats?.optString("likeCount")?.toLongOrNull() ?: 0L,
                        comments = stats?.optString("commentCount")?.toLongOrNull() ?: 0L,
                        durationLabel = details?.optString("duration", "") ?: ""
                    )
                )
            }
        }.sortedByDescending { it.views }
    }

    private fun executeGet(url: String, accessToken: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${body.take(240)}")
            }
            return JSONObject(body)
        }
    }
}
