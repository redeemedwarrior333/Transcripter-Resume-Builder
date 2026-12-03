package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ResumeEntry
import com.example.data.model.ResumeSectionType
import com.example.ui.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ResumeScreen(
    entriesState: UiState<List<ResumeEntry>>,
    onSaveEntry: (ResumeEntry, () -> Unit) -> Unit,
    onToggleIncluded: (String, Boolean) -> Unit,
    onDeleteEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableStateOf<ResumeSectionType?>(null) }
    var editingEntry by remember { mutableStateOf<ResumeEntry?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (entriesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(entriesState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val allEntries = entriesState.data
                val filtered = if (selectedSection == null) {
                    allEntries
                } else {
                    allEntries.filter { it.sectionType == selectedSection?.name }
                }

                LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedSection == null,
                                    onClick = { selectedSection = null },
                                    label = { Text("All (${allEntries.size})") }
                                )
                            }
                            items(ResumeSectionType.entries) { section ->
                                val count = allEntries.count { it.sectionType == section.name }
                                FilterChip(
                                    selected = selectedSection == section,
                                    onClick = { selectedSection = section },
                                    label = { Text("${section.pluralLabel} ($count)") }
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyResumeCard(
                                sectionLabel = selectedSection?.pluralLabel ?: "resume entries",
                                onAddClick = {
                                    editingEntry = ResumeEntry(
                                        sectionType = (selectedSection ?: ResumeSectionType.EXPERIENCE).name,
                                        sortOrder = allEntries.size.toLong()
                                    )
                                }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { entry ->
                            ResumeEntryCard(
                                entry = entry,
                                onToggleIncluded = { onToggleIncluded(entry.id, it) },
                                onEdit = { editingEntry = entry },
                                onDelete = { onDeleteEntry(entry.id) }
                            )
                        }
                    }
                }

                FloatingActionButton(
                    onClick = {
                        val currentCount = (entriesState as? UiState.Success)?.data?.size ?: 0
                        editingEntry = ResumeEntry(
                            sectionType = (selectedSection ?: ResumeSectionType.EXPERIENCE).name,
                            sortOrder = currentCount.toLong()
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(20.dp)
                        .testTag("add_resume_entry_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add resume entry")
                }
            }
        }
    }

    val entryToEdit = editingEntry
    if (entryToEdit != null) {
        ResumeEntryEditorDialog(
            initialEntry = entryToEdit,
            onDismiss = { editingEntry = null },
            onSave = { updated ->
                onSaveEntry(updated) { editingEntry = null }
            }
        )
    }
}

@Composable
private fun EmptyResumeCard(
    sectionLabel: String,
    onAddClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = "No $sectionLabel yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Add impactful work experience, technical projects, certifications, or honors—and toggle which items appear on each tailored PDF.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Resume Entry")
            }
        }
    }
}

@Composable
private fun ResumeEntryCard(
    entry: ResumeEntry,
    onToggleIncluded: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val section = ResumeSectionType.fromRaw(entry.sectionType)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (entry.includedInResume) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = section.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (entry.includedInResume) "In PDF" else "Hidden",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = entry.includedInResume,
                        onCheckedChange = onToggleIncluded
                    )
                }
            }

            Column {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val meta = listOf(entry.organization, entry.location, entry.dateRange)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (entry.bullets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    entry.bullets.forEach { bullet ->
                        Text(
                            text = "•  $bullet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit ${entry.title}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete ${entry.title}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResumeEntryEditorDialog(
    initialEntry: ResumeEntry,
    onDismiss: () -> Unit,
    onSave: (ResumeEntry) -> Unit
) {
    BackHandler(onBack = onDismiss)

    var sectionType by remember { mutableStateOf(ResumeSectionType.fromRaw(initialEntry.sectionType)) }
    var title by remember { mutableStateOf(initialEntry.title) }
    var organization by remember { mutableStateOf(initialEntry.organization) }
    var location by remember { mutableStateOf(initialEntry.location) }
    var dateRange by remember { mutableStateOf(initialEntry.dateRange) }
    var includedInResume by remember { mutableStateOf(initialEntry.includedInResume) }
    var newBullet by remember { mutableStateOf("") }
    val bullets = remember { mutableStateListOf<String>().apply { addAll(initialEntry.bullets) } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .widthIn(max = 580.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialEntry.id.isBlank()) "Add Resume Item" else "Edit Resume Item",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text("Section Category", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ResumeSectionType.entries.forEach { type ->
                                FilterChip(
                                    selected = sectionType == type,
                                    onClick = { sectionType = type },
                                    label = { Text(type.label) }
                                )
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(120) },
                            label = { Text("Role / Project / Credential Title *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("resume_title_input")
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = organization,
                            onValueChange = { organization = it.take(120) },
                            label = { Text("Organization / Company / Issuer") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("resume_org_input")
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = location,
                                onValueChange = { location = it.take(80) },
                                label = { Text("Location") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = dateRange,
                                onValueChange = { dateRange = it.take(60) },
                                label = { Text("Dates (e.g. May 2025–Aug 2025)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Include in Resume Export", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = includedInResume,
                                onCheckedChange = { includedInResume = it }
                            )
                        }
                    }
                    item {
                        Text("Accomplishment Bullets (${bullets.size}/12)", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newBullet,
                                onValueChange = { newBullet = it.take(300) },
                                label = { Text("Action verb + measurable outcome") },
                                maxLines = 3,
                                modifier = Modifier.weight(1f).testTag("resume_bullet_input")
                            )
                            Button(
                                onClick = {
                                    val clean = newBullet.trim()
                                    if (clean.isNotEmpty() && bullets.size < 12) {
                                        bullets.add(clean)
                                        newBullet = ""
                                    }
                                },
                                enabled = newBullet.isNotBlank() && bullets.size < 12,
                                modifier = Modifier.testTag("add_bullet_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add bullet")
                            }
                        }
                    }
                    items(bullets.indices.toList()) { idx ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "•  ${bullets[idx]}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { bullets.removeAt(idx) }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove bullet",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            onSave(
                                initialEntry.copy(
                                    sectionType = sectionType.name,
                                    title = title.trim(),
                                    organization = organization.trim(),
                                    location = location.trim(),
                                    dateRange = dateRange.trim(),
                                    bullets = bullets.toList(),
                                    includedInResume = includedInResume
                                )
                            )
                        },
                        enabled = title.trim().isNotEmpty(),
                        modifier = Modifier.testTag("save_resume_entry_button")
                    ) {
                        Text("Save Entry")
                    }
                }
            }
        }
    }
}
