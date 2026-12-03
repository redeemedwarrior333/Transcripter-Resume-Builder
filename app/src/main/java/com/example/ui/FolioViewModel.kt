package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AttireAdvice
import com.example.data.ai.CareerCoachAiService
import com.example.data.ai.InterviewScorecard
import com.example.data.model.GradeCalculator
import com.example.data.model.JobPlan
import com.example.data.model.JobPlanStatus
import com.example.data.model.ResumeEntry
import com.example.data.model.TranscriptEntry
import com.example.data.model.TranscriptSummary
import com.example.data.model.UserProfile
import com.example.data.repository.FolioRepository
import com.google.firebase.ai.Chat
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class InterviewMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String
)

class FolioViewModel(
    private val repository: FolioRepository,
    private val aiService: CareerCoachAiService,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String
) : ViewModel() {

    private companion object {
        const val TAG = "FolioVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName, initialEmail)
        }
    }

    private fun unwrapFirestoreError(error: Throwable, fallbackMsg: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallbackMsg, rootError)
        return UiState.Error(rootError.message ?: fallbackMsg)
    }

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            UiState.Success(
                profile ?: UserProfile(
                    userId = currentUserId,
                    fullName = initialDisplayName.ifBlank { "Scholar" },
                    email = initialEmail
                )
            )
        }
        .catch { error -> emit(unwrapFirestoreError(error, "Failed to load profile")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val transcriptEntriesState: StateFlow<UiState<List<TranscriptEntry>>> =
        repository.observeTranscriptEntries(currentUserId)
            .map<List<TranscriptEntry>, UiState<List<TranscriptEntry>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load transcript")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val transcriptSummaryState: StateFlow<TranscriptSummary> =
        transcriptEntriesState
            .map { state ->
                val entries = (state as? UiState.Success)?.data ?: emptyList()
                GradeCalculator.summarize(entries)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = GradeCalculator.summarize(emptyList())
            )

    val resumeEntriesState: StateFlow<UiState<List<ResumeEntry>>> =
        repository.observeResumeEntries(currentUserId)
            .map<List<ResumeEntry>, UiState<List<ResumeEntry>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load resume entries")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val jobPlansState: StateFlow<UiState<List<JobPlan>>> =
        repository.observeJobPlans(currentUserId)
            .map<List<JobPlan>, UiState<List<JobPlan>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load job plans")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun clearFeedbackMessage() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    // --- Profile CRUD ---
    fun saveProfile(profile: UserProfile, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.saveUserProfile(profile.copy(userId = currentUserId))
            result.onSuccess {
                _feedbackMessage.value = "Profile saved"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to save profile"
            }
        }
    }

    // --- Transcript CRUD ---
    fun saveTranscriptEntry(entry: TranscriptEntry, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.saveTranscriptEntry(entry.copy(userId = currentUserId))
            result.onSuccess {
                _feedbackMessage.value = if (entry.id.isBlank()) "Course added" else "Course updated"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to save course"
            }
        }
    }

    fun deleteTranscriptEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteTranscriptEntry(entryId)
                .onSuccess { _feedbackMessage.value = "Course removed" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to delete course" }
        }
    }

    // --- Resume CRUD ---
    fun saveResumeEntry(entry: ResumeEntry, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.saveResumeEntry(entry.copy(userId = currentUserId))
            result.onSuccess {
                _feedbackMessage.value = if (entry.id.isBlank()) "Resume item added" else "Resume item updated"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to save resume item"
            }
        }
    }

    fun toggleResumeEntryInclusion(entryId: String, included: Boolean) {
        viewModelScope.launch {
            repository.toggleResumeEntryInclusion(entryId, included)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update visibility" }
        }
    }

    fun deleteResumeEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteResumeEntry(entryId)
                .onSuccess { _feedbackMessage.value = "Resume item deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to delete item" }
        }
    }

    // --- Job Plan CRUD & AI Generation ---
    private val _isGeneratingJobPlan = MutableStateFlow(false)
    val isGeneratingJobPlan: StateFlow<Boolean> = _isGeneratingJobPlan.asStateFlow()

    fun saveJobPlan(plan: JobPlan, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveJobPlan(plan.copy(userId = currentUserId))
                .onSuccess {
                    _feedbackMessage.value = if (plan.id.isBlank()) "Job plan created" else "Job plan updated"
                    onSuccess()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save job plan" }
        }
    }

    fun generateAndSaveJobPlan(
        targetRole: String,
        targetCompany: String,
        industry: String,
        timeline: String,
        onComplete: () -> Unit = {}
    ) {
        if (targetRole.isBlank()) {
            _feedbackMessage.value = "Please enter a target role first"
            return
        }
        viewModelScope.launch {
            _isGeneratingJobPlan.value = true
            try {
                val context = buildCurrentCandidateContext()
                val generated = aiService.generateJobPlan(
                    targetRole = targetRole.trim(),
                    targetCompany = targetCompany.trim(),
                    industry = industry.trim(),
                    timeline = timeline.trim(),
                    candidateContext = context
                )
                generated.onSuccess { aiPlan ->
                    val newPlan = JobPlan(
                        userId = currentUserId,
                        targetRole = targetRole.trim(),
                        targetCompany = targetCompany.trim(),
                        industry = industry.trim(),
                        targetTimeline = timeline.trim(),
                        status = JobPlanStatus.PREPARING.name,
                        strategyNotes = aiPlan.strategyNotes,
                        actionSteps = aiPlan.actionSteps,
                        completedSteps = emptyList()
                    )
                    repository.saveJobPlan(newPlan)
                        .onSuccess {
                            _feedbackMessage.value = "Tailored job plan generated"
                            onComplete()
                        }
                        .onFailure { err ->
                            _feedbackMessage.value = err.localizedMessage ?: "Failed to save generated plan"
                        }
                }.onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to generate job plan"
                }
            } finally {
                _isGeneratingJobPlan.value = false
            }
        }
    }

    fun toggleJobPlanStep(plan: JobPlan, step: String) {
        viewModelScope.launch {
            repository.toggleJobPlanStep(plan, step)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update step" }
        }
    }

    fun updateJobPlanStatus(planId: String, status: JobPlanStatus) {
        viewModelScope.launch {
            repository.updateJobPlanStatus(planId, status)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update status" }
        }
    }

    fun deleteJobPlan(planId: String) {
        viewModelScope.launch {
            repository.deleteJobPlan(planId)
                .onSuccess { _feedbackMessage.value = "Job plan removed" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to delete job plan" }
        }
    }

    // --- Mock Interview Session ---
    private var activeInterviewChat: Chat? = null
    private var activeStreamJob: Job? = null
    private var activeRole: String = ""
    private var activeInterviewType: String = ""

    private val _interviewMessages = MutableStateFlow<List<InterviewMessage>>(emptyList())
    val interviewMessages: StateFlow<List<InterviewMessage>> = _interviewMessages.asStateFlow()

    private val _isInterviewStreaming = MutableStateFlow(false)
    val isInterviewStreaming: StateFlow<Boolean> = _isInterviewStreaming.asStateFlow()

    private val _interviewError = MutableStateFlow<String?>(null)
    val interviewError: StateFlow<String?> = _interviewError.asStateFlow()

    private val _interviewScorecardState = MutableStateFlow<UiState<InterviewScorecard>?>(null)
    val interviewScorecardState: StateFlow<UiState<InterviewScorecard>?> =
        _interviewScorecardState.asStateFlow()

    val isInterviewActive: StateFlow<Boolean> = _interviewMessages
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    fun startMockInterview(targetRole: String, companyCulture: String, interviewType: String) {
        val role = targetRole.trim().ifBlank { "Software Engineer" }
        activeStreamJob?.cancel()
        activeRole = role
        activeInterviewType = interviewType
        _interviewError.value = null
        _interviewScorecardState.value = null
        _interviewMessages.value = emptyList()

        val context = buildCurrentCandidateContext()
        val chat = aiService.createInterviewChat(role, companyCulture, interviewType, context)
        activeInterviewChat = chat

        streamChatTurn(
            chat = chat,
            prompt = "Start the mock interview now. Greet the candidate briefly by role and ask your first tailored interview question."
        )
    }

    fun sendInterviewResponse(userAnswer: String) {
        val trimmed = userAnswer.trim()
        val chat = activeInterviewChat ?: return
        if (trimmed.isEmpty() || _isInterviewStreaming.value) return

        _interviewError.value = null
        val userMsg = InterviewMessage(
            id = "u_${System.currentTimeMillis()}",
            isFromUser = true,
            text = trimmed
        )
        _interviewMessages.value = _interviewMessages.value + userMsg
        streamChatTurn(chat = chat, prompt = trimmed)
    }

    private fun streamChatTurn(chat: Chat, prompt: String) {
        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            _isInterviewStreaming.value = true
            val aiMsgId = "a_${System.currentTimeMillis()}"
            try {
                aiService.streamInterviewReply(chat, prompt).collect { partial ->
                    val current = _interviewMessages.value.toMutableList()
                    val existingIdx = current.indexOfFirst { it.id == aiMsgId }
                    val updatedMsg = InterviewMessage(id = aiMsgId, isFromUser = false, text = partial)
                    if (existingIdx >= 0) {
                        current[existingIdx] = updatedMsg
                    } else {
                        current.add(updatedMsg)
                    }
                    _interviewMessages.value = current
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Interview stream error", e)
                _interviewError.value = e.localizedMessage ?: "Interview coach encountered an error."
            } finally {
                _isInterviewStreaming.value = false
            }
        }
    }

    fun evaluateCurrentInterview() {
        val messages = _interviewMessages.value
        if (messages.isEmpty()) return
        viewModelScope.launch {
            _interviewScorecardState.value = UiState.Loading
            val transcript = messages.joinToString("\n") { msg ->
                val speaker = if (msg.isFromUser) "Candidate" else "Interviewer"
                "$speaker: ${msg.text}"
            }
            val result = aiService.evaluateInterview(
                targetRole = activeRole.ifBlank { "Target Role" },
                interviewType = activeInterviewType.ifBlank { "Behavioral" },
                transcriptLog = transcript
            )
            _interviewScorecardState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Could not generate scorecard.") }
            )
        }
    }

    fun resetMockInterview() {
        activeStreamJob?.cancel()
        activeInterviewChat = null
        _interviewMessages.value = emptyList()
        _interviewError.value = null
        _interviewScorecardState.value = null
        _isInterviewStreaming.value = false
    }

    // --- Dress & Attire Advisor ---
    private val _attireAdviceState = MutableStateFlow<UiState<AttireAdvice>?>(null)
    val attireAdviceState: StateFlow<UiState<AttireAdvice>?> = _attireAdviceState.asStateFlow()

    fun generateDressAdvice(targetRole: String, companyCulture: String, interviewFormat: String) {
        val role = targetRole.trim().ifBlank { "Early-Career Professional" }
        viewModelScope.launch {
            _attireAdviceState.value = UiState.Loading
            val result = aiService.generateDressAdvice(role, companyCulture, interviewFormat)
            _attireAdviceState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load attire guidance.") }
            )
        }
    }

    private fun buildCurrentCandidateContext(): String {
        val profile = (profileState.value as? UiState.Success)?.data
        val courses = (transcriptEntriesState.value as? UiState.Success)?.data ?: emptyList()
        val summary = transcriptSummaryState.value
        val resume = (resumeEntriesState.value as? UiState.Success)?.data ?: emptyList()
        return aiService.buildCandidateContext(profile, courses, summary, resume)
    }
}
