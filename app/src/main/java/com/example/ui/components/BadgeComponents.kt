@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.models.BadgeSanitizer
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeStatus
import com.example.models.ProfessionalBadgeType
import com.example.models.User
import com.example.ui.theme.*
import java.text.DateFormat
import java.util.Date

private data class BadgeVisualStyle(
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color,
    val icon: ImageVector
)

@Composable
private fun rememberBadgeStyle(type: ProfessionalBadgeType): BadgeVisualStyle {
    return when (type) {
        ProfessionalBadgeType.VERIFIED_VETERINARIAN -> BadgeVisualStyle(
            containerColor = VetoIceTeal,
            contentColor = VetoPrimary,
            borderColor = VetoPrimary.copy(alpha = 0.35f),
            icon = Icons.Filled.VerifiedUser
        )
        ProfessionalBadgeType.UNIVERSITY_FACULTY -> BadgeVisualStyle(
            containerColor = Color(0xFFE0E7FF),
            contentColor = Color(0xFF3730A3),
            borderColor = Color(0xFF4F46E5).copy(alpha = 0.35f),
            icon = Icons.Filled.School
        )
        ProfessionalBadgeType.VERIFIED_SPECIALIST -> BadgeVisualStyle(
            containerColor = Color(0xFFD1FAE5),
            contentColor = Color(0xFF065F46),
            borderColor = Color(0xFF059669).copy(alpha = 0.35f),
            icon = Icons.Filled.WorkspacePremium
        )
        ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL -> BadgeVisualStyle(
            containerColor = LocalVetoColors.current.premiumGoldContainer,
            contentColor = LocalVetoColors.current.onPremiumGoldContainer,
            borderColor = VetoBadgeGold.copy(alpha = 0.72f),
            icon = Icons.Filled.MilitaryTech
        )
    }
}

