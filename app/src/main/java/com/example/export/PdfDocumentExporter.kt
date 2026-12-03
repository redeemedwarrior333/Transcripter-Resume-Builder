package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.ResumeEntry
import com.example.data.model.ResumeSectionType
import com.example.data.model.ResumeTemplate
import com.example.data.model.TranscriptSummary
import com.example.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfDocumentExporter {

    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN_X = 48f
    private const val MARGIN_TOP = 50f
    private const val MARGIN_BOTTOM = 48f
    private val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)

    private val NAVY = Color.parseColor("#102A43")
    private val AMBER = Color.parseColor("#B45309")
    private val INK = Color.parseColor("#1E293B")
    private val MUTED = Color.parseColor("#475569")
    private val RULE = Color.parseColor("#CBD5E1")
    private val TINT_BG = Color.parseColor("#F1F5F9")

    suspend fun exportTranscriptPdf(
        context: Context,
        profile: UserProfile,
        summary: TranscriptSummary
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val document = PdfDocument()
            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = MARGIN_TOP

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN_TOP
                }
            }

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                textSize = 20f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AMBER
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val rulePaint = Paint().apply {
                color = RULE
                strokeWidth = 1f
            }
            val bgPaint = Paint().apply {
                color = TINT_BG
            }

            // Header Block
            canvas.drawText("ACADEMIC TRANSCRIPT", MARGIN_X, y, subHeaderPaint)
            y += 22f
            canvas.drawText(profile.fullName.ifBlank { "Student Record" }, MARGIN_X, y, titlePaint)
            y += 18f

            val institutionLine = listOf(profile.institution, profile.degreeProgram, profile.graduationYear)
                .filter { it.isNotBlank() }
                .joinToString("  •  ")
            if (institutionLine.isNotBlank()) {
                canvas.drawText(institutionLine, MARGIN_X, y, bodyPaint)
                y += 15f
            }
            val idAndDate = buildString {
                if (profile.studentId.isNotBlank()) append("Student ID: ${profile.studentId}   |   ")
                append("Issued: ${SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date())}")
                append("   |   Scale: ${profile.gpaScale}")
            }
            canvas.drawText(idAndDate, MARGIN_X, y, monoPaint)
            y += 14f

            // Summary Banner
            canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 38f, bgPaint)
            val gpaStr = String.format(Locale.US, "CUMULATIVE GPA: %.2f / %s", summary.cumulativeGpa, profile.gpaScale)
            val credStr = String.format(Locale.US, "CREDITS: %.1f", summary.totalCredits)
            val courseStr = "COURSES: ${summary.totalCourses}"
            canvas.drawText(gpaStr, MARGIN_X + 12f, y + 23f, boldPaint)
            canvas.drawText(credStr, MARGIN_X + 260f, y + 23f, boldPaint)
            canvas.drawText(courseStr, MARGIN_X + 390f, y + 23f, boldPaint)
            y += 54f

            if (summary.terms.isEmpty()) {
                canvas.drawText("No transcript coursework recorded yet.", MARGIN_X, y, bodyPaint)
            } else {
                summary.terms.forEach { term ->
                    ensureSpace(56f)
                    canvas.drawText(term.termName.uppercase(Locale.US), MARGIN_X, y, boldPaint)
                    val termStats = String.format(
                        Locale.US,
                        "Term GPA: %.2f  •  Credits: %.1f",
                        term.termGpa,
                        term.termCredits
                    )
                    canvas.drawText(termStats, PAGE_WIDTH - MARGIN_X - monoPaint.measureText(termStats), y, monoPaint)
                    y += 6f
                    canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, rulePaint)
                    y += 14f

                    // Column headers
                    canvas.drawText("CODE", MARGIN_X, y, subHeaderPaint)
                    canvas.drawText("COURSE TITLE", MARGIN_X + 78f, y, subHeaderPaint)
                    canvas.drawText("CR", PAGE_WIDTH - MARGIN_X - 110f, y, subHeaderPaint)
                    canvas.drawText("GRADE", PAGE_WIDTH - MARGIN_X - 70f, y, subHeaderPaint)
                    canvas.drawText("PTS", PAGE_WIDTH - MARGIN_X - 24f, y, subHeaderPaint)
                    y += 14f

                    term.courses.forEach { course ->
                        ensureSpace(22f)
                        canvas.drawText(course.courseCode.take(12), MARGIN_X, y, monoPaint)
                        canvas.drawText(course.courseTitle.take(44), MARGIN_X + 78f, y, bodyPaint)
                        canvas.drawText(String.format(Locale.US, "%.1f", course.credits), PAGE_WIDTH - MARGIN_X - 110f, y, monoPaint)
                        canvas.drawText(course.grade, PAGE_WIDTH - MARGIN_X - 66f, y, boldPaint)
                        val ptsStr = if (course.countsForGpa) String.format(Locale.US, "%.2f", course.gradePoints) else "—"
                        canvas.drawText(ptsStr, PAGE_WIDTH - MARGIN_X - 24f, y, monoPaint)
                        y += 17f
                    }
                    y += 12f
                }
            }

            document.finishPage(page)

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "FolioPress_Transcript.pdf")
            FileOutputStream(outFile).use { stream -> document.writeTo(stream) }
            document.close()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }
    }

    suspend fun exportResumePdf(
        context: Context,
        profile: UserProfile,
        entries: List<ResumeEntry>,
        summary: TranscriptSummary
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val template = ResumeTemplate.fromRaw(profile.resumeTemplate)
            val document = PdfDocument()
            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = MARGIN_TOP

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN_TOP
                }
            }

            fun drawWrappedText(text: String, paint: TextPaint, x: Float, maxWidth: Float): Float {
                val layout = StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, maxWidth.toInt().coerceAtLeast(40))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.05f)
                    .build()
                ensureSpace(layout.height.toFloat() + 4f)
                canvas.save()
                canvas.translate(x, y)
                layout.draw(canvas)
                canvas.restore()
                return layout.height.toFloat()
            }

            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                textSize = if (template == ResumeTemplate.EXECUTIVE) 20f else 23f
                typeface = if (template == ResumeTemplate.MODERN) {
                    Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                } else {
                    Typeface.create(Typeface.SERIF, Typeface.BOLD)
                }
            }
            val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AMBER
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val sectionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val itemTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = MUTED
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                textSize = 9.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val rulePaint = Paint().apply {
                color = if (template == ResumeTemplate.MODERN) AMBER else NAVY
                strokeWidth = if (template == ResumeTemplate.MODERN) 1.5f else 0.9f
            }

            // Header
            if (template == ResumeTemplate.MODERN) {
                val barPaint = Paint().apply { color = NAVY }
                canvas.drawRect(MARGIN_X, y - 18f, MARGIN_X + 5f, y + 36f, barPaint)
                canvas.drawText(profile.fullName.ifBlank { "Your Name" }, MARGIN_X + 14f, y, namePaint)
                y += 16f
                if (profile.headline.isNotBlank()) {
                    canvas.drawText(profile.headline, MARGIN_X + 14f, y, headlinePaint)
                    y += 15f
                }
                val contact = listOf(profile.email, profile.phone, profile.location, profile.website)
                    .filter { it.isNotBlank() }
                    .joinToString("  •  ")
                if (contact.isNotBlank()) {
                    y += drawWrappedText(contact, mutedPaint, MARGIN_X + 14f, CONTENT_WIDTH - 14f) + 8f
                }
            } else {
                val name = profile.fullName.ifBlank { "Your Name" }
                if (template == ResumeTemplate.CLASSIC) {
                    val nx = (PAGE_WIDTH - namePaint.measureText(name)) / 2f
                    canvas.drawText(name, nx.coerceAtLeast(MARGIN_X), y, namePaint)
                } else {
                    canvas.drawText(name, MARGIN_X, y, namePaint)
                }
                y += 17f
                if (profile.headline.isNotBlank()) {
                    if (template == ResumeTemplate.CLASSIC) {
                        val hx = (PAGE_WIDTH - headlinePaint.measureText(profile.headline)) / 2f
                        canvas.drawText(profile.headline, hx.coerceAtLeast(MARGIN_X), y, headlinePaint)
                        y += 14f
                    } else {
                        canvas.drawText(profile.headline, MARGIN_X, y, headlinePaint)
                        y += 14f
                    }
                }
                val contact = listOf(profile.email, profile.phone, profile.location, profile.website)
                    .filter { it.isNotBlank() }
                    .joinToString("  |  ")
                if (contact.isNotBlank()) {
                    y += drawWrappedText(contact, mutedPaint, MARGIN_X, CONTENT_WIDTH) + 8f
                }
            }

            canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, rulePaint)
            y += 16f

            fun drawSectionTitle(title: String) {
                ensureSpace(34f)
                canvas.drawText(title.uppercase(Locale.US), MARGIN_X, y, sectionHeaderPaint)
                y += 5f
                canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, Paint().apply {
                    color = RULE
                    strokeWidth = 0.75f
                })
                y += 13f
            }

            if (profile.summary.isNotBlank()) {
                drawSectionTitle("Profile Summary")
                y += drawWrappedText(profile.summary, bodyPaint, MARGIN_X, CONTENT_WIDTH) + 12f
            }

            if (profile.institution.isNotBlank() || summary.totalCourses > 0) {
                drawSectionTitle("Academic Background")
                val deg = profile.degreeProgram.ifBlank { "Academic Program" }
                canvas.drawText(deg, MARGIN_X, y, itemTitlePaint)
                if (profile.graduationYear.isNotBlank()) {
                    canvas.drawText(
                        profile.graduationYear,
                        PAGE_WIDTH - MARGIN_X - mutedPaint.measureText(profile.graduationYear),
                        y,
                        mutedPaint
                    )
                }
                y += 14f
                val sub = buildString {
                    if (profile.institution.isNotBlank()) append(profile.institution)
                    if (summary.gpaCredits > 0.0) {
                        if (isNotEmpty()) append("  •  ")
                        append(String.format(Locale.US, "GPA: %.2f / %s", summary.cumulativeGpa, profile.gpaScale))
                    }
                }
                if (sub.isNotBlank()) {
                    canvas.drawText(sub, MARGIN_X, y, mutedPaint)
                    y += 16f
                }
            }

            val activeEntries = entries.filter { it.includedInResume }
            val sectionOrder = listOf(
                ResumeSectionType.EXPERIENCE,
                ResumeSectionType.PROJECT,
                ResumeSectionType.EDUCATION,
                ResumeSectionType.CERTIFICATION,
                ResumeSectionType.HONOR
            )

            sectionOrder.forEach { section ->
                val sectionItems = activeEntries.filter { it.sectionType == section.name }
                if (sectionItems.isNotEmpty()) {
                    drawSectionTitle(section.pluralLabel)
                    sectionItems.forEach { item ->
                        ensureSpace(36f)
                        canvas.drawText(item.title, MARGIN_X, y, itemTitlePaint)
                        if (item.dateRange.isNotBlank()) {
                            canvas.drawText(
                                item.dateRange,
                                PAGE_WIDTH - MARGIN_X - mutedPaint.measureText(item.dateRange),
                                y,
                                mutedPaint
                            )
                        }
                        y += 13f
                        val orgLine = listOf(item.organization, item.location)
                            .filter { it.isNotBlank() }
                            .joinToString("  •  ")
                        if (orgLine.isNotBlank()) {
                            canvas.drawText(orgLine, MARGIN_X, y, mutedPaint)
                            y += 13f
                        }
                        item.bullets.forEach { bullet ->
                            y += drawWrappedText("•  $bullet", bodyPaint, MARGIN_X + 8f, CONTENT_WIDTH - 8f) + 3f
                        }
                        y += 8f
                    }
                }
            }

            if (profile.skills.isNotEmpty()) {
                drawSectionTitle("Skills & Competencies")
                y += drawWrappedText(profile.skills.joinToString("  •  "), bodyPaint, MARGIN_X, CONTENT_WIDTH) + 8f
            }

            document.finishPage(page)

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "FolioPress_Resume.pdf")
            FileOutputStream(outFile).use { stream -> document.writeTo(stream) }
            document.close()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }
    }
}
