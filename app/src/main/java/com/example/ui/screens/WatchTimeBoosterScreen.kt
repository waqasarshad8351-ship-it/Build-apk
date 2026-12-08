package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ExportHelper
import com.example.data.model.CapabilityTier
import com.example.data.model.ContentFormat
import com.example.data.model.WatchTimeAuditResult
import com.example.data.model.YouTubeAnalyticsReport
import com.example.ui.components.ActionUtilityRow
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaOutline
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaRose
import com.example.ui.theme.NexaTextSecondary
import com.example.ui.viewmodel.AiTaskState

@Composable
fun WatchTimeBoosterScreen(
    sharedScriptDraft: String,
    watchTimeState: AiTaskState<WatchTimeAuditResult>,
    youTubeReport: YouTubeAnalyticsReport,
    onAnalyze: (String, ContentFormat) -> Unit,
    onSaveAudit: (WatchTimeAuditResult, ContentFormat) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var scriptInput by remember(sharedScriptDraft) { mutableStateOf(sharedScriptDraft) }
    var selectedFormat by remember { mutableStateOf(ContentFormat.LONG_16_9) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioSectionHeader(
            title = "YouTube Watch Time Booster",
            subtitle = "Improve genuine viewer retention, 5–10 second hooks, pacing & duration. Zero bots, zero fake views, zero manipulation.",
            tier = CapabilityTier.FULLY_WORKING
        )

        if (youTubeReport.isConnected) {
            StudioCard(accentBorder = true) {
                Text("Connected Channel Retention Baseline", style = MaterialTheme.typography.titleSmall, color = NexaCyan)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Watch Time (28d): ${((youTubeReport.last28DaysWatchMinutes ?: 0L) / 60)} hrs",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Avg Retention: ${youTubeReport.averageViewPercentage?.let { String.format("%.1f%%", it) } ?: "N/A"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexaEmerald
                    )
                }
                if (youTubeReport.topVideos.size >= 2) {
                    val v1 = youTubeReport.topVideos[0]
                    val v2 = youTubeReport.topVideos[1]
                    Text(
                        text = "Top Comparison: \"${v1.title.take(28)}\" (${v1.views} views) vs \"${v2.title.take(28)}\" (${v2.views} views)",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexaTextSecondary
                    )
                }
            }
        }

        StudioCard {
            ChipSelectorRow(
                label = "TARGET VIDEO FORMAT",
                options = ContentFormat.entries,
                selected = selectedFormat,
                labelProvider = { "${it.label} (${it.aspectLabel})" },
                onSelect = { selectedFormat = it }
            )

            OutlinedTextField(
                value = scriptInput,
                onValueChange = { scriptInput = it },
                label = { Text("Paste Script or First 60 Seconds") },
                placeholder = { Text("Paste your opening hook and script body for retention scoring...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("watchtime_script_input"),
                minLines = 5,
                maxLines = 10
            )

            PrimaryGradientButton(
                text = "Analyze Engagement & Retention",
                icon = Icons.Default.Bolt,
                isLoading = watchTimeState is AiTaskState.Loading,
                onClick = { onAnalyze(scriptInput, selectedFormat) },
                testTag = "analyze_watchtime_button"
            )
        }

        when (watchTimeState) {
            is AiTaskState.Idle -> Unit
            is AiTaskState.Loading -> LoadingPulseCard("Evaluating 5–10s hook strength, pacing & drop-off risks...")
            is AiTaskState.Error -> ErrorBanner(watchTimeState.message)
            is AiTaskState.Success -> {
                val res = watchTimeState.data
                val summaryText = buildString {
                    appendLine("Retention Readiness Score: ${res.engagementScore}/100")
                    appendLine("Recommended Duration: ${res.recommendedDuration}")
                    appendLine("\n5-10s Hook Rewrite:\n${res.hookRewrite5To10s}")
                    appendLine("\nStronger Hooks:\n${res.strongerHooks.joinToString("\n- ", "- ")}")
                    appendLine("\nSlow / Boring Sections:\n${res.slowSections.joinToString("\n- ", "- ")}")
                    appendLine("\nPacing & Scene Changes:\n${res.pacingSuggestions.joinToString("\n- ", "- ")}")
                    appendLine("\nAverage View Duration Tips:\n${res.averageViewDurationTips.joinToString("\n- ", "- ")}")
                }

                StudioCard(accentBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(84.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = NexaOutline,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = if (res.engagementScore >= 75) NexaEmerald else NexaPurple,
                                    startAngle = -90f,
                                    sweepAngle = (res.engagementScore / 100f) * 360f,
                                    useCenter = false,
                                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${res.engagementScore}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Retention Readiness", style = MaterialTheme.typography.titleMedium)
                            Text("Ideal Duration: ${res.recommendedDuration}", style = MaterialTheme.typography.bodySmall, color = NexaCyan)
                            Text(res.retentionSummary, style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                        }
                    }

                    ActionUtilityRow(
                        onCopy = {
                            ExportHelper.copyToClipboard(context, "Watch Time Audit", summaryText)
                            onShowMessage("Retention audit copied.")
                        },
                        onSave = { onSaveAudit(res, selectedFormat) }
                    )
                }

                StudioCard {
                    Text("REWRITTEN FIRST 5–10 SECONDS", style = MaterialTheme.typography.labelMedium, color = NexaPurple)
                    Text(res.hookRewrite5To10s, style = MaterialTheme.typography.bodyLarge)

                    Text("STRONGER HOOK OPTIONS", style = MaterialTheme.typography.labelMedium, color = NexaBlue)
                    res.strongerHooks.forEachIndexed { idx, h ->
                        Text("${idx + 1}. $h", style = MaterialTheme.typography.bodyMedium, color = NexaTextSecondary)
                    }
                }

                StudioCard {
                    Text("SLOW OR BORING SECTIONS TO TIGHTEN", style = MaterialTheme.typography.labelMedium, color = NexaRose)
                    res.slowSections.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodyMedium, color = NexaTextSecondary)
                    }

                    Text("PACING & SCENE CHANGE SUGGESTIONS", style = MaterialTheme.typography.labelMedium, color = NexaCyan)
                    res.pacingSuggestions.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodyMedium, color = NexaTextSecondary)
                    }

                    Text("AVERAGE VIEW DURATION IMPROVEMENTS", style = MaterialTheme.typography.labelMedium, color = NexaEmerald)
                    res.averageViewDurationTips.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodyMedium, color = NexaTextSecondary)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
