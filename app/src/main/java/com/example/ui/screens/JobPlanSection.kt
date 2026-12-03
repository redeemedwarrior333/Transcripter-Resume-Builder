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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.JobPlan
import com.example.data.model.JobPlanStatus
import com.example.ui.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun JobPlanSection(
    plansState: UiState<List<JobPlan>>,
    isGenerating: Boolean,
    onGeneratePlan: (String, String, String, String, () -> Unit) -> Unit,
    onSavePlan: (JobPlan, () -> Unit) -> Unit,
    onToggleStep: (JobPlan, String) -> Unit,
    onUpdateStatus: (String, JobPlanStatus) -> Unit,
    onDeletePlan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreatorDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        when (plansState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(plansState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val plans = plansState.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Job Landing Roadmap",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Build a step-by-step action plan—tailored to your transcript and resume—to land interviews and convert offers.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                                Button(
                                    onClick = { showCreatorDialog = true },
                                    modifier = Modifier.testTag("open_job_plan_creator_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Create or Generate Job Plan")
                                }
                            }
                        }
                    }

                    if (plans.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Flag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text("No job plans yet", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Tap Create or Generate Job Plan above to map out target roles, milestones, and interview prep.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(plans, key = { it.id }) { plan ->
                            JobPlanCard(
                                plan = plan,
                                onToggleStep = { step -> onToggleStep(plan, step) },
                                onUpdateStatus = { status -> onUpdateStatus(plan.id, status) },
                                onAddCustomStep = { newStep ->
                                    val updated = plan.copy(
                                        actionSteps = (plan.actionSteps + newStep).take(20)
                                    )
                                    onSavePlan(updated) {}
                                },
                                onDelete = { onDeletePlan(plan.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatorDialog) {
        JobPlanCreatorDialog(
            isGenerating = isGenerating,
            onDismiss = { showCreatorDialog = false },
            onGenerateAiPlan = { role, company, industry, timeline ->
                onGeneratePlan(role, company, industry, timeline) {
                    showCreatorDialog = false
                }
            },
            onSaveManualPlan = { plan ->
                onSavePlan(plan) { showCreatorDialog = false }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JobPlanCard(
    plan: JobPlan,
    onToggleStep: (String) -> Unit,
    onUpdateStatus: (JobPlanStatus) -> Unit,
    onAddCustomStep: (String) -> Unit,
    onDelete: () -> Unit
) {
    val currentStatus = JobPlanStatus.fromRaw(plan.status)
    var customStep by remember { mutableStateOf("") }
    val totalSteps = plan.actionSteps.size
    val doneCount = plan.completedSteps.count { it in plan.actionSteps }
    val progress = if (totalSteps > 0) doneCount.toFloat() / totalSteps else 0f

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.targetRole,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val meta = listOf(plan.targetCompany, plan.industry, plan.targetTimeline)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete job plan",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                JobPlanStatus.entries.forEach { st ->
                    FilterChip(
                        selected = currentStatus == st,
                        onClick = { onUpdateStatus(st) },
                        label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            if (totalSteps > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Checklist Progress", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "$doneCount / $totalSteps",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                }
            }

            if (plan.strategyNotes.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = plan.strategyNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            plan.actionSteps.forEach { step ->
                val isDone = step in plan.completedSteps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isDone,
                        onCheckedChange = { onToggleStep(step) }
                    )
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (isDone) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            if (plan.actionSteps.size < 20) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customStep,
                        onValueChange = { customStep = it.take(250) },
                        label = { Text("Add milestone step") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = customStep.trim()
                            if (clean.isNotEmpty() && clean !in plan.actionSteps) {
                                customStep = ""
                                onAddCustomStep(clean)
                            }
                        },
                        enabled = customStep.isNotBlank()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add milestone")
                    }
                }
            }
        }
    }
}

@Composable
private fun JobPlanCreatorDialog(
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onGenerateAiPlan: (String, String, String, String) -> Unit,
    onSaveManualPlan: (JobPlan) -> Unit
) {
    BackHandler(enabled = !isGenerating, onBack = onDismiss)

    var targetRole by remember { mutableStateOf("") }
    var targetCompany by remember { mutableStateOf("") }
    var industry by remember { mutableStateOf("") }
    var timeline by remember { mutableStateOf("Next 6 Weeks") }
    var strategyNotes by remember { mutableStateOf("") }
    var newStep by remember { mutableStateOf("") }
    val manualSteps = remember {
        mutableStateListOf(
            "Tailor resume summary & top 3 bullets to role keywords",
            "Complete 2 mock interviews using Career Coach",
            "Reach out to 2 alumni or team engineers for insights"
        )
    }

    Dialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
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
                    Text("New Job Action Plan", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    IconButton(onClick = { if (!isGenerating) onDismiss() }) {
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
                            value = targetRole,
                            onValueChange = { targetRole = it.take(120) },
                            label = { Text("Target Role * (e.g. Product Analyst)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("job_plan_role_input")
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = targetCompany,
                                onValueChange = { targetCompany = it.take(120) },
                                label = { Text("Target Company") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = industry,
                                onValueChange = { industry = it.take(80) },
                                label = { Text("Industry") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = timeline,
                            onValueChange = { timeline = it.take(60) },
                            label = { Text("Target Timeline") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Button(
                            onClick = { onGenerateAiPlan(targetRole, targetCompany, industry, timeline) },
                            enabled = !isGenerating && targetRole.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_job_plan_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Crafting tailored roadmap...")
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Generate Tailored Plan with AI")
                            }
                        }
                    }
                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Or customize manually:", style = MaterialTheme.typography.titleSmall)
                    }
                    item {
                        OutlinedTextField(
                            value = strategyNotes,
                            onValueChange = { strategyNotes = it.take(1500) },
                            label = { Text("Strategy & Positioning Notes") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newStep,
                                onValueChange = { newStep = it.take(250) },
                                label = { Text("Add checklist step") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val clean = newStep.trim()
                                    if (clean.isNotEmpty() && manualSteps.size < 20) {
                                        manualSteps.add(clean)
                                        newStep = ""
                                    }
                                },
                                enabled = newStep.isNotBlank() && manualSteps.size < 20
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add step")
                            }
                        }
                    }
                    items(manualSteps.indices.toList()) { idx ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("•  ${manualSteps[idx]}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = { manualSteps.removeAt(idx) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove step", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss, enabled = !isGenerating) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            onSaveManualPlan(
                                JobPlan(
                                    targetRole = targetRole.trim(),
                                    targetCompany = targetCompany.trim(),
                                    industry = industry.trim(),
                                    targetTimeline = timeline.trim(),
                                    status = JobPlanStatus.PREPARING.name,
                                    strategyNotes = strategyNotes.trim(),
                                    actionSteps = manualSteps.toList(),
                                    completedSteps = emptyList()
                                )
                            )
                        },
                        enabled = !isGenerating && targetRole.isNotBlank()
                    ) {
                        Text("Save Manual Plan")
                    }
                }
            }
        }
    }
}
