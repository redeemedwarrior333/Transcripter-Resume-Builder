package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.CareerCoachAiService
import com.example.data.firebase.configureAppCheck
import com.example.data.model.GpaScale
import com.example.data.model.UserProfile
import com.example.data.repository.FolioRepository
import com.example.ui.FolioViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.screens.AppDestination
import com.example.ui.screens.CareerCoachScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PreviewExportScreen
import com.example.ui.screens.ResumeScreen
import com.example.ui.screens.TranscriptScreen
import com.example.ui.theme.FolioPressTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required first step for Firebase AI Logic App Check attestation
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            FolioPressTheme {
                FolioAppRoot()
            }
        }
    }
}

@Composable
fun FolioAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            FolioAuthenticatedShell(
                currentUserId = user.uid,
                displayName = user.displayName ?: "",
                email = user.email ?: ""
            )
        }
    }
}

private data class NavTabItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolioAuthenticatedShell(
    currentUserId: String,
    displayName: String,
    email: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FolioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FolioViewModel(
                    repository = FolioRepository(db),
                    aiService = CareerCoachAiService(),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialEmail = email
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val transcriptEntriesState by viewModel.transcriptEntriesState.collectAsStateWithLifecycle()
    val transcriptSummary by viewModel.transcriptSummaryState.collectAsStateWithLifecycle()
    val resumeEntriesState by viewModel.resumeEntriesState.collectAsStateWithLifecycle()
    val jobPlansState by viewModel.jobPlansState.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val interviewMessages by viewModel.interviewMessages.collectAsStateWithLifecycle()
    val isInterviewStreaming by viewModel.isInterviewStreaming.collectAsStateWithLifecycle()
    val interviewError by viewModel.interviewError.collectAsStateWithLifecycle()
    val scorecardState by viewModel.interviewScorecardState.collectAsStateWithLifecycle()
    val attireAdviceState by viewModel.attireAdviceState.collectAsStateWithLifecycle()
    val isGeneratingJobPlan by viewModel.isGeneratingJobPlan.collectAsStateWithLifecycle()

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.OVERVIEW) }
    var careerSubTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    BackHandler(enabled = currentDestination != AppDestination.OVERVIEW) {
        currentDestination = AppDestination.OVERVIEW
    }

    val navItems = remember {
        listOf(
            NavTabItem(AppDestination.OVERVIEW, R.string.nav_overview, Icons.Filled.Home, Icons.Outlined.Home),
            NavTabItem(AppDestination.TRANSCRIPT, R.string.nav_transcript, Icons.Filled.School, Icons.Outlined.School),
            NavTabItem(AppDestination.RESUME, R.string.nav_resume, Icons.Filled.Description, Icons.Outlined.Description),
            NavTabItem(AppDestination.CAREER, R.string.nav_career, Icons.Filled.Psychology, Icons.Outlined.Psychology),
            NavTabItem(AppDestination.EXPORT, R.string.nav_preview, Icons.Filled.PictureAsPdf, Icons.Outlined.PictureAsPdf)
        )
    }

    val activeProfile = (profileState as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)
    val gpaScale = GpaScale.fromRaw(activeProfile.gpaScale)
    val defaultRole = activeProfile.headline.ifBlank { activeProfile.degreeProgram }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentDestination) {
                                AppDestination.OVERVIEW -> stringResource(R.string.app_name)
                                AppDestination.TRANSCRIPT -> "Academic Transcript"
                                AppDestination.RESUME -> "Resume Builder"
                                AppDestination.CAREER -> "Career & Interview Studio"
                                AppDestination.EXPORT -> "Folio Preview & PDF"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        navItems.forEach { item ->
                            val selected = currentDestination == item.destination
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = item.destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.destination.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        navItems.forEach { item ->
                            val selected = currentDestination == item.destination
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = item.destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${item.destination.name.lowercase()}")
                            )
                        }
                    }
                }

                when (currentDestination) {
                    AppDestination.OVERVIEW -> OverviewScreen(
                        profileState = profileState,
                        transcriptSummary = transcriptSummary,
                        resumeState = resumeEntriesState,
                        jobPlansState = jobPlansState,
                        onSaveProfile = { updated, onDone -> viewModel.saveProfile(updated, onDone) },
                        onNavigate = { dest, subTab ->
                            if (subTab != null) careerSubTab = subTab
                            currentDestination = dest
                        },
                        onSignOut = {
                            signOutWithCleanup(credentialManager, scope)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AppDestination.TRANSCRIPT -> TranscriptScreen(
                        entriesState = transcriptEntriesState,
                        summary = transcriptSummary,
                        gpaScale = gpaScale,
                        onSaveCourse = { entry, onDone -> viewModel.saveTranscriptEntry(entry, onDone) },
                        onDeleteCourse = { id -> viewModel.deleteTranscriptEntry(id) },
                        modifier = Modifier.weight(1f)
                    )
                    AppDestination.RESUME -> ResumeScreen(
                        entriesState = resumeEntriesState,
                        onSaveEntry = { entry, onDone -> viewModel.saveResumeEntry(entry, onDone) },
                        onToggleIncluded = { id, included -> viewModel.toggleResumeEntryInclusion(id, included) },
                        onDeleteEntry = { id -> viewModel.deleteResumeEntry(id) },
                        modifier = Modifier.weight(1f)
                    )
                    AppDestination.CAREER -> CareerCoachScreen(
                        selectedSubTab = careerSubTab,
                        onSelectSubTab = { careerSubTab = it },
                        defaultRole = defaultRole,
                        interviewMessages = interviewMessages,
                        isInterviewStreaming = isInterviewStreaming,
                        interviewError = interviewError,
                        scorecardState = scorecardState,
                        attireAdviceState = attireAdviceState,
                        jobPlansState = jobPlansState,
                        isGeneratingJobPlan = isGeneratingJobPlan,
                        onStartInterview = { role, culture, type ->
                            viewModel.startMockInterview(role, culture, type)
                        },
                        onSendInterviewAnswer = { answer -> viewModel.sendInterviewResponse(answer) },
                        onScoreInterview = { viewModel.evaluateCurrentInterview() },
                        onResetInterview = { viewModel.resetMockInterview() },
                        onGenerateDressAdvice = { role, culture, format ->
                            viewModel.generateDressAdvice(role, culture, format)
                        },
                        onGenerateJobPlan = { role, company, industry, timeline, onDone ->
                            viewModel.generateAndSaveJobPlan(role, company, industry, timeline, onDone)
                        },
                        onSaveJobPlan = { plan, onDone -> viewModel.saveJobPlan(plan, onDone) },
                        onToggleJobPlanStep = { plan, step -> viewModel.toggleJobPlanStep(plan, step) },
                        onUpdateJobPlanStatus = { id, status -> viewModel.updateJobPlanStatus(id, status) },
                        onDeleteJobPlan = { id -> viewModel.deleteJobPlan(id) },
                        modifier = Modifier.weight(1f)
                    )
                    AppDestination.EXPORT -> PreviewExportScreen(
                        profileState = profileState,
                        transcriptSummary = transcriptSummary,
                        resumeState = resumeEntriesState,
                        onUpdateTemplate = { updated -> viewModel.saveProfile(updated) },
                        onFeedback = { msg -> viewModel.showFeedback(msg) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
