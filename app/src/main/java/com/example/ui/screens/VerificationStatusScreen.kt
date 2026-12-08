package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.models.DocumentVerificationStatus
import com.example.models.User
import com.example.models.VerificationSubmission
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationStatusScreen(
    user: User,
    submission: VerificationSubmission?,
    onNavigateBack: () -> Unit,
    onRequestVerificationClick: () -> Unit
) {
    val scrollState = rememberScrollState()
    val effectiveStatus = submission?.documentVerificationStatus
        ?: user.documentVerificationStatus

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Verification Status",
                subtitle = "Professional identity & credential review",
                onBack = onNavigateBack,
                backTestTag = "verif_status_back_btn",
                applyStatusBarPadding = true
            )
        },
        containerColor = VetoBackground
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (effectiveStatus) {
                    DocumentVerificationStatus.APPROVED -> {
                        StatusHeroCard(
                            icon = Icons.Filled.Verified,
                            iconColor = VetoPrimary,
                            backgroundColor = VetoIceTeal,
                            title = "Approved Veterinary Credential",
                            subtitle = "Your official identification document has been reviewed and approved (${user.appRole.displayName}).",
                            badgeText = stringResource(id = R.string.verif_status_approved),
                            badgeColor = VetoSuccess
                        )
                    }
                    DocumentVerificationStatus.PENDING -> {
                        StatusHeroCard(
                            icon = Icons.Filled.Pending,
                            iconColor = VetoWarning,
                            backgroundColor = VetoWarningContainer,
                            title = "Verification Pending Human Review",
                            subtitle = "AI pre-screening completed. A VETO Owner or Admin is reviewing your submitted document.",
                            badgeText = stringResource(id = R.string.verif_status_pending),
                            badgeColor = VetoWarning
                        )
                    }
                    DocumentVerificationStatus.NEEDS_RESUBMISSION -> {
                        StatusHeroCard(
                            icon = Icons.Outlined.Refresh,
                            iconColor = VetoWarning,
                            backgroundColor = VetoWarningContainer,
                            title = "Resubmission Requested",
                            subtitle = submission?.rejectionReason?.takeIf { it.isNotBlank() }
                                ?: "Please upload a clearer photo where all ID details are sharply visible.",
                            badgeText = stringResource(id = R.string.verif_status_needs_resubmission),
                            badgeColor = VetoWarning
                        )
                    }
                    DocumentVerificationStatus.REJECTED -> {
                        StatusHeroCard(
                            icon = Icons.Outlined.Warning,
                            iconColor = VetoError,
                            backgroundColor = VetoError.copy(alpha = 0.1f),
                            title = "Verification Rejected",
                            subtitle = submission?.rejectionReason?.takeIf { it.isNotBlank() }
                                ?: "The uploaded document could not be verified as a valid Veterinary Syndicate Card or Veterinary Student ID.",
                            badgeText = stringResource(id = R.string.verif_status_rejected),
                            badgeColor = VetoError
                        )
                    }
                    DocumentVerificationStatus.NOT_SUBMITTED -> {
                        StatusHeroCard(
                            icon = Icons.Outlined.Shield,
                            iconColor = VetoTextSecondary,
                            backgroundColor = VetoSurfaceSubtle,
                            title = "Account Not Verified",
                            subtitle = "Upload your Veterinary Syndicate Card or Faculty Student ID for AI pre-check and Owner/Admin verification.",
                            badgeText = stringResource(id = R.string.verif_status_not_submitted),
                            badgeColor = VetoTextSubtle
                        )
                    }
                }

                // Submission Details Card if present
                if (submission != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Submission & AI Pre-Check Details",
                                style = VetoTypography.sectionHeading,
                                color = VetoPrimary
                            )

                            DetailRow(label = "Document Type", value = submission.documentType.displayName)
                            DetailRow(label = "Applicant Name", value = submission.fullNameOrEntity)
                            DetailRow(
                                label = if (submission.registrationCategory.name == "STUDENT_REGISTRATION") {
                                    "Student Registration Number"
                                } else {
                                    "Professional License / Registration Number"
                                },
                                value = submission.licenseOrRegistrationNumber.ifBlank { "Not provided (Optional)" }
                            )
                            DetailRow(
                                label = "Issuing Organization",
                                value = submission.issuingAuthorityOrCountry.ifBlank { "Not specified" }
                            )
                            if (submission.graduationOrEstablishmentYear.isNotBlank()) {
                                DetailRow(
                                    label = if (submission.registrationCategory.name == "STUDENT_REGISTRATION") {
                                        "Expected Graduation Year"
                                    } else {
                                        "Graduation Year"
                                    },
                                    value = submission.graduationOrEstablishmentYear
                                )
                            }
                            if (submission.suggestedRole != null) {
                                DetailRow(label = "Suggested Role", value = submission.suggestedRole.displayName)
                            }
                            if (submission.confidenceScore > 0.0) {
                                DetailRow(
                                    label = "AI Confidence",
                                    value = "${(submission.confidenceScore * 100).roundToInt()}% (${submission.imageQuality})"
                                )
                            }
                            DetailRow(label = "Submitted", value = submission.submittedTimestamp)

                            if (!submission.rejectionReason.isNullOrBlank()) {
                                HorizontalDivider(color = VetoOutlineVariant)
                                Text(
                                    text = "Reviewer Feedback: ${submission.rejectionReason}",
                                    style = VetoTypography.secondaryDescription,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VetoError
                                )
                            }
                        }
                    }
                }

                // Action Button
                if (effectiveStatus != DocumentVerificationStatus.APPROVED) {
                    Button(
                        onClick = onRequestVerificationClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("start_or_resubmit_verification_btn")
                    ) {
                        Text(
                            text = if (effectiveStatus == DocumentVerificationStatus.NOT_SUBMITTED) {
                                "Start AI Identity Verification"
                            } else {
                                "Upload / Resubmit ID Document"
                            },
                            style = VetoTypography.button,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Perks Section
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Why Get Verified on VETO?",
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading
                        )

                        PerkItem(
                            icon = Icons.Outlined.Verified,
                            title = "Official Verified Badge",
                            description = "Distinguish yourself as a verified veterinarian or veterinary student across cases and comments."
                        )

                        PerkItem(
                            icon = Icons.Outlined.Biotech,
                            title = "Clinical Decision AI Full Access",
                            description = "Gain elevated AI-assisted differential diagnosis and dosing calculation allowances."
                        )

                        PerkItem(
                            icon = Icons.Outlined.Storefront,
                            title = "Trusted Marketplace Seller",
                            description = "Sell medical equipment and surgical supplies with enhanced trust badge ranking."
                        )

                        PerkItem(
                            icon = Icons.Outlined.School,
                            title = "Mentorship & CPD Hosting",
                            description = "Offer surgical and diagnostic mentorship and host accredited CPD workshops."
                        )
                    }
                }

                Text(
                    text = stringResource(id = R.string.login_branding_credit),
                    style = VetoTypography.metadata,
                    color = VetoTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusHeroCard(
    icon: ImageVector,
    iconColor: Color,
    backgroundColor: Color,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, iconColor.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(iconColor.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(32.dp))
            }

            Text(
                text = title,
                style = VetoTypography.cardTitle,
                fontWeight = FontWeight.Bold,
                color = VetoTextHeading,
                textAlign = TextAlign.Center
            )

            Text(
                text = subtitle,
                style = VetoTypography.secondaryDescription,
                color = VetoTextSecondary,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.15f)
            ) {
                Text(
                    text = badgeText,
                    style = VetoTypography.badge,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = VetoTypography.secondaryDescription,
            color = VetoTextSecondary,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = VetoTypography.secondaryDescription,
            fontWeight = FontWeight.Bold,
            color = VetoTextHeading,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f)
        )
    }
}

@Composable
private fun PerkItem(icon: ImageVector, title: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
            Text(text = description, style = VetoTypography.secondaryDescription, color = VetoTextSecondary)
        }
    }
}
