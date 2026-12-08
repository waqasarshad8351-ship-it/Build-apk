package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ExportHelper
import com.example.data.model.CapabilityTier
import com.example.data.model.ContentCategory
import com.example.data.model.ContentFormat
import com.example.data.model.ContentLanguage
import com.example.data.model.GeneratedScriptResult
import com.example.data.model.ProjectStatus
import com.example.data.model.ProjectType
import com.example.ui.components.ActionUtilityRow
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextSecondary
import com.example.ui.viewmodel.AiTaskState
import kotlin.math.roundToInt

@Composable
fun ScriptGeneratorScreen(
    scriptState: AiTaskState<GeneratedScriptResult>,
    defaultLanguage: ContentLanguage,
    defaultFormat: ContentFormat,
    onGenerate: (String, ContentLanguage, ContentCategory, ContentFormat, Int, String) -> Unit,
    onSaveProject: (String, ContentCategory, ContentLanguage, ContentFormat, Int, String, String?) -> Unit,
    onSendToVideoStudio: (String) -> Unit,
    onSendToWatchTime: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var topic by remember { mutableStateOf("") }
    var improveMode by remember { mutableStateOf(false) }
    var existingScript by remember { mutableStateOf("") }
    var selectedLanguage by remember(defaultLanguage) { mutableStateOf(defaultLanguage) }
    var selectedCategory by remember { mutableStateOf(ContentCategory.EDUCATION) }
    var selectedFormat by remember(defaultFormat) { mutableStateOf(defaultFormat) }
    var durationMinutes by remember(selectedFormat) {
        mutableFloatStateOf(if (selectedFormat == ContentFormat.SHORTS_9_16) 1f else 8f)
    }

    val currentResult = (scriptState as? AiTaskState.Success)?.data
    val txtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && currentResult != null) {
            ExportHelper.writeTxtToUri(context, uri, currentResult.toFormattedText())
                .onSuccess { onShowMessage("Script exported as TXT.") }
                .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null && currentResult != null) {
            ExportHelper.writePdfToUri(context, uri, currentResult.title, currentResult.toFormattedText())
                .onSuccess { onShowMessage("Script exported as PDF.") }
                .onFailure { onShowMessage("PDF export failed: ${it.localizedMessage}") }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioSectionHeader(
            title = "AI Script Generator",
            subtitle = "Create retention-engineered scripts with hooks, curiosity loops & visual scene cues in Urdu, English, Punjabi & Arabic.",
            tier = CapabilityTier.FULLY_WORKING
        )

        StudioCard {
            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("Video Topic or Title Idea") },
                placeholder = { Text("e.g., How Discipline Transforms Focus in 30 Days") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("script_topic_input"),
                minLines = 2,
                maxLines = 4
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Improve an existing script instead",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexaTextSecondary
                )
                Switch(checked = improveMode, onCheckedChange = { improveMode = it })
            }

            if (improveMode) {
                OutlinedTextField(
                    value = existingScript,
                    onValueChange = { existingScript = it },
                    label = { Text("Paste Existing Script") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8
                )
            }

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

            ChipSelectorRow(
                label = "FORMAT",
                options = ContentFormat.entries,
                selected = selectedFormat,
                labelProvider = { "${it.label} (${it.aspectLabel})" },
                onSelect = {
                    selectedFormat = it
                    durationMinutes = if (it == ContentFormat.SHORTS_9_16) 1f else 8f
                }
            )

            val minDur = 1f
            val maxDur = if (selectedFormat == ContentFormat.SHORTS_9_16) 3f else 30f
            Column {
                Text(
                    text = "TARGET DURATION: ${durationMinutes.roundToInt()} min",
                    style = MaterialTheme.typography.labelMedium,
                    color = NexaCyan
                )
                Slider(
                    value = durationMinutes.coerceIn(minDur, maxDur),
                    onValueChange = { durationMinutes = it },
                    valueRange = minDur..maxDur,
                    colors = SliderDefaults.colors(thumbColor = NexaPurple, activeTrackColor = NexaPurple)
                )
            }

            PrimaryGradientButton(
                text = if (improveMode) "Improve Script" else "Generate Original Script",
                icon = Icons.Default.AutoAwesome,
                isLoading = scriptState is AiTaskState.Loading,
                onClick = {
                    onGenerate(
                        topic,
                        selectedLanguage,
                        selectedCategory,
                        selectedFormat,
                        durationMinutes.roundToInt(),
                        if (improveMode) existingScript else ""
                    )
                },
                testTag = "generate_script_button"
            )
        }

        when (scriptState) {
            is AiTaskState.Idle -> Unit
            is AiTaskState.Loading -> LoadingPulseCard("Crafting opening hooks, curiosity loops & scene breakdown...")
            is AiTaskState.Error -> ErrorBanner(scriptState.message)
            is AiTaskState.Success -> {
                val res = scriptState.data
                val formatted = res.toFormattedText()

                StudioCard(accentBorder = true) {
                    Text(res.title, style = MaterialTheme.typography.headlineSmall)
                    Text("OPENING HOOK (0:00 - 0:10)", style = MaterialTheme.typography.labelMedium, color = NexaPurple)
                    Text(res.openingHook, style = MaterialTheme.typography.bodyLarge)

                    if (res.curiosityLoops.isNotEmpty()) {
                        Text("CURIOSITY LOOPS", style = MaterialTheme.typography.labelMedium, color = NexaBlue)
                        res.curiosityLoops.forEachIndexed { idx, loop ->
                            Text("${idx + 1}. $loop", style = MaterialTheme.typography.bodyMedium, color = NexaTextSecondary)
                        }
                    }

                    ActionUtilityRow(
                        onCopy = {
                            ExportHelper.copyToClipboard(context, res.title, formatted)
                            onShowMessage("Full script copied to clipboard.")
                        },
                        onSave = {
                            onSaveProject(
                                res.title,
                                selectedCategory,
                                selectedLanguage,
                                selectedFormat,
                                durationMinutes.roundToInt(),
                                formatted,
                                res.openingHook
                            )
                        },
                        extraLabel = "Regenerate",
                        onExtra = {
                            onGenerate(
                                topic.ifBlank { res.title },
                                selectedLanguage,
                                selectedCategory,
                                selectedFormat,
                                durationMinutes.roundToInt(),
                                if (improveMode) existingScript else ""
                            )
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { txtLauncher.launch("${res.title.take(30)}.txt") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Export TXT")
                        }
                        OutlinedButton(
                            onClick = { pdfLauncher.launch("${res.title.take(30)}.pdf") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.padding(2.dp))
                            Text("Export PDF")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSendToVideoStudio(formatted) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.MovieCreation, contentDescription = null)
                            Spacer(Modifier.padding(2.dp))
                            Text("To Video Studio")
                        }
                        OutlinedButton(
                            onClick = { onSendToWatchTime(formatted) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null)
                            Spacer(Modifier.padding(2.dp))
                            Text("Audit Retention")
                        }
                    }
                }

                res.scenes.forEach { scene ->
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "SCENE ${scene.sceneNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexaPurple
                            )
                            Text(
                                text = scene.timestampRange,
                                style = MaterialTheme.typography.labelMedium,
                                color = NexaCyan
                            )
                        }
                        Text(scene.narration, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "Visual: ${scene.visualDirection}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextSecondary
                        )
                        Text(
                            text = "Retention Cue: ${scene.retentionCue}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaBlue
                        )
                    }
                }

                StudioCard {
                    Text("ENGAGING ENDING & CTA", style = MaterialTheme.typography.labelMedium, color = NexaCyan)
                    Text(res.endingCta, style = MaterialTheme.typography.bodyMedium)
                    if (res.alternateHooks.isNotEmpty()) {
                        Text("ALTERNATIVE HOOK VERSIONS", style = MaterialTheme.typography.labelMedium, color = NexaPurple)
                        res.alternateHooks.forEachIndexed { idx, h ->
                            Text("• Version ${idx + 1}: $h", style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                        }
                    }
                    if (res.alternateVersionSummary.isNotBlank()) {
                        Text("ALTERNATE ANGLE", style = MaterialTheme.typography.labelMedium, color = NexaTextMuted)
                        Text(res.alternateVersionSummary, style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
