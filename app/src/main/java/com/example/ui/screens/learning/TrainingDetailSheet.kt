@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.util.CurrencyFormatter
import com.example.models.Training
import com.example.ui.components.SectionHeader
import com.example.ui.components.VetoAvatar
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSheetHeader
import com.example.ui.components.learning.CmeBadge
import com.example.ui.components.learning.EducationDisclaimerBanner
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun TrainingDetailSheet(
    training: Training,
    isEnrolled: Boolean,
    isSaved: Boolean,
    onEnrollClick: () -> Unit,
    onCancelEnrollmentClick: () -> Unit,
    onCompleteTrainingClick: () -> Unit,
    onToggleSaveClick: () -> Unit,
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
                title = training.title,
                subtitle = training.specialty.ifBlank { training.category.displayName },
                leadingIcon = Icons.Filled.School,
                leadingBadgeText = training.category.displayName,
                onDismiss = onDismiss,
                trailingActions = {
                    IconButton(
                        onClick = onToggleSaveClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Save",
                            tint = if (isSaved) VetoPrimary else VetoTextSubtle
                        )
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CmeBadge(cpdPoints = training.cpdPoints)
                        Surface(
                            color = VetoIceTeal,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = training.format.displayNameEn,
                                style = VetoTypography.badge,
                                color = VetoPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Date, Format & Location card
                    VetoPremiumCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(imageVector = Icons.Outlined.CalendarMonth, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(18.dp))
                                Text(text = training.date, style = VetoTypography.body, color = VetoTextHeading, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(imageVector = Icons.Outlined.LocationOn, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(18.dp))
                                Text(text = "${training.location} (${training.type.displayName})", style = VetoTypography.body, color = VetoTextHeading)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(imageVector = Icons.Outlined.Speed, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(18.dp))
                                Text(text = "Target Level: ${training.difficulty.displayName}", style = VetoTypography.body, color = VetoTextHeading)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(imageVector = Icons.Outlined.People, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(18.dp))
                                Text(text = "${training.seatsLeft} seats remaining (Class capacity: ${training.totalSeats})", style = VetoTypography.body, color = VetoTextHeading)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    EducationDisclaimerBanner()

                    Spacer(modifier = Modifier.height(16.dp))

                    SectionHeader(title = "Course Description")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = training.description,
                        style = VetoTypography.body,
                        color = VetoTextHeading
                    )

                    if (training.learningObjectives.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        SectionHeader(title = "Learning Objectives")
                        Spacer(modifier = Modifier.height(8.dp))
                        training.learningObjectives.forEach { obj ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = VetoSuccess,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .padding(top = 2.dp)
                                )
                                Text(
                                    text = obj,
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (training.syllabus.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        SectionHeader(title = "Course Syllabus & Wet-Labs")
                        Spacer(modifier = Modifier.height(8.dp))
                        training.syllabus.forEach { module ->
                            VetoPremiumCard(
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = module.title,
                                            style = VetoTypography.body,
                                            fontWeight = FontWeight.Bold,
                                            color = VetoTextHeading,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = VetoIceTeal,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "${module.durationMinutes} min",
                                                style = VetoTypography.badge,
                                                color = VetoPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = module.description,
                                        style = VetoTypography.secondaryDescription,
                                        color = VetoTextSubtle
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    SectionHeader(title = "Lead Faculty / Specialist")
                    Spacer(modifier = Modifier.height(8.dp))
                    VetoPremiumCard(shape = RoundedCornerShape(16.dp)) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VetoAvatar(
                                name = training.trainer.name,
                                avatarUrl = training.trainer.avatarUrl,
                                size = 48
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = training.trainer.name,
                                    style = VetoTypography.body,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                Text(
                                    text = training.trainer.title ?: "Veterinary Specialist",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Action Bar
            Surface(
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isEnrolled) {
                            OutlinedButton(
                                onClick = onCancelEnrollmentClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoError),
                                border = BorderStroke(1.dp, VetoError)
                            ) {
                                Text("Cancel Enrollment", style = VetoTypography.compactButton, textAlign = TextAlign.Center, maxLines = 2)
                            }

                            Button(
                                onClick = onCompleteTrainingClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VetoSuccess)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(imageVector = Icons.Filled.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Claim Certificate", style = VetoTypography.compactButton, textAlign = TextAlign.Center, maxLines = 2)
                                }
                            }
                        } else {
                            Button(
                                onClick = onEnrollClick,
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
                                    val isArabic = Locale.getDefault().language.equals("ar", ignoreCase = true)
                                    val formattedFee = CurrencyFormatter.formatTrainingFee(
                                        amount = training.price,
                                        currencyCode = training.currency,
                                        isArabic = isArabic
                                    )
                                    Icon(imageVector = Icons.Filled.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Enroll Now ($formattedFee)", style = VetoTypography.button, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
