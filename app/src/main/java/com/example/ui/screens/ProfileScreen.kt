@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.preferences.AppTheme
import com.example.core.preferences.AppearanceMode
import com.example.core.security.RolePermissionMatrix
import com.example.models.*
import com.example.ui.components.*
import com.example.ui.theme.*

enum class ProfileSubTab(val label: String) {
    MY_CASES("Clinical Cases"),
    MY_POSTS("Posts"),
    CREDENTIALS("Credentials & Skills")
}

@Composable
fun ProfileScreen(
    user: User,
    cases: List<ClinicalCase>,
    posts: List<Post>,
    onCaseClick: (ClinicalCase) -> Unit,
    onLikePost: (String) -> Unit,
    onSavePost: (String) -> Unit,
    onLikeCase: (String) -> Unit,
    onSaveCase: (String) -> Unit,
    onEditProfileClick: () -> Unit = {},
    onEditPhotoClick: () -> Unit = {},
    photoFeedbackMessage: String? = null,
    photoErrorMessage: String? = null,
    isPhotoUpdating: Boolean = false,
    onDismissPhotoFeedback: () -> Unit = {},
    onSignOutClick: () -> Unit = {},
    onRequestVerificationClick: () -> Unit = {},
    onCalculatorsClick: () -> Unit = {},
    onMentorshipClick: () -> Unit = {},
    onRegisterClinicClick: () -> Unit = {},
    onOpenOwnerDashboardClick: () -> Unit = {},
    onRunDiagnosticsClick: () -> Unit = {},
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    onAppearanceModeSelected: (AppearanceMode) -> Unit = {},
    appTheme: AppTheme = AppTheme.BLUE,
    onAppThemeSelected: (AppTheme) -> Unit = {},
    resolvedBadges: List<ProfessionalBadge> = BadgeSanitizer.filterActivePublicBadges(user.professionalBadges),
    onBadgeClick: ((ProfessionalBadge) -> Unit)? = null,
    onOpenBadgeApplicationClick: () -> Unit = {},
    onOpenVerificationCenterClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(ProfileSubTab.MY_CASES) }

    val myCases = cases.filter { it.author.id == user.id }
    val myPosts = posts.filter { it.author.id == user.id }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VetoBackground),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 820.dp)
            .fillMaxWidth()
            .fillMaxHeight(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
    ) {
        // Profile Banner & Doctor Card
        item {
            Surface(
                color = VetoCardBackground,
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 1.5.dp,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val editPhotoCd = stringResource(id = R.string.profile_photo_edit_cd)
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = editPhotoCd }
                                .clickable(
                                    enabled = !isPhotoUpdating,
                                    role = Role.Button,
                                    onClick = onEditPhotoClick
                                )
                                .testTag("profile_avatar_edit_trigger"),
                            contentAlignment = Alignment.Center
                        ) {
                            VetoAvatar(
                                initials = user.avatarInitials,
                                name = user.name,
                                avatarUrl = user.avatarUrl,
                                size = 68,
                                backgroundColor = VetoIceTeal,
                                textColor = VetoPrimary,
                                isVerified = false
                            )
                            if (isPhotoUpdating) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(VetoPrimary)
                                    .border(1.5.dp, VetoCardBackground, CircleShape)
                                    .testTag("profile_avatar_camera_badge"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoCamera,
                                    contentDescription = editPhotoCd,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = user.name,
                                    style = VetoTypography.screenTitle,
                                    color = VetoTextHeading,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (user.verificationStatus == VerificationStatus.VERIFIED) {
                                    Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = VetoPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(
                                text = user.title,
                                style = VetoTypography.label,
                                color = VetoPrimary
                            )
                            user.clinicName?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoTextSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = VetoTextSubtle,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = user.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoTextSubtle
                                )
                            }
                        }
                    }

                    if (resolvedBadges.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ProfessionalBadgeRow(
                            badges = resolvedBadges,
                            compact = true,
                            maxVisible = 4,
                            onBadgeClick = onBadgeClick
                        )
                    }

                    if (!photoErrorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_photo_status_error"),
                            shape = RoundedCornerShape(12.dp),
                            color = VetoErrorContainer,
                            border = BorderStroke(1.dp, VetoError.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = photoErrorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoOnErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissPhotoFeedback,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(id = R.string.action_close),
                                        tint = VetoOnErrorContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else if (!photoFeedbackMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_photo_status_success"),
                            shape = RoundedCornerShape(12.dp),
                            color = VetoSuccessContainer,
                            border = BorderStroke(1.dp, VetoSuccess.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = photoFeedbackMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoOnSuccessContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissPhotoFeedback,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(id = R.string.action_close),
                                        tint = VetoOnSuccessContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Bio
                    Text(
                        text = user.bio,
                        style = VetoTypography.body,
                        color = VetoTextSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Profile Actions: Edit Profile & Sign Out
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onEditProfileClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Edit Profile",
                                style = VetoTypography.compactButton,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }

                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoError),
                            border = BorderStroke(1.dp, VetoError.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sign Out",
                                style = VetoTypography.compactButton,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Register Veterinary Facility Button
                    OutlinedButton(
                        onClick = onRegisterClinicClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoPrimary),
                        border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_register_clinic_btn")
                    ) {
                        Icon(Icons.Filled.AddBusiness, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Register Veterinary Clinic / Hospital",
                            style = VetoTypography.compactButton,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Verification Status Banner (reflects 5-state DocumentVerificationStatus)
                    val isApproved = user.documentVerificationStatus == DocumentVerificationStatus.APPROVED ||
                        user.verificationStatus == VerificationStatus.VERIFIED
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRequestVerificationClick() }
                            .testTag("profile_verification_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isApproved) VetoIceTeal else VetoWarningContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isApproved) VetoPrimary.copy(alpha = 0.3f) else VetoWarning.copy(alpha = 0.35f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isApproved) Icons.Filled.VerifiedUser else Icons.Filled.Pending,
                                    contentDescription = null,
                                    tint = if (isApproved) VetoPrimary else VetoOnWarningContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = if (isApproved) {
                                            "Verified Licensed Practitioner"
                                        } else {
                                            "Verification Status: ${user.documentVerificationStatus.displayName}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isApproved) VetoPrimary else VetoOnWarningContainer
                                    )
                                    Text(
                                        text = if (isApproved) {
                                            "Official identity approved (${RolePermissionMatrix.resolveEffectiveRole(user).displayName})"
                                        } else {
                                            "Tap to upload ID or inspect AI review status"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isApproved) VetoTextSecondary else VetoOnWarningContainer
                                    )
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = VetoTextSubtle)
                        }
                    }

                    // RBAC-Gated Owner / Admin / Moderator Governance Console Entry
                    if (RolePermissionMatrix.canAccessAdminDashboard(user)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val effectiveRole = RolePermissionMatrix.resolveEffectiveRole(user)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenOwnerDashboardClick() }
                                .testTag("profile_owner_console_entry"),
                            shape = RoundedCornerShape(14.dp),
                            color = VetoPrimaryDark,
                            border = BorderStroke(1.dp, VetoSecondary.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = VetoTertiary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(id = R.string.admin_console_title),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${effectiveRole.displayName} • ${stringResource(id = R.string.admin_console_subtitle)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = VetoTertiary)
                            }
                        }
                    }

                    if (RolePermissionMatrix.canAccessVerificationCenter(user)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenVerificationCenterClick() }
                                .testTag("profile_verification_center_entry"),
                            shape = RoundedCornerShape(14.dp),
                            color = VetoIceTeal,
                            border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = VetoPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(id = R.string.verification_center_title),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = VetoOnPrimaryContainer
                                        )
                                        Text(
                                            text = stringResource(id = R.string.verification_center_subtitle),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VetoTextSecondary
                                        )
                                    }
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = VetoPrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenBadgeApplicationClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoPrimary),
                        border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_apply_badge_btn")
                    ) {
                        Icon(Icons.Filled.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.badge_apply_cta),
                            style = VetoTypography.compactButton,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Statistics Row
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(VetoSurfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatCounter(count = "${user.stats.casesCount}", label = "Cases")
                        StatCounter(count = "${user.stats.postsCount}", label = "Posts")
                        StatCounter(count = "${user.stats.helpfulAnswers}", label = "Solutions")
                        StatCounter(count = "${user.stats.followersCount}", label = "Followers")
                        StatCounter(count = "${user.stats.reputationPoints}", label = "XP")
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Badges row
                    Text(
                        text = "Professional Recognitions",
                        style = VetoTypography.label,
                        color = VetoTextHeading
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        user.badges.forEach { badge ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(VetoIceTeal)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stars,
                                        contentDescription = null,
                                        tint = VetoBadgeGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = badge.title,
                                        style = VetoTypography.badge,
                                        color = VetoOnPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    // Appearance Preference Selector (App Color Theme + Light / Dark / System Default)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(id = R.string.appearance_section_title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(id = R.string.appearance_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = VetoTextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // App Theme Palette Selector (Blue Theme vs Pink Theme)
                    Text(
                        text = stringResource(id = R.string.appearance_theme_palette_title),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = VetoTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("appearance_theme_selector"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val themeSpecs = listOf(
                            AppThemeOptionSpec(
                                theme = AppTheme.BLUE,
                                titleRes = R.string.appearance_theme_blue,
                                descRes = R.string.appearance_theme_blue_desc,
                                primarySwatch = VetoBluePrimary,
                                deepSwatch = VetoBlueNavy,
                                secondarySwatch = VetoBlueSecondary,
                                backgroundSwatch = VetoBlueBackgroundLight
                            ),
                            AppThemeOptionSpec(
                                theme = AppTheme.PINK,
                                titleRes = R.string.appearance_theme_pink,
                                descRes = R.string.appearance_theme_pink_desc,
                                primarySwatch = VetoPinkPrimary,
                                deepSwatch = VetoPinkDeep,
                                secondarySwatch = VetoPinkSecondary,
                                backgroundSwatch = VetoPinkBackgroundLight
                            )
                        )
                        themeSpecs.forEach { spec ->
                            val isSelected = appTheme == spec.theme
                            val titleText = stringResource(id = spec.titleRes)
                            val selectedLabel = stringResource(id = R.string.appearance_theme_selected)
                            Surface(
                                onClick = { onAppThemeSelected(spec.theme) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) VetoIceTeal else VetoSurfaceSubtle,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) VetoPrimary else VetoCardBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 84.dp)
                                    .semantics {
                                        selected = isSelected
                                        contentDescription = if (isSelected) "$titleText, $selectedLabel" else titleText
                                    }
                                    .testTag("app_theme_${spec.theme.name}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Color Preview Swatches
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.testTag("app_theme_preview_${spec.theme.name}")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(spec.primarySwatch)
                                                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(spec.deepSwatch)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(spec.secondarySwatch)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(spec.backgroundSwatch)
                                                    .border(1.dp, VetoOutline, CircleShape)
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = selectedLabel,
                                                tint = VetoPrimary,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .testTag("app_theme_selected_icon_${spec.theme.name}")
                                            )
                                        }
                                    }
                                    Text(
                                        text = titleText,
                                        style = VetoTypography.navLabel,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelected) VetoOnPrimaryContainer else VetoTextHeading,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(id = spec.descRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) VetoTextPrimary else VetoTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(id = R.string.appearance_mode_title),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = VetoTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            Triple(AppearanceMode.LIGHT, R.string.appearance_light, Icons.Outlined.LightMode),
                            Triple(AppearanceMode.DARK, R.string.appearance_dark, Icons.Outlined.DarkMode),
                            Triple(AppearanceMode.SYSTEM, R.string.appearance_system, Icons.Outlined.BrightnessAuto)
                        )
                        options.forEach { (mode, labelRes, icon) ->
                            val isSelected = appearanceMode == mode
                            Surface(
                                onClick = { onAppearanceModeSelected(mode) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) VetoIceTeal else VetoSurfaceSubtle,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) VetoPrimary else VetoCardBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 68.dp)
                                    .semantics { selected = isSelected }
                                    .testTag("appearance_mode_${mode.name}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = stringResource(id = labelRes),
                                        tint = if (isSelected) VetoPrimary else VetoTextSubtle,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(id = labelRes),
                                        style = VetoTypography.navLabel,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) VetoOnPrimaryContainer else VetoTextHeading,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        onClick = onRunDiagnosticsClick,
                        shape = RoundedCornerShape(14.dp),
                        color = VetoSurfaceSubtle,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("profile_diagnostics_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = null,
                                tint = VetoPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(id = R.string.diagnostics_button_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                Text(
                                    text = stringResource(id = R.string.diagnostics_button_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VetoTextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = VetoTextSubtle
                            )
                        }
                    }
                }
            }
        }

        // Sub Tabs Row
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = VetoCardBackground,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                TabRow(
                    selectedTabIndex = ProfileSubTab.values().indexOf(selectedTab),
                    containerColor = VetoCardBackground,
                    contentColor = VetoPrimary,
                    divider = { HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp) }
                ) {
                    ProfileSubTab.values().forEach { tab ->
                        val isSelected = tab == selectedTab
                        Tab(
                            selected = isSelected,
                            onClick = { selectedTab = tab },
                            text = {
                                Text(
                                    text = tab.label,
                                    style = VetoTypography.navLabel,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) VetoPrimary else VetoTextSubtle,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Tab Content
        when (selectedTab) {
            ProfileSubTab.MY_CASES -> {
                if (myCases.isEmpty()) {
                    item {
                        VetoEmptyState(
                            title = "No published clinical cases yet",
                            message = "Share diagnostic cases and surgical outcomes with fellow veterinarians.",
                            icon = Icons.Outlined.MedicalServices
                        )
                    }
                } else {
                    items(myCases, key = { "prof_c_${it.id}" }) { caseItem ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ClinicalCaseCard(
                                case = caseItem,
                                onCaseClick = { onCaseClick(caseItem) },
                                onLikeClick = { onLikeCase(caseItem.id) },
                                onSaveClick = { onSaveCase(caseItem.id) },
                                badgeResolver = { resolvedBadges },
                                onBadgeClick = onBadgeClick?.let { cb -> { _, b -> cb(b) } }
                            )
                        }
                    }
                }
            }

            ProfileSubTab.MY_POSTS -> {
                if (myPosts.isEmpty()) {
                    item {
                        VetoEmptyState(
                            title = "No published posts yet",
                            message = "Start a peer discussion, share clinical pearls, or post a question.",
                            icon = Icons.Outlined.Forum
                        )
                    }
                } else {
                    items(myPosts, key = { "prof_p_${it.id}" }) { post ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            PostCard(
                                post = post,
                                onLikeClick = { onLikePost(post.id) },
                                onSaveClick = { onSavePost(post.id) },
                                onCommentSubmit = { /* comment */ },
                                badgeResolver = { resolvedBadges },
                                onBadgeClick = onBadgeClick?.let { cb -> { _, b -> cb(b) } }
                            )
                        }
                    }
                }
            }

            ProfileSubTab.CREDENTIALS -> {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = VetoCardBackground,
                        shadowElevation = 1.dp,
                        border = BorderStroke(1.dp, VetoCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            if (resolvedBadges.isNotEmpty()) {
                                Text(
                                    text = stringResource(id = R.string.badge_section_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                ProfessionalBadgeRow(
                                    badges = resolvedBadges,
                                    compact = false,
                                    maxVisible = 6,
                                    onBadgeClick = onBadgeClick
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                            }

                            Text(
                                text = "Education & Training",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = user.education,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VetoTextSecondary
                            )

                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "Clinical Competencies & Skills",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            user.skills.forEach { skill ->
                                Row(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = VetoSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = skill,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VetoTextHeading
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "Board Certifications & Fellowships",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (user.certifications.isEmpty()) {
                                Text(
                                    text = "No certifications recorded yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoTextSubtle
                                )
                            } else {
                                user.certifications.forEach { cert ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Verified, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(16.dp))
                                        Text(text = cert, style = MaterialTheme.typography.bodyMedium, color = VetoTextHeading)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "Languages",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = user.languages.joinToString(" • "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = VetoTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // About VETO & App Information Footer
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                color = VetoCardBackground,
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, VetoCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.veto_mascot_icon_1794778361848),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(id = R.string.about_veto_title),
                                    style = VetoTypography.cardTitle,
                                    color = VetoTextHeading
                                )
                                Text(
                                    text = stringResource(id = R.string.app_brand_tagline),
                                    style = VetoTypography.metadata,
                                    color = VetoTextMuted
                                )
                            }
                        }
                        Surface(
                            color = VetoIceTeal,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = VetoTypography.badge,
                                color = VetoPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = stringResource(id = R.string.about_veto_description),
                        style = VetoTypography.secondaryDescription,
                        color = VetoTextSecondary
                    )

                    HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)

                    Text(
                        text = stringResource(id = R.string.app_credit_author),
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Medium,
                        color = VetoTextMuted,
                        modifier = Modifier.testTag("about_branding_credit")
                    )
                }
            }
        }
    }
    }
}

@Composable
fun StatCounter(count: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.widthIn(min = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count,
            style = VetoTypography.statValue,
            color = VetoPrimary
        )
        Text(
            text = label,
            style = VetoTypography.statLabel,
            color = VetoTextSubtle,
            textAlign = TextAlign.Center
        )
    }
}

private data class AppThemeOptionSpec(
    val theme: AppTheme,
    val titleRes: Int,
    val descRes: Int,
    val primarySwatch: Color,
    val deepSwatch: Color,
    val secondarySwatch: Color,
    val backgroundSwatch: Color
)
