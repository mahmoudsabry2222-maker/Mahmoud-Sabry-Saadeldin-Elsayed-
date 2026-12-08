package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.validation.RequiredValidator
import com.example.models.VerificationType
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationScreen(
    onDismiss: () -> Unit,
    onSubmitVerification: (
        type: VerificationType,
        fullNameOrEntity: String,
        licenseNumber: String,
        authority: String,
        year: String,
        notes: String
    ) -> Unit
) {
    var selectedType by remember { mutableStateOf(VerificationType.VETERINARIAN) }
    var fullNameOrEntity by remember { mutableStateOf("") }
    var licenseNumber by remember { mutableStateOf("") }
    var issuingAuthority by remember { mutableStateOf("") }
    var establishmentYear by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var attachedDocumentName by remember { mutableStateOf<String?>(null) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var licenseError by remember { mutableStateOf<String?>(null) }
    var authorityError by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()

    fun attemptSubmit() {
        val nameRes = RequiredValidator.validate(fullNameOrEntity, "Full Name or Entity")
        val licenseRes = RequiredValidator.validate(licenseNumber, "License / Registration Number")
        val authorityRes = RequiredValidator.validate(issuingAuthority, "Issuing Authority")

        nameError = nameRes.errorMessage
        licenseError = licenseRes.errorMessage
        authorityError = authorityRes.errorMessage

        if (nameRes.isValid && licenseRes.isValid && authorityRes.isValid) {
            onSubmitVerification(
                selectedType,
                fullNameOrEntity.trim(),
                licenseNumber.trim(),
                issuingAuthority.trim(),
                establishmentYear.trim(),
                notes.trim()
            )
            onDismiss()
        }
    }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Professional Verification",
                subtitle = "Licensed veterinarians, clinics & certified trainers",
                onBack = onDismiss,
                applyStatusBarPadding = true
            )
        },
        containerColor = VetoBackground
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Informational Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = VetoIceTeal.copy(alpha = 0.6f),
                border = androidx.compose.foundation.BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(VetoPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Get Verified on VETO",
                            style = VetoTypography.sectionHeading,
                            color = VetoOnPrimaryContainer
                        )
                        Text(
                            text = "Verified badges are granted exclusively to licensed practitioners, accredited clinics, and certified trainers.",
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSecondary
                        )
                    }
                }
            }

            // Step 1: Verification Type
            Text(
                text = "1. Select Verification Category",
                style = VetoTypography.sectionHeading,
                color = VetoTextHeading
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VerificationType.values().forEach { type ->
                    val isSelected = selectedType == type
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedType = type },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) VetoIceTeal else VetoCardBackground,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) VetoPrimary else VetoBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedType = type },
                                colors = RadioButtonDefaults.colors(selectedColor = VetoPrimary)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = type.displayName,
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) VetoOnPrimaryContainer else VetoTextHeading
                                )
                                Text(
                                    text = type.description,
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Step 2: Credentials Form
            Text(
                text = "2. Official License & Syndicate Details",
                style = VetoTypography.sectionHeading,
                color = VetoTextHeading
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = VetoCardBackground,
                border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = fullNameOrEntity,
                        onValueChange = {
                            fullNameOrEntity = it
                            if (nameError != null) nameError = null
                        },
                        label = { Text("Full Name or Registered Entity", style = VetoTypography.inputLabel) },
                        textStyle = VetoTypography.inputText,
                        isError = nameError != null,
                        supportingText = nameError?.let { { Text(it, color = VetoError, style = VetoTypography.caption) } },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = licenseNumber,
                        onValueChange = {
                            licenseNumber = it
                            if (licenseError != null) licenseError = null
                        },
                        label = { Text("Registration / Syndicate License Number", style = VetoTypography.inputLabel) },
                        placeholder = { Text("e.g. VET-2023-8849", style = VetoTypography.inputPlaceholder) },
                        textStyle = VetoTypography.inputText,
                        leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null, tint = VetoPrimary) },
                        isError = licenseError != null,
                        supportingText = licenseError?.let { { Text(it, color = VetoError, style = VetoTypography.caption) } },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = issuingAuthority,
                        onValueChange = {
                            issuingAuthority = it
                            if (authorityError != null) authorityError = null
                        },
                        label = { Text("Issuing Authority / Country", style = VetoTypography.inputLabel) },
                        placeholder = { Text("e.g. Egyptian Veterinary Syndicate, RCVS, AVMA", style = VetoTypography.inputPlaceholder) },
                        textStyle = VetoTypography.inputText,
                        leadingIcon = { Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = VetoPrimary) },
                        isError = authorityError != null,
                        supportingText = authorityError?.let { { Text(it, color = VetoError, style = VetoTypography.caption) } },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = establishmentYear,
                        onValueChange = { establishmentYear = it },
                        label = { Text("Graduation or Registration Year", style = VetoTypography.inputLabel) },
                        placeholder = { Text("2018", style = VetoTypography.inputPlaceholder) },
                        textStyle = VetoTypography.inputText,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Step 3: Supporting Document
            Text(
                text = "3. Supporting Document (License / Certificate)",
                style = VetoTypography.sectionHeading,
                color = VetoTextHeading
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = VetoCardBackground,
                border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (attachedDocumentName != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = VetoIceTeal.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Description, contentDescription = null, tint = VetoPrimary)
                                    Text(
                                        text = attachedDocumentName ?: "",
                                        style = VetoTypography.secondaryDescription,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoTextHeading
                                    )
                                }
                                TextButton(
                                    onClick = { attachedDocumentName = null },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Change", color = VetoPrimary, style = VetoTypography.compactButton)
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { attachedDocumentName = "veterinary_credentials_doc.pdf" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Select Document / Photo", style = VetoTypography.compactButton)
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Additional Verification Notes (Optional)", style = VetoTypography.inputLabel) },
                        placeholder = { Text("Mention hospital affiliations or sub-specialties", style = VetoTypography.inputPlaceholder) },
                        textStyle = VetoTypography.inputText,
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Disclaimer Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VetoSurfaceSubtle,
                border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = VetoTextSubtle, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Submitted credentials undergo manual peer committee validation. Verification takes approximately 24-48 business hours.",
                        style = VetoTypography.caption,
                        color = VetoTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Submit Button
            Button(
                onClick = { attemptSubmit() },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text(
                    text = "Submit Verification Request",
                    style = VetoTypography.button,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}
