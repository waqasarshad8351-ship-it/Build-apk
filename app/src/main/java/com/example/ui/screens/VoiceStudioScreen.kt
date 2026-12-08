package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.ContentLanguage
import com.example.data.voice.VoiceStudioUiState
import com.example.ui.components.CapabilityBadge
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaOutlineSoft
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaPurpleContainer
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextSecondary

@Composable
fun VoiceStudioScreen(
    sharedScriptDraft: String,
    voiceState: VoiceStudioUiState,
    defaultLanguage: ContentLanguage,
    defaultSpeed: Float,
    defaultPitch: Float,
    onRefreshVoices: (ContentLanguage) -> Unit,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: (String, ContentLanguage, Float, Float) -> Unit,
    onSynthesizeWav: (String, ContentLanguage, Float, Float) -> Unit,
    onPlaySavedWav: () -> Unit,
    onStop: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedLanguage by remember(defaultLanguage) { mutableStateOf(defaultLanguage) }
    var scriptText by remember(sharedScriptDraft) { mutableStateOf(sharedScriptDraft) }
    var speed by remember(defaultSpeed) { mutableFloatStateOf(defaultSpeed) }
    var pitch by remember(defaultPitch) { mutableFloatStateOf(defaultPitch) }

    LaunchedEffect(selectedLanguage) {
        onRefreshVoices(selectedLanguage)
    }

    val wavSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        val file = voiceState.lastAudioFile
        if (uri != null && file != null && file.exists()) {
            ExportHelper.copyFileToUri(context, file, uri)
                .onSuccess { onShowMessage("Voiceover WAV saved.") }
                .onFailure { onShowMessage("Save failed: ${it.localizedMessage}") }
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
            title = "AI Voice Studio",
            subtitle = "Preview voiceovers, adjust speed & tone, and export WAV audio. External studio voices are clearly separated.",
            tier = CapabilityTier.FULLY_WORKING
        )

        StudioCard {
            ChipSelectorRow(
                label = "VOICE LANGUAGE",
                options = ContentLanguage.entries,
                selected = selectedLanguage,
                labelProvider = { it.label },
                onSelect = { selectedLanguage = it }
            )

            Text(voiceState.statusMessage, style = MaterialTheme.typography.bodySmall, color = NexaCyan)

            Text("AVAILABLE VOICES", style = MaterialTheme.typography.labelMedium, color = NexaTextMuted)
            voiceState.availableOptions.forEach { option ->
                val isSelected = option.id == voiceState.selectedVoiceId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectVoice(option.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) NexaPurpleContainer else NexaSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) NexaPurple else NexaOutlineSoft
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(option.displayName, style = MaterialTheme.typography.titleSmall)
                            CapabilityBadge(
                                tier = if (option.requiresExternalService) {
                                    CapabilityTier.REQUIRES_PAID_BILLING
                                } else {
                                    CapabilityTier.FULLY_WORKING
                                }
                            )
                        }
                        Text(
                            text = "${option.genderHint} • ${option.note}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextSecondary
                        )
                    }
                }
            }

            Column {
                Text(
                    text = "SPEECH SPEED: ${String.format("%.2fx", speed)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NexaPurple
                )
                Slider(
                    value = speed,
                    onValueChange = { speed = it },
                    valueRange = 0.6f..1.6f,
                    colors = SliderDefaults.colors(thumbColor = NexaPurple, activeTrackColor = NexaPurple)
                )
            }

            Column {
                Text(
                    text = "TONE / PITCH: ${String.format("%.2fx", pitch)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NexaBlue
                )
                Slider(
                    value = pitch,
                    onValueChange = { pitch = it },
                    valueRange = 0.7f..1.3f,
                    colors = SliderDefaults.colors(thumbColor = NexaBlue, activeTrackColor = NexaBlue)
                )
            }

            OutlinedTextField(
                value = scriptText,
                onValueChange = { scriptText = it },
                label = { Text("Voiceover Text") },
                placeholder = { Text("Paste narration text to preview or export as WAV...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_script_input"),
                minLines = 4,
                maxLines = 8
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryGradientButton(
                    text = if (voiceState.isSpeaking) "Speaking..." else "Live Preview",
                    icon = Icons.Default.GraphicEq,
                    onClick = { onPreviewVoice(scriptText, selectedLanguage, speed, pitch) },
                    modifier = Modifier.weight(1f),
                    testTag = "voice_preview_button"
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSynthesizeWav(scriptText, selectedLanguage, speed, pitch) },
                    enabled = !voiceState.isSynthesizingFile,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(if (voiceState.isSynthesizingFile) "Rendering..." else "Render WAV Audio")
                }
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier
                        .weight(0.6f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop playback")
                    Spacer(Modifier.width(4.dp))
                    Text("Stop")
                }
            }

            val wavFile = voiceState.lastAudioFile
            if (wavFile != null && wavFile.exists()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NexaSurface,
                    border = BorderStroke(1.dp, NexaEmerald.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Exported Audio Ready: ${wavFile.name}", style = MaterialTheme.typography.titleSmall, color = NexaEmerald)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onPlaySavedWav,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Play WAV")
                            }
                            OutlinedButton(
                                onClick = { wavSaveLauncher.launch(wavFile.name) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Download")
                            }
                            OutlinedButton(
                                onClick = {
                                    ExportHelper.shareFile(context, wavFile, "audio/wav", "Share Voiceover WAV")
                                },
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share WAV")
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
