package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GpaScale
import com.example.data.model.JobPlan
import com.example.data.model.ResumeEntry
import com.example.data.model.ResumeTemplate
import com.example.data.model.TranscriptSummary
import com.example.data.model.UserProfile
import com.example.ui.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

enum class AppDestination {
    OVERVIEW, TRANSCRIPT, RESUME, CAREER, EXPORT
}

@Composable
fun OverviewScreen(
    profileState: UiState<UserProfile>,
    transcriptSummary: TranscriptSummary,
    resumeState: UiState<List<ResumeEntry>>,
    jobPlansState: UiState<List<JobPlan>>,
    onSaveProfile: (UserProfile, () -> Unit) -> Unit,
    onNavigate: (AppDestination, Int?) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showProfileEditor by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val resumeEntries = (resumeState as? UiState.Success)?.data ?: emptyList()
    val jobPlans = (jobPlansState as? UiState.Success)?.data ?: emptyList()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (profileState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = profileState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is UiState.Success -> {
                val userProfile = profileState.data
                LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        HeroProfileCard(
                            profile = userProfile,
                            onEditClick = { showProfileEditor = true },
                            onSignOut = onSignOut
                        )
                    }

                    item {
                        MetricsStrip(
                            summary = transcriptSummary,
                            gpaScale = userProfile.gpaScale,
                            activeResumeCount = resumeEntries.count { it.includedInResume },
                            activeJobPlanCount = jobPlans.size
                        )
                    }

                    item {
                        Text(
                            text = "Studio Workspaces",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudioTile(
                                    icon = Icons.Default.School,
                                    title = "Transcript Ledger",
                                    subtitle = "${transcriptSummary.totalCourses} courses logged",
                                    accent = MaterialTheme.colorScheme.primary,
                                    onClick = { onNavigate(AppDestination.TRANSCRIPT, null) },
                                    modifier = Modifier.weight(1f).testTag("overview_card_transcript")
                                )
                                StudioTile(
                                    icon = Icons.Default.Description,
                                    title = "Resume Builder",
                                    subtitle = "${resumeEntries.size} entries saved",
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    onClick = { onNavigate(AppDestination.RESUME, null) },
                                    modifier = Modifier.weight(1f).testTag("overview_card_resume")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudioTile(
                                    icon = Icons.Default.RecordVoiceOver,
                                    title = "Mock Interview",
                                    subtitle = "Live coaching & score",
                                    accent = MaterialTheme.colorScheme.secondary,
                                    onClick = { onNavigate(AppDestination.CAREER, 0) },
                                    modifier = Modifier.weight(1f).testTag("overview_card_interview")
                                )
                                StudioTile(
                                    icon = Icons.Default.Checkroom,
                                    title = "Dress & Attire",
                                    subtitle = "Role-specific pointers",
                                    accent = MaterialTheme.colorScheme.primary,
                                    onClick = { onNavigate(AppDestination.CAREER, 1) },
                                    modifier = Modifier.weight(1f).testTag("overview_card_attire")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudioTile(
                                    icon = Icons.Default.Flag,
                                    title = "Job Action Plan",
                                    subtitle = "${jobPlans.size} active roadmaps",
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    onClick = { onNavigate(AppDestination.CAREER, 2) },
                                    modifier = Modifier.weight(1f).testTag("overview_card_job_plan")
                                )
                                StudioTile(
                                    icon = Icons.Default.PictureAsPdf,
                                    title = "Preview & PDF",
                                    subtitle = "Export & share folio",
                                    accent = MaterialTheme.colorScheme.secondary,
                                    onClick = { onNavigate(AppDestination.EXPORT, null) },
                                    modifier = Modifier.weight(1f).testTag("overview_card_export")
                                )
                            }
                        }
                    }

                    if (userProfile.skills.isNotEmpty() || userProfile.summary.isNotBlank()) {
                        item {
                            CandidateSnapshotCard(
                                profile = userProfile,
                                onEditClick = { showProfileEditor = true }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showProfileEditor && profile != null) {
        ProfileEditorDialog(
            initialProfile = profile,
            onDismiss = { showProfileEditor = false },
            onSave = { updated ->
                onSaveProfile(updated) { showProfileEditor = false }
            }
        )
    }
}

@Composable
private fun HeroProfileCard(
    profile: UserProfile,
    onEditClick: () -> Unit,
    onSignOut: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.86f)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FOLIO IDENTITY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = profile.fullName.ifBlank { "Set Your Name" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        if (profile.headline.isNotBlank()) {
                            Text(
                                text = profile.headline,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = onEditClick,
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit profile",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                val academicLine = listOf(profile.institution, profile.degreeProgram, profile.graduationYear)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (academicLine.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = academicLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    TextButton(
                        onClick = onEditClick,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "+ Complete institution, contact & skills header",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricsStrip(
    summary: TranscriptSummary,
    gpaScale: String,
    activeResumeCount: Int,
    activeJobPlanCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MetricChipCard(
            label = "GPA ($gpaScale)",
            value = String.format(Locale.US, "%.2f", summary.cumulativeGpa),
            modifier = Modifier.weight(1f)
        )
        MetricChipCard(
            label = "CREDITS",
            value = String.format(Locale.US, "%.1f", summary.totalCredits),
            modifier = Modifier.weight(1f)
        )
        MetricChipCard(
            label = "RESUME",
            value = "$activeResumeCount",
            modifier = Modifier.weight(1f)
        )
        MetricChipCard(
            label = "PLANS",
            value = "$activeJobPlanCount",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricChipCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StudioTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CandidateSnapshotCard(
    profile: UserProfile,
    onEditClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Executive Summary & Skills",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onEditClick) {
                    Text("Edit")
                }
            }
            if (profile.summary.isNotBlank()) {
                Text(
                    text = profile.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (profile.skills.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profile.skills.forEach { skill ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = skill,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileEditorDialog(
    initialProfile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit
) {
    BackHandler(onBack = onDismiss)

    var fullName by remember { mutableStateOf(initialProfile.fullName) }
    var headline by remember { mutableStateOf(initialProfile.headline) }
    var email by remember { mutableStateOf(initialProfile.email) }
    var phone by remember { mutableStateOf(initialProfile.phone) }
    var location by remember { mutableStateOf(initialProfile.location) }
    var website by remember { mutableStateOf(initialProfile.website) }
    var institution by remember { mutableStateOf(initialProfile.institution) }
    var degreeProgram by remember { mutableStateOf(initialProfile.degreeProgram) }
    var graduationYear by remember { mutableStateOf(initialProfile.graduationYear) }
    var studentId by remember { mutableStateOf(initialProfile.studentId) }
    var summary by remember { mutableStateOf(initialProfile.summary) }
    var gpaScale by remember { mutableStateOf(initialProfile.gpaScale) }
    var resumeTemplate by remember { mutableStateOf(initialProfile.resumeTemplate) }
    var newSkill by remember { mutableStateOf("") }
    val skills = remember { mutableStateListOf<String>().apply { addAll(initialProfile.skills) } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .widthIn(max = 600.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Edit Identity & Preferences",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close editor")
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
                            value = fullName,
                            onValueChange = { fullName = it.take(100) },
                            label = { Text("Full Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = headline,
                            onValueChange = { headline = it.take(140) },
                            label = { Text("Headline (e.g. Computer Science Senior • Backend)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it.take(120) },
                                label = { Text("Email") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it.take(40) },
                                label = { Text("Phone") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = location,
                                onValueChange = { location = it.take(100) },
                                label = { Text("City / Region") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = website,
                                onValueChange = { website = it.take(200) },
                                label = { Text("Portfolio / LinkedIn") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = institution,
                            onValueChange = { institution = it.take(120) },
                            label = { Text("University / School") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = degreeProgram,
                                onValueChange = { degreeProgram = it.take(120) },
                                label = { Text("Degree & Major") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = graduationYear,
                                onValueChange = { graduationYear = it.take(20) },
                                label = { Text("Grad Year") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = studentId,
                            onValueChange = { studentId = it.take(40) },
                            label = { Text("Student ID (optional for transcript header)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = summary,
                            onValueChange = { summary = it.take(1200) },
                            label = { Text("Resume Professional Summary") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Text("Skills (${skills.size}/30)", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newSkill,
                                onValueChange = { newSkill = it.take(50) },
                                label = { Text("Add skill") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val clean = newSkill.trim()
                                    if (clean.isNotEmpty() && skills.size < 30 && clean !in skills) {
                                        skills.add(clean)
                                        newSkill = ""
                                    }
                                },
                                enabled = newSkill.isNotBlank() && skills.size < 30
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add skill")
                            }
                        }
                        if (skills.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                skills.forEach { skill ->
                                    InputChip(
                                        selected = true,
                                        onClick = { skills.remove(skill) },
                                        label = { Text(skill) },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove $skill",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Text("Transcript GPA Scale", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GpaScale.entries.forEach { scale ->
                                FilterChip(
                                    selected = gpaScale == scale.label,
                                    onClick = { gpaScale = scale.label },
                                    label = { Text("${scale.label} Scale") }
                                )
                            }
                        }
                    }
                    item {
                        Text("Resume PDF Template", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ResumeTemplate.entries.forEach { template ->
                                FilterChip(
                                    selected = resumeTemplate == template.name,
                                    onClick = { resumeTemplate = template.name },
                                    label = { Text(template.label) }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            onSave(
                                initialProfile.copy(
                                    fullName = fullName.trim(),
                                    headline = headline.trim(),
                                    email = email.trim(),
                                    phone = phone.trim(),
                                    location = location.trim(),
                                    website = website.trim(),
                                    institution = institution.trim(),
                                    degreeProgram = degreeProgram.trim(),
                                    graduationYear = graduationYear.trim(),
                                    studentId = studentId.trim(),
                                    summary = summary.trim(),
                                    skills = skills.toList(),
                                    gpaScale = gpaScale,
                                    resumeTemplate = resumeTemplate
                                )
                            )
                        },
                        enabled = fullName.trim().isNotEmpty(),
                        modifier = Modifier.testTag("save_profile_button")
                    ) {
                        Text("Save Profile")
                    }
                }
            }
        }
    }
}
