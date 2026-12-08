@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.models.*
import com.example.ui.components.ProfessionalBadgeRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.VetoAvatar
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@Composable
fun ClinicalCaseDetailSheet(
    case: ClinicalCase,
    onDismiss: () -> Unit,
    onLikeClick: () -> Unit,
    onSaveClick: () -> Unit,
    onAddComment: (String) -> Unit,
    onOpenCaseChat: () -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null
) {
    var commentText by remember { mutableStateOf("") }
    var showAddReferenceDialog by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val isArabic = locale.language.startsWith("ar")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VetoBackground,
        dragHandle = {
            Surface(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(44.dp)
                    .height(4.dp),
                shape = RoundedCornerShape(2.dp),
                color = VetoOutline
            ) {}
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            VetoSheetHeader(
                title = "Clinical Medical Record",
                leadingBadgeText = case.id,
                leadingIcon = Icons.Filled.MedicalServices,
                onDismiss = onDismiss,
                trailingActions = {
                    IconButton(
                        onClick = onSaveClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (case.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Save",
                            tint = if (case.isSaved) VetoPrimary else VetoTextSubtle
                        )
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Title & Action Header
                item {
                    Text(
                        text = case.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 180.dp)
                                .align(Alignment.CenterVertically),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VetoAvatar(
                                initials = case.author.avatarInitials,
                                name = case.author.name,
                                avatarUrl = case.author.avatarUrl,
                                size = 42,
                                backgroundColor = VetoIceTeal,
                                textColor = VetoPrimary,
                                isVerified = case.author.verificationStatus == VerificationStatus.VERIFIED
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = case.author.name,
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                Text(
                                    text = "${case.author.title} • ${case.timestamp}",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSubtle
                                )
                                val authorBadges = badgeResolver(case.author)
                                if (authorBadges.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    ProfessionalBadgeRow(
                                        badges = authorBadges,
                                        compact = true,
                                        maxVisible = 4,
                                        onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(case.author, b) } }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onOpenCaseChat,
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .heightIn(min = 44.dp)
                                .testTag("discuss_this_case_btn")
                        ) {
                            Icon(
                                imageVector = if (case.discussionAccessMode == DiscussionAccessMode.RESTRICTED) {
                                    Icons.Outlined.Lock
                                } else {
                                    Icons.Outlined.Forum
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.case_discuss_btn),
                                style = VetoTypography.compactButton,
                                color = Color.White
                            )
                        }
                    }
                }

                // Patient Demographics Card
                item {
                    MedicalSectionCard(title = "Patient Demographics") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Species: ${case.species.displayName}",
                                    style = VetoTypography.body,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f).widthIn(min = 120.dp)
                                )
                                Text(
                                    text = "Breed: ${case.breed}",
                                    style = VetoTypography.body,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f).widthIn(min = 120.dp)
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Age: ${case.age}",
                                    style = VetoTypography.body,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f).widthIn(min = 120.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.case_sex_display_prefix)}: ${AnimalSex.formatDisplay(case.sex, isArabic)}",
                                    style = VetoTypography.body,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f).widthIn(min = 120.dp)
                                )
                            }
                            case.weight?.let {
                                Text(text = "Body Weight: $it", style = VetoTypography.body, color = VetoTextHeading)
                            }
                        }
                    }
                }

                // Clinical Timeline
                if (case.timeline.isNotEmpty()) {
                    item {
                        MedicalSectionCard(title = "Clinical Case Progression Timeline") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                case.timeline.forEachIndexed { idx, step ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(VetoPrimary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(text = "${idx + 1}", color = Color.White, style = VetoTypography.badge)
                                            }
                                            if (idx < case.timeline.size - 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(28.dp)
                                                        .background(VetoOutline)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = step.stage,
                                                    style = VetoTypography.label,
                                                    fontWeight = FontWeight.Bold,
                                                    color = VetoTextHeading,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = step.dateOrTime,
                                                    style = VetoTypography.caption,
                                                    color = VetoTextSubtle
                                                )
                                            }
                                            Text(text = step.description, style = MaterialTheme.typography.bodySmall, color = VetoTextSecondary, modifier = Modifier.padding(top = 2.dp))
                                            step.findings?.let {
                                                Text(text = "Findings: $it", style = MaterialTheme.typography.labelSmall, color = VetoPrimary, modifier = Modifier.padding(top = 2.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Diagnostic Attachments Gallery
                if (case.diagnosticAttachments.isNotEmpty()) {
                    item {
                        MedicalSectionCard(title = "Diagnostic Tests & Imaging Attachments") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                case.diagnosticAttachments.forEach { att ->
                                    Surface(
                                        color = VetoSurfaceVariant,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = when (att.type) {
                                                    "ULTRASOUND" -> Icons.Outlined.GraphicEq
                                                    "RADIOGRAPH" -> Icons.Outlined.CameraAlt
                                                    else -> Icons.Outlined.Science
                                                },
                                                contentDescription = null,
                                                tint = VetoPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(text = att.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                                                Text(text = att.summary, style = MaterialTheme.typography.bodySmall, color = VetoTextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Chief Complaint & History
                item {
                    MedicalSectionCard(title = "Chief Complaint & Medical History") {
                        Text(
                            text = "Chief Complaint:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )
                        Text(text = case.chiefComplaint, style = MaterialTheme.typography.bodyMedium, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Medical History:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )
                        Text(text = case.medicalHistory, style = MaterialTheme.typography.bodyMedium, color = VetoTextSecondary)
                    }
                }

                // Physical Exam & Lab Findings
                item {
                    MedicalSectionCard(title = "Physical Examination & Lab Findings") {
                        Text(
                            text = "Physical Examination:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )
                        Text(text = case.physicalExamination, style = MaterialTheme.typography.bodyMedium, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Laboratory Results:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )
                        Text(text = case.laboratoryResults, style = MaterialTheme.typography.bodyMedium, color = VetoTextSecondary)
                        case.imagingFindings?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Imaging Findings (US/X-Ray):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VetoPrimary
                            )
                            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = VetoTextSecondary)
                        }
                    }
                }

                // Differential Diagnosis & Final Diagnosis
                item {
                    MedicalSectionCard(title = "Diagnosis & Differentials") {
                        if (case.differentialDiagnosis.isNotEmpty()) {
                            Text(
                                text = "Differential Diagnoses:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VetoPrimary
                            )
                            case.differentialDiagnosis.forEachIndexed { index, diff ->
                                Text(text = "${index + 1}. $diff", style = MaterialTheme.typography.bodyMedium, color = VetoTextHeading)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        case.finalDiagnosis?.let {
                            Text(
                                text = "Final Diagnosis:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VetoPrimary
                            )
                            Text(text = it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = VetoPrimary)
                        }
                    }
                }

                // Treatment Protocol & Clinical Outcome
                item {
                    MedicalSectionCard(title = "Treatment Protocol & Clinical Outcome") {
                        Text(
                            text = "Treatment Protocol:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )
                        Text(text = case.treatmentApproach, style = MaterialTheme.typography.bodyMedium, color = VetoTextHeading)
                        case.outcome?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Outcome:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VetoSuccess
                            )
                            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = VetoTextSecondary)
                        }
                    }
                }

                // Evidence References Section
                if (case.references.isNotEmpty()) {
                    item {
                        MedicalSectionCard(title = "Evidence-Based References (${case.references.size})") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                case.references.forEachIndexed { idx, ref ->
                                    Surface(
                                        color = VetoSurfaceVariant,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "${idx + 1}. ${ref.title} (${ref.publicationYear ?: "N/A"})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = VetoTextHeading
                                            )
                                            if (ref.authors != null) {
                                                Text(text = ref.authors, style = MaterialTheme.typography.bodySmall, color = VetoTextSubtle)
                                            }
                                            if (ref.journalOrBook != null) {
                                                Text(text = ref.journalOrBook, style = MaterialTheme.typography.labelSmall, color = VetoPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Peer Discussion Question Banner
                item {
                    Surface(
                        color = VetoIceTeal,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(imageVector = Icons.Filled.Psychology, contentDescription = null, tint = VetoPrimary)
                                Text(
                                    text = "Veterinary Peer Discussion Inquiry",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = case.discussionQuestion,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading
                            )
                        }
                    }
                }

                // Case Discussions Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Case Discussions (${case.comments.size})",
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading,
                            modifier = Modifier.weight(1f)
                        )

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onLikeClick() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (case.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = if (case.isLiked) VetoError else VetoTextSubtle,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${case.likesCount} Helpful",
                                style = VetoTypography.caption,
                                color = if (case.isLiked) VetoError else VetoTextSubtle
                            )
                        }
                    }
                }

                // Comments List
                items(case.comments, key = { it.id }) { comment ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    VetoAvatar(
                                        initials = comment.author.avatarInitials,
                                        name = comment.author.name,
                                        avatarUrl = comment.author.avatarUrl,
                                        size = 28,
                                        backgroundColor = VetoIceTeal,
                                        textColor = VetoPrimary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = comment.author.name,
                                            style = VetoTypography.label,
                                            fontWeight = FontWeight.Bold,
                                            color = VetoTextHeading
                                        )
                                        val commentBadges = badgeResolver(comment.author)
                                        if (commentBadges.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            ProfessionalBadgeRow(
                                                badges = commentBadges,
                                                compact = true,
                                                maxVisible = 3,
                                                onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(comment.author, b) } }
                                            )
                                        }
                                    }
                                }
                                Text(text = comment.timestamp, style = VetoTypography.caption, color = VetoTextSubtle)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = comment.content, style = VetoTypography.body, color = VetoTextSecondary)
                        }
                    }
                }
            }

            // Bottom Input
            Surface(
                color = VetoCardBackground,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        placeholder = { Text("Contribute clinical opinion or diagnosis...", style = VetoTypography.inputPlaceholder, color = VetoTextSubtle) },
                        textStyle = VetoTypography.inputText,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = VetoBackground,
                            unfocusedContainerColor = VetoBackground,
                            focusedBorderColor = VetoPrimary,
                            unfocusedBorderColor = VetoOutline
                        ),
                        maxLines = 3
                    )

                    FilledIconButton(
                        onClick = {
                            if (commentText.isNotBlank()) {
                                onAddComment(commentText)
                                commentText = ""
                            }
                        },
                        enabled = commentText.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = VetoPrimary,
                            contentColor = Color.White,
                            disabledContainerColor = VetoIceTeal,
                            disabledContentColor = VetoTextSubtle
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Submit Opinion",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MedicalSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    VetoPremiumCard(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(title = title)
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}
