@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.components.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.MentorProfile
import com.example.ui.components.VetoAvatar
import com.example.ui.theme.*

@Composable
fun MentorProfileCard(
    mentor: MentorProfile,
    onMentorClick: () -> Unit,
    onRequestClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onMentorClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
        border = BorderStroke(1.dp, VetoCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Mentor Header (Avatar, Name, Specialty, Verification)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VetoAvatar(
                    name = mentor.user.name,
                    avatarUrl = mentor.user.avatarUrl,
                    size = 52
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = mentor.user.name,
                            style = VetoTypography.cardTitle.copy(fontWeight = FontWeight.Bold),
                            color = VetoTextHeading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (mentor.isVerifiedSpecialist) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified Specialist",
                                tint = VetoPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = mentor.specialty,
                        style = VetoTypography.secondaryDescription.copy(fontWeight = FontWeight.SemiBold),
                        color = VetoPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "${mentor.institution} • ${mentor.yearsExperience}+ yrs exp",
                        style = VetoTypography.caption,
                        color = VetoTextSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Rating Pill
                Surface(
                    color = VetoWarningContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Rating",
                            tint = VetoOnWarningContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "%.1f".format(mentor.rating),
                            style = VetoTypography.badge,
                            color = Color(0xFF92400E)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bio
            Text(
                text = mentor.bio,
                style = VetoTypography.secondaryDescription,
                color = VetoTextHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Specialty & Species Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                mentor.speciesFocus.take(2).forEach { species ->
                    Surface(
                        color = VetoBackground,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = species.displayName,
                            style = VetoTypography.caption,
                            color = VetoTextHeading,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                if (mentor.languages.isNotEmpty()) {
                    Surface(
                        color = VetoBackground,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = mentor.languages.first(),
                            style = VetoTypography.caption,
                            color = VetoTextSubtle,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Footer: Slots & Request Button
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (mentor.isAcceptingMentees) Color(0xFF10B981) else Color(0xFFEF4444))
                    )
                    Text(
                        text = if (mentor.isAcceptingMentees) "${mentor.availableSlots} mentorship slots available" else "Fully booked",
                        style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium),
                        color = if (mentor.isAcceptingMentees) Color(0xFF047857) else Color(0xFFB91C1C)
                    )
                }

                Button(
                    onClick = onRequestClick,
                    enabled = mentor.isAcceptingMentees,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VetoPrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 38.dp)
                ) {
                    Text(
                        text = "Request Mentorship",
                        style = VetoTypography.compactButton,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
