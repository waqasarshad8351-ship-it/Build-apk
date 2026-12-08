package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CapabilityTier
import com.example.data.model.ContentCategory
import com.example.data.model.ContentFormat
import com.example.data.model.ContentLanguage
import com.example.data.model.VideoStoryboardResult
import com.example.data.model.VisualStyle
import com.example.ui.components.CapabilityBadge
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ExpandableNoticeCard
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaObsidian
import com.example.ui.theme.NexaOutline
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextSecondary
import com.example.ui.viewmodel.AiTaskState
import kotlinx.coroutines.delay

@Composable
fun VideoStudioScreen(
    sharedScriptDraft: String,
    storyboardState: AiTaskState<VideoStoryboardResult>,
    sceneImages: Map<Int, AiTaskState<Bitmap>>,
    defaultLanguage: ContentLanguage,
    defaultFormat: ContentFormat,
    onGenerateStoryboard: (String, VisualStyle, ContentFormat, ContentLanguage) -> Unit,
    onGenerateSceneImage: (Int, String, Boolean) -> Unit,
    onSpeakSceneVoiceover: (String, ContentLanguage) -> Unit,
    onSaveStoryboard: (VideoStoryboardResult, ContentFormat, ContentLanguage, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var scriptInput by remember(sharedScriptDraft) { mutableStateOf(sharedScriptDraft) }
    var selectedStyle by remember { mutableStateOf(VisualStyle.CINEMATIC_MOVIE) }
    var selectedFormat by remember(defaultFormat) { mutableStateOf(defaultFormat) }
    var selectedLanguage by remember(defaultLanguage) { mutableStateOf(defaultLanguage) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var activeSceneIdx by remember { mutableIntStateOf(0) }
    var showRenderNotice by remember { mutableStateOf(false) }

    val storyboard = (storyboardState as? AiTaskState.Success)?.data
    LaunchedEffect(isPreviewPlaying, storyboard) {
        if (isPreviewPlaying && storyboard != null && storyboard.scenes.isNotEmpty()) {
            while (isPreviewPlaying) {
                delay(3200L)
                activeSceneIdx = (activeSceneIdx + 1) % storyboard.scenes.size
            }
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
            title = "AI Video Studio",
            subtitle = "Convert scripts into visual scenes with 4 AI styles, subtitles, transitions, voiceover & live storyboard preview.",
            tier = CapabilityTier.FULLY_WORKING
        )

        ExpandableNoticeCard(
            title = "MP4 Video Render & AI Image Generation Status",
            body = "• Scene script breakdown, subtitles, transitions & voiceover preview: Fully Working.\n" +
                "• AI scene image generation (gemini-nano-banana-2.1): Requires Firebase Blaze billing.\n" +
                "• Final MP4 cloud video compilation: Requires an external rendering API (e.g., FFmpeg server, Creatomate, or Shotstack). This studio previews scenes live and exports storyboards without faking MP4 files.",
            expanded = showRenderNotice,
            onToggle = { showRenderNotice = !showRenderNotice }
        )

        StudioCard {
            ChipSelectorRow(
                label = "VISUAL STYLE",
                options = VisualStyle.entries,
                selected = selectedStyle,
                labelProvider = { it.label },
                onSelect = { selectedStyle = it }
            )

            ChipSelectorRow(
                label = "VIDEO FORMAT",
                options = ContentFormat.entries,
                selected = selectedFormat,
                labelProvider = { "${it.label} (${it.aspectLabel})" },
                onSelect = { selectedFormat = it }
            )

            ChipSelectorRow(
                label = "VOICEOVER LANGUAGE",
                options = ContentLanguage.entries,
                selected = selectedLanguage,
                labelProvider = { it.label },
                onSelect = { selectedLanguage = it }
            )

            OutlinedTextField(
                value = scriptInput,
                onValueChange = { scriptInput = it },
                label = { Text("Script to Convert into Video Scenes") },
                placeholder = { Text("Paste your script or generate one in AI Script Generator...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_script_input"),
                minLines = 4,
                maxLines = 8
            )

            PrimaryGradientButton(
                text = "Convert Script to Video Scenes",
                icon = Icons.Default.MovieCreation,
                isLoading = storyboardState is AiTaskState.Loading,
                onClick = {
                    isPreviewPlaying = false
                    activeSceneIdx = 0
                    onGenerateStoryboard(scriptInput, selectedStyle, selectedFormat, selectedLanguage)
                },
                testTag = "build_storyboard_button"
            )
        }

        when (storyboardState) {
            is AiTaskState.Idle -> Unit
            is AiTaskState.Loading -> LoadingPulseCard("Building scenes, subtitle cues & transitions...")
            is AiTaskState.Error -> ErrorBanner(storyboardState.message)
            is AiTaskState.Success -> {
                val result = storyboardState.data
                val scenes = result.scenes
                val currentScene = scenes.getOrNull(activeSceneIdx)

                // Interactive Storyboard Preview Player
                StudioCard(accentBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(result.title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${result.formatLabel} • ${result.visualStyleLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexaCyan
                            )
                        }
                    }

                    val aspect = if (selectedFormat == ContentFormat.SHORTS_9_16) 9f / 16f else 16f / 9f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (selectedFormat == ContentFormat.SHORTS_9_16) 0.62f else 1f)
                            .align(Alignment.CenterHorizontally)
                            .aspectRatio(aspect)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, NexaPurple.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .background(NexaObsidian)
                    ) {
                        val sceneImgState = currentScene?.let { sceneImages[it.sceneIndex] }
                        val generatedBitmap = (sceneImgState as? AiTaskState.Success)?.data
                        if (generatedBitmap != null) {
                            Image(
                                bitmap = generatedBitmap.asImageBitmap(),
                                contentDescription = "Scene ${currentScene.sceneIndex} artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_creator_backdrop),
                                contentDescription = "Storyboard preview canvas",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.8f))
                                    )
                                )
                        )

                        if (currentScene != null) {
                            Surface(
                                color = NexaObsidian.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Scene ${currentScene.sceneIndex}/${scenes.size} • ${currentScene.transitionType}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexaCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = currentScene.subtitleText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { isPreviewPlaying = !isPreviewPlaying },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Preview Play"
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isPreviewPlaying) "Pause Preview" else "Play Storyboard")
                        }
                        OutlinedButton(
                            onClick = {
                                val fullVo = scenes.joinToString(" ") { it.voiceoverLine }
                                onSpeakSceneVoiceover(fullVo, selectedLanguage)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = "Voiceover Preview")
                            Spacer(Modifier.width(6.dp))
                            Text("Voiceover")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveStoryboard(result, selectedFormat, selectedLanguage, selectedStyle.label)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Save Storyboard")
                        }
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("MP4 Render (Ext. Service)")
                        }
                    }
                    CapabilityBadge(tier = CapabilityTier.REQUIRES_API_KEY)
                }

                // Individual Scene Cards
                scenes.forEachIndexed { idx, scene ->
                    val imgState = sceneImages[scene.sceneIndex]
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Scene ${scene.sceneIndex} • ${scene.durationSeconds}s • ${scene.transitionType}",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexaPurple
                            )
                            OutlinedButton(
                                onClick = { activeSceneIdx = idx },
                                modifier = Modifier.height(38.dp),
                                border = BorderStroke(1.dp, NexaOutline)
                            ) {
                                Text("Preview", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text("Voiceover: ${scene.voiceoverLine}", style = MaterialTheme.typography.bodyMedium)
                        Text("Subtitle: \"${scene.subtitleText}\"", style = MaterialTheme.typography.bodySmall, color = NexaCyan)
                        Text("Visual Prompt: ${scene.imagePrompt}", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)

                        when (imgState) {
                            is AiTaskState.Loading -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Generating AI scene frame (30-60s)...", style = MaterialTheme.typography.bodySmall)
                            }
                            is AiTaskState.Error -> ErrorBanner(imgState.message)
                            is AiTaskState.Success -> Image(
                                bitmap = imgState.data.asImageBitmap(),
                                contentDescription = "Generated scene ${scene.sceneIndex}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            null, AiTaskState.Idle -> Unit
                        }

                        OutlinedButton(
                            onClick = {
                                onGenerateSceneImage(
                                    scene.sceneIndex,
                                    "${selectedStyle.promptHint}. ${scene.imagePrompt}",
                                    selectedFormat == ContentFormat.SHORTS_9_16
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Generate AI Scene Frame (Blaze Plan)")
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
