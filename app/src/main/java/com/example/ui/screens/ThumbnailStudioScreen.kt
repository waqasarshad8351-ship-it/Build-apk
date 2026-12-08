package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.ExportHelper
import com.example.data.model.CapabilityTier
import com.example.data.model.ContentCategory
import com.example.data.model.ThumbnailStyle
import com.example.ui.components.CapabilityBadge
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaTextSecondary
import com.example.ui.viewmodel.AiTaskState

@Composable
fun ThumbnailStudioScreen(
    conceptsState: AiTaskState<List<String>>,
    thumbnailImageState: AiTaskState<Bitmap>,
    onGenerateConcepts: (String, ThumbnailStyle, ContentCategory) -> Unit,
    onGenerateImage: (String, ThumbnailStyle) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var videoTitle by remember { mutableStateOf("") }
    var overlayTitle by remember { mutableStateOf("STOP SCROLLING") }
    var imagePrompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(ThumbnailStyle.HIGH_CONTRAST_CREATOR) }
    var selectedCategory by remember { mutableStateOf(ContentCategory.EDUCATION) }

    val aiBitmap = (thumbnailImageState as? AiTaskState.Success)?.data

    val pngExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            val baseBitmap = aiBitmap ?: BitmapFactory.decodeResource(context.resources, R.drawable.img_creator_backdrop)
            val finalBitmap = renderThumbnailWithOverlay(baseBitmap, overlayTitle)
            ExportHelper.writeBitmapPngToUri(context, uri, finalBitmap)
                .onSuccess { onShowMessage("1280×720 YouTube thumbnail PNG exported.") }
                .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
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
            title = "AI Thumbnail Studio",
            subtitle = "Brainstorm high-CTR concepts, customize 16:9 YouTube thumbnail text overlays, and generate AI artwork.",
            tier = CapabilityTier.REQUIRES_PAID_BILLING
        )

        // Live 16:9 YouTube Thumbnail Preview Canvas
        StudioCard(accentBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("16:9 YouTube Thumbnail Canvas (1280×720)", style = MaterialTheme.typography.titleSmall)
                CapabilityBadge(tier = CapabilityTier.FULLY_WORKING)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, NexaPurple.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            ) {
                if (aiBitmap != null) {
                    Image(
                        bitmap = aiBitmap.asImageBitmap(),
                        contentDescription = "AI Generated Thumbnail Background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_creator_backdrop),
                        contentDescription = "Thumbnail template studio backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)
                            )
                        )
                )
                if (overlayTitle.isNotBlank()) {
                    Text(
                        text = overlayTitle.uppercase(),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Start,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                            .fillMaxWidth(0.7f)
                    )
                }
            }

            OutlinedTextField(
                value = overlayTitle,
                onValueChange = { overlayTitle = it },
                label = { Text("Editable Thumbnail Title Overlay") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("thumbnail_overlay_input"),
                singleLine = true
            )

            OutlinedButton(
                onClick = { pngExportLauncher.launch("nexa_thumbnail_1280x720.png") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Download 1280×720 Thumbnail PNG")
            }
        }

        // Concept & AI Image Generation Controls
        StudioCard {
            OutlinedTextField(
                value = videoTitle,
                onValueChange = { videoTitle = it },
                label = { Text("Video Title / Topic") },
                placeholder = { Text("e.g., 5 Habits That Quietly Ruin Focus") },
                modifier = Modifier.fillMaxWidth()
            )

            ChipSelectorRow(
                label = "DESIGN STYLE",
                options = ThumbnailStyle.entries,
                selected = selectedStyle,
                labelProvider = { it.label },
                onSelect = { selectedStyle = it }
            )

            ChipSelectorRow(
                label = "CATEGORY",
                options = ContentCategory.entries,
                selected = selectedCategory,
                labelProvider = { it.label },
                onSelect = { selectedCategory = it }
            )

            PrimaryGradientButton(
                text = "Generate Thumbnail Concepts",
                icon = Icons.Default.AutoAwesome,
                isLoading = conceptsState is AiTaskState.Loading,
                onClick = { onGenerateConcepts(videoTitle, selectedStyle, selectedCategory) }
            )

            OutlinedTextField(
                value = imagePrompt,
                onValueChange = { imagePrompt = it },
                label = { Text("AI Image Background Prompt (Nano Banana 2.1)") },
                placeholder = { Text("e.g., Dramatic portrait of a creator under neon blue studio rim light") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            OutlinedButton(
                onClick = { onGenerateImage(imagePrompt.ifBlank { videoTitle }, selectedStyle) },
                enabled = thumbnailImageState !is AiTaskState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Default.Image, contentDescription = null, tint = NexaCyan)
                Spacer(Modifier.width(8.dp))
                Text("Generate AI Thumbnail Image (Requires Blaze Plan)", color = NexaCyan)
            }
        }

        when (thumbnailImageState) {
            is AiTaskState.Loading -> LoadingPulseCard("Synthesizing 16:9 thumbnail artwork via gemini-nano-banana-2.1 (30–60s)...")
            is AiTaskState.Error -> ErrorBanner(thumbnailImageState.message)
            else -> Unit
        }

        when (conceptsState) {
            is AiTaskState.Loading -> LoadingPulseCard("Designing 3 high-contrast thumbnail concepts...")
            is AiTaskState.Error -> ErrorBanner(conceptsState.message)
            is AiTaskState.Success -> {
                conceptsState.data.forEachIndexed { idx, concept ->
                    StudioCard {
                        Text("CONCEPT ${idx + 1}", style = MaterialTheme.typography.labelMedium, color = NexaPurple)
                        Text(concept, style = MaterialTheme.typography.bodyMedium, color = NexaTextSecondary)
                        OutlinedButton(
                            onClick = { imagePrompt = concept.take(240) },
                            modifier = Modifier.height(42.dp)
                        ) {
                            Text("Use as Image Prompt", color = NexaBlue)
                        }
                    }
                }
            }
            else -> Unit
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun renderThumbnailWithOverlay(source: Bitmap, titleText: String): Bitmap {
    val target = Bitmap.createScaledBitmap(source, 1280, 720, true).copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(target)
    val scrimPaint = Paint().apply {
        color = android.graphics.Color.argb(140, 8, 10, 20)
    }
    canvas.drawRect(0f, 0f, 760f, 720f, scrimPaint)

    if (titleText.isNotBlank()) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 76f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(12f, 4f, 4f, android.graphics.Color.BLACK)
        }
        val words = titleText.uppercase().split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val next = if (current.isEmpty()) w else "$current $w"
            if (textPaint.measureText(next) <= 680f) {
                current = next
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = w
            }
        }
        if (current.isNotEmpty()) lines.add(current)

        var y = 260f
        lines.take(4).forEach { line ->
            canvas.drawText(line, 56f, y, textPaint)
            y += 92f
        }
    }
    return target
}
