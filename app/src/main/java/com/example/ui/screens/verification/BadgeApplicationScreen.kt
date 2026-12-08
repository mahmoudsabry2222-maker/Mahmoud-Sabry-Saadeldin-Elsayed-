@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens.verification

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.models.BadgeApplicationKind
import com.example.models.BadgeSanitizer
import com.example.models.ProfessionalBadgeType
import com.example.models.SupportedDocumentType
import com.example.models.User
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*
import com.example.ui.viewmodel.VerificationPipelineUiState
import java.io.File
import kotlin.math.roundToInt

/**
 * Unified Professional Badge Application & Distinguished Nomination Screen.
 *
 * Supports:
 * - VERIFIED_VETERINARIAN (Syndicate Card)
 * - UNIVERSITY_FACULTY (Staff ID / Employment Letter / Appointment Doc -> institution, faculty, dept, position)
 * - VERIFIED_SPECIALIST (Specialty / Board Certificate -> explicit narrow specialty, blocks overbroad claims)
 * - DISTINGUISHED_PROFESSIONAL (Self-Application or Peer Nomination)
 *
 * Invariant: AI never grants or revokes badges; submissions enter strictly as PENDING for human review.
 */
@Composable
fun BadgeApplicationScreen(
    currentUser: User,
    initialBadgeType: ProfessionalBadgeType,
    initialNominationTarget: User? = null,
    colleagueCandidates: List<User> = emptyList(),
    pipelineState: VerificationPipelineUiState,
    onSelectExpectedDocumentType: (SupportedDocumentType) -> Unit,
    onProcessDocumentBytes: (ByteArray) -> Unit,
    onResetDraft: () -> Unit,
    onSubmit: (
        badgeType: ProfessionalBadgeType,
        applicationKind: BadgeApplicationKind,
        targetUid: String,
        targetName: String,
        institution: String,
        faculty: String,
        department: String,
        academicPosition: String,
        specialty: String,
        achievementSummary: String,
        nominationRationale: String,
        credentialNumberOrCode: String
    ) -> Unit,
    onNavigateBack: () -> Unit
) {
    BackHandler { onNavigateBack() }

    val context = LocalContext.current
    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")

    var selectedBadgeType by remember(initialBadgeType, initialNominationTarget) {
        mutableStateOf(
            if (initialNominationTarget != null) ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL
            else initialBadgeType
        )
    }
    var applicationKind by remember(initialNominationTarget) {
        mutableStateOf(
            if (initialNominationTarget != null) BadgeApplicationKind.NOMINATION
            else BadgeApplicationKind.SELF_APPLICATION
        )
    }
    var selectedTargetUid by remember(initialNominationTarget, currentUser.id) {
        mutableStateOf(initialNominationTarget?.id ?: currentUser.id)
    }
    var selectedTargetName by remember(initialNominationTarget, currentUser.name) {
        mutableStateOf(initialNominationTarget?.name ?: currentUser.name)
    }

    var institution by remember(pipelineState.analysis?.institution) {
        mutableStateOf(pipelineState.analysis?.institution.orEmpty())
    }
    var faculty by remember(pipelineState.analysis?.faculty) {
        mutableStateOf(pipelineState.analysis?.faculty.orEmpty())
    }
    var department by remember(pipelineState.analysis?.department) {
        mutableStateOf(pipelineState.analysis?.department.orEmpty())
    }
    var academicPosition by remember(pipelineState.analysis?.academicPosition) {
        mutableStateOf(pipelineState.analysis?.academicPosition.orEmpty())
    }
    var specialty by remember(pipelineState.analysis?.verifiedSpecialty) {
        mutableStateOf(pipelineState.analysis?.verifiedSpecialty.orEmpty())
    }
    var achievementSummary by remember(pipelineState.analysis?.achievementSummary) {
        mutableStateOf(pipelineState.analysis?.achievementSummary.orEmpty())
    }
    var nominationRationale by remember { mutableStateOf("") }
    var credentialNumber by remember(pipelineState.analysis?.membershipOrStudentNumber) {
        mutableStateOf(pipelineState.analysis?.membershipOrStudentNumber.orEmpty())
    }
    var localPickerError by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val availableColleagues = remember(colleagueCandidates, currentUser.id) {
        colleagueCandidates.filter { it.id.isNotBlank() && it.id != currentUser.id }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = readBadgeUriBytes(context, uri)
            if (bytes != null) {
                localPickerError = null
                onProcessDocumentBytes(bytes)
            } else {
                localPickerError = if (isArabic) "تعذر قراءة ملف الصورة المحدد." else "Unable to read the selected image file."
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val captureUri = pendingCameraUri
        if (success && captureUri != null) {
            val bytes = readBadgeUriBytes(context, captureUri)
            if (bytes != null) {
                localPickerError = null
                onProcessDocumentBytes(bytes)
            } else {
                localPickerError = if (isArabic) "تعذر تحميل الصورة الملتقطة." else "Captured camera image could not be loaded."
            }
        }
    }

    val overbroadSpecialtyError = selectedBadgeType == ProfessionalBadgeType.VERIFIED_SPECIALIST &&
        specialty.isNotBlank() &&
        BadgeSanitizer.isOverbroadSpecialtyClaim(specialty)

    val isEvidenceRequired = selectedBadgeType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL ||
        applicationKind == BadgeApplicationKind.SELF_APPLICATION

    val hasValidEvidence = !isEvidenceRequired ||
        (pipelineState.sanitizedJpegBytes != null && pipelineState.qualityAssessment?.isAcceptable == true)

    val canSubmit = !pipelineState.isAnalyzing &&
        !pipelineState.isSubmitting &&
        pipelineState.blockingError == null &&
        pipelineState.analysis?.isSuspectedFabricated != true &&
        hasValidEvidence &&
        !overbroadSpecialtyError &&
        when (selectedBadgeType) {
            ProfessionalBadgeType.VERIFIED_VETERINARIAN -> true
            ProfessionalBadgeType.UNIVERSITY_FACULTY -> institution.isNotBlank()
            ProfessionalBadgeType.VERIFIED_SPECIALIST -> specialty.isNotBlank() && !overbroadSpecialtyError
            ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL -> {
                if (applicationKind == BadgeApplicationKind.NOMINATION) {
                    selectedTargetUid.isNotBlank() && selectedTargetUid != currentUser.id && nominationRationale.isNotBlank()
                } else {
                    achievementSummary.isNotBlank()
                }
            }
        }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = if (applicationKind == BadgeApplicationKind.NOMINATION) {
                    stringResource(id = R.string.badge_nomination_title)
                } else {
                    stringResource(id = R.string.badge_application_title)
                },
                subtitle = selectedBadgeType.localizedTitle(isArabic),
                onBack = onNavigateBack,
                backTestTag = "badge_app_back_btn",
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
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .testTag("badge_application_screen"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Bilingual AI Guard Notice
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VetoIceTeal,
                    border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = VetoPrimary)
                        Text(
                            text = stringResource(id = R.string.badge_ai_guard_notice),
                            style = VetoTypography.caption,
                            color = VetoPrimaryDark,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Badge Type Selector (unless pre-locked to peer nomination)
                if (initialNominationTarget == null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isArabic) "اختر نوع الشارة المهنية" else "Select Professional Badge Type",
                                style = VetoTypography.label,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProfessionalBadgeType.entries.forEach { bType ->
                                    FilterChip(
                                        selected = selectedBadgeType == bType,
                                        onClick = {
                                            selectedBadgeType = bType
                                            if (bType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
                                                applicationKind = BadgeApplicationKind.SELF_APPLICATION
                                                selectedTargetUid = currentUser.id
                                                selectedTargetName = currentUser.name
                                            }
                                            onResetDraft()
                                            onSelectExpectedDocumentType(defaultDocTypeForBadge(bType))
                                        },
                                        label = {
                                            Text(
                                                text = bType.localizedTitle(isArabic),
                                                style = VetoTypography.caption
                                            )
                                        },
                                        modifier = Modifier.testTag("select_badge_type_${bType.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Application Mode for Distinguished Professional (Self vs Nomination)
                if (selectedBadgeType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isArabic) "نوع الطلب" else "Submission Path",
                                style = VetoTypography.label,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = applicationKind == BadgeApplicationKind.SELF_APPLICATION,
                                    onClick = {
                                        applicationKind = BadgeApplicationKind.SELF_APPLICATION
                                        selectedTargetUid = currentUser.id
                                        selectedTargetName = currentUser.name
                                    },
                                    label = { Text(if (isArabic) "تقديم شخصي" else "Self Application", style = VetoTypography.caption) },
                                    modifier = Modifier.testTag("distinguished_mode_self")
                                )
                                FilterChip(
                                    selected = applicationKind == BadgeApplicationKind.NOMINATION,
                                    onClick = {
                                        applicationKind = BadgeApplicationKind.NOMINATION
                                        val firstPeer = initialNominationTarget ?: availableColleagues.firstOrNull()
                                        if (firstPeer != null) {
                                            selectedTargetUid = firstPeer.id
                                            selectedTargetName = firstPeer.name
                                        } else if (selectedTargetUid == currentUser.id) {
                                            selectedTargetUid = ""
                                            selectedTargetName = ""
                                        }
                                    },
                                    label = { Text(if (isArabic) "ترشيح زميل" else "Peer Nomination", style = VetoTypography.caption) },
                                    modifier = Modifier.testTag("distinguished_mode_nomination")
                                )
                            }

                            if (applicationKind == BadgeApplicationKind.NOMINATION) {
                                if (availableColleagues.isNotEmpty()) {
                                    Text(
                                        text = if (isArabic) "اختر الزميل المرشح" else "Select Colleague to Nominate",
                                        style = VetoTypography.caption,
                                        color = VetoTextSecondary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        availableColleagues.take(8).forEach { colleague ->
                                            FilterChip(
                                                selected = selectedTargetUid == colleague.id,
                                                onClick = {
                                                    selectedTargetUid = colleague.id
                                                    selectedTargetName = colleague.name
                                                },
                                                label = { Text(colleague.name, style = VetoTypography.caption) }
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = selectedTargetName,
                                    onValueChange = { selectedTargetName = it },
                                    label = { Text(if (isArabic) "اسم الزميل المرشح" else "Nominee Full Name") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = selectedTargetUid,
                                    onValueChange = { selectedTargetUid = it },
                                    label = { Text(if (isArabic) "معرف الزميل (UID)" else "Nominee User ID (UID)") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("nominee_uid_input")
                                )
                            }
                        }
                    }
                }

                // Supporting Document Capture / Upload (Photo Picker + Camera)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isArabic) "المستند الداعم (يُحفظ بسرية)" else "Supporting Evidence (Private Storage)",
                            style = VetoTypography.label,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextHeading
                        )

                        if (selectedBadgeType == ProfessionalBadgeType.UNIVERSITY_FACULTY) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    SupportedDocumentType.UNIVERSITY_STAFF_ID,
                                    SupportedDocumentType.UNIVERSITY_EMPLOYMENT_LETTER,
                                    SupportedDocumentType.INSTITUTIONAL_APPOINTMENT_DOCUMENT
                                ).forEach { docType ->
                                    FilterChip(
                                        selected = pipelineState.expectedDocumentType == docType,
                                        onClick = { onSelectExpectedDocumentType(docType) },
                                        label = {
                                            Text(
                                                if (isArabic) docType.displayNameAr else docType.displayName,
                                                style = VetoTypography.caption
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("badge_pick_gallery_btn")
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(id = R.string.verif_pick_gallery), style = VetoTypography.compactButton)
                            }
                            OutlinedButton(
                                onClick = {
                                    val captureUri = createBadgeCaptureUri(context)
                                    if (captureUri != null) {
                                        pendingCameraUri = captureUri
                                        cameraLauncher.launch(captureUri)
                                    } else {
                                        localPickerError = if (isArabic) "تعذر تجهيز الكاميرا." else "Unable to prepare camera capture."
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("badge_take_photo_btn")
                            ) {
                                Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(id = R.string.verif_take_photo), style = VetoTypography.compactButton)
                            }
                        }

                        if (pipelineState.isAnalyzing) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = VetoPrimary, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(stringResource(id = R.string.verif_analyzing), style = VetoTypography.caption, color = VetoPrimary)
                            }
                        }

                        pipelineState.previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Document Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VetoSurfaceSubtle)
                            )
                        }

                        pipelineState.analysis?.let { analysis ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (analysis.isSuspectedFabricated) VetoErrorContainer else VetoSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${if (isArabic) "الفحص الأولي بالذكاء الاصطناعي" else "AI Pre-Screening"}: ${(analysis.confidenceScore * 100).roundToInt()}% (${analysis.imageQuality})",
                                        style = VetoTypography.caption,
                                        fontWeight = FontWeight.Bold,
                                        color = if (analysis.isSuspectedFabricated) VetoOnErrorContainer else VetoPrimaryDark
                                    )
                                    analysis.tamperOrFabricationWarnings.forEach { warn ->
                                        Text("• $warn", style = VetoTypography.caption, color = VetoError)
                                    }
                                    analysis.detectedIssues.forEach { issue ->
                                        Text("• $issue", style = VetoTypography.caption, color = VetoError)
                                    }
                                }
                            }
                        }

                        val activeError = localPickerError ?: pipelineState.blockingError ?: pipelineState.aiServiceError
                        if (!activeError.isNullOrBlank()) {
                            Text(
                                text = activeError,
                                style = VetoTypography.caption,
                                color = VetoError,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Badge-Specific Structured Fields
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isArabic) "بيانات الاعتماد" else "Credential Details",
                            style = VetoTypography.label,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextHeading
                        )

                        if (selectedBadgeType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
                            OutlinedTextField(
                                value = institution,
                                onValueChange = { institution = it },
                                label = { Text(stringResource(id = R.string.badge_issuing_authority)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_institution_input")
                            )
                        }

                        if (selectedBadgeType == ProfessionalBadgeType.UNIVERSITY_FACULTY) {
                            OutlinedTextField(
                                value = faculty,
                                onValueChange = { faculty = it },
                                label = { Text(stringResource(id = R.string.badge_faculty_label)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_faculty_input")
                            )
                            OutlinedTextField(
                                value = department,
                                onValueChange = { department = it },
                                label = { Text(stringResource(id = R.string.badge_department_label)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_department_input")
                            )
                            OutlinedTextField(
                                value = academicPosition,
                                onValueChange = { academicPosition = it },
                                label = { Text(stringResource(id = R.string.badge_academic_position_label)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_position_input")
                            )
                        }

                        if (selectedBadgeType == ProfessionalBadgeType.VERIFIED_SPECIALIST) {
                            OutlinedTextField(
                                value = specialty,
                                onValueChange = { specialty = it },
                                isError = overbroadSpecialtyError,
                                label = { Text(stringResource(id = R.string.badge_verified_specialty_label)) },
                                supportingText = {
                                    Text(
                                        text = if (overbroadSpecialtyError) {
                                            if (isArabic) "يرجى إدخال تخصص بيطري دقيق ومحدد (لا تُقبل التخصصات العامة المطلقة)."
                                            else "Specify an exact narrow specialty (e.g., Veterinary Cardiology); overbroad claims are blocked."
                                        } else {
                                            if (isArabic) "يتم التحقق من هذا التخصص المحدد فقط دون تعميم."
                                            else "Only this explicitly verified specialty will be displayed publicly."
                                        },
                                        color = if (overbroadSpecialtyError) VetoError else VetoTextSubtle
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_specialty_input")
                            )
                        }

                        if (selectedBadgeType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
                            OutlinedTextField(
                                value = achievementSummary,
                                onValueChange = { achievementSummary = it },
                                minLines = 3,
                                label = { Text(stringResource(id = R.string.badge_criteria_label)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_achievement_input")
                            )
                            if (applicationKind == BadgeApplicationKind.NOMINATION) {
                                OutlinedTextField(
                                    value = nominationRationale,
                                    onValueChange = { nominationRationale = it },
                                    minLines = 3,
                                    label = { Text(stringResource(id = R.string.badge_rationale_label)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("badge_nomination_rationale_input")
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = credentialNumber,
                                onValueChange = { credentialNumber = it },
                                label = {
                                    Text(
                                        if (isArabic) "رقم القيد / الشهادة (خاص بالمراجعين فقط)"
                                        else "Credential / ID Number (Private to reviewers only)"
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_credential_number_input")
                            )
                        }

                        Button(
                            onClick = {
                                onSubmit(
                                    selectedBadgeType,
                                    applicationKind,
                                    selectedTargetUid,
                                    selectedTargetName,
                                    institution,
                                    faculty,
                                    department,
                                    academicPosition,
                                    specialty,
                                    achievementSummary,
                                    nominationRationale,
                                    credentialNumber
                                )
                            },
                            enabled = canSubmit,
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("submit_badge_application_btn")
                        ) {
                            if (pipelineState.isSubmitting) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (applicationKind == BadgeApplicationKind.NOMINATION) {
                                    stringResource(id = R.string.badge_submit_nomination)
                                } else {
                                    stringResource(id = R.string.badge_submit_application)
                                },
                                style = VetoTypography.button,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun defaultDocTypeForBadge(type: ProfessionalBadgeType): SupportedDocumentType {
    return when (type) {
        ProfessionalBadgeType.VERIFIED_VETERINARIAN -> SupportedDocumentType.VETERINARY_SYNDICATE_CARD
        ProfessionalBadgeType.UNIVERSITY_FACULTY -> SupportedDocumentType.UNIVERSITY_STAFF_ID
        ProfessionalBadgeType.VERIFIED_SPECIALIST -> SupportedDocumentType.SPECIALTY_BOARD_CERTIFICATE
        ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL -> SupportedDocumentType.DISTINCTION_ACHIEVEMENT_PORTFOLIO
    }
}

private fun readBadgeUriBytes(context: Context, uri: Uri): ByteArray? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } catch (_: Throwable) {
        null
    }
}

private fun createBadgeCaptureUri(context: Context): Uri? {
    return try {
        val captureDir = File(context.cacheDir, "verification_captures")
        if (!captureDir.exists()) captureDir.mkdirs()
        val file = File(captureDir, "badge_capture_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Throwable) {
        null
    }
}
