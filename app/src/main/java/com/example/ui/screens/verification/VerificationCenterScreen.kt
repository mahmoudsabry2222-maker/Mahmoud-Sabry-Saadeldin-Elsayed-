@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens.verification

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.security.RolePermissionMatrix
import com.example.data.backend.BadgeFieldOverrides
import com.example.models.BadgeApplication
import com.example.models.BadgeApplicationKind
import com.example.models.BadgeAuditEntry
import com.example.models.BadgeLifecycleOperation
import com.example.models.BadgeSanitizer
import com.example.models.Permission
import com.example.models.PrivateBadgeEvidenceRef
import com.example.models.ProfessionalBadgeStatus
import com.example.models.ProfessionalBadgeType
import com.example.models.User
import com.example.ui.components.VetoBrandHeader
import com.example.ui.components.VetoEmptyState
import com.example.ui.screens.admin.StatusChip
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private enum class VerificationCenterTab(val titleEn: String, val titleAr: String) {
    FACULTY_AND_SPECIALIST("Faculty & Specialists", "هيئة التدريس والأخصائيون"),
    DISTINGUISHED_COMMITTEE("Distinguished Committee", "لجنة التميز"),
    AUDIT_LOGS("Badge Audit Log", "سجل التدقيق"),
    GOVERNANCE_ROLES("Badge Governance (Owner)", "صلاحيات المراجعة")
}

/**
 * Separated Professional Verification Center.
 *
 * Security & Separation of Duties:
 * - Ordinary ADMIN without badgeReviewer / distinguishedCommittee claims has NO access.
 * - Badge Reviewers can ONLY view & review VERIFIED_VETERINARIAN, UNIVERSITY_FACULTY, VERIFIED_SPECIALIST.
 * - Distinguished Committee members can ONLY view & review DISTINGUISHED_PROFESSIONAL.
 * - Anti-self-approval is enforced before any review action is enabled.
 * - Reviewers can correct/override extracted fields before approval; Reject / More Evidence / Suspend /
 *   Expire / Revoke require a non-blank reason saved to the immutable audit trail.
 */
