package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.MentorProfile
import com.example.models.MentorshipArea
import com.example.ui.components.VetoAvatar
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MentorshipSheet(
    mentors: List<MentorProfile>,
    onRequestMentorship: (mentorId: String, topicArea: MentorshipArea, message: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMentorForRequest by remember { mutableStateOf<MentorProfile?>(null) }
    var selectedTopicArea by remember { mutableStateOf(MentorshipArea.SMALL_ANIMAL_SURGERY) }
    var requestMessage by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VetoBackground,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = VetoOutline)
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
        ) {
            VetoSheetHeader(
                title = "Find a Veterinary Mentor",
                subtitle = "1-on-1 surgical & diagnostic clinical guidance",
                leadingIcon = Icons.Filled.School,
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
            Spacer(modifier = Modifier.height(14.dp))

            if (selectedMentorForRequest != null) {
                // Request Dialog Mode
                val mentor = selectedMentorForRequest!!
                Surface(
                    color = VetoCardBackground,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Send Mentorship Request to ${mentor.user.name}",
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Select Focus Area:", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(6.dp))
                        mentor.mentorshipAreas.forEach { area ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedTopicArea = area }
                                    .padding(vertical = 2.dp)
                            ) {
                                RadioButton(
                                    selected = selectedTopicArea == area,
                                    onClick = { selectedTopicArea = area }
                                )
                                Text(
                                    text = area.displayName,
                                    style = VetoTypography.body,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = requestMessage,
                            onValueChange = { requestMessage = it },
                            label = { Text("Introduce your clinical goals...", style = VetoTypography.inputLabel) },
                            placeholder = { Text("e.g., I would like guidance on reading complex thoracic radiographs and emergency ultrasound...", style = VetoTypography.inputPlaceholder) },
                            textStyle = VetoTypography.inputText,
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { selectedMentorForRequest = null },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Cancel", style = VetoTypography.button)
                            }
                            Button(
                                onClick = {
                                    onRequestMentorship(mentor.id, selectedTopicArea, requestMessage)
                                    selectedMentorForRequest = null
                                },
                                enabled = requestMessage.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Send Request", style = VetoTypography.button, color = Color.White)
                            }
                        }
                    }
                }
            } else if (mentors.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    VetoEmptyState(
                        title = "No mentors available right now",
                        message = "Senior specialists accepting 1-on-1 surgical and diagnostic guidance will appear here.",
                        icon = Icons.Outlined.School
                    )
                }
            } else {
                // List of Mentors
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 60.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(mentors) { mentor ->
                        MentorCard(
                            mentor = mentor,
                            onRequestClick = { selectedMentorForRequest = mentor }
                        )
                    }
                }
            }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MentorCard(
    mentor: MentorProfile,
    onRequestClick: () -> Unit
) {
    Surface(
        color = VetoCardBackground,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, VetoCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 180.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VetoAvatar(
                        initials = mentor.user.avatarInitials,
                        name = mentor.user.name,
                        avatarUrl = mentor.user.avatarUrl,
                        size = 54,
                        backgroundColor = VetoIceTeal,
                        textColor = VetoPrimary,
                        isVerified = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mentor.user.name,
                            style = VetoTypography.cardTitle,
                            color = VetoTextHeading
                        )
                        Text(
                            text = mentor.specialty,
                            style = VetoTypography.secondaryDescription,
                            fontWeight = FontWeight.SemiBold,
                            color = VetoPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.Star, contentDescription = null, tint = VetoBadgeGold, modifier = Modifier.size(14.dp))
                            Text(text = "${mentor.rating} (${mentor.experienceYears} yrs exp)", style = VetoTypography.caption, color = VetoTextSubtle)
                        }
                    }
                }

                // Online/Availability Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (mentor.isAvailable) VetoSuccess.copy(alpha = 0.1f) else VetoWarning.copy(alpha = 0.1f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (mentor.isAvailable) VetoSuccess else VetoWarning)
                        )
                        Text(
                            text = if (mentor.isAvailable) "Accepting" else "Full",
                            style = VetoTypography.badge,
                            color = if (mentor.isAvailable) VetoSuccess else VetoWarning
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = mentor.aboutMentorship,
                style = VetoTypography.secondaryDescription,
                color = VetoTextSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                mentor.mentorshipAreas.forEach { area ->
                    Surface(
                        color = VetoSurfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = area.displayName,
                            style = VetoTypography.caption,
                            color = VetoTextHeading,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onRequestClick,
                enabled = mentor.isAvailable,
                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Request Mentorship", style = VetoTypography.button, color = Color.White)
            }
        }
    }
}
