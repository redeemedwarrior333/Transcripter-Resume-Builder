package com.example.data.ai

import android.util.Log
import com.example.data.model.ResumeEntry
import com.example.data.model.TranscriptEntry
import com.example.data.model.TranscriptSummary
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "CareerCoachAiService"
private const val AI_TIMEOUT_MS = 60_000L

data class InterviewScorecard(
    val overallScore: Int,
    val clarityScore: Int,
    val starStructureScore: Int,
    val roleFitScore: Int,
    val verdict: String,
    val strengths: List<String>,
    val improvements: List<String>
)

data class AttireAdvice(
    val styleSummary: String,
    val recommendedOutfit: List<String>,
    val groomingAndCameraTips: List<String>,
    val colorPalette: List<String>,
    val avoidList: List<String>
)

data class GeneratedJobPlan(
    val strategyNotes: String,
    val actionSteps: List<String>
)

class CareerCoachAiService {

    private val chatModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val scorecardModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "overallScore" to Schema.integer("Overall interview score from 0 to 100"),
                "clarityScore" to Schema.integer("Communication clarity score from 0 to 100"),
                "starStructureScore" to Schema.integer("STAR behavioral structure score from 0 to 100"),
                "roleFitScore" to Schema.integer("Technical and role fit score from 0 to 100"),
                "verdict" to Schema.string("Concise 1-2 sentence hiring committee summary"),
                "strengths" to Schema.array(Schema.string(), "2 to 4 concrete strengths demonstrated"),
                "improvements" to Schema.array(Schema.string(), "2 to 4 specific improvements to practice next")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val attireModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "styleSummary" to Schema.string("Dress code classification and rationale (e.g. Business Formal, Smart Business Casual)"),
                "recommendedOutfit" to Schema.array(Schema.string(), "4 to 5 specific outfit recommendations covering top, bottom/dress, footwear, and layers"),
                "groomingAndCameraTips" to Schema.array(Schema.string(), "3 to 4 grooming, posture, or video-call lighting/framing pointers"),
                "colorPalette" to Schema.array(Schema.string(), "3 recommended colors or fabrics and why they work"),
                "avoidList" to Schema.array(Schema.string(), "3 to 4 attire or presentation mistakes to avoid for this role/format")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val jobPlanModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "strategyNotes" to Schema.string("Tailored 2-4 sentence positioning strategy connecting candidate background to the target role"),
                "actionSteps" to Schema.array(Schema.string(), "6 to 8 concrete, ordered action steps to prepare, network, apply, and score the job")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    fun buildCandidateContext(
        profile: UserProfile?,
        transcriptEntries: List<TranscriptEntry>,
        summary: TranscriptSummary,
        resumeEntries: List<ResumeEntry>
    ): String {
        val sb = StringBuilder()
        if (profile != null) {
            sb.appendLine("Candidate: ${profile.fullName}")
            if (profile.headline.isNotBlank()) sb.appendLine("Headline: ${profile.headline}")
            if (profile.institution.isNotBlank() || profile.degreeProgram.isNotBlank()) {
                sb.appendLine("Education: ${profile.degreeProgram} at ${profile.institution} (${profile.graduationYear})")
            }
            if (profile.skills.isNotEmpty()) {
                sb.appendLine("Skills: ${profile.skills.joinToString(", ")}")
            }
            if (profile.summary.isNotBlank()) {
                sb.appendLine("Profile Summary: ${profile.summary}")
            }
        }
        if (transcriptEntries.isNotEmpty()) {
            sb.appendLine(
                String.format(
                    Locale.US,
                    "Transcript: Cumulative GPA %.2f (%s scale), %.1f credits across %d courses.",
                    summary.cumulativeGpa,
                    profile?.gpaScale ?: "4.0",
                    summary.totalCredits,
                    summary.totalCourses
                )
            )
            val topCourses = transcriptEntries.take(8).joinToString("; ") {
                "${it.courseCode} ${it.courseTitle} (${it.grade})"
            }
            sb.appendLine("Notable Courses: $topCourses")
        }
        val activeResume = resumeEntries.filter { it.includedInResume }.take(6)
        if (activeResume.isNotEmpty()) {
            sb.appendLine("Resume Highlights:")
            activeResume.forEach { entry ->
                sb.appendLine("- [${entry.sectionType}] ${entry.title} at ${entry.organization} (${entry.dateRange})")
                entry.bullets.take(2).forEach { b -> sb.appendLine("  * $b") }
            }
        }
        return sb.toString().ifBlank { "Early-career applicant building their first transcript and resume." }
    }

    fun createInterviewChat(
        targetRole: String,
        companyCulture: String,
        interviewType: String,
        candidateContext: String
    ): Chat {
        val systemPrimer = """
            You are an expert hiring manager and interview coach conducting a realistic mock interview.
            Target Role: $targetRole
            Company / Culture Style: $companyCulture
            Interview Format: $interviewType
            
            Candidate Profile & Academic Record:
            $candidateContext
            
            Instructions:
            - Ask one focused, thoughtful interview question at a time.
            - Reference specific courses, projects, or roles from the candidate's record when relevant.
            - After the candidate answers, give brief, constructive, actionable coaching (2-3 sentences on what worked and one concrete improvement), then immediately ask the next sharp question.
            - Keep your tone encouraging, crisp, and professional. Do not use markdown code fences.
        """.trimIndent()

        return chatModel.startChat(
            history = listOf(
                content("user") { text(systemPrimer) },
                content("model") {
                    text("Understood. I am ready to conduct a realistic $interviewType mock interview for the $targetRole role tailored to your background.")
                }
            )
        )
    }

