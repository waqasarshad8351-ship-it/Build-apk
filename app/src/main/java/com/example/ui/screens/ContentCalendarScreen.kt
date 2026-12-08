package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.CalendarEntry
import com.example.data.model.CalendarSuggestionItem
import com.example.data.model.CapabilityTier
import com.example.data.model.ContentCategory
import com.example.data.model.ContentFormat
import com.example.data.model.ContentLanguage
import com.example.data.model.ProjectStatus
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.NexaAmber
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextSecondary
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.DataState

@Composable
fun ContentCalendarScreen(
    calendarState: DataState<List<CalendarEntry>>,
    suggestionsState: AiTaskState<List<CalendarSuggestionItem>>,
    defaultLanguage: ContentLanguage,
    defaultNiche: String,
    onGenerate30DayPlan: (String, ContentLanguage, ContentCategory) -> Unit,
    onSaveEntry: (Int, String, ContentCategory, ContentFormat, ContentLanguage, String) -> Unit,
    onSaveAllSuggestions: (List<CalendarSuggestionItem>, ContentLanguage) -> Unit,
    onUpdateStatus: (String, ProjectStatus) -> Unit,
    onDeleteEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var niche by remember(defaultNiche) { mutableStateOf(defaultNiche) }
    var selectedLanguage by remember(defaultLanguage) { mutableStateOf(defaultLanguage) }
    var selectedCategory by remember { mutableStateOf(ContentCategory.EDUCATION) }
    var showAddDialog by remember { mutableStateOf(false) }

    if (showAddDialog) {
        AddCalendarIdeaDialog(
            defaultLanguage = selectedLanguage,
            defaultCategory = selectedCategory,
            onDismiss = { showAddDialog = false },
            onConfirm = { day, title, cat, fmt, lang, notes ->
                onSaveEntry(day, title, cat, fmt, lang, notes)
                showAddDialog = false
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioSectionHeader(
            title = "30-Day Content Calendar",
            subtitle = "Plan daily topics, schedule uploads, and track Draft, In Progress, and Published status.",
            tier = CapabilityTier.FULLY_WORKING
        )

        StudioCard {
            OutlinedTextField(
                value = niche,
                onValueChange = { niche = it },
                label = { Text("Channel Niche / Focus") },
                modifier = Modifier.fillMaxWidth()
            )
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
            PrimaryGradientButton(
                text = "Generate 30-Day AI Content Calendar",
                icon = Icons.Default.AutoAwesome,
                isLoading = suggestionsState is AiTaskState.Loading,
                onClick = { onGenerate30DayPlan(niche, selectedLanguage, selectedCategory) }
            )
            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("  Add Video Idea Manually")
            }
        }

        when (suggestionsState) {
            is AiTaskState.Loading -> LoadingPulseCard("Building 30-day upload schedule & topic mix...")
            is AiTaskState.Error -> ErrorBanner(suggestionsState.message)
            is AiTaskState.Success -> {
                val items = suggestionsState.data
                StudioCard(accentBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${items.size} AI Suggested Slots", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { onSaveAllSuggestions(items, selectedLanguage) }) {
                            Text("Save All")
                        }
                    }
                    items.take(6).forEach { s ->
                        Text(
                            text = "Day ${s.dayNumber} (${s.format.aspectLabel}): ${s.topicTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextSecondary
                        )
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }

        Text("Saved Schedule & Ideas", style = MaterialTheme.typography.titleLarge)

        when (calendarState) {
            is DataState.Loading -> LoadingPulseCard("Syncing cloud calendar...")
            is DataState.Error -> ErrorBanner(calendarState.message)
            is DataState.Success -> {
                val entries = calendarState.data
                if (entries.isEmpty()) {
                    StudioCard {
                        Text("No scheduled videos yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Generate a 30-day AI calendar above or tap 'Add Video Idea Manually' to start planning.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextMuted
                        )
                    }
                } else {
                    entries.forEach { entry ->
                        val status = ProjectStatus.fromRaw(entry.status)
                        val statusColor = when (status) {
                            ProjectStatus.DRAFT -> NexaAmber
                            ProjectStatus.IN_PROGRESS -> NexaBlue
                            ProjectStatus.PUBLISHED -> NexaEmerald
                        }
                        val nextStatus = when (status) {
                            ProjectStatus.DRAFT -> ProjectStatus.IN_PROGRESS
                            ProjectStatus.IN_PROGRESS -> ProjectStatus.PUBLISHED
                            ProjectStatus.PUBLISHED -> ProjectStatus.DRAFT
                        }

                        StudioCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DAY ${entry.dayNumber} • ${entry.scheduledDate}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexaCyan
                                )
                                IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete entry",
                                        tint = NexaTextMuted
                                    )
                                }
                            }
                            Text(entry.topicTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${entry.category} • ${ContentFormat.fromRaw(entry.format).label} • ${entry.language}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaTextSecondary
                            )
                            if (!entry.notes.isNullOrBlank()) {
                                Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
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
                                TextButton(onClick = { onUpdateStatus(entry.id, nextStatus) }) {
                                    Text("Move to ${nextStatus.label}", color = NexaPurple)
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
private fun AddCalendarIdeaDialog(
    defaultLanguage: ContentLanguage,
    defaultCategory: ContentCategory,
    onDismiss: () -> Unit,
    onConfirm: (Int, String, ContentCategory, ContentFormat, ContentLanguage, String) -> Unit
) {
    var dayNumber by remember { mutableIntStateOf(1) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(ContentFormat.LONG_16_9) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Video Idea") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dayNumber.toString(),
                    onValueChange = { dayNumber = it.toIntOrNull()?.coerceIn(1, 30) ?: 1 },
                    label = { Text("Day Number (1-30)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Video Topic / Title") }
                )
                ChipSelectorRow(
                    label = "FORMAT",
                    options = ContentFormat.entries,
                    selected = format,
                    labelProvider = { it.label },
                    onSelect = { format = it }
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Hook / Notes") }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onConfirm(dayNumber, title, defaultCategory, format, defaultLanguage, notes)
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
