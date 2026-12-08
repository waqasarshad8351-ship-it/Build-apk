package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.ExportHelper
import com.example.data.model.CapabilityTier
import com.example.data.model.ContentFormat
import com.example.data.model.ContentLanguage
import com.example.data.model.CreatorProject
import com.example.data.model.ProjectStatus
import com.example.data.model.ProjectType
import com.example.data.preferences.StudioPreferences
import com.example.ui.components.CapabilityBadge
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.NexaAmber
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaRose
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextSecondary
import com.example.ui.viewmodel.DataState

@Composable
fun MyProjectsScreen(
    projectsState: DataState<List<CreatorProject>>,
    onUpdateStatus: (String, ProjectStatus) -> Unit,
    onDeleteProject: (String) -> Unit,
    onLoadIntoScriptStudio: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var filterStatus by remember { mutableStateOf<ProjectStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var exportCandidate by remember { mutableStateOf<CreatorProject?>(null) }

    val txtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val project = exportCandidate
        if (uri != null && project != null) {
            ExportHelper.writeTxtToUri(context, uri, project.scriptContent)
                .onSuccess { onShowMessage("Exported \"${project.title}\" as TXT.") }
                .onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val project = exportCandidate
        if (uri != null && project != null) {
            ExportHelper.writePdfToUri(context, uri, project.title, project.scriptContent)
                .onSuccess { onShowMessage("Exported \"${project.title}\" as PDF.") }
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
            title = "My Projects & History",
            subtitle = "Organize saved scripts, storyboards, audits, and SEO packages. Export TXT or PDF anytime.",
            tier = CapabilityTier.FULLY_WORKING
        )

        StudioCard {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search Saved Projects") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            ChipSelectorRow(
                label = "STATUS FILTER",
                options = listOf<ProjectStatus?>(null) + ProjectStatus.entries,
                selected = filterStatus,
                labelProvider = { it?.label ?: "All" },
                onSelect = { filterStatus = it }
            )
        }

        when (projectsState) {
            is DataState.Loading -> LoadingPulseCard("Syncing projects from Firestore...")
            is DataState.Error -> ErrorBanner(projectsState.message)
            is DataState.Success -> {
                val filtered = projectsState.data.filter { proj ->
                    val statusMatch = filterStatus == null || proj.status == filterStatus?.name
                    val queryMatch = searchQuery.isBlank() ||
                        proj.title.contains(searchQuery, ignoreCase = true) ||
                        proj.category.contains(searchQuery, ignoreCase = true)
                    statusMatch && queryMatch
                }

                if (filtered.isEmpty()) {
                    StudioCard {
                        Text("No saved projects match this filter", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Generate a script, retention audit, storyboard, or SEO package and tap Save to store it securely.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextMuted
                        )
                    }
                } else {
                    filtered.forEach { project ->
                        val status = ProjectStatus.fromRaw(project.status)
                        val nextStatus = when (status) {
                            ProjectStatus.DRAFT -> ProjectStatus.IN_PROGRESS
                            ProjectStatus.IN_PROGRESS -> ProjectStatus.PUBLISHED
                            ProjectStatus.PUBLISHED -> ProjectStatus.DRAFT
                        }
                        val statusColor = when (status) {
                            ProjectStatus.DRAFT -> NexaAmber
                            ProjectStatus.IN_PROGRESS -> NexaBlue
                            ProjectStatus.PUBLISHED -> NexaEmerald
                        }

                        StudioCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${ProjectType.fromRaw(project.projectType).label.uppercase()} • ${project.category}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexaPurple
                                )
                                IconButton(onClick = { onDeleteProject(project.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete project", tint = NexaTextMuted)
                                }
                            }
                            Text(project.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${project.language} • ${ContentFormat.fromRaw(project.format).label} • ${project.durationMinutes} min",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaCyan
                            )
                            Text(
                                text = project.scriptContent.take(240) + if (project.scriptContent.length > 240) "..." else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaTextSecondary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        ExportHelper.copyToClipboard(context, project.title, project.scriptContent)
                                        onShowMessage("Project copied.")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                                    Text(" Copy")
                                }
                                OutlinedButton(
                                    onClick = {
                                        exportCandidate = project
                                        txtLauncher.launch("${project.title.take(28)}.txt")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("TXT") }
                                OutlinedButton(
                                    onClick = {
                                        exportCandidate = project
                                        pdfLauncher.launch("${project.title.take(28)}.pdf")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                    Text(" PDF")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = statusColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = status.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Row {
                                    TextButton(onClick = { onLoadIntoScriptStudio(project.scriptContent) }) {
                                        Text("Open", color = NexaCyan)
                                    }
                                    TextButton(onClick = { onUpdateStatus(project.id, nextStatus) }) {
                                        Text(nextStatus.label, color = NexaPurple)
                                    }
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
fun SettingsScreen(
    userEmail: String,
    userName: String,
    preferences: StudioPreferences,
    onSetDefaultLanguage: (ContentLanguage) -> Unit,
    onSetDefaultFormat: (ContentFormat) -> Unit,
    onSetNiche: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nicheDraft by remember(preferences.channelNiche) { mutableStateOf(preferences.channelNiche) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioSectionHeader(
            title = "Studio Settings & Setup",
            subtitle = "Manage creator defaults, Google account, and view honest service capability tiers.",
            tier = CapabilityTier.FULLY_WORKING
        )

        StudioCard(accentBorder = true) {
            Text("Creator Account", style = MaterialTheme.typography.titleMedium)
            Text(userName.ifBlank { "Google Creator" }, style = MaterialTheme.typography.titleSmall, color = NexaCyan)
            if (userEmail.isNotBlank()) {
                Text(userEmail, style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
            }
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NexaRose),
                border = BorderStroke(1.dp, NexaRose.copy(alpha = 0.6f))
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                Text("  Sign Out")
            }
        }

        StudioCard {
            Text("Default Studio Preferences", style = MaterialTheme.typography.titleMedium)
            ChipSelectorRow(
                label = "DEFAULT LANGUAGE",
                options = ContentLanguage.entries,
                selected = preferences.defaultLanguage,
                labelProvider = { it.label },
                onSelect = onSetDefaultLanguage
            )
            ChipSelectorRow(
                label = "DEFAULT VIDEO FORMAT",
                options = ContentFormat.entries,
                selected = preferences.defaultFormat,
                labelProvider = { "${it.label} (${it.aspectLabel})" },
                onSelect = onSetDefaultFormat
            )
            OutlinedTextField(
                value = nicheDraft,
                onValueChange = { nicheDraft = it },
                label = { Text("Primary Channel Niche") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(onClick = { onSetNiche(nicheDraft) }, modifier = Modifier.fillMaxWidth()) {
                Text("Save Niche Preference")
            }
        }

        StudioCard {
            Text("Feature Capability & Service Transparency", style = MaterialTheme.typography.titleMedium)
            CapabilityRow("AI Script Generator, Watch Time Booster, SEO, Repurposing, Utilities, 30-Day Calendar, Cloud Sync, TXT/PDF Export", CapabilityTier.FULLY_WORKING)
            CapabilityRow("YouTube Channel Analytics Dashboard (YouTube Data API v3 + Analytics API v2)", CapabilityTier.REQUIRES_OAUTH_SETUP)
            CapabilityRow("AI Image Generation (Scene Frames & Thumbnail Backgrounds via gemini-nano-banana-2.1)", CapabilityTier.REQUIRES_PAID_BILLING)
            CapabilityRow("Cloud MP4 Video Rendering & Neural Studio Voices (External FFmpeg / ElevenLabs / Cloud TTS)", CapabilityTier.REQUIRES_API_KEY)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun CapabilityRow(feature: String, tier: CapabilityTier) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(feature, style = MaterialTheme.typography.bodySmall, color = NexaTextSecondary)
        CapabilityBadge(tier = tier)
    }
}