    fun streamInterviewReply(chat: Chat, userPrompt: String): Flow<String> = flow {
        val accumulated = StringBuilder()
        try {
            withTimeout(AI_TIMEOUT_MS) {
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Interviewer returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Mock interview response timed out", e)
            throw IllegalStateException("Response timed out after 60 seconds. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Mock interview streaming failed", e)
            throw e
        }
    }

    suspend fun evaluateInterview(
        targetRole: String,
        interviewType: String,
        transcriptLog: String
    ): Result<InterviewScorecard> {
        return try {
            val prompt = """
                Evaluate this mock interview session for the role "$targetRole" ($interviewType format).
                Provide realistic, constructive scores (0-100) and specific strengths and improvements based on the candidate's actual answers.
                
                Conversation transcript:
                $transcriptLog
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                scorecardModel.generateContent(prompt)
            }
            val rawJson = response.text ?: throw IllegalStateException("Empty scorecard response.")
            val json = JSONObject(rawJson)
            val strengthsArr = json.optJSONArray("strengths")
            val improvementsArr = json.optJSONArray("improvements")
            Result.success(
                InterviewScorecard(
                    overallScore = json.optInt("overallScore", 75).coerceIn(0, 100),
                    clarityScore = json.optInt("clarityScore", 75).coerceIn(0, 100),
                    starStructureScore = json.optInt("starStructureScore", 75).coerceIn(0, 100),
                    roleFitScore = json.optInt("roleFitScore", 75).coerceIn(0, 100),
                    verdict = json.optString("verdict", "Solid foundation with room to sharpen quantified impact."),
                    strengths = if (strengthsArr != null) {
                        (0 until strengthsArr.length()).map { strengthsArr.getString(it) }
                    } else emptyList(),
                    improvements = if (improvementsArr != null) {
                        (0 until improvementsArr.length()).map { improvementsArr.getString(it) }
                    } else emptyList()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Scorecard timed out", e)
            Result.failure(IllegalStateException("Interview evaluation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scorecard failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateDressAdvice(
        targetRole: String,
        companyCulture: String,
        interviewFormat: String
    ): Result<AttireAdvice> {
        return try {
            val prompt = """
                Provide practical, modern, inclusive interview dress attire and presentation guidance.
                Target Role: $targetRole
                Company / Industry Culture: $companyCulture
                Interview Format: $interviewFormat
                
                Be specific about fabric, fit, colors, footwear, grooming, and video framing if applicable.
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                attireModel.generateContent(prompt)
            }
            val rawJson = response.text ?: throw IllegalStateException("Empty attire advice response.")
            val json = JSONObject(rawJson)
            fun readList(key: String): List<String> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).map { arr.getString(it) }
            }
            Result.success(
                AttireAdvice(
                    styleSummary = json.optString("styleSummary", "Smart Business Casual"),
                    recommendedOutfit = readList("recommendedOutfit"),
                    groomingAndCameraTips = readList("groomingAndCameraTips"),
                    colorPalette = readList("colorPalette"),
                    avoidList = readList("avoidList")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Dress advice timed out", e)
            Result.failure(IllegalStateException("Attire guidance timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Dress advice failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateJobPlan(
        targetRole: String,
        targetCompany: String,
        industry: String,
        timeline: String,
        candidateContext: String
    ): Result<GeneratedJobPlan> {
        return try {
            val prompt = """
                Create a high-impact, step-by-step job search and interview preparation plan to help this candidate score the job.
                Target Role: $targetRole
                Target Company: ${targetCompany.ifBlank { "Top employers in this field" }}
                Industry: ${industry.ifBlank { "General" }}
                Timeline: ${timeline.ifBlank { "Next 4-8 weeks" }}
                
                Candidate Background:
                $candidateContext
                
                Produce a crisp positioning strategy and 6-8 concrete, actionable checklist steps (referencing resume tailoring, transcript/portfolio leverage, networking, and interview drills).
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                jobPlanModel.generateContent(prompt)
            }
            val rawJson = response.text ?: throw IllegalStateException("Empty job plan response.")
            val json = JSONObject(rawJson)
            val arr = json.optJSONArray("actionSteps")
            val steps = if (arr != null) {
                (0 until arr.length()).map { arr.getString(it).take(250) }.filter { it.isNotBlank() }.take(20)
            } else emptyList()

            Result.success(
                GeneratedJobPlan(
                    strategyNotes = json.optString("strategyNotes", "").take(1500),
                    actionSteps = steps
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Job plan generation timed out", e)
            Result.failure(IllegalStateException("Job plan generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Job plan generation failed", e)
            Result.failure(e)
        }
    }
}