@Composable
fun VerificationCenterScreen(
    actor: User,
    applications: List<BadgeApplication>,
    auditLogs: List<BadgeAuditEntry>,
    directoryUsers: List<User>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onReviewOrManageBadge: (
        applicationId: String?,
        targetUid: String,
        badgeType: ProfessionalBadgeType,
        badgeId: String?,
        operation: BadgeLifecycleOperation,
        reason: String,
        overrides: BadgeFieldOverrides,
        expectedReviewVersion: Long?,
        internalNotes: String?
    ) -> Unit,
    onManageGovernanceRole: (targetUid: String, badgeReviewer: Boolean?, distinguishedCommittee: Boolean?) -> Unit,
    onLoadPrivateEvidenceMeta: suspend (applicationId: String) -> Result<PrivateBadgeEvidenceRef?>,
    onLoadPrivateEvidenceImage: suspend (storagePath: String) -> Result<ByteArray>,
    onNavigateBack: () -> Unit
) {
    BackHandler { onNavigateBack() }

    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
    val hasAccess = RolePermissionMatrix.canAccessVerificationCenter(actor)

    if (!hasAccess) {
        Scaffold(
            topBar = {
                VetoBrandHeader(
                    title = stringResource(id = R.string.verification_center_title),
                    onBack = onNavigateBack,
                    applyStatusBarPadding = true
                )
            },
            containerColor = VetoBackground
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(24.dp)
                    .testTag("verification_center_access_denied"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.verification_center_access_denied),
                    style = VetoTypography.body,
                    color = VetoError,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val allowedTabs = remember(actor) {
        buildList {
            if (RolePermissionMatrix.hasPermission(actor, Permission.REVIEW_FACULTY_AND_SPECIALIST_BADGES)) {
                add(VerificationCenterTab.FACULTY_AND_SPECIALIST)
            }
            if (RolePermissionMatrix.hasPermission(actor, Permission.REVIEW_DISTINGUISHED_BADGES)) {
                add(VerificationCenterTab.DISTINGUISHED_COMMITTEE)
            }
            add(VerificationCenterTab.AUDIT_LOGS)
            if (RolePermissionMatrix.canManageBadgeGovernanceRoles(actor)) {
                add(VerificationCenterTab.GOVERNANCE_ROLES)
            }
        }
    }

    var selectedTab by remember(allowedTabs) {
        mutableStateOf(allowedTabs.firstOrNull() ?: VerificationCenterTab.AUDIT_LOGS)
    }

    var reasonDialogState by remember {
        mutableStateOf<Triple<BadgeApplication, BadgeLifecycleOperation, BadgeFieldOverrides>?>(null)
    }
    var reasonInput by remember { mutableStateOf("") }

    var evidencePreviewApp by remember { mutableStateOf<BadgeApplication?>(null) }
    var evidenceMeta by remember { mutableStateOf<PrivateBadgeEvidenceRef?>(null) }
    var evidenceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var evidenceLoading by remember { mutableStateOf(false) }
    var evidenceError by remember { mutableStateOf<String?>(null) }

    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = stringResource(id = R.string.verification_center_title),
                subtitle = stringResource(id = R.string.verification_center_subtitle),
                onBack = onNavigateBack,
                backTestTag = "verification_center_back_btn",
                applyStatusBarPadding = true,
                trailingActions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("verification_center_refresh_btn")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                }
            )
        },
        containerColor = VetoBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("verification_center_screen")
        ) {
            if (isLoading) {
                LinearProgressIndicator(color = VetoPrimary, modifier = Modifier.fillMaxWidth())
            }

            // Tab Strip
            ScrollableTabRow(
                selectedTabIndex = allowedTabs.indexOf(selectedTab).coerceAtLeast(0),
                containerColor = VetoCardBackground,
                contentColor = VetoPrimary,
                edgePadding = 12.dp
            ) {
                allowedTabs.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        modifier = Modifier.testTag("verif_center_tab_${tab.name.lowercase()}"),
                        text = {
                            Text(
                                text = if (isArabic) tab.titleAr else tab.titleEn,
                                style = VetoTypography.compactButton,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                VerificationCenterTab.FACULTY_AND_SPECIALIST -> {
                    val queue = remember(applications) {
                        applications.filter { it.badgeType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL }
                    }
                    BadgeReviewQueueList(
                        actor = actor,
                        applications = queue,
                        isArabic = isArabic,
                        onInspectEvidence = { app ->
                            evidencePreviewApp = app
                            evidenceMeta = null
                            evidenceBitmap = null
                            evidenceError = null
                            evidenceLoading = true
                            coroutineScope.launch {
                                val metaRes = onLoadPrivateEvidenceMeta(app.id)
                                val meta = metaRes.getOrNull()
                                evidenceMeta = meta
                                val path = meta?.storagePath?.takeIf { it.isNotBlank() } ?: app.privateStoragePath
                                if (path.isNotBlank()) {
                                    val imgRes = onLoadPrivateEvidenceImage(path)
                                    imgRes.onSuccess { bytes ->
                                        evidenceBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        if (evidenceBitmap == null) evidenceError = "Unable to decode private image."
                                    }.onFailure { err ->
                                        evidenceError = err.message ?: "Unable to load private evidence."
                                    }
                                } else {
                                    evidenceError = metaRes.exceptionOrNull()?.message
                                }
                                evidenceLoading = false
                            }
                        },
                        onAction = { app, op, overrides ->
                            if (op.requiresMandatoryReason) {
                                reasonInput = ""
                                reasonDialogState = Triple(app, op, overrides)
                            } else {
                                onReviewOrManageBadge(
                                    app.id,
                                    app.targetUid,
                                    app.badgeType,
                                    app.linkedBadgeId,
                                    op,
                                    "",
                                    overrides,
                                    app.reviewVersion,
                                    null
                                )
                            }
                        }
                    )
                }

                VerificationCenterTab.DISTINGUISHED_COMMITTEE -> {
                    val queue = remember(applications) {
                        applications.filter { it.badgeType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL }
                    }
                    BadgeReviewQueueList(
                        actor = actor,
                        applications = queue,
                        isArabic = isArabic,
                        onInspectEvidence = { app ->
                            evidencePreviewApp = app
                            evidenceMeta = null
                            evidenceBitmap = null
                            evidenceError = null
                            evidenceLoading = true
                            coroutineScope.launch {
                                val metaRes = onLoadPrivateEvidenceMeta(app.id)
                                val meta = metaRes.getOrNull()
                                evidenceMeta = meta
                                val path = meta?.storagePath?.takeIf { it.isNotBlank() } ?: app.privateStoragePath
                                if (path.isNotBlank()) {
                                    val imgRes = onLoadPrivateEvidenceImage(path)
                                    imgRes.onSuccess { bytes ->
                                        evidenceBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    }.onFailure { err ->
                                        evidenceError = err.message
                                    }
                                }
                                evidenceLoading = false
                            }
                        },
                        onAction = { app, op, overrides ->
                            if (op.requiresMandatoryReason) {
                                reasonInput = ""
                                reasonDialogState = Triple(app, op, overrides)
                            } else {
                                onReviewOrManageBadge(
                                    app.id,
                                    app.targetUid,
                                    app.badgeType,
                                    app.linkedBadgeId,
                                    op,
                                    overrides.decisionRationale ?: "",
                                    overrides,
                                    app.reviewVersion,
                                    null
                                )
                            }
                        }
                    )
                }

                VerificationCenterTab.AUDIT_LOGS -> {
                    BadgeAuditLogList(auditLogs = auditLogs, isArabic = isArabic)
                }

                VerificationCenterTab.GOVERNANCE_ROLES -> {
                    OwnerBadgeGovernancePanel(
                        actor = actor,
                        users = directoryUsers,
                        onManageGovernanceRole = onManageGovernanceRole
                    )
                }
            }
        }
    }

    // Mandatory Reason Dialog for Reject / More Evidence / Suspend / Expire / Revoke
    reasonDialogState?.let { (app, operation, overrides) ->
        AlertDialog(
            onDismissRequest = { reasonDialogState = null },
            containerColor = VetoCardBackground,
            title = {
                Text(
                    text = "${operation.localizedLabel(isArabic)} • ${stringResource(id = R.string.badge_mandatory_reason_title)}",
                    style = VetoTypography.sectionHeading
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = app.targetName.ifBlank { app.targetUid },
                        style = VetoTypography.label,
                        color = VetoPrimary
                    )
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it },
                        placeholder = { Text(stringResource(id = R.string.badge_mandatory_reason_hint)) },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("badge_decision_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewOrManageBadge(
                            app.id,
                            app.targetUid,
                            app.badgeType,
                            app.linkedBadgeId,
                            operation,
                            reasonInput.trim(),
                            overrides,
                            app.reviewVersion,
                            null
                        )
                        reasonDialogState = null
                    },
                    enabled = reasonInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (isArabic) "تأكيد" else "Confirm", style = VetoTypography.compactButton, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { reasonDialogState = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(id = R.string.action_close), style = VetoTypography.compactButton)
                }
            }
        )
    }

    // Private Evidence Dialog (Authorized Badge Reviewers & Committee Only)
    evidencePreviewApp?.let { app ->
        AlertDialog(
            onDismissRequest = { evidencePreviewApp = null },
            containerColor = VetoCardBackground,
            title = {
                Text(
                    text = "Private Evidence: ${app.targetName.ifBlank { app.targetUid }}",
                    style = VetoTypography.cardTitle
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    evidenceMeta?.let { meta ->
                        if (meta.redactedCredentialPreview.isNotBlank()) {
                            Text("Credential Ref: ${meta.redactedCredentialPreview}", style = VetoTypography.caption)
                        }
                        if (meta.aiExtractedRawSummary.isNotBlank()) {
                            Text("AI Summary: ${meta.aiExtractedRawSummary}", style = VetoTypography.caption)
                        }
                        if (meta.tamperFlags.isNotEmpty()) {
                            Text("Tamper Flags: ${meta.tamperFlags.joinToString()}", style = VetoTypography.caption, color = VetoError)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 280.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VetoSurfaceSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            evidenceLoading -> CircularProgressIndicator(color = VetoPrimary)
                            evidenceBitmap != null -> Image(
                                bitmap = evidenceBitmap!!.asImageBitmap(),
                                contentDescription = "Private Supporting Document",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                            !evidenceError.isNullOrBlank() -> Text(
                                text = evidenceError!!,
                                style = VetoTypography.caption,
                                color = VetoError,
                                modifier = Modifier.padding(12.dp)
                            )
                            else -> Text(
                                text = if (isArabic) "لا توجد صورة مرفقة." else "No attached document image.",
                                style = VetoTypography.caption,
                                color = VetoTextSecondary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { evidencePreviewApp = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(id = R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun BadgeReviewQueueList(
    actor: User,
    applications: List<BadgeApplication>,
    isArabic: Boolean,
    onInspectEvidence: (BadgeApplication) -> Unit,
    onAction: (BadgeApplication, BadgeLifecycleOperation, BadgeFieldOverrides) -> Unit
) {
    if (applications.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            VetoEmptyState(
                title = if (isArabic) "لا توجد طلبات شارات حالياً" else "No badge applications in queue",
                message = if (isArabic) "ستظهر طلبات الاعتماد والترشيحات الجديدة هنا للمراجعة." else "New professional distinction and specialist applications will appear here for review.",
                icon = Icons.Outlined.WorkspacePremium,
                modifier = Modifier.widthIn(max = 560.dp)
            )
        }
        return
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .fillMaxHeight(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(applications, key = { it.id }) { app ->
                BadgeApplicationReviewCard(
                    actor = actor,
                    app = app,
                    isArabic = isArabic,
                    onInspectEvidence = { onInspectEvidence(app) },
                    onAction = { op, overrides -> onAction(app, op, overrides) }
                )
            }
        }
    }
}

@Composable
private fun BadgeApplicationReviewCard(
    actor: User,
    app: BadgeApplication,
    isArabic: Boolean,
    onInspectEvidence: () -> Unit,
    onAction: (BadgeLifecycleOperation, BadgeFieldOverrides) -> Unit
) {
    val isSelfLocked = RolePermissionMatrix.isSelfBadgeInvolvement(actor, app.targetUid, app.applicantUid, app.nominatorUid)
    val canManage = RolePermissionMatrix.canManageBadgeLifecycle(actor, app.badgeType, app.targetUid, app.applicantUid, app.nominatorUid)
    val canViewPrivate = RolePermissionMatrix.canViewPrivateBadgeEvidence(actor)

    var editInstitution by remember(app.id, app.updatedAtMillis) { mutableStateOf(app.effectiveInstitution()) }
    var editFaculty by remember(app.id, app.updatedAtMillis) { mutableStateOf(app.effectiveFaculty()) }
    var editDepartment by remember(app.id, app.updatedAtMillis) { mutableStateOf(app.effectiveDepartment()) }
    var editPosition by remember(app.id, app.updatedAtMillis) { mutableStateOf(app.effectiveAcademicPosition()) }
    var editSpecialty by remember(app.id, app.updatedAtMillis) { mutableStateOf(app.effectiveSpecialty()) }
    var editRationale by remember(app.id, app.updatedAtMillis) { mutableStateOf(app.decisionRationale ?: app.nominationRationale) }
    var isEditingOverrides by remember { mutableStateOf(false) }

    val overrides = BadgeFieldOverrides(
        institution = editInstitution.takeIf { it.isNotBlank() },
        faculty = editFaculty.takeIf { it.isNotBlank() },
        department = editDepartment.takeIf { it.isNotBlank() },
        academicPosition = editPosition.takeIf { it.isNotBlank() },
        verifiedSpecialty = editSpecialty.takeIf { it.isNotBlank() },
        criteria = app.achievementSummary.takeIf { it.isNotBlank() },
        decisionRationale = editRationale.takeIf { it.isNotBlank() }
    )

    val overbroadBlocked = app.badgeType == ProfessionalBadgeType.VERIFIED_SPECIALIST &&
        BadgeSanitizer.isOverbroadSpecialtyClaim(editSpecialty)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VetoCardBackground,
        border = BorderStroke(1.dp, VetoCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("badge_queue_card_${app.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.targetName.ifBlank { app.targetUid },
                        style = VetoTypography.cardTitle,
                        color = VetoTextHeading
                    )
                    Text(
                        text = "${app.badgeType.localizedTitle(isArabic)} • ${
                            if (app.applicationKind == BadgeApplicationKind.NOMINATION) {
                                "Nominated by ${app.nominatorName ?: app.nominatorUid}"
                            } else {
                                "Self-Application"
                            }
                        }",
                        style = VetoTypography.caption,
                        color = VetoPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                StatusChip(
                    label = app.status.localizedLabel(isArabic),
                    color = when (app.status) {
                        ProfessionalBadgeStatus.ACTIVE -> VetoSuccess
                        ProfessionalBadgeStatus.PENDING -> VetoWarning
                        else -> VetoError
                    }
                )
            }

            if (app.aiConfidenceScore > 0.0) {
                Text(
                    text = "AI Extraction (${(app.aiConfidenceScore * 100).roundToInt()}%): ${app.aiPreCheckStatus}",
                    style = VetoTypography.caption,
                    color = VetoTextSecondary
                )
            }
            if (editInstitution.isNotBlank()) {
                Text("Institution: $editInstitution", style = VetoTypography.caption, color = VetoTextSecondary)
            }
            if (app.badgeType == ProfessionalBadgeType.UNIVERSITY_FACULTY) {
                Text(
                    text = "Faculty: ${editFaculty.ifBlank { "—" }} • Dept: ${editDepartment.ifBlank { "—" }} • Role: ${editPosition.ifBlank { "—" }}",
                    style = VetoTypography.caption,
                    color = VetoTextSecondary
                )
            }
            if (app.badgeType == ProfessionalBadgeType.VERIFIED_SPECIALIST) {
                Text(
                    text = "Specialty: ${editSpecialty.ifBlank { "—" }}",
                    style = VetoTypography.caption,
                    color = if (overbroadBlocked) VetoError else VetoPrimaryDark,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (app.achievementSummary.isNotBlank()) {
                Text("Achievements: ${app.achievementSummary}", style = VetoTypography.caption, color = VetoTextSecondary)
            }
            if (app.nominationRationale.isNotBlank()) {
                Text("Nomination Rationale: ${app.nominationRationale}", style = VetoTypography.caption, color = VetoTextSecondary)
            }
            if (app.isSuspectedFabricated) {
                Text(
                    text = "WARNING: Document flagged for potential tampering/fabrication.",
                    style = VetoTypography.caption,
                    color = VetoError,
                    fontWeight = FontWeight.Bold
                )
            }

            if (canViewPrivate && (app.evidenceRefId.isNotBlank() || app.privateStoragePath.isNotBlank())) {
                OutlinedButton(
                    onClick = onInspectEvidence,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("inspect_badge_evidence_${app.id}")
                ) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isArabic) "عرض المستند الخاص" else "View Private Supporting Evidence", style = VetoTypography.compactButton)
                }
            }

            if (canManage) {
                TextButton(
                    onClick = { isEditingOverrides = !isEditingOverrides },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isEditingOverrides) "Hide Reviewer Field Corrections" else "Edit Extracted Fields Before Decision",
                        style = VetoTypography.compactButton
                    )
                }

                if (isEditingOverrides) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (app.badgeType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
                            OutlinedTextField(
                                value = editInstitution,
                                onValueChange = { editInstitution = it },
                                label = { Text("Corrected Institution") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (app.badgeType == ProfessionalBadgeType.UNIVERSITY_FACULTY) {
                            OutlinedTextField(
                                value = editFaculty,
                                onValueChange = { editFaculty = it },
                                label = { Text("Corrected Faculty") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editDepartment,
                                onValueChange = { editDepartment = it },
                                label = { Text("Corrected Department") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editPosition,
                                onValueChange = { editPosition = it },
                                label = { Text("Corrected Academic Position") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (app.badgeType == ProfessionalBadgeType.VERIFIED_SPECIALIST) {
                            OutlinedTextField(
                                value = editSpecialty,
                                onValueChange = { editSpecialty = it },
                                isError = overbroadBlocked,
                                label = { Text("Corrected Verified Specialty") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (app.badgeType == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL) {
                            OutlinedTextField(
                                value = editRationale,
                                onValueChange = { editRationale = it },
                                label = { Text("Committee Decision Rationale") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (isSelfLocked) {
                Text(
                    text = stringResource(id = R.string.badge_self_approval_locked),
                    style = VetoTypography.caption,
                    color = VetoError,
                    fontWeight = FontWeight.Medium
                )
            } else if (canManage) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { onAction(BadgeLifecycleOperation.APPROVE, overrides) },
                        enabled = !overbroadBlocked &&
                            (app.badgeType != ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL ||
                                editRationale.isNotBlank() || app.achievementSummary.isNotBlank()),
                        colors = ButtonDefaults.buttonColors(containerColor = VetoSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("approve_badge_btn_${app.id}")
                    ) {
                        Text(BadgeLifecycleOperation.APPROVE.localizedLabel(isArabic), style = VetoTypography.compactButton, color = Color.White)
                    }

                    OutlinedButton(
                        onClick = { onAction(BadgeLifecycleOperation.REQUEST_MORE_EVIDENCE, overrides) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("more_evidence_badge_btn_${app.id}")
                    ) {
                        Text(BadgeLifecycleOperation.REQUEST_MORE_EVIDENCE.localizedLabel(isArabic), style = VetoTypography.compactButton)
                    }

                    OutlinedButton(
                        onClick = { onAction(BadgeLifecycleOperation.REJECT, overrides) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reject_badge_btn_${app.id}")
                    ) {
                        Text(BadgeLifecycleOperation.REJECT.localizedLabel(isArabic), style = VetoTypography.compactButton)
                    }

                    if (app.status == ProfessionalBadgeStatus.ACTIVE || app.linkedBadgeId != null) {
                        OutlinedButton(
                            onClick = { onAction(BadgeLifecycleOperation.SUSPEND, overrides) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(BadgeLifecycleOperation.SUSPEND.localizedLabel(isArabic), style = VetoTypography.compactButton)
                        }
                        OutlinedButton(
                            onClick = { onAction(BadgeLifecycleOperation.EXPIRE, overrides) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(BadgeLifecycleOperation.EXPIRE.localizedLabel(isArabic), style = VetoTypography.compactButton)
                        }
                        OutlinedButton(
                            onClick = { onAction(BadgeLifecycleOperation.REVOKE, overrides) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoError),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(BadgeLifecycleOperation.REVOKE.localizedLabel(isArabic), style = VetoTypography.compactButton)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeAuditLogList(auditLogs: List<BadgeAuditEntry>, isArabic: Boolean) {
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    if (auditLogs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            VetoEmptyState(
                title = if (isArabic) "لا توجد سجلات تدقيق بعد" else "No badge governance events yet",
                message = if (isArabic) "سيتم تسجيل كافة قرارات الشارات هنا بشكل آمن." else "All professional badge reviews and lifecycle actions are recorded here.",
                icon = Icons.Outlined.History,
                modifier = Modifier.widthIn(max = 560.dp)
            )
        }
        return
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 860.dp)
            .fillMaxWidth()
            .fillMaxHeight(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(auditLogs, key = { it.id }) { entry ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${entry.action.name} • ${entry.badgeType.localizedTitle(isArabic)}",
                            style = VetoTypography.label,
                            fontWeight = FontWeight.Bold,
                            color = if (entry.action.name.contains("BLOCKED")) VetoError else VetoPrimaryDark
                        )
                        if (entry.timestampMillis > 0L) {
                            Text(
                                text = formatter.format(Date(entry.timestampMillis)),
                                style = VetoTypography.caption,
                                color = VetoTextSubtle
                            )
                        }
                    }
                    Text(
                        text = "Actor: ${entry.actorUid} -> Target: ${entry.targetUid} (${entry.previousStatus} -> ${entry.newStatus})",
                        style = VetoTypography.caption,
                        color = VetoTextSecondary
                    )
                    if (entry.reason.isNotBlank()) {
                        Text("Reason: ${entry.reason}", style = VetoTypography.caption, color = VetoTextHeading)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun OwnerBadgeGovernancePanel(
    actor: User,
    users: List<User>,
    onManageGovernanceRole: (targetUid: String, badgeReviewer: Boolean?, distinguishedCommittee: Boolean?) -> Unit
) {
    val candidates = remember(users, actor.id) {
        users.filter { it.id.isNotBlank() && it.id != actor.id && !RolePermissionMatrix.isTargetProtectedOwner(it) }
    }
    var manualTargetUid by remember { mutableStateOf("") }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 860.dp)
            .fillMaxWidth()
            .fillMaxHeight(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VetoIceTeal,
                border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Separated Governance Authorities (Owner Only)",
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Bold,
                        color = VetoPrimaryDark
                    )
                    Text(
                        text = "Appointing a Badge Reviewer or Distinguished Committee member does NOT grant general ADMIN suspension or role-assignment powers.",
                        style = VetoTypography.caption,
                        color = VetoTextSecondary
                    )
                    OutlinedTextField(
                        value = manualTargetUid,
                        onValueChange = { manualTargetUid = it },
                        label = { Text("Direct User UID (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (manualTargetUid.isNotBlank()) {
                                    onManageGovernanceRole(manualTargetUid.trim(), true, null)
                                }
                            },
                            enabled = manualTargetUid.isNotBlank(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Grant Reviewer", style = VetoTypography.compactButton)
                        }
                        Button(
                            onClick = {
                                if (manualTargetUid.isNotBlank()) {
                                    onManageGovernanceRole(manualTargetUid.trim(), null, true)
                                }
                            },
                            enabled = manualTargetUid.isNotBlank(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Grant Committee", style = VetoTypography.compactButton)
                        }
                    }
                }
            }
        }

        items(candidates, key = { it.id }) { candidate ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(candidate.name, style = VetoTypography.cardTitle, color = VetoTextHeading)
                    Text("${candidate.appRole.displayName} • ${candidate.email}", style = VetoTypography.caption, color = VetoTextSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(id = R.string.badge_governance_reviewer_role), style = VetoTypography.caption, modifier = Modifier.weight(1f))
                        Switch(
                            checked = candidate.isBadgeReviewerClaim,
                            onCheckedChange = { enabled ->
                                onManageGovernanceRole(candidate.id, enabled, null)
                            },
                            modifier = Modifier.testTag("toggle_badge_reviewer_${candidate.id}")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(id = R.string.badge_governance_committee_role), style = VetoTypography.caption, modifier = Modifier.weight(1f))
                        Switch(
                            checked = candidate.isDistinguishedCommitteeClaim,
                            onCheckedChange = { enabled ->
                                onManageGovernanceRole(candidate.id, null, enabled)
                            },
                            modifier = Modifier.testTag("toggle_committee_${candidate.id}")
                        )
                    }
                }
            }
        }
    }
    }
}
