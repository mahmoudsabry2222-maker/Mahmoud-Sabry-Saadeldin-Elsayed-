@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.*
import com.example.ui.theme.*

@Composable
fun EmergencyCaseCard(
    emergencyCase: EmergencyCase,
    onClick: () -> Unit,
    onSaveToggle: () -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val priorityColor = Color(emergencyCase.priority.colorHex)
    val isCritical = emergencyCase.priority == EmergencyPriority.CRITICAL

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("emergency_case_card_${emergencyCase.id}"),
        shape = RoundedCornerShape(18.dp),
        color = VetoCardBackground,
        border = BorderStroke(
            width = if (isCritical) 2.dp else 1.dp,
            color = if (isCritical) priorityColor else priorityColor.copy(alpha = 0.35f)
        ),
        shadowElevation = if (isCritical) 3.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            // Header Row: Priority Badge, Category/Species, and Save Bookmark
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Priority Badge
                    Surface(
                        color = priorityColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, priorityColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isCritical) Icons.Filled.Warning else Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = priorityColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = emergencyCase.priority.displayName.uppercase(),
                                style = VetoTypography.badge,
                                color = priorityColor
                            )
                        }
                    }

                    // Species / Category Chip
                    Surface(
                        color = VetoSurfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${emergencyCase.species.displayName.substringBefore(" ")} • ${emergencyCase.emergencyCategory.displayName.substringBefore("&").trim()}",
                            style = VetoTypography.badge.copy(fontWeight = FontWeight.Medium),
                            color = VetoTextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Status Badge if not active
                    if (emergencyCase.status != EmergencyStatus.ACTIVE) {
                        Surface(
                            color = Color(emergencyCase.status.colorHex).copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = emergencyCase.status.displayName,
                                style = VetoTypography.badge,
                                color = Color(emergencyCase.status.colorHex),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSaveToggle,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("save_emergency_${emergencyCase.id}")
                ) {
                    Icon(
                        imageVector = if (emergencyCase.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (emergencyCase.isSaved) "Saved" else "Save",
                        tint = if (emergencyCase.isSaved) VetoPrimary else VetoTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Chief Emergency Headline
            Text(
                text = emergencyCase.chiefEmergency,
                style = VetoTypography.cardTitle.copy(fontWeight = FontWeight.Bold),
                color = VetoTextHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Red Flags Indicators (if any)
            if (emergencyCase.redFlags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "Red Flags",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(14.dp)
                    )
                    emergencyCase.redFlags.take(2).forEach { flag ->
                        Surface(
                            color = VetoErrorContainer,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.5.dp, Color(0xFFEF4444).copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = flag.displayName,
                                style = VetoTypography.badge,
                                color = VetoOnErrorContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (emergencyCase.redFlags.size > 2) {
                        Text(
                            text = "+${emergencyCase.redFlags.size - 2}",
                            style = VetoTypography.badge,
                            color = Color(0xFFDC2626)
                        )
                    }
                }
            }

            // Clinical Signs Preview
            if (emergencyCase.clinicalSigns.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = emergencyCase.clinicalSigns,
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Quick Signalment (Breed, Age, Weight)
            val signalment = listOfNotNull(
                emergencyCase.breed?.takeIf { it.isNotBlank() },
                emergencyCase.age?.takeIf { it.isNotBlank() },
                emergencyCase.weight?.takeIf { it.isNotBlank() }
            ).joinToString(" • ")

            if (signalment.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Patient: $signalment",
                    style = VetoTypography.label.copy(fontWeight = FontWeight.SemiBold),
                    color = VetoPrimary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Footer: Author & Verification, Response Count, Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Author row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(VetoPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = emergencyCase.authorAvatarInitials.ifBlank { emergencyCase.authorName.take(2).uppercase() },
                            style = VetoTypography.badge,
                            color = Color.White
                        )
                    }
                    Text(
                        text = emergencyCase.authorName,
                        style = VetoTypography.secondaryDescription.copy(fontWeight = FontWeight.SemiBold),
                        color = VetoTextHeading,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (emergencyCase.authorVerificationStatus == VerificationStatus.VERIFIED) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified DVM",
                            tint = VetoBadgeGold,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "• ${emergencyCase.createdAt}",
                        style = VetoTypography.caption,
                        color = VetoTextSecondary,
                        maxLines = 1
                    )
                }

                // Response count badge
                Surface(
                    color = if (emergencyCase.responsesCount > 0) VetoIceTeal else VetoSurfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ModeComment,
                            contentDescription = null,
                            tint = if (emergencyCase.responsesCount > 0) VetoPrimary else VetoTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${emergencyCase.responsesCount} responses",
                            style = VetoTypography.badge,
                            color = if (emergencyCase.responsesCount > 0) VetoPrimary else VetoTextSecondary
                        )
                    }
                }
            }

            val authorBadges = badgeResolver(emergencyCase.author)
            if (authorBadges.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                ProfessionalBadgeRow(
                    badges = authorBadges,
                    compact = true,
                    maxVisible = 3,
                    onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(emergencyCase.author, b) } }
                )
            }
        }
    }
}
