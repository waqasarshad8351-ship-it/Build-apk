package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ExportHelper
import com.example.data.model.CapabilityTier
import com.example.data.model.ContentCategory
import com.example.data.model.ContentLanguage
import com.example.data.model.RepurposeResult
import com.example.data.model.SeoOptimizationResult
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
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextSecondary
import com.example.ui.viewmodel.AiTaskState

@Composable
fun SeoAndToolsScreen(
    sharedScriptDraft: String,
    seoState: AiTaskState<SeoOptimizationResult>,
    repurposeState: AiTaskState<RepurposeResult>,
    utilityState: AiTaskState<String>,
    defaultLanguage: ContentLanguage,
    onGenerateSeo: (String, ContentLanguage, ContentCategory) -> Unit,
    onSaveSeo: (SeoOptimizationResult, ContentLanguage, ContentCategory) -> Unit,
    onRepurpose: (String, ContentLanguage) -> Unit,
    onSaveRepurpose: (RepurposeResult, ContentLanguage) -> Unit,
    onRunUtility: (String, String, ContentLanguage) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedLanguage by remember(defaultLanguage) { mutableStateOf(defaultLanguage) }
    var selectedCategory by remember { mutableStateOf(ContentCategory.EDUCATION) }
    var seoInput by remember(sharedScriptDraft) { mutableStateOf(sharedScriptDraft.take(1500)) }
    var repurposeInput by remember(sharedScriptDraft) { mutableStateOf(sharedScriptDraft) }
    var utilityInput by remember(sharedScriptDraft) { mutableStateOf(sharedScriptDraft) }
    var selectedUtility by remember { mutableStateOf("Subtitle SRT Generator") }

    val utilityOptions = listOf(
        "Subtitle SRT Generator",
        "Script Grammar Improvement",
        "Content Originality & Similarity Advisory",
        "Copyright & Licensing Checklist",
        "Video Duration Advisor"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioSectionHeader(
            title = "SEO, Repurposing & Tools",
            subtitle = "YouTube SEO optimization, multi-platform short repurposing, subtitles, grammar & copyright checklists.",
            tier = CapabilityTier.FULLY_WORKING
        )

        TabRow(
            selectedTabIndex = activeTab,
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("YouTube SEO") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Repurpose") })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Creator Tools") })
        }

        when (activeTab) {
            0 -> {
                StudioCard {
                    ChipSelectorRow(
                        label = "LANGUAGE",
                        options = ContentLanguage.entries,
                        selected = selectedLanguage,
                        labelProvider = { it.label },
                        onSelect = { selectedLanguage = it }
                    )
                    ChipSelectorRow(
                        label = "CATEGORY",
                        options = ContentCategory.entries,
                        selected = selectedCategory,
                        labelProvider = { it.label },
                        onSelect = { selectedCategory = it }
                    )
                    OutlinedTextField(
                        value = seoInput,
                        onValueChange = { seoInput = it },
                        label = { Text("Video Topic, Title, or Script Summary") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seo_topic_input"),
                        minLines = 3,
                        maxLines = 6
                    )
                    PrimaryGradientButton(
                        text = "Generate Honest YouTube SEO Package",
                        icon = Icons.Default.Search,
                        isLoading = seoState is AiTaskState.Loading,
                        onClick = { onGenerateSeo(seoInput, selectedLanguage, selectedCategory) },
                        testTag = "generate_seo_button"
                    )
                }

                when (seoState) {
                    is AiTaskState.Loading -> LoadingPulseCard("Scoring title strength, tags, hashtags & anti-clickbait check...")
                    is AiTaskState.Error -> ErrorBanner(seoState.message)
                    is AiTaskState.Success -> {
                        val seo = seoState.data
                        val fullSeo = buildString {
                            seo.titles.forEach { appendLine("${it.title} (${it.strengthScore}/100)") }
                            appendLine("\nDescription:\n${seo.description}")
                            appendLine("\nHashtags: ${seo.hashtags.joinToString(" ")}")
                            appendLine("\nTags: ${seo.tags.joinToString(", ")}")
                        }
                        StudioCard(accentBorder = true) {
                            Text("TITLE IDEAS & STRENGTH ANALYSIS", style = MaterialTheme.typography.labelMedium, color = NexaPurple)
                            seo.titles.forEach { idea ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(idea.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        Text("${idea.strengthScore}/100", style = MaterialTheme.typography.labelMedium, color = NexaEmerald)
                                    }
                                    LinearProgressIndicator(
                                        progress = { idea.strengthScore / 100f },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = NexaPurple
                                    )
                                    Text(idea.rationale, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                                }
                            }
                            ActionUtilityRow(
                                onCopy = {
                                    ExportHelper.copyToClipboard(context, "YouTube SEO", fullSeo)
                                    onShowMessage("SEO package copied.")
                                },
                                onSave = { onSaveSeo(seo, selectedLanguage, selectedCategory) }
                            )
                        }
                        StudioCard {
                            Text("DESCRIPTION", style = MaterialTheme.typography.labelMedium, color = NexaCyan)
                            Text(seo.description, style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                            Text("HASHTAGS", style = MaterialTheme.typography.labelMedium, color = NexaBlue)
                            Text(seo.hashtags.joinToString(" "), style = MaterialTheme.typography.bodyMedium)
                            Text("TAGS & KEYWORDS", style = MaterialTheme.typography.labelMedium, color = NexaPurple)
                            Text(seo.tags.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                            Text("THUMBNAIL TEXT SUGGESTIONS", style = MaterialTheme.typography.labelMedium, color = NexaEmerald)
                            seo.thumbnailTextIdeas.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                            Text("CLICKBAIT SAFETY CHECK", style = MaterialTheme.typography.labelMedium, color = NexaCyan)
                            Text(seo.clickbaitSafetyCheck, style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                        }
                    }
                    AiTaskState.Idle -> Unit
                }
            }

            1 -> {
                StudioCard {
                    ChipSelectorRow(
                        label = "LANGUAGE",
                        options = ContentLanguage.entries,
                        selected = selectedLanguage,
                        labelProvider = { it.label },
                        onSelect = { selectedLanguage = it }
                    )
                    OutlinedTextField(
                        value = repurposeInput,
                        onValueChange = { repurposeInput = it },
                        label = { Text("Long Video Script to Repurpose") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 8
                    )
                    PrimaryGradientButton(
                        text = "Repurpose Into Shorts, Reels, TikTok & Posts",
                        icon = Icons.Default.Repeat,
                        isLoading = repurposeState is AiTaskState.Loading,
                        onClick = { onRepurpose(repurposeInput, selectedLanguage) }
                    )
                }

                when (repurposeState) {
                    is AiTaskState.Loading -> LoadingPulseCard("Converting long script into Shorts, Reels, TikTok & captions...")
                    is AiTaskState.Error -> ErrorBanner(repurposeState.message)
                    is AiTaskState.Success -> {
                        val rep = repurposeState.data
                        val fullRep = buildString {
                            appendLine("=== YOUTUBE SHORTS ==="); rep.youtubeShorts.forEach { appendLine("- $it\n") }
                            appendLine("=== INSTAGRAM REELS ==="); rep.instagramReels.forEach { appendLine("- $it\n") }
                            appendLine("=== FACEBOOK REELS ==="); rep.facebookReels.forEach { appendLine("- $it\n") }
                            appendLine("=== TIKTOK SCRIPTS ==="); rep.tiktokScripts.forEach { appendLine("- $it\n") }
                            appendLine("=== CAPTIONS ==="); rep.socialCaptions.forEach { appendLine("- $it") }
                        }
                        StudioCard(accentBorder = true) {
                            ActionUtilityRow(
                                onCopy = {
                                    ExportHelper.copyToClipboard(context, "Repurposed Scripts", fullRep)
                                    onShowMessage("All repurposed scripts copied.")
                                },
                                onSave = { onSaveRepurpose(rep, selectedLanguage) }
                            )
                            RepurposeBlock("YOUTUBE SHORTS SCRIPTS", rep.youtubeShorts)
                            RepurposeBlock("INSTAGRAM REELS SCRIPTS", rep.instagramReels)
                            RepurposeBlock("FACEBOOK REELS SCRIPTS", rep.facebookReels)
                            RepurposeBlock("TIKTOK SCRIPTS", rep.tiktokScripts)
                            RepurposeBlock("SOCIAL CAPTIONS & POSTS", rep.socialCaptions)
                        }
                    }
                    AiTaskState.Idle -> Unit
                }
            }

            else -> {
                StudioCard {
                    ChipSelectorRow(
                        label = "CREATOR UTILITY",
                        options = utilityOptions,
                        selected = selectedUtility,
                        labelProvider = { it },
                        onSelect = { selectedUtility = it }
                    )
                    ChipSelectorRow(
                        label = "LANGUAGE",
                        options = ContentLanguage.entries,
                        selected = selectedLanguage,
                        labelProvider = { it.label },
                        onSelect = { selectedLanguage = it }
                    )
                    OutlinedTextField(
                        value = utilityInput,
                        onValueChange = { utilityInput = it },
                        label = { Text("Script, Topic, or Asset Details") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 8
                    )
                    PrimaryGradientButton(
                        text = "Run $selectedUtility",
                        icon = Icons.Default.AutoFixHigh,
                        isLoading = utilityState is AiTaskState.Loading,
                        onClick = { onRunUtility(selectedUtility, utilityInput, selectedLanguage) }
                    )
                }

                // Static Copyright & Licensing Quick Checklist always accessible
                StudioCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NexaEmerald)
                        Text("Creator Copyright & Licensing Checklist", style = MaterialTheme.typography.titleSmall)
                    }
                    Text("• Verify commercial license for all background music and SFX.", style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                    Text("• Keep stock footage receipts / Creative Commons attribution ready.", style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                    Text("• Confirm fair-use commentary transforms third-party clips meaningfully.", style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                    Text("• Disclose realistic synthetic/altered media in YouTube Studio if applicable.", style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                }

                when (utilityState) {
                    is AiTaskState.Loading -> LoadingPulseCard("Running $selectedUtility...")
                    is AiTaskState.Error -> ErrorBanner(utilityState.message)
                    is AiTaskState.Success -> {
                        StudioCard(accentBorder = true) {
                            Text(selectedUtility.uppercase(), style = MaterialTheme.typography.labelMedium, color = NexaCyan)
                            Text(utilityState.data, style = MaterialTheme.typography.bodyMedium, color = NexaTextSecondary)
                            OutlinedButton(
                                onClick = {
                                    ExportHelper.copyToClipboard(context, selectedUtility, utilityState.data)
                                    onShowMessage("Output copied.")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Copy Output") }
                        }
                    }
                    AiTaskState.Idle -> Unit
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun RepurposeBlock(header: String, items: List<String>) {
    if (items.isEmpty()) return
    Text(header, style = MaterialTheme.typography.labelMedium, color = NexaPurple)
    items.forEachIndexed { idx, item ->
        Text("${idx + 1}. $item", style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
    }
}
