package com.example.ui.screens.admin

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.security.RolePermissionMatrix
import com.example.models.DocumentVerificationStatus
import com.example.models.User
import com.example.models.VerificationSubmission
import com.example.ui.components.VetoEmptyState
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminVerificationTab(
    actor: User,
    submissions: List<VerificationSubmission>,
    onLoadPrivateImage: suspend (String) -> Result<ByteArray>,
    onReviewSubmission: (VerificationSubmission, DocumentVerificationStatus, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingOnly by remember { mutableStateOf(true) }
    var reasonDialogTarget by remember { mutableStateOf<Pair<VerificationSubmission, DocumentVerificationStatus>?>(null) }
    var reasonText by remember { mutableStateOf("") }
    var inspectingImageSub by remember { mutableStateOf<VerificationSubmission?>(null) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var imageError by remember { mutableStateOf<String?>(null) }
    var isLoadingImage by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    val displayed = remember(submissions, pendingOnly) {
        if (pendingOnly) {
            submissions.filter { it.documentVerificationStatus == DocumentVerificationStatus.PENDING }
        } else {
            submissions
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_verification_tab")
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = pendingOnly,
                onClick = { pendingOnly = true },
                label = {
                    val count = submissions.count { it.documentVerificationStatus == DocumentVerificationStatus.PENDING }
                    Text("Pending ($count)", style = VetoTypography.caption)
                }
            )
            FilterChip(
                selected = !pendingOnly,
                onClick = { pendingOnly = false },
                label = { Text("All (${submissions.size})", style = VetoTypography.caption) }
            )
        }

        if (displayed.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                VetoEmptyState(
                    title = if (pendingOnly) "Verification queue is clear" else "No verification records yet",
                    message = if (pendingOnly) "All pending practitioner and student credentials have been reviewed." else "Submitted ID cards and licenses will appear here.",
                    icon = Icons.Outlined.VerifiedUser
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayed, key = { it.id }) { sub ->
                    val canReview = RolePermissionMatrix.canReviewTargetSubmission(actor, sub.userId)
                    val isSelfSubmission = actor.id == sub.userId

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verif_queue_card_${sub.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sub.fullNameOrEntity.ifBlank { sub.userId },
                                        style = VetoTypography.cardTitle,
                                        color = VetoTextHeading
                                    )
                                    val regText = sub.licenseOrRegistrationNumber.takeIf { it.isNotBlank() }?.let { num ->
                                        if (sub.isProfessionalLicenseNumber) "License #$num" else "Reg #$num"
                                    } ?: "No registration number provided (Optional)"
                                    Text(
                                        text = "${sub.documentType.displayName} • $regText",
                                        style = VetoTypography.secondaryDescription,
                                        color = VetoPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                StatusChip(
                                    label = sub.documentVerificationStatus.displayName,
                                    color = when (sub.documentVerificationStatus) {
                                        DocumentVerificationStatus.APPROVED -> VetoSuccess
                                        DocumentVerificationStatus.PENDING -> VetoWarning
                                        else -> VetoError
                                    }
                                )
                            }

                            Text(
                                text = "Issuing Organization: ${sub.issuingAuthorityOrCountry.ifBlank { "—" }}" +
                                    (sub.graduationOrEstablishmentYear.takeIf { it.isNotBlank() }?.let { " • Year: $it" } ?: ""),
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSecondary
                            )

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (sub.suggestedRole != null) {
                                    StatusChip("AI Suggests: ${sub.suggestedRole.displayName}", VetoPrimaryDark)
                                }
                                if (sub.confidenceScore > 0.0) {
                                    StatusChip("${(sub.confidenceScore * 100).roundToInt()}% (${sub.imageQuality})", VetoTealAccent)
                                }
                            }

                            if (sub.detectedIssues.isNotEmpty()) {
                                sub.detectedIssues.forEach { issue ->
                                    Text(
                                        text = "• $issue",
                                        style = VetoTypography.caption,
                                        color = VetoError
                                    )
                                }
                            }

                            if (!sub.rejectionReason.isNullOrBlank()) {
                                Text(
                                    text = "Decision note: ${sub.rejectionReason}",
                                    style = VetoTypography.caption,
                                    color = VetoError,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (!sub.storagePath.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        inspectingImageSub = sub
                                        loadedBitmap = null
                                        imageError = null
                                        isLoadingImage = true
                                        coroutineScope.launch {
                                            val res = onLoadPrivateImage(sub.storagePath)
                                            isLoadingImage = false
                                            res.onSuccess { bytes ->
                                                loadedBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                                if (loadedBitmap == null) {
                                                    imageError = "Unable to decode verification document image."
                                                }
                                            }.onFailure { err ->
                                                imageError = err.message ?: "Failed to load protected image."
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("view_private_doc_btn_${sub.id}")
                                ) {
                                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("View Private ID Photo", style = VetoTypography.compactButton)
                                }
                            }

                            if (isSelfSubmission) {
                                Text(
                                    text = "Self-review blocked: another Owner or Admin must review this request.",
                                    style = VetoTypography.caption,
                                    color = VetoError
                                )
                            } else if (canReview) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            onReviewSubmission(sub, DocumentVerificationStatus.APPROVED, null)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = VetoSuccess),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .widthIn(min = 96.dp)
                                            .heightIn(min = 48.dp)
                                            .testTag("approve_verif_btn_${sub.id}")
                                    ) {
                                        Text(stringResource(id = R.string.admin_approve), style = VetoTypography.compactButton, color = Color.White)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            reasonText = ""
                                            reasonDialogTarget = sub to DocumentVerificationStatus.NEEDS_RESUBMISSION
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoWarning),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .widthIn(min = 96.dp)
                                            .heightIn(min = 48.dp)
                                            .testTag("resubmit_verif_btn_${sub.id}")
                                    ) {
                                        Text("Resubmit", style = VetoTypography.compactButton)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            reasonText = ""
                                            reasonDialogTarget = sub to DocumentVerificationStatus.REJECTED
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoError),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .widthIn(min = 96.dp)
                                            .heightIn(min = 48.dp)
                                            .testTag("reject_verif_btn_${sub.id}")
                                    ) {
                                        Text(stringResource(id = R.string.admin_reject), style = VetoTypography.compactButton)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Mandatory Rejection / Resubmission Reason Dialog
    reasonDialogTarget?.let { (sub, decision) ->
        AlertDialog(
            onDismissRequest = { reasonDialogTarget = null },
            containerColor = VetoCardBackground,
            title = {
                Text(
                    text = if (decision == DocumentVerificationStatus.REJECTED) {
                        "Reject Verification"
                    } else {
                        "Request Document Resubmission"
                    },
                    style = VetoTypography.sectionHeading
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Provide a clear reason visible to the applicant:", style = VetoTypography.secondaryDescription)
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Reason (Required)", style = VetoTypography.inputLabel) },
                        textStyle = VetoTypography.inputText,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rejection_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewSubmission(sub, decision, reasonText.trim())
                        reasonDialogTarget = null
                    },
                    enabled = reasonText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (decision == DocumentVerificationStatus.REJECTED) VetoError else VetoWarning
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Submit Decision", style = VetoTypography.compactButton, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { reasonDialogTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", style = VetoTypography.compactButton)
                }
            }
        )
    }

    // Protected Private ID Photo Viewer Dialog
    inspectingImageSub?.let { sub ->
        AlertDialog(
            onDismissRequest = { inspectingImageSub = null },
            containerColor = VetoCardBackground,
            title = { Text("Protected ID: ${sub.fullNameOrEntity}", style = VetoTypography.sectionHeading) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 320.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VetoSurfaceSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoadingImage -> CircularProgressIndicator(color = VetoPrimary)
                        imageError != null -> Text(imageError!!, style = VetoTypography.secondaryDescription, color = VetoError, modifier = Modifier.padding(16.dp))
                        loadedBitmap != null -> Image(
                            bitmap = loadedBitmap!!.asImageBitmap(),
                            contentDescription = "Applicant ID Document",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { inspectingImageSub = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", style = VetoTypography.compactButton)
                }
            }
        )
    }
}
