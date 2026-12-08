@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens.verification

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.models.DocumentVerificationStatus
import com.example.models.ImageQualityRating
import com.example.models.SupportedDocumentType
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*
import com.example.ui.viewmodel.VerificationPipelineUiState
import java.io.File
import kotlin.math.roundToInt

/**
 * AI-Assisted Professional Identity Verification Screen.
 *
 * Uses Android Photo Picker (`PickVisualMedia`) and `FileProvider` `TakePicture` (zero storage/camera permissions).
 * Never auto-approves accounts; submits verified pre-screened documents strictly as `PENDING`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalVerificationScreen(
    pipelineState: VerificationPipelineUiState,
    onSelectExpectedDocumentType: (SupportedDocumentType) -> Unit,
    onProcessDocumentBytes: (ByteArray) -> Unit,
    onResetDraft: () -> Unit,
    onSubmitVerification: (
        fullName: String,
        institution: String,
        registrationNumber: String,
        graduationYear: String,
        notes: String
    ) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var fullName by remember(pipelineState.analysis?.extractedName) {
        mutableStateOf(pipelineState.analysis?.extractedName.orEmpty())
    }
    var institution by remember(pipelineState.analysis?.institution) {
        mutableStateOf(pipelineState.analysis?.institution.orEmpty())
    }
    var registrationNumber by remember(pipelineState.analysis?.membershipOrStudentNumber) {
        mutableStateOf(pipelineState.analysis?.membershipOrStudentNumber.orEmpty())
    }
    var graduationYear by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var localPickerError by remember { mutableStateOf<String?>(null) }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = readUriBytesSafely(context, uri)
            if (bytes != null) {
                localPickerError = null
                onProcessDocumentBytes(bytes)
            } else {
                localPickerError = "Unable to read the selected image file."
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val captureUri = pendingCameraUri
        if (success && captureUri != null) {
            val bytes = readUriBytesSafely(context, captureUri)
            if (bytes != null) {
                localPickerError = null
                onProcessDocumentBytes(bytes)
            } else {
                localPickerError = "Captured camera image could not be loaded."
            }
        }
    }

    val canSubmit = !pipelineState.isAnalyzing &&
        !pipelineState.isSubmitting &&
        pipelineState.sanitizedJpegBytes != null &&
        pipelineState.qualityAssessment?.isAcceptable == true &&
        pipelineState.blockingError == null &&
        (pipelineState.analysis?.documentType != SupportedDocumentType.UNKNOWN) &&
        (pipelineState.analysis?.categoryMatched != false) &&
        fullName.isNotBlank()

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = stringResource(id = R.string.verif_screen_title),
                subtitle = stringResource(id = R.string.login_branding_credit),
                onBack = onNavigateBack,
                backTestTag = "verification_back_button",
                applyStatusBarPadding = true
            )
        },
        containerColor = VetoBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Instructional Security Banner
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VetoIceTeal,
                    border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = VetoPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.verif_screen_subtitle),
                                style = VetoTypography.secondaryDescription,
                                color = VetoPrimaryDark,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(id = R.string.verif_ai_guard_notice),
                                style = VetoTypography.caption,
                                color = VetoTextSecondary
                            )
                        }
                    }
                }

                // Step 1: Select Document Type
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.verif_doc_type_label),
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                SupportedDocumentType.VETERINARY_SYNDICATE_CARD to stringResource(id = R.string.verif_doc_syndicate_card),
                                SupportedDocumentType.VETERINARY_STUDENT_ID to stringResource(id = R.string.verif_doc_student_id_card)
                            ).forEach { (docType, label) ->
                                val selected = pipelineState.expectedDocumentType == docType
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectExpectedDocumentType(docType) },
                                    label = {
                                        Text(
                                            text = label,
                                            style = VetoTypography.label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (docType == SupportedDocumentType.VETERINARY_SYNDICATE_CARD) {
                                                Icons.Outlined.Badge
                                            } else {
                                                Icons.Outlined.School
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("doc_type_${docType.name}")
                                )
                            }
                        }

                        // Step 2: Capture or Pick Image
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VetoPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 136.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("pick_gallery_doc_btn")
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.verif_pick_gallery),
                                    style = VetoTypography.compactButton,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Button(
                                onClick = {
                                    val captureUri = createCameraCaptureUri(context)
                                    if (captureUri != null) {
                                        pendingCameraUri = captureUri
                                        cameraLauncher.launch(captureUri)
                                    } else {
                                        localPickerError = "Unable to initialize secure camera capture file."
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 136.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("take_photo_doc_btn")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.verif_take_photo),
                                    style = VetoTypography.compactButton,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Preview & Image Quality Metrics
                pipelineState.previewBitmap?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Selected Verification Document",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 160.dp, max = 240.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VetoSurfaceSubtle)
                            )

                            pipelineState.qualityAssessment?.let { qa ->
                                val qualityColor = when (qa.rating) {
                                    ImageQualityRating.GOOD -> VetoSuccess
                                    ImageQualityRating.ACCEPTABLE -> VetoWarning
                                    ImageQualityRating.POOR -> VetoError
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = qualityColor.copy(alpha = 0.14f),
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    ) {
                                        Text(
                                            text = "Quality: ${qa.rating.name} (${qa.widthPx}×${qa.heightPx})",
                                            style = VetoTypography.badge,
                                            color = qualityColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    TextButton(
                                        onClick = onResetDraft,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = stringResource(id = R.string.verif_retake_btn),
                                            style = VetoTypography.compactButton
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Analyzing Progress
                if (pipelineState.isAnalyzing) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = VetoPrimary,
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = stringResource(id = R.string.verif_analyzing),
                                style = VetoTypography.body,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Blocking Error or AI Service Notice
                val displayedError = localPickerError ?: pipelineState.blockingError ?: pipelineState.aiServiceError
                if (!displayedError.isNullOrBlank()) {
                    val isHardBlock = localPickerError != null || pipelineState.blockingError != null
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isHardBlock) VetoErrorContainer else VetoWarningContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isHardBlock) VetoError.copy(alpha = 0.4f) else VetoWarning.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (isHardBlock) Icons.Filled.ErrorOutline else Icons.Filled.Info,
                                contentDescription = null,
                                tint = if (isHardBlock) VetoError else VetoWarning
                            )
                            Text(
                                text = displayedError,
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextHeading,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // AI Structured Pre-Screening Output Summary + Editable Review Form
                pipelineState.analysis?.let { analysis ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_ai_analysis_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "AI Document Extraction",
                                    style = VetoTypography.sectionHeading,
                                    color = VetoPrimary,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = VetoIceTeal,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                ) {
                                    Text(
                                        text = "${(analysis.confidenceScore * 100).roundToInt()}% confidence",
                                        style = VetoTypography.badge,
                                        color = VetoPrimaryDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Detected Type: ${analysis.documentType.displayName}",
                                style = VetoTypography.secondaryDescription,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading
                            )
                            Text(
                                text = "Suggested Account Role: ${analysis.suggestedRole?.displayName ?: "Requires manual review"}",
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSecondary
                            )
                            Text(
                                text = "Pre-Screen Status: ${DocumentVerificationStatus.PENDING.displayName} (Owner/Admin approval required)",
                                style = VetoTypography.caption,
                                color = VetoWarning,
                                fontWeight = FontWeight.Bold
                            )

                            if (analysis.detectedIssues.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    analysis.detectedIssues.forEach { issue ->
                                        Text(
                                            text = "• $issue",
                                            style = VetoTypography.caption,
                                            color = VetoError
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = VetoOutlineVariant)

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Full Legal Name on ID", style = VetoTypography.inputLabel) },
                                textStyle = VetoTypography.inputText,
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("verif_fullname_input")
                            )

                            val activeDocType = analysis.documentType.takeIf { it != SupportedDocumentType.UNKNOWN }
                                ?: pipelineState.expectedDocumentType
                            val isStudentDoc = activeDocType == SupportedDocumentType.VETERINARY_STUDENT_ID

                            OutlinedTextField(
                                value = registrationNumber,
                                onValueChange = { registrationNumber = it },
                                label = { Text(stringResource(id = R.string.verif_reg_number_label), style = VetoTypography.inputLabel) },
                                placeholder = { Text(stringResource(id = R.string.verif_reg_number_placeholder), style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("verif_number_input")
                            )

                            if (isStudentDoc) {
                                Text(
                                    text = stringResource(id = R.string.verif_student_reg_notice),
                                    style = VetoTypography.caption,
                                    color = VetoTextSecondary
                                )
                            }

                            val orgOptions = listOf(
                                stringResource(id = R.string.verif_org_egyptian_syndicate),
                                stringResource(id = R.string.verif_org_vet_faculty),
                                stringResource(id = R.string.verif_org_other_authority)
                            )
                            Text(
                                text = stringResource(id = R.string.verif_issuing_org_label),
                                style = VetoTypography.label,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                orgOptions.forEachIndexed { idx, orgOption ->
                                    FilterChip(
                                        selected = institution.equals(orgOption, ignoreCase = true),
                                        onClick = { institution = orgOption },
                                        label = {
                                            Text(
                                                text = orgOption,
                                                style = VetoTypography.label
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 44.dp)
                                            .testTag("verif_issuing_org_option_$idx")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = institution,
                                onValueChange = { institution = it },
                                label = { Text(stringResource(id = R.string.verif_issuing_org_label), style = VetoTypography.inputLabel) },
                                textStyle = VetoTypography.inputText,
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("verif_institution_input")
                            )

                            OutlinedTextField(
                                value = graduationYear,
                                onValueChange = { graduationYear = it },
                                label = {
                                    Text(
                                        text = stringResource(
                                            id = if (isStudentDoc) {
                                                R.string.verif_grad_year_student
                                            } else {
                                                R.string.verif_grad_year_graduate
                                            }
                                        ),
                                        style = VetoTypography.inputLabel
                                    )
                                },
                                textStyle = VetoTypography.inputText,
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("verif_graduation_year_input")
                            )

                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Additional Reviewer Notes (Optional)", style = VetoTypography.inputLabel) },
                                textStyle = VetoTypography.inputText,
                                minLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    onSubmitVerification(
                                        fullName,
                                        institution,
                                        registrationNumber,
                                        graduationYear,
                                        notes
                                    )
                                },
                                enabled = canSubmit,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VetoPrimary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("submit_ai_verification_btn")
                            ) {
                                if (pipelineState.isSubmitting) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = stringResource(id = R.string.verif_submit_btn),
                                    style = VetoTypography.button,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Footer Branding
                Text(
                    text = stringResource(id = R.string.login_branding_credit),
                    style = VetoTypography.metadata,
                    color = VetoTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
            }
        }
    }
}

private fun readUriBytesSafely(context: Context, uri: Uri): ByteArray? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.readBytes()
        }
    } catch (_: Throwable) {
        null
    }
}

private fun createCameraCaptureUri(context: Context): Uri? {
    return try {
        val captureDir = File(context.cacheDir, "verification_captures")
        if (!captureDir.exists()) captureDir.mkdirs()
        val file = File(captureDir, "verif_capture_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Throwable) {
        null
    }
}
