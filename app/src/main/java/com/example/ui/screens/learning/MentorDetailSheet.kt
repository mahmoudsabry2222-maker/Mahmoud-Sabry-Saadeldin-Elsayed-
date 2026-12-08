@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.models.MentorProfile
import com.example.ui.components.SectionHeader
import com.example.ui.components.VetoAvatar
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSheetHeader
import com.example.ui.components.learning.EducationDisclaimerBanner
import com.example.ui.theme.*

@Composable
fun MentorDetailSheet(
    mentor: MentorProfile,
    onRequestMentorshipClick: () -> Unit,
    onDismiss: () -> Unit
) {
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
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VetoSheetHeader(
                title = "Specialist Profile",
                subtitle = mentor.specialty,
                leadingIcon = Icons.Filled.SupervisorAccount,
                onDismiss = onDismiss
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .weight(1f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
            ) {
                item {
                    // Profile Header Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                        border = BorderStroke(1.dp, VetoCardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            VetoAvatar(
                                name = mentor.user.name,
                                avatarUrl = mentor.user.avatarUrl,
                                size = 72
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = mentor.user.name,
                                    style = VetoTypography.cardTitle,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading,
                                    textAlign = TextAlign.Center
                                )
                                if (mentor.isVerifiedSpecialist) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = "Verified Specialist",
                                        tint = VetoPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = mentor.specialty,
                                style = VetoTypography.body,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${mentor.institution} • ${mentor.yearsExperience}+ Years Experience",
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSubtle,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                maxItemsInEachRow = 3
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).widthIn(min = 84.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = "Rating", style = VetoTypography.caption, color = VetoTextSubtle, textAlign = TextAlign.Center)
                                    Text(text = "⭐ %.1f".format(mentor.rating), style = VetoTypography.statValue, color = VetoTextHeading)
                                }
                                Column(
                                    modifier = Modifier.weight(1f).widthIn(min = 84.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = "Total Mentees", style = VetoTypography.caption, color = VetoTextSubtle, textAlign = TextAlign.Center)
                                    Text(text = "${mentor.menteesCount}", style = VetoTypography.statValue, color = VetoTextHeading)
                                }
                                Column(
                                    modifier = Modifier.weight(1f).widthIn(min = 84.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = "Available Slots", style = VetoTypography.caption, color = VetoTextSubtle, textAlign = TextAlign.Center)
                                    Text(text = "${mentor.availableSlots}", style = VetoTypography.statValue, color = if (mentor.availableSlots > 0) VetoSuccess else VetoError)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    EducationDisclaimerBanner()

                    Spacer(modifier = Modifier.height(16.dp))

                    // Bio
                    Text(
                        text = "About the Mentor",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = mentor.bio,
                        style = VetoTypography.body,
                        color = VetoTextHeading
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Focus Areas
                    Text(
                        text = "Clinical Mentorship Areas",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    mentor.areas.forEach { area ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                            border = BorderStroke(1.dp, VetoCardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = VetoPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = area.displayName,
                                    style = VetoTypography.secondaryDescription,
                                    fontWeight = FontWeight.Medium,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Species & Languages
                    Text(
                        text = "Species & Languages",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        mentor.speciesFocus.forEach { s ->
                            Surface(color = VetoIceTeal, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = s.displayName,
                                    style = VetoTypography.badge,
                                    color = VetoPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        mentor.languages.forEach { l ->
                            Surface(color = VetoSurfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = l,
                                    style = VetoTypography.badge,
                                    color = VetoTextHeading,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Apply CTA
            Surface(
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = onRequestMentorshipClick,
                            enabled = mentor.isAcceptingMentees,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(imageVector = Icons.Filled.School, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (mentor.isAcceptingMentees) "Apply for 1-on-1 Mentorship" else "Mentor Currently Unavailable",
                                    style = VetoTypography.button,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
