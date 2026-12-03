package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.JobPlan
import com.example.data.model.JobPlanStatus
import com.example.data.model.ResumeEntry
import com.example.data.model.ResumeSectionType
import com.example.data.model.ResumeTemplate
import com.example.data.model.TranscriptEntry
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FolioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeTranscriptEntries(userId: String): Flow<List<TranscriptEntry>> = flow {
        val path = "users/$userId/transcriptEntries"
        emitAll(
            db.collection("users").document(userId).collection("transcriptEntries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TranscriptEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<TranscriptEntry> { it.termOrder }.thenBy { it.courseCode })
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeResumeEntries(userId: String): Flow<List<ResumeEntry>> = flow {
        val path = "users/$userId/resumeEntries"
        emitAll(
            db.collection("users").document(userId).collection("resumeEntries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ResumeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sortOrder }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeJobPlans(userId: String): Flow<List<JobPlan>> = flow {
        val path = "users/$userId/jobPlans"
        emitAll(
            db.collection("users").document(userId).collection("jobPlans")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JobPlan::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String, email: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { "Scholar" }.take(100)
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "headline" to "",
                    "email" to email.trim().take(120),
                    "phone" to "",
                    "location" to "",
                    "website" to "",
                    "institution" to "",
                    "degreeProgram" to "",
                    "graduationYear" to "",
                    "studentId" to "",
                    "summary" to "",
                    "skills" to emptyList<String>(),
                    "gpaScale" to "4.0",
                    "resumeTemplate" to ResumeTemplate.CLASSIC.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val fullName = profile.fullName.trim().take(100)
            require(fullName.isNotEmpty()) { "Full name is required." }
            val cleanSkills = profile.skills.map { it.trim().take(50) }.filter { it.isNotEmpty() }.take(30)
            val validScale = if (profile.gpaScale in listOf("4.0", "4.3")) profile.gpaScale else "4.0"
            val validTemplate = ResumeTemplate.fromRaw(profile.resumeTemplate).name

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val exists = docRef.get().await().exists()

            if (exists) {
                docRef.update(
                    mapOf(
                        "fullName" to fullName,
                        "headline" to profile.headline.trim().take(140),
                        "email" to profile.email.trim().take(120),
                        "phone" to profile.phone.trim().take(40),
                        "location" to profile.location.trim().take(100),
                        "website" to profile.website.trim().take(200),
                        "institution" to profile.institution.trim().take(120),
                        "degreeProgram" to profile.degreeProgram.trim().take(120),
                        "graduationYear" to profile.graduationYear.trim().take(20),
                        "studentId" to profile.studentId.trim().take(40),
                        "summary" to profile.summary.trim().take(1200),
                        "skills" to cleanSkills,
                        "gpaScale" to validScale,
                        "resumeTemplate" to validTemplate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to fullName,
                        "headline" to profile.headline.trim().take(140),
                        "email" to profile.email.trim().take(120),
                        "phone" to profile.phone.trim().take(40),
                        "location" to profile.location.trim().take(100),
                        "website" to profile.website.trim().take(200),
                        "institution" to profile.institution.trim().take(120),
                        "degreeProgram" to profile.degreeProgram.trim().take(120),
                        "graduationYear" to profile.graduationYear.trim().take(20),
                        "studentId" to profile.studentId.trim().take(40),
                        "summary" to profile.summary.trim().take(1200),
                        "skills" to cleanSkills,
                        "gpaScale" to validScale,
                        "resumeTemplate" to validTemplate,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTranscriptEntry(entry: TranscriptEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transcriptEntries"
        return try {
            val uid = requireUserId()
            val termName = entry.termName.trim().take(60)
            val courseCode = entry.courseCode.trim().take(24)
            val courseTitle = entry.courseTitle.trim().take(120)
            val grade = entry.grade.trim().take(8)
            require(termName.isNotEmpty()) { "Term name is required." }
            require(courseCode.isNotEmpty()) { "Course code is required." }
            require(courseTitle.isNotEmpty()) { "Course title is required." }
            require(grade.isNotEmpty()) { "Grade is required." }

            val termOrder = entry.termOrder.coerceIn(0L, 999999L)
            val credits = entry.credits.coerceIn(0.0, 24.0)
            val gradePoints = entry.gradePoints.coerceIn(0.0, 4.3)
            val category = entry.category.trim().take(40)
            val notes = entry.notes.trim().take(300)

            val colRef = db.collection("users").document(uid).collection("transcriptEntries")
            if (entry.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "termName" to termName,
                        "termOrder" to termOrder,
                        "courseCode" to courseCode,
                        "courseTitle" to courseTitle,
                        "credits" to credits,
                        "grade" to grade,
                        "gradePoints" to gradePoints,
                        "countsForGpa" to entry.countsForGpa,
                        "category" to category,
                        "notes" to notes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = colRef.document(entry.id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "termName" to termName,
                        "termOrder" to termOrder,
                        "courseCode" to courseCode,
                        "courseTitle" to courseTitle,
                        "credits" to credits,
                        "grade" to grade,
                        "gradePoints" to gradePoints,
                        "countsForGpa" to entry.countsForGpa,
                        "category" to category,
                        "notes" to notes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTranscriptEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transcriptEntries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Entry ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("transcriptEntries").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveResumeEntry(entry: ResumeEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/resumeEntries"
        return try {
            val uid = requireUserId()
            val title = entry.title.trim().take(120)
            require(title.isNotEmpty()) { "Title is required." }
            val sectionType = ResumeSectionType.fromRaw(entry.sectionType).name
            val organization = entry.organization.trim().take(120)
            val location = entry.location.trim().take(80)
            val dateRange = entry.dateRange.trim().take(60)
            val sortOrder = entry.sortOrder.coerceIn(0L, 10000L)
            val bullets = entry.bullets.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(12)

            val colRef = db.collection("users").document(uid).collection("resumeEntries")
            if (entry.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "sectionType" to sectionType,
                        "title" to title,
                        "organization" to organization,
                        "location" to location,
                        "dateRange" to dateRange,
                        "sortOrder" to sortOrder,
                        "bullets" to bullets,
                        "includedInResume" to entry.includedInResume,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = colRef.document(entry.id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "sectionType" to sectionType,
                        "title" to title,
                        "organization" to organization,
                        "location" to location,
                        "dateRange" to dateRange,
                        "sortOrder" to sortOrder,
                        "bullets" to bullets,
                        "includedInResume" to entry.includedInResume,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleResumeEntryInclusion(entryId: String, included: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/resumeEntries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Resume entry ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("resumeEntries").document(entryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "includedInResume" to included,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteResumeEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/resumeEntries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Resume entry ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("resumeEntries").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveJobPlan(plan: JobPlan): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/jobPlans"
        return try {
            val uid = requireUserId()
            val targetRole = plan.targetRole.trim().take(120)
            require(targetRole.isNotEmpty()) { "Target role is required." }
            val targetCompany = plan.targetCompany.trim().take(120)
            val industry = plan.industry.trim().take(80)
            val targetTimeline = plan.targetTimeline.trim().take(60)
            val status = JobPlanStatus.fromRaw(plan.status).name
            val strategyNotes = plan.strategyNotes.trim().take(1500)
            val actionSteps = plan.actionSteps.map { it.trim().take(250) }.filter { it.isNotEmpty() }.take(20)
            val completedSteps = plan.completedSteps
                .map { it.trim().take(250) }
                .filter { it in actionSteps }
                .take(20)

            val colRef = db.collection("users").document(uid).collection("jobPlans")
            if (plan.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "targetRole" to targetRole,
                        "targetCompany" to targetCompany,
                        "industry" to industry,
                        "targetTimeline" to targetTimeline,
                        "status" to status,
                        "strategyNotes" to strategyNotes,
                        "actionSteps" to actionSteps,
                        "completedSteps" to completedSteps,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = colRef.document(plan.id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "targetRole" to targetRole,
                        "targetCompany" to targetCompany,
                        "industry" to industry,
                        "targetTimeline" to targetTimeline,
                        "status" to status,
                        "strategyNotes" to strategyNotes,
                        "actionSteps" to actionSteps,
                        "completedSteps" to completedSteps,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleJobPlanStep(plan: JobPlan, step: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/jobPlans/${plan.id}"
        return try {
            val uid = requireUserId()
            require(plan.id.isNotBlank()) { "Job plan ID must not be blank." }
            val updatedCompleted = if (step in plan.completedSteps) {
                plan.completedSteps - step
            } else {
                (plan.completedSteps + step).distinct().take(20)
            }
            val docRef = db.collection("users").document(uid).collection("jobPlans").document(plan.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completedSteps" to updatedCompleted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateJobPlanStatus(planId: String, status: JobPlanStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/jobPlans/$planId"
        return try {
            val uid = requireUserId()
            require(planId.isNotBlank()) { "Job plan ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("jobPlans").document(planId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteJobPlan(planId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/jobPlans/$planId"
        return try {
            val uid = requireUserId()
            require(planId.isNotBlank()) { "Job plan ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("jobPlans").document(planId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
