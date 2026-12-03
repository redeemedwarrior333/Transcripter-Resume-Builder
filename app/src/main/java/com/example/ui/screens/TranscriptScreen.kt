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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.School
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GpaScale
import com.example.data.model.GradeCalculator
import com.example.data.model.TermSummary
import com.example.data.model.TranscriptEntry
import com.example.data.model.TranscriptSummary
import com.example.ui.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun TranscriptScreen(
    entriesState: UiState<List<TranscriptEntry>>,
    summary: TranscriptSummary,
    gpaScale: GpaScale,
    onSaveCourse: (TranscriptEntry, () -> Unit) -> Unit,
    onDeleteCourse: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingCourse by remember { mutableStateOf<TranscriptEntry?>(null) }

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
                LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        TranscriptGpaHeaderCard(
                            summary = summary,
                            gpaScale = gpaScale
                        )
                    }

                    if (summary.terms.isEmpty()) {
                        item {
                            EmptyTranscriptCard(
                                onAddCourse = { editingCourse = TranscriptEntry(termName = "Fall 2026") }
                            )
                        }
                    } else {
                        items(summary.terms, key = { it.termName }) { term ->
                            TermLedgerCard(
                                term = term,
                                onEditCourse = { editingCourse = it },
                                onDeleteCourse = onDeleteCourse
                            )
                        }
                    }
                }

                FloatingActionButton(
                    onClick = {
                        editingCourse = TranscriptEntry(
                            termName = summary.terms.firstOrNull()?.termName ?: "Fall 2026"
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(20.dp)
                        .testTag("add_course_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add course")
                }
            }
        }
    }

    val courseToEdit = editingCourse
    if (courseToEdit != null) {
        CourseEditorDialog(
            initialEntry = courseToEdit,
            gpaScale = gpaScale,
            onDismiss = { editingCourse = null },
            onSave = { updated ->
                onSaveCourse(updated) { editingCourse = null }
            }
        )
    }
}

@Composable
private fun TranscriptGpaHeaderCard(
    summary: TranscriptSummary,
    gpaScale: GpaScale
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CUMULATIVE GPA (${gpaScale.label} SCALE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format(Locale.US, "%.2f", summary.cumulativeGpa),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${String.format(Locale.US, "%.1f", summary.totalCredits)} credits",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "${summary.totalCourses} courses • ${summary.terms.size} terms",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun EmptyTranscriptCard(onAddCourse: () -> Unit) {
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
                imageVector = Icons.Default.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = "Start your academic ledger",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Log courses by semester to calculate term and cumulative GPA, track major credits, and export a formatted transcript PDF.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onAddCourse) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add First Course")
            }
        }
    }
}

@Composable
private fun TermLedgerCard(
    term: TermSummary,
    onEditCourse: (TranscriptEntry) -> Unit,
    onDeleteCourse: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = term.termName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "GPA %.2f • %.1f cr",
                            term.termGpa,
                            term.termCredits
                        ),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            term.courses.forEachIndexed { idx, course ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = course.courseCode,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (course.category.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = course.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = course.courseTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f cr • %s",
                                course.credits,
                                if (course.countsForGpa) "${String.format(Locale.US, "%.2f", course.gradePoints)} pts" else "Non-GPA"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = course.grade,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    IconButton(onClick = { onEditCourse(course) }) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Edit ${course.courseCode}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteCourse(course.id) }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete ${course.courseCode}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (idx < term.courses.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseEditorDialog(
    initialEntry: TranscriptEntry,
    gpaScale: GpaScale,
    onDismiss: () -> Unit,
    onSave: (TranscriptEntry) -> Unit
) {
    BackHandler(onBack = onDismiss)

    var termName by remember { mutableStateOf(initialEntry.termName) }
    var courseCode by remember { mutableStateOf(initialEntry.courseCode) }
    var courseTitle by remember { mutableStateOf(initialEntry.courseTitle) }
    var creditsText by remember { mutableStateOf(initialEntry.credits.toString()) }
    var grade by remember { mutableStateOf(initialEntry.grade) }
    var gradePointsText by remember { mutableStateOf(initialEntry.gradePoints.toString()) }
    var countsForGpa by remember { mutableStateOf(initialEntry.countsForGpa) }
    var category by remember { mutableStateOf(initialEntry.category.ifBlank { "Major Core" }) }
    var notes by remember { mutableStateOf(initialEntry.notes) }

    val categories = listOf("Major Core", "Elective", "General Ed", "Lab / Seminar", "Transfer")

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
                        text = if (initialEntry.id.isBlank()) "Add Transcript Course" else "Edit Course",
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
                        OutlinedTextField(
                            value = termName,
                            onValueChange = { termName = it.take(60) },
                            label = { Text("Semester / Term * (e.g. Fall 2025)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("course_term_input")
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = courseCode,
                                onValueChange = { courseCode = it.take(24) },
                                label = { Text("Course Code * (e.g. CS 162)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("course_code_input")
                            )
                            OutlinedTextField(
                                value = creditsText,
                                onValueChange = { creditsText = it.take(6) },
                                label = { Text("Credits *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(0.6f).testTag("course_credits_input")
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = courseTitle,
                            onValueChange = { courseTitle = it.take(120) },
                            label = { Text("Course Title *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("course_title_input")
                        )
                    }
                    item {
                        Text("Grade", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GradeCalculator.commonGrades.forEach { g ->
                                FilterChip(
                                    selected = grade == g,
                                    onClick = {
                                        grade = g
                                        val (pts, gpaEligible) = GradeCalculator.defaultPointsForGrade(g, gpaScale)
                                        gradePointsText = pts.toString()
                                        countsForGpa = gpaEligible
                                    },
                                    label = { Text(g, fontFamily = JetBrainsMonoFontFamily) }
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = gradePointsText,
                                onValueChange = { gradePointsText = it.take(5) },
                                label = { Text("Grade Points") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Count in GPA", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = countsForGpa,
                                    onCheckedChange = { countsForGpa = it }
                                )
                            }
                        }
                    }
                    item {
                        Text("Category", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it.take(300) },
                            label = { Text("Honors / Notes (optional)") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(10.dp))
                    val isFormValid = termName.isNotBlank() && courseCode.isNotBlank() && courseTitle.isNotBlank()
                    Button(
                        onClick = {
                            val parsedCredits = creditsText.toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 3.0
                            val parsedPoints = gradePointsText.toDoubleOrNull()?.coerceIn(0.0, 4.3) ?: 0.0
                            onSave(
                                initialEntry.copy(
                                    termName = termName.trim(),
                                    termOrder = GradeCalculator.inferTermOrder(termName),
                                    courseCode = courseCode.trim().uppercase(Locale.US),
                                    courseTitle = courseTitle.trim(),
                                    credits = parsedCredits,
                                    grade = grade.trim(),
                                    gradePoints = parsedPoints,
                                    countsForGpa = countsForGpa,
                                    category = category.trim(),
                                    notes = notes.trim()
                                )
                            )
                        },
                        enabled = isFormValid,
                        modifier = Modifier.testTag("save_course_button")
                    ) {
                        Text("Save Course")
                    }
                }
            }
        }
    }
}
