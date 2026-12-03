package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ResumeEntry
import com.example.data.model.ResumeSectionType
import com.example.data.model.ResumeTemplate
import com.example.data.model.TranscriptSummary
import com.example.data.model.UserProfile
import com.example.export.PdfDocumentExporter
import com.example.ui.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OxfordNavy
import com.example.ui.theme.ParchmentAmber
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SlateMuted
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreviewExportScreen(
    profileState: UiState<UserProfile>,
    transcriptSummary: TranscriptSummary,
    resumeState: UiState<List<ResumeEntry>>,
    onUpdateTemplate: (UserProfile) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var docTab by remember { mutableIntStateOf(0) } // 0 = Resume, 1 = Transcript
    var isExporting by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val resumeEntries = (resumeState as? UiState.Success)?.data ?: emptyList()

    fun launchPdfAction(openDirectly: Boolean) {
        if (profile == null || isExporting) return
        scope.launch {
            isExporting = true
            val result = if (docTab == 0) {
                PdfDocumentExporter.exportResumePdf(context, profile, resumeEntries, transcriptSummary)
            } else {
                PdfDocumentExporter.exportTranscriptPdf(context, profile, transcriptSummary)
            }
            isExporting = false
            result.onSuccess { uri: Uri ->
                val intent = if (openDirectly) {
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/pdf")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                } else {
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "${profile.fullName} - ${if (docTab == 0) "Resume" else "Academic Transcript"}"
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        },
                        "Share PDF"
                    )
                }
                try {
                    context.startActivity(intent)
                } catch (_: Exception) {
                    onFeedback("PDF saved! No PDF viewer app found to open directly; use Share PDF.")
                }
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "Failed to export PDF")
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (profile == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val activeTemplate = ResumeTemplate.fromRaw(profile.resumeTemplate)

            LazyColumn(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    val docOptions = listOf("Resume Folio", "Academic Transcript")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        docOptions.forEachIndexed { index, label ->
                            SegmentedButton(
                                selected = docTab == index,
                                onClick = { docTab = index },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = docOptions.size),
                                modifier = Modifier.testTag("preview_tab_$index")
                            ) {
                                Text(label)
                            }
                        }
                    }
                }

                if (docTab == 0) {
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ResumeTemplate.entries.forEach { template ->
                                FilterChip(
                                    selected = activeTemplate == template,
                                    onClick = {
                                        onUpdateTemplate(profile.copy(resumeTemplate = template.name))
                                    },
                                    label = { Text(template.label) }
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { launchPdfAction(openDirectly = false) },
                            enabled = !isExporting,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("share_pdf_button")
                        ) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                        }
                        OutlinedButton(
                            onClick = { launchPdfAction(openDirectly = true) },
                            enabled = !isExporting,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("open_pdf_button")
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open PDF")
                        }
                    }
                }

                item {
                    // Authentic white paper sheet preview
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (docTab == 0) {
                            ResumePaperPreview(
                                profile = profile,
                                template = activeTemplate,
                                entries = resumeEntries.filter { it.includedInResume },
                                summary = transcriptSummary
                            )
                        } else {
                            TranscriptPaperPreview(
                                profile = profile,
                                summary = transcriptSummary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumePaperPreview(
    profile: UserProfile,
    template: ResumeTemplate,
    entries: List<ResumeEntry>,
    summary: TranscriptSummary
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (template == ResumeTemplate.MODERN) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(54.dp)
                        .background(OxfordNavy)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = profile.fullName.ifBlank { "Your Name" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = OxfordNavy
                    )
                    if (profile.headline.isNotBlank()) {
                        Text(
                            text = profile.headline,
                            style = MaterialTheme.typography.labelLarge,
                            color = ParchmentAmber
                        )
                    }
                }
            }
        } else {
            val align = if (template == ResumeTemplate.CLASSIC) TextAlign.Center else TextAlign.Start
            Text(
                text = profile.fullName.ifBlank { "Your Name" },
                fontFamily = PlayfairDisplayFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium,
                color = OxfordNavy,
                textAlign = align,
                modifier = Modifier.fillMaxWidth()
            )
            if (profile.headline.isNotBlank()) {
                Text(
                    text = profile.headline,
                    style = MaterialTheme.typography.labelLarge,
                    color = ParchmentAmber,
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val contactLine = listOf(profile.email, profile.phone, profile.location, profile.website)
            .filter { it.isNotBlank() }
            .joinToString("  •  ")
        if (contactLine.isNotBlank()) {
            Text(
                text = contactLine,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted,
                textAlign = if (template == ResumeTemplate.CLASSIC) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
        }

        HorizontalDivider(
            thickness = if (template == ResumeTemplate.MODERN) 1.5.dp else 1.dp,
            color = if (template == ResumeTemplate.MODERN) ParchmentAmber else OxfordNavy
        )

        if (profile.summary.isNotBlank()) {
            PaperSectionHeading("Profile Summary")
            Text(text = profile.summary, style = MaterialTheme.typography.bodySmall, color = SlateInk)
        }

        if (profile.institution.isNotBlank() || summary.totalCourses > 0) {
            PaperSectionHeading("Academic Background")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = profile.degreeProgram.ifBlank { "Academic Program" },
                    style = MaterialTheme.typography.titleSmall,
                    color = SlateInk
                )
                if (profile.graduationYear.isNotBlank()) {
                    Text(
                        text = profile.graduationYear,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }
            val eduMeta = buildString {
                if (profile.institution.isNotBlank()) append(profile.institution)
                if (summary.gpaCredits > 0.0) {
                    if (isNotEmpty()) append("  •  ")
                    append(String.format(Locale.US, "GPA: %.2f / %s", summary.cumulativeGpa, profile.gpaScale))
                }
            }
            if (eduMeta.isNotBlank()) {
                Text(text = eduMeta, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
        }

        val order = listOf(
            ResumeSectionType.EXPERIENCE,
            ResumeSectionType.PROJECT,
            ResumeSectionType.EDUCATION,
            ResumeSectionType.CERTIFICATION,
            ResumeSectionType.HONOR
        )
        order.forEach { sec ->
            val items = entries.filter { it.sectionType == sec.name }
            if (items.isNotEmpty()) {
                PaperSectionHeading(sec.pluralLabel)
                items.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk,
                                modifier = Modifier.weight(1f)
                            )
                            if (item.dateRange.isNotBlank()) {
                                Text(
                                    text = item.dateRange,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                            }
                        }
                        val org = listOf(item.organization, item.location).filter { it.isNotBlank() }.joinToString(" • ")
                        if (org.isNotBlank()) {
                            Text(text = org, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        item.bullets.forEach { b ->
                            Text(
                                text = "•  $b",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateInk,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (profile.skills.isNotEmpty()) {
            PaperSectionHeading("Skills & Competencies")
            Text(
                text = profile.skills.joinToString("  •  "),
                style = MaterialTheme.typography.bodySmall,
                color = SlateInk
            )
        }
    }
}

@Composable
private fun TranscriptPaperPreview(
    profile: UserProfile,
    summary: TranscriptSummary
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "ACADEMIC TRANSCRIPT",
            style = MaterialTheme.typography.labelSmall,
            color = ParchmentAmber
        )
        Text(
            text = profile.fullName.ifBlank { "Student Record" },
            fontFamily = PlayfairDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineMedium,
            color = OxfordNavy
        )
        val inst = listOf(profile.institution, profile.degreeProgram, profile.graduationYear)
            .filter { it.isNotBlank() }
            .joinToString("  •  ")
        if (inst.isNotBlank()) {
            Text(text = inst, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        }

        Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = String.format(Locale.US, "CUMULATIVE GPA: %.2f / %s", summary.cumulativeGpa, profile.gpaScale),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    color = OxfordNavy
                )
                Text(
                    text = String.format(Locale.US, "%.1f CR", summary.totalCredits),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    color = OxfordNavy
                )
            }
        }

        if (summary.terms.isEmpty()) {
            Text(
                text = "Add courses in the Transcript tab to populate your official ledger preview.",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )
        } else {
            summary.terms.forEach { term ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = term.termName.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelLarge,
                            color = OxfordNavy
                        )
                        Text(
                            text = String.format(Locale.US, "Term GPA %.2f • %.1f cr", term.termGpa, term.termCredits),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted
                        )
                    }
                    HorizontalDivider(color = Color(0xFFCBD5E1))
                    term.courses.forEach { course ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = course.courseCode,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = OxfordNavy,
                                modifier = Modifier.width(68.dp)
                            )
                            Text(
                                text = course.courseTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateInk,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", course.credits),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End
                            )
                            Text(
                                text = course.grade,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall,
                                color = OxfordNavy,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperSectionHeading(title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title.uppercase(Locale.US),
            style = MaterialTheme.typography.labelMedium,
            color = OxfordNavy
        )
        HorizontalDivider(color = Color(0xFFCBD5E1))
    }
}
