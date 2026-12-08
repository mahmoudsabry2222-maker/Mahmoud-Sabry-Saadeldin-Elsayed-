package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.EmergencyCase
import com.example.models.EmergencyReportReason
import com.example.ui.theme.*

@Composable
fun ReportEmergencyCaseDialog(
    emergencyCase: EmergencyCase,
    onDismiss: () -> Unit,
    onSubmitReport: (EmergencyReportReason, String?) -> Unit
) {
    var selectedReason by remember { mutableStateOf(EmergencyReportReason.MEDICAL_MISINFORMATION) }
    var detailsText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VetoCardBackground,
        modifier = Modifier.testTag("report_emergency_dialog"),
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text(
                    text = "Report Emergency Case",
                    style = VetoTypography.sectionHeading,
                    color = VetoTextHeading
                )
                Text(
                    text = "Help maintain clinical safety and syndication ethics.",
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Violation Reason",
                    style = VetoTypography.label,
                    fontWeight = FontWeight.SemiBold,
                    color = VetoPrimary
                )

                EmergencyReportReason.values().forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (selectedReason == reason),
                            onClick = { selectedReason = reason },
                            colors = RadioButtonDefaults.colors(selectedColor = VetoPrimary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reason.displayName,
                                style = VetoTypography.body,
                                fontWeight = FontWeight.Medium,
                                color = VetoTextHeading
                            )
                            Text(
                                text = reason.description,
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = detailsText,
                    onValueChange = { detailsText = it },
                    label = { Text("Clinical Context / Additional Details (Optional)", style = VetoTypography.inputLabel) },
                    placeholder = { Text("Describe specific concern or dosage issue...", style = VetoTypography.inputPlaceholder) },
                    textStyle = VetoTypography.inputText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_emergency_details_input"),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    maxLines = 4
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmitReport(selectedReason, detailsText.takeIf { it.isNotBlank() })
                },
                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("submit_emergency_report_button")
            ) {
                Text("Submit Report", style = VetoTypography.compactButton)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cancel_emergency_report_button")
            ) {
                Text("Cancel", style = VetoTypography.compactButton, color = VetoTextSecondary)
            }
        }
    )
}
