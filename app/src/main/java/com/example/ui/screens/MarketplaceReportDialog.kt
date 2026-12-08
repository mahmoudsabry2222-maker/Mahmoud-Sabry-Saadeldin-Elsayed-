package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.models.MarketplaceListing
import com.example.models.MarketplaceReportReason
import com.example.ui.theme.*

@Composable
fun MarketplaceReportDialog(
    listing: MarketplaceListing,
    onDismiss: () -> Unit,
    onConfirmReport: (reason: MarketplaceReportReason, details: String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(MarketplaceReportReason.FRAUD_SCAM) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VetoCardBackground,
        title = {
            Text(
                text = "Report Equipment Listing",
                style = VetoTypography.sectionHeading,
                color = VetoTextHeading
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Help maintain clinical integrity on the VETO network. Why are you reporting \"${listing.title}\"?",
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary
                )

                Spacer(modifier = Modifier.height(4.dp))

                MarketplaceReportReason.values().forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason }
                            .padding(vertical = 2.dp)
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            colors = RadioButtonDefaults.colors(selectedColor = VetoPrimary)
                        )
                        Text(
                            text = reason.displayName,
                            style = VetoTypography.body,
                            color = VetoTextHeading,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Additional Details (Optional)", style = VetoTypography.inputLabel) },
                    placeholder = { Text("Provide any context for the audit committee...", style = VetoTypography.inputPlaceholder) },
                    textStyle = VetoTypography.inputText,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    minLines = 2,
                    maxLines = 4
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReport(selectedReason, details) },
                colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Submit Report", style = VetoTypography.compactButton, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", style = VetoTypography.compactButton, color = VetoTextSecondary)
            }
        }
    )
}
