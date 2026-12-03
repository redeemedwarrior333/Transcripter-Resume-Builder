package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

enum class GpaScale(val label: String, val maxPoints: Double) {
    SCALE_4_0("4.0", 4.0),
    SCALE_4_3("4.3", 4.3);

    companion object {
        fun fromRaw(raw: String?): GpaScale =
            entries.firstOrNull { it.label == raw } ?: SCALE_4_0
    }
}

enum class ResumeTemplate(val label: String, val tagline: String) {
    CLASSIC("Classic Academic", "Centered serif header with crisp horizontal rules"),
    MODERN("Modern Editorial", "Left-aligned navy accent bar and clean two-tone hierarchy"),
    EXECUTIVE("Executive Brief", "Compact high-density summary for senior & technical roles");

    companion object {
        fun fromRaw(raw: String?): ResumeTemplate =
            entries.firstOrNull { it.name == raw } ?: CLASSIC
    }
}

enum class ResumeSectionType(val label: String, val pluralLabel: String) {
    EXPERIENCE("Experience", "Experience"),
    PROJECT("Project", "Projects"),
    EDUCATION("Education", "Education"),
    CERTIFICATION("Certification", "Certifications"),
    HONOR("Honor / Award", "Honors & Awards");

    companion object {
        fun fromRaw(raw: String?): ResumeSectionType =
            entries.firstOrNull { it.name == raw } ?: EXPERIENCE
    }
}

enum class JobPlanStatus(val label: String) {
    EXPLORING("Exploring"),
    PREPARING("Preparing"),
    APPLIED("Applied"),
    INTERVIEWING("Interviewing"),
    OFFER("Offer");

    companion object {
        fun fromRaw(raw: String?): JobPlanStatus =
            entries.firstOrNull { it.name == raw } ?: PREPARING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val fullName: String = "",
    val headline: String = "",
    val email: String = "",
    val phone: String = "",
    val location: String = "",
    val website: String = "",
    val institution: String = "",
    val degreeProgram: String = "",
    val graduationYear: String = "",
    val studentId: String = "",
    val summary: String = "",
    val skills: List<String> = emptyList(),
    val gpaScale: String = GpaScale.SCALE_4_0.label,
    val resumeTemplate: String = ResumeTemplate.CLASSIC.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TranscriptEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val termName: String = "",
    val termOrder: Long = 202601L,
    val courseCode: String = "",
    val courseTitle: String = "",
    val credits: Double = 3.0,
    val grade: String = "A",
    val gradePoints: Double = 4.0,
    val countsForGpa: Boolean = true,
    val category: String = "Major Core",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResumeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sectionType: String = ResumeSectionType.EXPERIENCE.name,
    val title: String = "",
    val organization: String = "",
    val location: String = "",
    val dateRange: String = "",
    val sortOrder: Long = 0L,
    val bullets: List<String> = emptyList(),
    val includedInResume: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JobPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetRole: String = "",
    val targetCompany: String = "",
    val industry: String = "",
    val targetTimeline: String = "",
    val status: String = JobPlanStatus.PREPARING.name,
    val strategyNotes: String = "",
    val actionSteps: List<String> = emptyList(),
    val completedSteps: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class TermSummary(
    val termName: String,
    val termOrder: Long,
    val courses: List<TranscriptEntry>,
    val termGpa: Double,
    val termCredits: Double,
    val gpaCredits: Double
)

data class TranscriptSummary(
    val cumulativeGpa: Double,
    val totalCredits: Double,
    val gpaCredits: Double,
    val totalCourses: Int,
    val terms: List<TermSummary>
)

object GradeCalculator {
    val commonGrades = listOf(
        "A+", "A", "A-", "B+", "B", "B-", "C+", "C", "C-", "D+", "D", "D-", "F", "P", "NP", "W"
    )

    fun defaultPointsForGrade(grade: String, scale: GpaScale): Pair<Double, Boolean> {
        return when (grade.trim().uppercase(Locale.US)) {
            "A+" -> (if (scale == GpaScale.SCALE_4_3) 4.3 else 4.0) to true
            "A" -> 4.0 to true
            "A-" -> 3.7 to true
            "B+" -> 3.3 to true
            "B" -> 3.0 to true
            "B-" -> 2.7 to true
            "C+" -> 2.3 to true
            "C" -> 2.0 to true
            "C-" -> 1.7 to true
            "D+" -> 1.3 to true
            "D" -> 1.0 to true
            "D-" -> 0.7 to true
            "F" -> 0.0 to true
            "P", "CR", "S", "NP", "NC", "W", "I", "AU" -> 0.0 to false
            else -> 0.0 to false
        }
    }

    fun inferTermOrder(termName: String): Long {
        val yearMatch = Regex("(19|20)\\d{2}").find(termName)
        val year = yearMatch?.value?.toLongOrNull() ?: 2026L
        val lower = termName.lowercase(Locale.US)
        val seasonCode = when {
            "winter" in lower -> 1L
            "spring" in lower -> 2L
            "summer" in lower -> 3L
            "fall" in lower || "autumn" in lower -> 4L
            else -> 5L
        }
        return (year * 100L + seasonCode).coerceIn(0L, 999999L)
    }

    fun summarize(entries: List<TranscriptEntry>): TranscriptSummary {
        val grouped = entries
            .groupBy { it.termName.ifBlank { "Unassigned Term" } }
            .map { (termName, list) ->
                val sortedList = list.sortedBy { it.courseCode }
                val termOrder = sortedList.maxOfOrNull { it.termOrder } ?: 0L
                val totalCredits = sortedList.sumOf { it.credits }
                val gpaEntries = sortedList.filter { it.countsForGpa && it.credits > 0.0 }
                val gpaCredits = gpaEntries.sumOf { it.credits }
                val qualityPoints = gpaEntries.sumOf { it.credits * it.gradePoints }
                val termGpa = if (gpaCredits > 0.0) qualityPoints / gpaCredits else 0.0
                TermSummary(
                    termName = termName,
                    termOrder = termOrder,
                    courses = sortedList,
                    termGpa = termGpa,
                    termCredits = totalCredits,
                    gpaCredits = gpaCredits
                )
            }
            .sortedByDescending { it.termOrder }

        val allTotalCredits = entries.sumOf { it.credits }
        val allGpaEntries = entries.filter { it.countsForGpa && it.credits > 0.0 }
        val allGpaCredits = allGpaEntries.sumOf { it.credits }
        val allQualityPoints = allGpaEntries.sumOf { it.credits * it.gradePoints }
        val cumulativeGpa = if (allGpaCredits > 0.0) allQualityPoints / allGpaCredits else 0.0

        return TranscriptSummary(
            cumulativeGpa = cumulativeGpa,
            totalCredits = allTotalCredits,
            gpaCredits = allGpaCredits,
            totalCourses = entries.size,
            terms = grouped
        )
    }
}
