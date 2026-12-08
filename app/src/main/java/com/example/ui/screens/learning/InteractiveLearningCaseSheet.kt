package com.example.ui.screens.learning

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.models.*
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSheetHeader
import com.example.ui.components.learning.CmeBadge
import com.example.ui.components.learning.EducationDisclaimerBanner
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InteractiveLearningCaseSheet(
    case: ClinicalLearningCase,
    progress: LearningCaseProgress?,
    onSubmitAnswer: (stepId: String, optionId: String) -> Unit,
    onNextStep: () -> Unit,
    onCompleteCase: () -> Unit,
    onResetCase: () -> Unit,
    onDismiss: () -> Unit
) {
    val totalSteps = case.steps.size
    val currentStepIndex = (progress?.currentStepIndex ?: 0).coerceIn(0, totalSteps - 1)
    val currentStep = case.steps.getOrNull(currentStepIndex)
    val selectedOptionId = progress?.answers?.get(currentStep?.id ?: "")
    val hasAnsweredCurrentStep = selectedOptionId != null
    val isFinished = progress?.isCompleted == true || (currentStepIndex == totalSteps - 1 && hasAnsweredCurrentStep)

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
                title = case.title,
                subtitle = "${case.specialty} • ${case.cpdPoints} CPD Credits",
                leadingIcon = Icons.Filled.Quiz,
                leadingBadgeText = case.specialty,
                onDismiss = onDismiss
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Step Progress Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 20.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isFinished && progress?.isCompleted == true) "Simulation Completed" else "Step ${currentStepIndex + 1} of $totalSteps: ${currentStep?.stage?.displayName ?: ""}",
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Bold,
                        color = VetoPrimary,
                        modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                    )
                    Text(
                        text = "Score: ${progress?.earnedXp ?: 0} XP",
                        style = VetoTypography.badge,
                        color = VetoWarning
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                val progressFraction = if (isFinished && progress?.isCompleted == true) 1.0f else (currentStepIndex + 1).toFloat() / totalSteps.toFloat()
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = VetoPrimary,
                    trackColor = VetoIceTeal
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Disclaimer Banner
                item {
                    EducationDisclaimerBanner()
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Case Title & Signalment Card
                item {
                    Text(
                        text = case.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                        border = BorderStroke(1.dp, VetoCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(imageVector = Icons.Filled.Pets, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Patient Signalment: ${case.signalment.species.displayName} (${case.signalment.breed})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Age: ${case.signalment.age} • Sex: ${case.signalment.sex} • Weight: ${case.signalment.weightKg} kg",
                                style = MaterialTheme.typography.bodySmall,
                                color = VetoTextSubtle
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Chief Complaint: ${case.signalment.chiefComplaint}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = VetoError
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Patient Vitals Card (if available)
                if (case.patientVitals != null) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = VetoSurfaceSubtle),
                            border = BorderStroke(1.dp, VetoOutline)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Triage Vital Signs & Physical Exam",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                Spacer(modifier = Modifier.height(8.dp))

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    maxItemsInEachRow = 3
                                ) {
                                    Column(modifier = Modifier.weight(1f).widthIn(min = 90.dp)) {
                                        Text("HR: ${case.patientVitals.heartRateBpm} bpm", style = VetoTypography.secondaryDescription, fontWeight = FontWeight.SemiBold, color = VetoTextHeading)
                                        Text("RR: ${case.patientVitals.respiratoryRateBrpm} brpm", style = VetoTypography.secondaryDescription, fontWeight = FontWeight.SemiBold, color = VetoTextHeading)
                                        Text("Temp: ${case.patientVitals.temperatureCelsius}°C", style = VetoTypography.secondaryDescription, fontWeight = FontWeight.SemiBold, color = VetoTextHeading)
                                    }
                                    Column(modifier = Modifier.weight(1f).widthIn(min = 90.dp)) {
                                        Text("CRT: ${case.patientVitals.capillaryRefillTimeSec}s", style = VetoTypography.secondaryDescription, color = VetoTextHeading)
                                        Text("MM: ${case.patientVitals.mucousMembranes}", style = VetoTypography.secondaryDescription, color = VetoTextHeading)
                                        Text("BP: ${case.patientVitals.bloodPressureSystolic} mmHg", style = VetoTypography.secondaryDescription, color = VetoTextHeading)
                                    }
                                    Column(modifier = Modifier.weight(1f).widthIn(min = 90.dp)) {
                                        Text("Mentation: ${case.patientVitals.mentation}", style = VetoTypography.secondaryDescription, color = VetoTextHeading)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                // If finished and marked completed, show summary screen
                if (isFinished && progress?.isCompleted == true) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = VetoSuccessContainer),
                            border = BorderStroke(1.dp, VetoSuccess)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = null,
                                    tint = VetoSuccess,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Clinical Simulation Passed!",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoOnSuccessContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Final Assessment Score: ${progress.finalScore}% • +${case.cpdPoints} CPD Credits",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoOnSuccessContainer
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = case.clinicalDebrief,
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoOnSuccessContainer
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = onResetCase,
                                    colors = ButtonDefaults.buttonColors(containerColor = VetoSuccess),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Retake Case Simulation", style = VetoTypography.button)
                                }
                            }
                        }
                    }
                } else if (currentStep != null) {
                    // Question Prompt for current step
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                            border = BorderStroke(1.dp, VetoCardBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = currentStep.title,
                                    style = VetoTypography.cardTitle,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = currentStep.prompt,
                                    style = VetoTypography.body,
                                    color = VetoTextHeading
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Choose the optimal clinical decision:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextSubtle
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Options list
                    itemsIndexed(currentStep.options) { index, option ->
                        val isSelected = selectedOptionId == option.id
                        val isCorrect = option.isCorrect
                        val showResult = hasAnsweredCurrentStep

                        val cardBg = when {
                            !showResult && isSelected -> VetoIceTeal
                            showResult && isCorrect -> VetoSuccessContainer
                            showResult && isSelected && !isCorrect -> VetoErrorContainer
                            else -> VetoCardBackground
                        }

                        val cardBorder = when {
                            !showResult && isSelected -> VetoPrimary
                            showResult && isCorrect -> VetoSuccess
                            showResult && isSelected && !isCorrect -> VetoError
                            else -> VetoCardBorder
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable(enabled = !hasAnsweredCurrentStep) {
                                    onSubmitAnswer(currentStep.id, option.id)
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            border = BorderStroke(if (isSelected || (showResult && isCorrect)) 1.5.dp else 1.dp, cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    showResult && isCorrect -> VetoSuccess
                                                    showResult && isSelected && !isCorrect -> VetoError
                                                    isSelected -> VetoPrimary
                                                    else -> VetoBackground
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (showResult && isCorrect) {
                                            Icon(imageVector = Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        } else if (showResult && isSelected && !isCorrect) {
                                            Icon(imageVector = Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        } else {
                                            Text(
                                                text = ('A' + index).toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color.White else VetoTextHeading
                                            )
                                        }
                                    }

                                    Text(
                                        text = option.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = VetoTextHeading,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Explanation text shown after answering
                                if (showResult && (isSelected || isCorrect)) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        color = VetoCardBackground.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = if (isCorrect) "✓ Clinical Rationale:" else "✗ Diagnostic Feedback:",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCorrect) VetoOnSuccessContainer else VetoOnErrorContainer
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = option.explanation,
                                                style = VetoTypography.secondaryDescription,
                                                color = VetoTextHeading
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Actions
            if (!isFinished || progress?.isCompleted != true) {
                Surface(
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            if (currentStepIndex < totalSteps - 1) {
                                Button(
                                    onClick = onNextStep,
                                    enabled = hasAnsweredCurrentStep,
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
                                        Text("Next Clinical Step", style = VetoTypography.button, textAlign = TextAlign.Center)
                                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else {
                                Button(
                                    onClick = onCompleteCase,
                                    enabled = hasAnsweredCurrentStep,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = VetoSuccess)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(imageVector = Icons.Filled.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("Complete Case & Claim CME Points", style = VetoTypography.button, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
