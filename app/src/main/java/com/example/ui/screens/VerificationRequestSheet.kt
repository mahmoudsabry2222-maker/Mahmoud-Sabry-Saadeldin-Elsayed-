@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.models.VerificationType
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@Composable
fun VerificationRequestSheet(
    onSubmit: (
        type: VerificationType,
        fullNameOrEntity: String,
        licenseNumber: String,
        authority: String,
        year: String,
        notes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(VerificationType.VETERINARIAN) }
    var nameInput by remember { mutableStateOf("") }
    var licenseInput by remember { mutableStateOf("") }
    var authorityInput by remember { mutableStateOf("") }
    var yearInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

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
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                VetoSheetHeader(
                    title = "Professional Verification",
                    subtitle = "Get verified badge & specialist privileges",
                    onDismiss = onDismiss
                )

                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {

                Surface(
                    color = VetoCardBackground,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Select Credential Category:",
                            style = VetoTypography.label,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextHeading
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VerificationType.values().forEach { type ->
                                val isSelected = selectedType == type
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedType = type },
                                    label = {
                                        Text(
                                            text = type.displayName,
                                            style = VetoTypography.label
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 40.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Full Legal / Entity Name", style = VetoTypography.inputLabel) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = licenseInput,
                            onValueChange = { licenseInput = it },
                            label = { Text("Professional License / Tax ID", style = VetoTypography.inputLabel) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = authorityInput,
                            onValueChange = { authorityInput = it },
                            label = { Text("Issuing Veterinary Syndicate / Board", style = VetoTypography.inputLabel) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = yearInput,
                            onValueChange = { yearInput = it },
                            label = { Text("Graduation / Founding Year", style = VetoTypography.inputLabel) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text("Additional Certifications & Degrees", style = VetoTypography.inputLabel) },
                            textStyle = VetoTypography.inputText,
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = {
                                onSubmit(selectedType, nameInput, licenseInput, authorityInput, yearInput, notesInput)
                            },
                            enabled = nameInput.isNotBlank() && licenseInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Submit for Verification",
                                color = Color.White,
                                style = VetoTypography.button,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }
}
