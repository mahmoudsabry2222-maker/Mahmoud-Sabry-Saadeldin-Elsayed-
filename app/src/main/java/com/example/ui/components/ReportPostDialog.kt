package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.Post
import com.example.models.ReportReason
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportPostDialog(
    post: Post,
    onDismiss: () -> Unit,
    onConfirmReport: (ReportReason, String?) -> Unit
) {
    var selectedReason by remember { mutableStateOf(ReportReason.MEDICAL_MISINFORMATION) }
    var additionalNotes by remember { mutableStateOf("") }

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .widthIn(max = 520.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = VetoCardBackground,
            border = BorderStroke(1.dp, VetoCardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ReportProblem,
                            contentDescription = null,
                            tint = VetoError,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Report Clinical Post",
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = VetoTextSubtle)
                    }
                }

                Text(
                    text = "Help maintain peer review integrity and evidence-based standards in the VETO community.",
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                HorizontalDivider(color = VetoOutlineVariant)

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Select Reason:",
                    style = VetoTypography.label,
                    fontWeight = FontWeight.Bold,
                    color = VetoTextHeading
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Reasons list
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportReason.values().forEach { reason ->
                        val isSelected = selectedReason == reason
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) VetoIceTeal else VetoSurfaceVariant,
                            border = BorderStroke(1.dp, if (isSelected) VetoPrimary else Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = isSelected,
                                    onClick = { selectedReason = reason }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedReason = reason },
                                    colors = RadioButtonDefaults.colors(selectedColor = VetoPrimary)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = reason.displayName,
                                        style = VetoTypography.label,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoTextHeading
                                    )
                                    Text(
                                        text = reason.description,
                                        style = VetoTypography.secondaryDescription,
                                        color = VetoTextSubtle
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = additionalNotes,
                    onValueChange = { additionalNotes = it },
                    label = { Text("Additional context (optional)", style = VetoTypography.inputLabel) },
                    placeholder = { Text("Describe specific inaccuracies or protocol concerns...", style = VetoTypography.inputPlaceholder) },
                    textStyle = VetoTypography.inputText,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel", style = VetoTypography.button, color = VetoTextSecondary)
                    }

                    Button(
                        onClick = {
                            onConfirmReport(selectedReason, additionalNotes.ifBlank { null })
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VetoError)
                    ) {
                        Text("Submit Report", style = VetoTypography.button, color = Color.White)
                    }
                }
            }
        }
    }
}
