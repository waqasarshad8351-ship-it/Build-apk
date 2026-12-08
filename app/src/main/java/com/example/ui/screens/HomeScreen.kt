package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CalendarEntry
import com.example.data.model.CapabilityTier
import com.example.data.model.CreatorProject
import com.example.data.model.YouTubeAnalyticsReport
import com.example.ui.components.CapabilityBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaObsidian
import com.example.ui.theme.NexaOutlineSoft
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaSurfaceElevated
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextSecondary

enum class StudioDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector
) {
    HOME("home", "Home", "Home", Icons.Default.AutoFixHigh),
    SCRIPT("script", "AI Script Generator", "Scripts", Icons.Default.Description),
    VIDEO("video", "AI Video Studio", "Video", Icons.Default.MovieCreation),
    WATCH_TIME("watch_time", "Watch Time Booster", "Retention", Icons.Default.Timer),
    ANALYTICS("analytics", "YouTube Analytics", "Analytics", Icons.Default.Analytics),
    THUMBNAIL("thumbnail", "Thumbnail Studio", "Thumbs", Icons.Default.Image),
    VOICE("voice", "Voice Studio", "Voice", Icons.Default.GraphicEq),
    SEO_TOOLS("seo_tools", "SEO & Creator Tools", "SEO", Icons.Default.AutoFixHigh),
    CALENDAR("calendar", "Content Calendar", "Calendar", Icons.Default.CalendarMonth),
    PROJECTS("projects", "My Projects", "Projects", Icons.Default.FolderSpecial),
    SETTINGS("settings", "Settings", "Settings", Icons.Default.Settings)
}

private data class ModuleTile(
    val destination: StudioDestination,
    val description: String,
    val tier: CapabilityTier
)

@Composable
fun HomeScreen(
    userName: String,
    projects: List<CreatorProject>,
    calendarEntries: List<CalendarEntry>,
    youTubeReport: YouTubeAnalyticsReport,
    onNavigate: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val modules = listOf(
        ModuleTile(StudioDestination.SCRIPT, "Multi-language scripts, hooks & scenes", CapabilityTier.FULLY_WORKING),
        ModuleTile(StudioDestination.VIDEO, "4 visual styles, storyboard & preview", CapabilityTier.FULLY_WORKING),
        ModuleTile(StudioDestination.WATCH_TIME, "5–10s hook rewrite & retention audit", CapabilityTier.FULLY_WORKING),
        ModuleTile(StudioDestination.ANALYTICS, "Official OAuth & YouTube API metrics", CapabilityTier.REQUIRES_OAUTH_SETUP),
        ModuleTile(StudioDestination.THUMBNAIL, "Concepts, overlay editor & AI art", CapabilityTier.REQUIRES_PAID_BILLING),
        ModuleTile(StudioDestination.VOICE, "On-device TTS WAV & studio voices", CapabilityTier.FULLY_WORKING),
        ModuleTile(StudioDestination.SEO_TOOLS, "SEO, repurposing, SRT & checklists", CapabilityTier.FULLY_WORKING),
        ModuleTile(StudioDestination.CALENDAR, "30-day planner & workflow tracking", CapabilityTier.FULLY_WORKING),
        ModuleTile(StudioDestination.PROJECTS, "Saved history, TXT & PDF exports", CapabilityTier.FULLY_WORKING),
        ModuleTile(StudioDestination.SETTINGS, "Preferences & setup status guide", CapabilityTier.FULLY_WORKING)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(
                    1.dp,
                    Brush.linearGradient(listOf(NexaPurple.copy(alpha = 0.7f), NexaBlue.copy(alpha = 0.7f))),
                    RoundedCornerShape(22.dp)
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = "Nexa AI Studio hero banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(NexaObsidian.copy(alpha = 0.92f), NexaObsidian.copy(alpha = 0.45f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "WELCOME BACK, ${userName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NexaCyan
                )
                Text(
                    text = "Nexa AI Creator Studio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ethical storytelling, genuine watch-time optimization, and multi-platform production.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexaTextSecondary
                )
            }
        }

        // Quick Stats Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickStatCard(
                label = "Projects",
                value = projects.size.toString(),
                accent = NexaPurple,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(StudioDestination.PROJECTS) }
            )
            QuickStatCard(
                label = "Planned Days",
                value = calendarEntries.size.toString(),
                accent = NexaBlue,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(StudioDestination.CALENDAR) }
            )
            QuickStatCard(
                label = "YouTube",
                value = if (youTubeReport.isConnected) "Live" else "Setup",
                accent = NexaCyan,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(StudioDestination.ANALYTICS) }
            )
        }

        // Transparency Reminder
        StudioCard(accentBorder = true) {
            Text(
                text = "Transparent Creator Architecture",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Every AI script, retention audit, SEO package, repurpose flow, and calendar plan runs live on Gemini via Firebase AI Logic. No fake views, no clickbait, and no guaranteed growth promises.",
                style = MaterialTheme.typography.bodySmall,
                color = NexaTextSecondary
            )
        }

        Text(
            text = "Creator Studio Modules",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        modules.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { tile ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_${tile.destination.route}")
                            .clickable { onNavigate(tile.destination) },
                        shape = RoundedCornerShape(18.dp),
                        color = NexaSurfaceElevated,
                        border = BorderStroke(1.dp, NexaOutlineSoft)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = tile.destination.icon,
                                contentDescription = tile.destination.label,
                                tint = NexaPurple,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = tile.destination.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tile.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaTextMuted
                            )
                            CapabilityBadge(tier = tile.tier)
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun QuickStatCard(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = NexaSurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = value, style = MaterialTheme.typography.headlineSmall, color = accent)
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = NexaTextSecondary)
        }
    }
}