@Composable
fun ProfessionalBadgeChip(
    badge: ProfessionalBadge,
    compact: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
    val style = rememberBadgeStyle(badge.type)
    val baseTitle = badge.localizedTitle(isArabic)
    val displayLabel = when (badge.type) {
        ProfessionalBadgeType.VERIFIED_SPECIALIST -> {
            val spec = badge.verifiedSpecialty?.trim().orEmpty()
            if (spec.isNotBlank()) {
                if (compact) "${if (isArabic) "أخصائي" else "Specialist"}: $spec" else "$baseTitle • $spec"
            } else {
                baseTitle
            }
        }
        ProfessionalBadgeType.UNIVERSITY_FACULTY -> {
            val inst = badge.issuingAuthorityOrInstitution.trim()
            if (!compact && inst.isNotBlank()) "$baseTitle • $inst" else baseTitle
        }
        else -> baseTitle
    }

    val cdText = buildString {
        append(badge.localizedTitle(isArabic))
        badge.verifiedSpecialty?.takeIf { it.isNotBlank() }?.let { append(", $it") }
        if (badge.issuingAuthorityOrInstitution.isNotBlank()) {
            append(", ${badge.issuingAuthorityOrInstitution}")
        }
    }

    val baseModifier = modifier
        .testTag("badge_chip_${badge.type.name.lowercase()}")
        .semantics { contentDescription = cdText }
        .let { m ->
            if (onClick != null) {
                m.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onClick)
            } else {
                m
            }
        }

    Surface(
        modifier = baseModifier,
        shape = RoundedCornerShape(10.dp),
        color = style.containerColor,
        border = BorderStroke(1.dp, style.borderColor)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = style.contentColor,
                modifier = Modifier.size(if (compact) 13.dp else 16.dp)
            )
            Text(
                text = displayLabel,
                style = VetoTypography.badge,
                color = style.contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Renders strictly active, non-expired public badges. Suspended/expired/revoked/pending badges
 * are filtered defensively here as well as in repositories and mappers.
 */
@Composable
fun ProfessionalBadgeRow(
    badges: List<ProfessionalBadge>,
    compact: Boolean = true,
    maxVisible: Int = 4,
    onBadgeClick: ((ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeBadges = remember(badges) {
        BadgeSanitizer.filterActivePublicBadges(badges)
    }
    if (activeBadges.isEmpty()) return

    val visible = activeBadges.take(maxVisible)
    val overflow = activeBadges.size - visible.size

    FlowRow(
        modifier = modifier.testTag("professional_badge_row"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        visible.forEach { badge ->
            ProfessionalBadgeChip(
                badge = badge,
                compact = compact,
                onClick = onBadgeClick?.let { cb -> { cb(badge) } }
            )
        }
        if (overflow > 0) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = VetoSurfaceVariant,
                border = BorderStroke(1.dp, VetoCardBorder)
            ) {
                Text(
                    text = "+$overflow",
                    style = VetoTypography.badge,
                    color = VetoTextSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun BadgeDetailsSheet(
    owner: User,
    badge: ProfessionalBadge,
    onDismiss: () -> Unit,
    onNominateColleague: ((User) -> Unit)? = null
) {
    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
    val style = rememberBadgeStyle(badge.type)
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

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
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("badge_details_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(id = R.string.badge_details_title),
                    style = VetoTypography.sectionHeading,
                    color = VetoTextHeading,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("badge_details_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(id = R.string.action_close),
                        tint = VetoTextSubtle
                    )
                }
            }

            // Highlight Credential Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = style.containerColor.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, style.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = style.icon,
                            contentDescription = null,
                            tint = style.contentColor,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = badge.localizedTitle(isArabic),
                                style = VetoTypography.cardTitle,
                                fontWeight = FontWeight.Bold,
                                color = style.contentColor
                            )
                            Text(
                                text = if (isArabic) badge.publicTitleEn else badge.publicTitleAr,
                                style = VetoTypography.caption,
                                color = style.contentColor.copy(alpha = 0.85f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VetoCardBackground
                        ) {
                            Text(
                                text = badge.status.localizedLabel(isArabic),
                                style = VetoTypography.badge,
                                color = if (badge.status == ProfessionalBadgeStatus.ACTIVE) VetoSuccess else VetoError,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "${owner.name}${owner.title.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""}",
                        style = VetoTypography.body,
                        fontWeight = FontWeight.SemiBold,
                        color = VetoTextHeading
                    )
                }
            }

            // Public Verification Metadata (strictly no private paths, hashes, IDs, or internal notes)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (badge.issuingAuthorityOrInstitution.isNotBlank()) {
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_issuing_authority),
                            value = badge.issuingAuthorityOrInstitution
                        )
                    }
                    badge.faculty?.takeIf { it.isNotBlank() }?.let {
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_faculty_label),
                            value = it
                        )
                    }
                    badge.department?.takeIf { it.isNotBlank() }?.let {
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_department_label),
                            value = it
                        )
                    }
                    badge.academicPosition?.takeIf { it.isNotBlank() }?.let {
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_academic_position_label),
                            value = it
                        )
                    }
                    badge.verifiedSpecialty?.takeIf { it.isNotBlank() }?.let {
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_verified_specialty_label),
                            value = it
                        )
                    }
                    badge.criteria?.takeIf { it.isNotBlank() }?.let {
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_criteria_label),
                            value = it
                        )
                    }
                    badge.decisionRationale?.takeIf { it.isNotBlank() }?.let {
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_rationale_label),
                            value = it
                        )
                    }

                    if (badge.issuedAtMillis > 0L) {
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_issued_date_label),
                            value = dateFormatter.format(Date(badge.issuedAtMillis))
                        )
                    }
                    badge.expiresAtMillis?.takeIf { it > 0L }?.let { exp ->
                        BadgeDetailField(
                            label = stringResource(id = R.string.badge_expires_date_label),
                            value = dateFormatter.format(Date(exp))
                        )
                    }
                    badge.nextReverificationAtMillis?.takeIf { it > 0L }?.let { rev ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = VetoTextSubtle,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${stringResource(id = R.string.badge_next_reverification_label)}: ${dateFormatter.format(Date(rev))}",
                                style = VetoTypography.caption,
                                color = VetoTextSecondary
                            )
                        }
                    }
                }
            }

            // Privacy Isolation Notice
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VetoSurfaceVariant,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = VetoPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.badge_private_evidence_notice),
                        style = VetoTypography.caption,
                        color = VetoTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (onNominateColleague != null &&
                owner.id.isNotBlank() &&
                owner.professionalBadges.none {
                    it.type == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL &&
                        it.status == ProfessionalBadgeStatus.ACTIVE
                }
            ) {
                OutlinedButton(
                    onClick = { onNominateColleague(owner) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("badge_details_nominate_btn")
                ) {
                    Icon(Icons.Filled.Stars, contentDescription = null, tint = VetoBadgeGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.badge_nominate_cta),
                        style = VetoTypography.compactButton
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgeDetailField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = VetoTypography.caption,
            color = VetoTextSubtle,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            style = VetoTypography.body,
            color = VetoTextHeading,
            fontWeight = FontWeight.Medium
        )
    }
}
