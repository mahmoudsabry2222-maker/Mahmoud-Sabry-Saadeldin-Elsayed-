package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.audit.AuditEvent
import com.example.core.security.RolePermissionMatrix
import com.example.models.AccountStatus
import com.example.models.AdminAppSettings
import com.example.models.AppRole
import com.example.models.User
import com.example.models.UserType
import com.example.ui.theme.*
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminGovernanceTab(
    actor: User,
    users: List<User>,
    auditLogs: List<AuditEvent>,
    settings: AdminAppSettings,
    onAssignRole: (User, AppRole) -> Unit,
    onSaveSettings: (AdminAppSettings) -> Unit,
    onNavigateSection: (AdminSection) -> Unit = {},
    onOpenVerificationCenterClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val canManageAdmins = RolePermissionMatrix.canManageAdminsAndModerators(actor)
    val canEditSettings = RolePermissionMatrix.canEditAppSettings(actor)

    var requireVerifiedPublish by remember(settings) {
        mutableStateOf(settings.verificationRequiredForPublishing)
    }
    var aiPreCheckEnabled by remember(settings) {
        mutableStateOf(settings.aiVerificationPreCheckEnabled)
    }
    var bannerMessage by remember(settings) {
        mutableStateOf(settings.maintenanceBannerMessage)
    }

    var isAssignStaffDialogOpen by remember { mutableStateOf(false) }
    var selectedCandidateUid by remember { mutableStateOf<String?>(null) }
    var selectedStaffRole by remember { mutableStateOf(AppRole.MODERATOR) }

    val ownerAccounts = remember(users) {
        users.filter { RolePermissionMatrix.isTargetProtectedOwner(it) }
    }
    val adminStaff = remember(users) {
        users.filter {
            !RolePermissionMatrix.isTargetProtectedOwner(it) &&
                (it.isAdminClaim || it.appRole == AppRole.ADMIN)
        }
    }
    val moderatorStaff = remember(users) {
        users.filter {
            !RolePermissionMatrix.isTargetProtectedOwner(it) &&
                !it.isAdminClaim &&
                it.appRole != AppRole.ADMIN &&
                (it.isModeratorClaim || it.appRole == AppRole.MODERATOR)
        }
    }
    val assignableCandidates = remember(users) {
        users.filter { candidate ->
            !RolePermissionMatrix.isTargetProtectedOwner(candidate) &&
                candidate.id.isNotBlank() &&
                candidate.id != actor.id
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_governance_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section 1: Exclusive Owner Administration Hub
        if (canManageAdmins) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VetoIceTeal.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_administration_section")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(id = R.string.owner_admin_section_title),
                                    style = VetoTypography.sectionHeading,
                                    color = VetoPrimaryDark
                                )
                                Text(
                                    text = "Exclusive permanent Owner authority over staff appointments & governance.",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                            }
                            StatusChip("OWNER ONLY", VetoPrimaryDark)
                        }

                        // Direct Governance Shortcuts
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 2
                        ) {
                            OutlinedButton(
                                onClick = { onNavigateSection(AdminSection.VERIFICATIONS) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 130.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("owner_quick_verifications_btn")
                            ) {
                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.owner_verif_review_title),
                                    style = VetoTypography.compactButton
                                )
                            }
                            OutlinedButton(
                                onClick = { onNavigateSection(AdminSection.USERS) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 130.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("owner_quick_users_btn")
                            ) {
                                Icon(Icons.Outlined.People, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.owner_user_management_title),
                                    style = VetoTypography.compactButton
                                )
                            }
                        }

                        Button(
                            onClick = {
                                selectedCandidateUid = assignableCandidates.firstOrNull()?.id
                                selectedStaffRole = AppRole.MODERATOR
                                isAssignStaffDialogOpen = true
                            },
                            enabled = assignableCandidates.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("owner_assign_staff_btn")
                        ) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.owner_assign_staff_btn),
                                style = VetoTypography.button,
                                color = Color.White
                            )
                        }

                        if (RolePermissionMatrix.canAccessVerificationCenter(actor)) {
                            OutlinedButton(
                                onClick = onOpenVerificationCenterClick,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("owner_open_verification_center_btn")
                            ) {
                                Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.verification_center_open_btn),
                                    style = VetoTypography.compactButton
                                )
                            }
                        }
                    }
                }
            }

            // Admin Management Card
            item {
                StaffManagementCard(
                    title = stringResource(id = R.string.owner_admin_management_title),
                    emptyText = "No delegated Admin accounts appointed yet.",
                    staffList = ownerAccounts + adminStaff,
                    onRevokePermissions = { staff ->
                        val restored = if (staff.userType == UserType.STUDENT) AppRole.VETERINARY_STUDENT else AppRole.VETERINARIAN
                        onAssignRole(staff, restored)
                    },
                    cardTag = "owner_admin_management_card"
                )
            }

            // Moderator Management Card
            item {
                StaffManagementCard(
                    title = stringResource(id = R.string.owner_mod_management_title),
                    emptyText = "No Moderator accounts appointed yet.",
                    staffList = moderatorStaff,
                    onRevokePermissions = { staff ->
                        val restored = if (staff.userType == UserType.STUDENT) AppRole.VETERINARY_STUDENT else AppRole.VETERINARIAN
                        onAssignRole(staff, restored)
                    },
                    cardTag = "owner_mod_management_card"
                )
            }
        }

        // Section 2: Owner-Only Application Settings
        if (canEditSettings) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_app_settings_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.owner_app_settings_title),
                            style = VetoTypography.cardTitle,
                            color = VetoPrimaryDark
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Require Verified ID to Publish Cases",
                                style = VetoTypography.body,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = requireVerifiedPublish,
                                onCheckedChange = { requireVerifiedPublish = it }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Enable AI Document Pre-Check",
                                style = VetoTypography.body,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = aiPreCheckEnabled,
                                onCheckedChange = { aiPreCheckEnabled = it }
                            )
                        }

                        OutlinedTextField(
                            value = bannerMessage,
                            onValueChange = { bannerMessage = it },
                            label = { Text("Community Announcement Banner (Optional)", style = VetoTypography.inputLabel) },
                            textStyle = VetoTypography.inputText,
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                onSaveSettings(
                                    settings.copy(
                                        verificationRequiredForPublishing = requireVerifiedPublish,
                                        aiVerificationPreCheckEnabled = aiPreCheckEnabled,
                                        maintenanceBannerMessage = bannerMessage.trim()
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_admin_settings_btn")
                        ) {
                            Text(stringResource(id = R.string.admin_save_settings), style = VetoTypography.button, color = Color.White)
                        }
                    }
                }
            }
        }

        // Section 3: Authoritative Audit Logs
        item {
            Text(
                text = "${stringResource(id = R.string.owner_audit_logs_title)} (${auditLogs.size})",
                style = VetoTypography.cardTitle,
                color = VetoTextHeading,
                modifier = Modifier.testTag("owner_audit_logs_header")
            )
        }

        if (auditLogs.isEmpty()) {
            item {
                Text(
                    text = "No audit log entries loaded yet.",
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary
                )
            }
        } else {
            items(auditLogs, key = { it.id }) { event ->
                val dateText = remember(event.timestamp) {
                    if (event.timestamp > 0L) {
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(event.timestamp))
                    } else {
                        "Recent"
                    }
                }
                val resolvedActor = event.actorUid.ifBlank { event.actorId }
                val resolvedTarget = event.targetUid ?: event.targetEntityId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audit_log_card_${event.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = event.action.ifBlank { event.eventType.name },
                                style = VetoTypography.label,
                                fontWeight = FontWeight.Bold,
                                color = VetoPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            event.result?.takeIf { it.isNotBlank() }?.let { res ->
                                StatusChip(res, VetoTealAccent)
                            }
                        }
                        Text(
                            text = "Actor: $resolvedActor" +
                                (resolvedTarget?.let { " • Target: $it" } ?: ""),
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSecondary
                        )
                        if (!event.previousRole.isNullOrBlank() || !event.newRole.isNullOrBlank()) {
                            Text(
                                text = "Role: ${event.previousRole.orEmpty().ifBlank { "—" }} → ${event.newRole.orEmpty().ifBlank { "—" }}",
                                style = VetoTypography.caption,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading
                            )
                        }
                        Text(
                            text = dateText,
                            style = VetoTypography.caption,
                            color = VetoTextMuted
                        )
                    }
                }
            }
        }
    }

    if (isAssignStaffDialogOpen && canManageAdmins) {
        val selectedCandidate = assignableCandidates.firstOrNull { it.id == selectedCandidateUid }
            ?: assignableCandidates.firstOrNull()
        AlertDialog(
            onDismissRequest = { isAssignStaffDialogOpen = false },
            containerColor = VetoCardBackground,
            title = {
                Text(
                    text = stringResource(id = R.string.owner_assign_staff_btn),
                    style = VetoTypography.sectionHeading
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Select an existing user and assign ADMIN or MODERATOR claims.",
                        style = VetoTypography.secondaryDescription,
                        color = VetoTextSecondary
                    )
                    Text(
                        text = "Role to Assign",
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(AppRole.ADMIN, AppRole.MODERATOR).forEach { staffRole ->
                            FilterChip(
                                selected = selectedStaffRole == staffRole,
                                onClick = { selectedStaffRole = staffRole },
                                label = { Text(staffRole.displayName, style = VetoTypography.caption) },
                                modifier = Modifier.testTag("assign_staff_role_${staffRole.name}")
                            )
                        }
                    }
                    HorizontalDivider(color = VetoOutlineVariant)
                    Text(
                        text = "Select User",
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        assignableCandidates.take(8).forEach { candidate ->
                            FilterChip(
                                selected = selectedCandidate?.id == candidate.id,
                                onClick = { selectedCandidateUid = candidate.id },
                                label = {
                                    Text(
                                        text = "${candidate.name.ifBlank { candidate.email }} (${candidate.appRole.displayName})",
                                        style = VetoTypography.caption,
                                        maxLines = 2
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("assign_staff_user_${candidate.id}")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedCandidate != null) {
                            onAssignRole(selectedCandidate, selectedStaffRole)
                        }
                        isAssignStaffDialogOpen = false
                    },
                    enabled = selectedCandidate != null,
                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_assign_staff_btn")
                ) {
                    Text("Confirm Assignment", style = VetoTypography.compactButton, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { isAssignStaffDialogOpen = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", style = VetoTypography.compactButton)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffManagementCard(
    title: String,
    emptyText: String,
    staffList: List<User>,
    onRevokePermissions: (User) -> Unit,
    cardTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VetoCardBackground,
        border = BorderStroke(1.dp, VetoCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTag)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = VetoTypography.cardTitle,
                color = VetoPrimaryDark
            )
            if (staffList.isEmpty()) {
                Text(
                    text = emptyText,
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary
                )
            } else {
                staffList.forEach { staff ->
                    val isProtectedOwner = RolePermissionMatrix.isTargetProtectedOwner(staff)
                    val appointedDate = remember(staff.appointedAtMillis) {
                        staff.appointedAtMillis?.takeIf { it > 0L }?.let { millis ->
                            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
                        } ?: "Recorded on appointment"
                    }
                    val statusLabel = when {
                        staff.accountStatus == AccountStatus.SUSPENDED -> "SUSPENDED"
                        !staff.staffStatus.isNullOrBlank() -> staff.staffStatus
                        else -> "ACTIVE"
                    }
                    val appointerLabel = staff.appointedByEmail?.takeIf { it.isNotBlank() }
                        ?: staff.appointedByUid?.takeIf { it.isNotBlank() }
                        ?: "Owner"

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VetoSurfaceSubtle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_member_row_${staff.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = staff.name.ifBlank { staff.email.ifBlank { staff.id } },
                                        style = VetoTypography.body,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoTextHeading
                                    )
                                    if (staff.email.isNotBlank()) {
                                        Text(
                                            text = staff.email,
                                            style = VetoTypography.caption,
                                            color = VetoTextSecondary
                                        )
                                    }
                                }
                                StatusChip(
                                    label = staff.appRole.displayName,
                                    color = if (isProtectedOwner) VetoPrimaryDark else VetoPrimary
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusChip(
                                    label = "Status: $statusLabel",
                                    color = if (statusLabel == "ACTIVE") VetoSuccess else VetoError
                                )
                                if (!isProtectedOwner) {
                                    Text(
                                        text = "Appointed: $appointedDate",
                                        style = VetoTypography.caption,
                                        color = VetoTextSecondary
                                    )
                                }
                            }

                            if (!isProtectedOwner) {
                                Text(
                                    text = "Appointed by: $appointerLabel",
                                    style = VetoTypography.caption,
                                    color = VetoTextSecondary
                                )
                            }

                            if (isProtectedOwner) {
                                Text(
                                    text = stringResource(id = R.string.admin_owner_protected),
                                    style = VetoTypography.badge,
                                    color = VetoPrimaryDark
                                )
                            } else {
                                OutlinedButton(
                                    onClick = { onRevokePermissions(staff) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoError),
                                    border = BorderStroke(1.dp, VetoError.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("revoke_staff_btn_${staff.id}")
                                ) {
                                    Text(stringResource(id = R.string.owner_revoke_staff_btn), style = VetoTypography.compactButton)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

