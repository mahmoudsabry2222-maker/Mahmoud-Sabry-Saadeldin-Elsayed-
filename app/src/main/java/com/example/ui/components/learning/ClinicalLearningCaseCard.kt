@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.components.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.ClinicalLearningCase
import com.example.models.LearningCaseProgress
import com.example.models.TrainingDifficulty
import com.example.ui.theme.*

@Composable
fun ClinicalLearningCaseCard(
    case: ClinicalLearningCase,
    progress: LearningCaseProgress?,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompleted = progress?.isCompleted == true
    val currentStep = progress?.currentStepIndex ?: 0
    val totalSteps = case.steps.size

    val diffColor = when (case.difficulty) {
        TrainingDifficulty.BEGINNER -> Color(0xFF10B981)
        TrainingDifficulty.INTERMEDIATE -> Color(0xFF3B82F6)
        TrainingDifficulty.ADVANCED -> Color(0xFFF59E0B)
        TrainingDifficulty.EXPERT -> Color(0xFFEF4444)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCardClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
        border = BorderStroke(1.dp, if (isCompleted) Color(0xFF86EFAC) else VetoCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top badges row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = diffColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = case.difficulty.displayName,
                            style = VetoTypography.badge,
                            color = diffColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Surface(
                        color = VetoIceTeal,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = case.species.displayName,
                            style = VetoTypography.badge.copy(fontWeight = FontWeight.SemiBold),
                            color = VetoPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                CmeBadge(cpdPoints = case.cpdPoints)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Title
            Text(
                text = case.title,
                style = VetoTypography.cardTitle.copy(fontWeight = FontWeight.Bold),
                color = VetoTextHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Patient Presentation Snippet
            Surface(
                color = VetoBackground,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pets,
                        contentDescription = null,
                        tint = VetoPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Patient: ${case.signalment.species.displayName} (${case.signalment.breed}), ${case.signalment.age}, ${case.signalment.sex} • Chief Complaint: ${case.signalment.chiefComplaint}",
                        style = VetoTypography.secondaryDescription,
                        color = VetoTextHeading,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Meta Info: Specialty, Estimated Time, Steps + Action CTA
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = VetoTextSubtle,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${case.estimatedMinutes} min",
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSubtle
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FormatListNumbered,
                            contentDescription = null,
                            tint = VetoTextSubtle,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$totalSteps Simulation Steps",
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSubtle
                        )
                    }
                }

                // Status indication
                if (isCompleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Completed",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Passed (${progress?.finalScore ?: 100}%)",
                            style = VetoTypography.badge,
                            color = Color(0xFF10B981)
                        )
                    }
                } else if (progress != null && progress.answers.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircleOutline,
                            contentDescription = "In progress",
                            tint = VetoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Step ${currentStep + 1}/$totalSteps",
                            style = VetoTypography.badge,
                            color = VetoPrimary
                        )
                    }
                } else {
                    Button(
                        onClick = onCardClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VetoPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Text(
                            text = "Start Case",
                            style = VetoTypography.compactButton,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
