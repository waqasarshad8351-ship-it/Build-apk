package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.CapabilityTier
import com.example.data.model.YouTubeAnalyticsReport
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ExpandableNoticeCard
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaOutlineSoft
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextSecondary
import com.example.ui.viewmodel.AiTaskState

@Composable
fun YouTubeAnalyticsScreen(
    youTubeState: AiTaskState<YouTubeAnalyticsReport>,
    onConnectYouTube: (Activity) -> Unit,
    modifier: Modifier = Modifier
) {
    val activity = LocalContext.current as? Activity
    var showSetupGuide by remember { mutableStateOf(false) }
    var compareIdxA by remember { mutableIntStateOf(0) }
    var compareIdxB by remember { mutableIntStateOf(1) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioSectionHeader(
            title = "YouTube Channel Analytics",
            subtitle = "Connect your real channel securely using official Google OAuth, YouTube Data API v3, and YouTube Analytics API v2.",
            tier = CapabilityTier.REQUIRES_OAUTH_SETUP
        )

        ExpandableNoticeCard(
            title = "Official Google OAuth & Cloud Console Setup Guide",
            body = "1. Open Google Cloud Console for project gen-lang-client-0636836004.\n" +
                "2. Enable YouTube Data API v3 and YouTube Analytics API.\n" +
                "3. Configure OAuth Consent Screen with scopes youtube.readonly and yt-analytics.readonly.\n" +
                "4. Tap 'Connect YouTube Channel' below to authorize securely via Google Play Services.",
            expanded = showSetupGuide,
            onToggle = { showSetupGuide = !showSetupGuide }
        )

        PrimaryGradientButton(
            text = if ((youTubeState as? AiTaskState.Success)?.data?.isConnected == true) {
                "Refresh YouTube Channel Analytics"
            } else {
                "Connect YouTube Channel (OAuth)"
            },
            icon = if ((youTubeState as? AiTaskState.Success)?.data?.isConnected == true) {
                Icons.Default.Refresh
            } else {
                Icons.Default.Link
            },
            isLoading = youTubeState is AiTaskState.Loading,
            onClick = { activity?.let(onConnectYouTube) },
            testTag = "connect_youtube_button"
        )

        when (youTubeState) {
            is AiTaskState.Idle -> Unit
            is AiTaskState.Loading -> LoadingPulseCard("Authorizing Google OAuth & querying YouTube APIs...")
            is AiTaskState.Error -> ErrorBanner(youTubeState.message)
            is AiTaskState.Success -> {
                val report = youTubeState.data
                if (!report.isConnected) {
                    StudioCard {
                        Text("Channel Not Connected", style = MaterialTheme.typography.titleMedium)
                        Text(report.statusMessage, style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                        Text(
                            text = "Note: We never fabricate or simulate channel views, subscribers, or watch hours. Connect your channel to view real metrics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextMuted
                        )
                    }
                } else {
                    StudioCard(accentBorder = true) {
                        Text(report.channelTitle, style = MaterialTheme.typography.headlineSmall)
                        Text(report.statusMessage, style = MaterialTheme.typography.bodySmall, color = NexaCyan)
                    }

                    // Key Metric Grid
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnalyticsMetricTile("Views (28d)", report.last28DaysViews?.toString() ?: "Unavailable", Modifier.weight(1f))
                        AnalyticsMetricTile(
                            "Watch Time",
                            report.last28DaysWatchMinutes?.let { "${it / 60}h ${it % 60}m" } ?: "Unavailable",
                            Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnalyticsMetricTile(
                            "Avg View Dur.",
                            report.averageViewDurationSeconds?.let { "${it}s" } ?: "Unavailable",
                            Modifier.weight(1f)
                        )
                        AnalyticsMetricTile(
                            "Avg Retention",
                            report.averageViewPercentage?.let { String.format("%.1f%%", it) } ?: "Unavailable",
                            Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnalyticsMetricTile("Subs Gained (28d)", report.subscribersGained?.toString() ?: "Unavailable", Modifier.weight(1f))
                        AnalyticsMetricTile("Total Subs", report.subscriberCount?.toString() ?: "Hidden", Modifier.weight(1f))
                    }

                    // Unavailable API metric transparency
                    StudioCard {
                        Text("API Metric Availability Notice", style = MaterialTheme.typography.titleSmall, color = NexaPurple)
                        Text("• Returning Viewers: ${report.returningViewersNote}", style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                        Text("• Retention Curve: ${report.retentionCurveNote}", style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                    }

                    // Performance Trends Chart
                    if (report.dailyTrends.isNotEmpty()) {
                        StudioCard {
                            Text("28-Day Views Trend", style = MaterialTheme.typography.titleMedium)
                            val maxViews = (report.dailyTrends.maxOfOrNull { it.views } ?: 1L).coerceAtLeast(1L)
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            ) {
                                val count = report.dailyTrends.size.coerceAtLeast(1)
                                val barWidth = (size.width / count) * 0.65f
                                val gap = (size.width / count) * 0.35f
                                report.dailyTrends.forEachIndexed { idx, point ->
                                    val barHeight = (point.views.toFloat() / maxViews.toFloat()) * size.height
                                    val x = idx * (barWidth + gap)
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(listOf(NexaCyan, NexaPurple)),
                                        topLeft = Offset(x, size.height - barHeight),
                                        size = Size(barWidth, barHeight.coerceAtLeast(4f)),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                }
                            }
                        }
                    }

                    // Top Performing Videos & Video Comparison
                    if (report.topVideos.isNotEmpty()) {
                        StudioCard {
                            Text("Top Performing Recent Videos", style = MaterialTheme.typography.titleMedium)
                            report.topVideos.take(5).forEachIndexed { idx, video ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = NexaSurface,
                                    border = BorderStroke(1.dp, NexaOutlineSoft)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("${idx + 1}. ${video.title}", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${video.views} views • ${video.likes} likes • ${video.comments} comments • ${video.publishedAt}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NexaTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (report.topVideos.size >= 2) {
                            val vA = report.topVideos.getOrElse(compareIdxA) { report.topVideos[0] }
                            val vB = report.topVideos.getOrElse(compareIdxB) { report.topVideos[1] }
                            StudioCard {
                                Text("Video Comparison", style = MaterialTheme.typography.titleMedium)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { compareIdxA = (compareIdxA + 1) % report.topVideos.size },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Cycle Video A") }
                                    OutlinedButton(
                                        onClick = { compareIdxB = (compareIdxB + 1) % report.topVideos.size },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Cycle Video B") }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AnalyticsMetricTile(vA.title.take(26), "${vA.views} views\n${vA.likes} likes", Modifier.weight(1f))
                                    AnalyticsMetricTile(vB.title.take(26), "${vB.views} views\n${vB.likes} likes", Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AnalyticsMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = NexaSurface,
        border = BorderStroke(1.dp, NexaOutlineSoft)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = NexaTextMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, color = NexaEmerald)
        }
    }
}
