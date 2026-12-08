package com.example.ui.screens.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.validation.EducationValidators
import com.example.models.MentorProfile
import com.example.models.MentorshipArea
import com.example.ui.components.learning.EducationDisclaimerBanner
import com.example.ui.theme.*

@Composable
fun RequestMentorshipDialog(
    mentor: MentorProfile,
    onSendRequest: (topicArea: MentorshipArea, message: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedArea by remember { mutableStateOf(mentor.areas.firstOrNull() ?: MentorshipArea.SMALL_ANIMAL_SURGERY) }
    var message by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.School,
                    contentDescription = null,
                    tint = VetoPrimary
                )
                Text(
                    text = "Request Mentorship",
                    style = VetoTypography.cardTitle,
                    fontWeight = FontWeight.Bold,
                    color = VetoTextHeading,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Applying to Dr. ${mentor.user.name} (${mentor.specialty})",
                    style = VetoTypography.secondaryDescription,
                    color = VetoPrimary,
                    fontWeight = FontWeight.SemiBold
                )

                EducationDisclaimerBanner()

                Text(
                    text = "Select Clinical Mentorship Focus Area",
                    style = VetoTypography.label,
                    fontWeight = FontWeight.Bold,
                    color = VetoTextHeading
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    mentor.areas.forEach { area ->
                        val isSelected = selectedArea == area
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedArea = area },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) VetoIceTeal else VetoBackground,
                            border = BorderStroke(1.dp, if (isSelected) VetoPrimary else VetoOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedArea = area },
                                    colors = RadioButtonDefaults.colors(selectedColor = VetoPrimary)
                                )
                                Text(
                                    text = area.displayName,
                                    style = VetoTypography.secondaryDescription,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Clinical Case & Mentorship Goals",
                    style = VetoTypography.label,
                    fontWeight = FontWeight.Bold,
                    color = VetoTextHeading
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = it
                        errorMessage = null
                    },
                    placeholder = {
                        Text(
                            "Describe the complex case, surgical technique, or diagnostic challenge you want to review...",
                            style = VetoTypography.inputPlaceholder,
                            color = VetoTextSubtle
                        )
                    },
                    textStyle = VetoTypography.inputText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 110.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = VetoBackground,
                        unfocusedContainerColor = VetoBackground,
                        focusedBorderColor = VetoPrimary,
                        unfocusedBorderColor = VetoOutline
                    )
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        style = VetoTypography.secondaryDescription,
                        color = VetoError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validation = EducationValidators.validateMentorshipRequest(message, selectedArea)
                    if (validation.isValid) {
                        onSendRequest(selectedArea, message)
                    } else {
                        errorMessage = validation.errorMessage
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Submit Application", style = VetoTypography.compactButton)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Cancel", style = VetoTypography.compactButton, color = VetoTextSubtle)
            }
        },
        containerColor = VetoCardBackground,
        shape = RoundedCornerShape(16.dp)
    )
}
