package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ai.AttireAdvice
import com.example.data.ai.InterviewScorecard
import com.example.data.model.JobPlan
import com.example.data.model.JobPlanStatus
import com.example.ui.InterviewMessage
import com.example.ui.UiState

@Composable
fun CareerCoachScreen(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    defaultRole: String,
    interviewMessages: List<InterviewMessage>,
    isInterviewStreaming: Boolean,
    interviewError: String?,
    scorecardState: UiState<InterviewScorecard>?,
    attireAdviceState: UiState<AttireAdvice>?,
    jobPlansState: UiState<List<JobPlan>>,
    isGeneratingJobPlan: Boolean,
    onStartInterview: (String, String, String) -> Unit,
    onSendInterviewAnswer: (String) -> Unit,
    onScoreInterview: () -> Unit,
    onResetInterview: () -> Unit,
    onGenerateDressAdvice: (String, String, String) -> Unit,
    onGenerateJobPlan: (String, String, String, String, () -> Unit) -> Unit,
    onSaveJobPlan: (JobPlan, () -> Unit) -> Unit,
    onToggleJobPlanStep: (JobPlan, String) -> Unit,
    onUpdateJobPlanStatus: (String, JobPlanStatus) -> Unit,
    onDeleteJobPlan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Mock Interview", "Dress & Attire", "Job Plan")

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedSubTab == index,
                        onClick = { onSelectSubTab(index) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        modifier = Modifier.testTag("career_tab_$index")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }

            when (selectedSubTab) {
                0 -> MockInterviewSection(
                    messages = interviewMessages,
                    isStreaming = isInterviewStreaming,
                    errorText = interviewError,
                    scorecardState = scorecardState,
                    defaultRole = defaultRole,
                    onStartInterview = onStartInterview,
                    onSendAnswer = onSendInterviewAnswer,
                    onScoreInterview = onScoreInterview,
                    onResetInterview = onResetInterview,
                    modifier = Modifier.weight(1f)
                )
                1 -> DressAttireSection(
                    attireAdviceState = attireAdviceState,
                    defaultRole = defaultRole,
                    onGenerateAdvice = onGenerateDressAdvice,
                    modifier = Modifier.weight(1f)
                )
                else -> JobPlanSection(
                    plansState = jobPlansState,
                    isGenerating = isGeneratingJobPlan,
                    onGeneratePlan = onGenerateJobPlan,
                    onSavePlan = onSaveJobPlan,
                    onToggleStep = onToggleJobPlanStep,
                    onUpdateStatus = onUpdateJobPlanStatus,
                    onDeletePlan = onDeleteJobPlan,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
