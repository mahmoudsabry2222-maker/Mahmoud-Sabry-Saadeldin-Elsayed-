package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.models.CaseOfTheWeek
import com.example.models.DiagnosisSubmission
import com.example.ui.components.SectionHeader
import com.example.ui.components.VetoAvatar
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CaseOfTheWeekSheet(
    challenge: CaseOfTheWeek?,
    onSubmitDiagnosis: (differential: String, diagnosticPlan: String, treatment: String) -> Unit,
    onDismiss: () -> Unit
) {
    var showSubmitForm by remember { mutableStateOf(false) }
    var diffInput by remember { mutableStateOf("") }
    var planInput by remember { mutableStateOf("") }
    var treatInput by remember { mutableStateOf("") }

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
        if (challenge == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VetoEmptyState(
                    title = "No Active Case of the Week",
                    message = "Grand rounds challenges will appear here once published by the VETO clinical board.",
                    icon = Icons.Filled.EmojiEvents,
                    actionLabel = "Close",
                    onActionClick = onDismiss
                )
            }
            return@ModalBottomSheet
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            VetoSheetHeader(
                title = "Case of the Week #${challenge.weekNumber}",
                subtitle = "Diagnostic Grand Rounds • +${challenge.rewardReputation} Pts",
                leadingIcon = Icons.Filled.EmojiEvents,
                onDismiss = onDismiss
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 60.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    // Case Overview Card
                    Surface(
                        color = VetoCardBackground,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = challenge.title,
                                style = VetoTypography.cardTitle,
                                color = VetoTextHeading
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${challenge.species.displayName} • ${challenge.breed} • ${challenge.age}",
                                style = VetoTypography.label,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoPrimary
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                            Text("Clinical Presentation & History:", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                            Text(text = challenge.historyAndPresentation, style = VetoTypography.body, color = VetoTextSecondary, modifier = Modifier.padding(top = 4.dp))

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Vitals & Physical Findings:", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                            Text(text = challenge.vitalSigns, style = VetoTypography.body, color = VetoTextSecondary, modifier = Modifier.padding(top = 4.dp))

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Key Diagnostic Clues:", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                            challenge.abnormalFindings.forEach { clue ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                ) {
                                    Text("•", style = VetoTypography.secondaryDescription, color = VetoPrimary, fontWeight = FontWeight.Bold)
                                    Text(text = clue, style = VetoTypography.secondaryDescription, color = VetoTextHeading, modifier = Modifier.weight(1f))
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            if (!showSubmitForm) {
                                Button(
                                    onClick = { showSubmitForm = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(imageVector = Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Submit Diagnostic Workup (+25 Pts)", style = VetoTypography.button, color = Color.White)
                                }
                            }
                        }
                    }
                }

                if (showSubmitForm) {
                    item {
                        Surface(
                            color = VetoIceTeal.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.5.dp, VetoPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Your Differential & Management Plan",
                                    style = VetoTypography.sectionHeading,
                                    color = VetoPrimary
                                )
                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = diffInput,
                                    onValueChange = { diffInput = it },
                                    label = { Text("Primary Differential Diagnosis", style = VetoTypography.inputLabel) },
                                    placeholder = { Text("e.g., Dilated Cardiomyopathy Stage B2", style = VetoTypography.inputPlaceholder) },
                                    textStyle = VetoTypography.inputText,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = planInput,
                                    onValueChange = { planInput = it },
                                    label = { Text("Diagnostic Confirmation Plan", style = VetoTypography.inputLabel) },
                                    placeholder = { Text("e.g., Echocardiogram, 24h Holter ECG, NT-proBNP", style = VetoTypography.inputPlaceholder) },
                                    textStyle = VetoTypography.inputText,
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = treatInput,
                                    onValueChange = { treatInput = it },
                                    label = { Text("Initial Therapeutic Approach", style = VetoTypography.inputLabel) },
                                    placeholder = { Text("e.g., Pimobendan, Sotalol, Enalapril", style = VetoTypography.inputPlaceholder) },
                                    textStyle = VetoTypography.inputText,
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { showSubmitForm = false },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Cancel", style = VetoTypography.button)
                                    }
                                    Button(
                                        onClick = {
                                            onSubmitDiagnosis(diffInput, planInput, treatInput)
                                            showSubmitForm = false
                                            diffInput = ""
                                            planInput = ""
                                            treatInput = ""
                                        },
                                        enabled = diffInput.isNotBlank() && planInput.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Submit", style = VetoTypography.button, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(title = "Colleague Submissions (${challenge.submissionsCount})")
                }

                items(challenge.submissions) { sub ->
                    SubmissionCard(sub)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubmissionCard(sub: DiagnosisSubmission) {
    Surface(
        color = VetoCardBackground,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VetoCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 160.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VetoAvatar(
                        initials = sub.author.avatarInitials,
                        name = sub.author.name,
                        avatarUrl = sub.author.avatarUrl,
                        size = 38,
                        backgroundColor = VetoSurfaceVariant,
                        textColor = VetoPrimary,
                        isVerified = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = sub.author.name, fontWeight = FontWeight.Bold, style = VetoTypography.body, color = VetoTextHeading)
                        Text(text = sub.author.specialty, style = VetoTypography.caption, color = VetoTextSubtle)
                    }
                }
                if (sub.isHelpfulAnswer) {
                    Surface(
                        color = VetoSuccess.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, tint = VetoSuccess, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Expert Approved", style = VetoTypography.badge, color = VetoSuccess)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Differential Diagnosis:", fontWeight = FontWeight.Bold, style = VetoTypography.label, color = VetoPrimary)
            Text(text = sub.differentialDiagnosis, style = VetoTypography.body, color = VetoTextHeading)

            Spacer(modifier = Modifier.height(8.dp))
            Text("Diagnostic Workup:", fontWeight = FontWeight.Bold, style = VetoTypography.label, color = VetoTextSecondary)
            Text(text = sub.diagnosticPlan, style = VetoTypography.secondaryDescription, color = VetoTextSecondary)

            Spacer(modifier = Modifier.height(8.dp))
            Text("Therapeutic Protocol:", fontWeight = FontWeight.Bold, style = VetoTypography.label, color = VetoTextSecondary)
            Text(text = sub.treatmentApproach, style = VetoTypography.secondaryDescription, color = VetoTextSecondary)
        }
    }
}
