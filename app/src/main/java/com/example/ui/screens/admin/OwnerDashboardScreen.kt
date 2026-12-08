package com.example.ui.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.core.audit.AuditEvent
import com.example.core.security.RolePermissionMatrix
import com.example.models.*
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*

enum class AdminSection(val titleRes: Int, val icon: ImageVector) {
    OVERVIEW(R.string.admin_tab_overview, Icons.Outlined.Dashboard),
    USERS(R.string.admin_tab_users, Icons.Outlined.People),
    VERIFICATIONS(R.string.admin_tab_verifications, Icons.Outlined.VerifiedUser),
    MODERATION(R.string.admin_tab_moderation, Icons.Outlined.Gavel),
    GOVERNANCE(R.string.admin_tab_governance, Icons.Outlined.AdminPanelSettings)
}

/**
 * Adaptive Owner, Admin & Moderator Governance Console.
 *
 * Security & Responsive invariants:
 * - Strictly enforces [RolePermissionMatrix.canAccessAdminDashboard] and per-section permissions.
 * - Switches automatically between phone [NavigationBar] and tablet [NavigationRail] via [BoxWithConstraints].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerDashboardScreen(
    currentUser: User,
    stats: AdminDashboardStats,
    users: List<User>,
    verificationQueue: List<VerificationSubmission>,
    moderationReports: List<ModerationReportItem>,
    auditLogs: List<AuditEvent>,
    appSettings: AdminAppSettings,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onLoadPrivateImage: suspend (String) -> Result<ByteArray>,
    onReviewVerification: (VerificationSubmission, DocumentVerificationStatus, String?) -> Unit,
    onSuspendUser: (User, String) -> Unit,
    onReactivateUser: (User) -> Unit,
    onAssignRole: (User, AppRole) -> Unit,
    onModerateContent: (ModerationReportItem, Boolean, String) -> Unit,
    onUpdateSettings: (AdminAppSettings) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenVerificationCenterClick: () -> Unit = {}
) {
    val isAuthorized = RolePermissionMatrix.canAccessAdminDashboard(currentUser)
    if (!isAuthorized) {
        Scaffold(
            topBar = {
                VetoBrandHeader(
                    title = stringResource(id = R.string.admin_console_title),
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
                    .testTag("admin_access_denied_screen"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.admin_access_denied),
                    style = VetoTypography.body,
                    color = VetoError,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val effectiveRole = RolePermissionMatrix.resolveEffectiveRole(currentUser)
    val allowedSections = remember(currentUser) {
        buildList {
            if (RolePermissionMatrix.canViewAnalytics(currentUser)) add(AdminSection.OVERVIEW)
            if (RolePermissionMatrix.hasPermission(currentUser, Permission.VIEW_ALL_USERS)) add(AdminSection.USERS)
            if (RolePermissionMatrix.canReviewVerifications(currentUser)) add(AdminSection.VERIFICATIONS)
            if (RolePermissionMatrix.canModerateContent(currentUser)) add(AdminSection.MODERATION)
            if (RolePermissionMatrix.hasPermission(currentUser, Permission.VIEW_AUDIT_LOGS) ||
                RolePermissionMatrix.canEditAppSettings(currentUser)
            ) {
                add(AdminSection.GOVERNANCE)
            }
        }
    }

    var selectedSection by remember(allowedSections) {
        mutableStateOf(allowedSections.firstOrNull() ?: AdminSection.MODERATION)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                VetoBrandHeader(
                    title = stringResource(id = R.string.admin_console_title),
                    subtitle = "${effectiveRole.displayName} • ${stringResource(id = R.string.login_branding_credit)}",
                    onBack = onNavigateBack,
                    backTestTag = "admin_back_button",
                    applyStatusBarPadding = true,
                    trailingActions = {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("admin_refresh_button")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Dashboard", tint = Color.White)
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen && allowedSections.size > 1) {
                    NavigationBar(containerColor = VetoBottomBarSurface) {
                        allowedSections.forEach { section ->
                            NavigationBarItem(
                                selected = selectedSection == section,
                                onClick = { selectedSection = section },
                                icon = { Icon(section.icon, contentDescription = stringResource(id = section.titleRes)) },
                                label = {
                                    Text(
                                        text = stringResource(id = section.titleRes),
                                        style = VetoTypography.navLabel,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("admin_nav_${section.name}")
                            )
                        }
                    }
                }
            },
            containerColor = VetoBackground
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen && allowedSections.size > 1) {
                    NavigationRail(containerColor = VetoBottomBarSurface) {
                        allowedSections.forEach { section ->
                            NavigationRailItem(
                                selected = selectedSection == section,
                                onClick = { selectedSection = section },
                                icon = { Icon(section.icon, contentDescription = stringResource(id = section.titleRes)) },
                                label = {
                                    Text(
                                        text = stringResource(id = section.titleRes),
                                        style = VetoTypography.navLabel,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("admin_rail_${section.name}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (isLoading) {
                        LinearProgressIndicator(
                            color = VetoPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 960.dp).fillMaxSize()) {
                        when (selectedSection) {
                            AdminSection.OVERVIEW -> AdminOverviewTab(
                                stats = stats,
                                isWideScreen = isWideScreen,
                                onNavigateSection = { target ->
                                    if (allowedSections.contains(target)) selectedSection = target
                                }
                            )
                            AdminSection.USERS -> AdminUsersTab(
                                actor = currentUser,
                                users = users,
                                onSuspendUser = onSuspendUser,
                                onReactivateUser = onReactivateUser,
                                onAssignRole = onAssignRole
                            )
                            AdminSection.VERIFICATIONS -> AdminVerificationTab(
                                actor = currentUser,
                                submissions = verificationQueue,
                                onLoadPrivateImage = onLoadPrivateImage,
                                onReviewSubmission = onReviewVerification
                            )
                            AdminSection.MODERATION -> AdminModerationTab(
                                actor = currentUser,
                                reports = moderationReports,
                                onModerateContent = onModerateContent
                            )
                            AdminSection.GOVERNANCE -> AdminGovernanceTab(
                                actor = currentUser,
                                users = users,
                                auditLogs = auditLogs,
                                settings = appSettings,
                                onAssignRole = onAssignRole,
                                onSaveSettings = onUpdateSettings,
                                onNavigateSection = { target ->
                                    if (allowedSections.contains(target)) selectedSection = target
                                },
                                onOpenVerificationCenterClick = onOpenVerificationCenterClick
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}
