package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.validation.EmergencyCaseValidator
import com.example.models.*
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateEmergencyCaseScreen(
    initialDraft: DraftEmergencyCase? = null,
    onDismiss: () -> Unit,
    onSaveDraft: (DraftEmergencyCase) -> Unit,
    onPublish: (
        species: Species,
        priority: EmergencyPriority,
        category: EmergencyCategory,
        chiefEmergency: String,
        briefHistory: String,
        helpRequested: String,
        clinicalSigns: String,
        breed: String?,
        age: String?,
        weight: String?,
        sex: String?,
        currentMedications: String?,
        allergies: String?,
        temperature: String?,
        heartRate: String?,
        respiratoryRate: String?,
        mucousMembranes: String?,
        hydrationStatus: String?,
        currentActions: String?,
        diagnosticSummary: String?,
        media: List<String>,
        redFlags: List<EmergencyRedFlag>
    ) -> Unit
) {
    var selectedSpecies by remember { mutableStateOf(initialDraft?.species ?: Species.CANINE) }
    var selectedPriority by remember { mutableStateOf(initialDraft?.priority ?: EmergencyPriority.CRITICAL) }
    var selectedCategory by remember { mutableStateOf(initialDraft?.category ?: EmergencyCategory.TRAUMA) }

    var chiefEmergency by remember { mutableStateOf(initialDraft?.chiefEmergency ?: "") }
    var briefHistory by remember { mutableStateOf(initialDraft?.briefHistory ?: "") }
    var clinicalSigns by remember { mutableStateOf(initialDraft?.clinicalSigns ?: "") }
    var helpRequested by remember { mutableStateOf(initialDraft?.helpRequested ?: "") }

    // Patient Signalment (Optional)
    var breed by remember { mutableStateOf(initialDraft?.breed ?: "") }
    var age by remember { mutableStateOf(initialDraft?.age ?: "") }
    var weight by remember { mutableStateOf(initialDraft?.weight ?: "") }
    var sex by remember { mutableStateOf(initialDraft?.sex ?: "") }
    var currentMedications by remember { mutableStateOf(initialDraft?.currentMedications ?: "") }
    var allergies by remember { mutableStateOf(initialDraft?.allergies ?: "") }

    // Red Flags Selection
    var selectedRedFlags by remember { mutableStateOf<List<EmergencyRedFlag>>(initialDraft?.selectedRedFlags ?: emptyList()) }

    // Vitals (Optional)
    var temperature by remember { mutableStateOf(initialDraft?.temperature ?: "") }
    var heartRate by remember { mutableStateOf(initialDraft?.heartRate ?: "") }
    var respiratoryRate by remember { mutableStateOf(initialDraft?.respiratoryRate ?: "") }
    var mucousMembranes by remember { mutableStateOf(initialDraft?.mucousMembranes ?: "") }
    var hydrationStatus by remember { mutableStateOf(initialDraft?.hydrationStatus ?: "") }

    // Interventions & Diagnostics (Optional)
    var currentActions by remember { mutableStateOf(initialDraft?.currentActions ?: "") }
    var diagnosticSummary by remember { mutableStateOf(initialDraft?.diagnosticSummary ?: "") }

    var showOptionalSignalment by remember { mutableStateOf(breed.isNotBlank() || age.isNotBlank() || weight.isNotBlank() || currentMedications.isNotBlank() || allergies.isNotBlank()) }
    var showOptionalVitals by remember { mutableStateOf(temperature.isNotBlank() || heartRate.isNotBlank() || respiratoryRate.isNotBlank()) }
    var showOptionalDiagnostics by remember { mutableStateOf(currentActions.isNotBlank() || diagnosticSummary.isNotBlank()) }
    var showRedFlagsSection by remember { mutableStateOf(selectedRedFlags.isNotEmpty()) }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Emergency Case Consultation",
                subtitle = "Rapid Clinical Peer Assistance",
                onBack = onDismiss,
                backTestTag = "close_create_emergency_button",
                applyStatusBarPadding = true,
                trailingActions = {
                    TextButton(
                        onClick = {
                            val draft = DraftEmergencyCase(
                                species = selectedSpecies,
                                priority = selectedPriority,
                                category = selectedCategory,
                                chiefEmergency = chiefEmergency,
                                briefHistory = briefHistory,
                                clinicalSigns = clinicalSigns,
                                breed = breed,
                                age = age,
                                weight = weight,
                                sex = sex,
                                currentMedications = currentMedications,
                                allergies = allergies,
                                temperature = temperature,
                                heartRate = heartRate,
                                respiratoryRate = respiratoryRate,
                                mucousMembranes = mucousMembranes,
                                hydrationStatus = hydrationStatus,
                                currentActions = currentActions,
                                diagnosticSummary = diagnosticSummary,
                                helpRequested = helpRequested,
                                selectedRedFlags = selectedRedFlags
                            )
                            onSaveDraft(draft)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("save_emergency_draft_button")
                    ) {
                        Text("Save Draft", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = VetoCardBackground,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, VetoCardBorder)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 780.dp)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (errorMessage != null) {
                        Surface(
                            color = VetoErrorContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, VetoError)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = VetoError,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoOnErrorContainer,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val validation = EmergencyCaseValidator.validateRequired(
                                species = selectedSpecies,
                                priority = selectedPriority,
                                chiefEmergency = chiefEmergency,
                                briefHistory = briefHistory,
                                helpRequested = helpRequested
                            )
                            if (!validation.isValid) {
                                errorMessage = validation.errorMessage
                            } else {
                                errorMessage = null
                                onPublish(
                                    selectedSpecies,
                                    selectedPriority,
                                    selectedCategory,
                                    chiefEmergency,
                                    briefHistory,
                                    helpRequested,
                                    clinicalSigns,
                                    breed,
                                    age,
                                    weight,
                                    sex,
                                    currentMedications,
                                    allergies,
                                    temperature,
                                    heartRate,
                                    respiratoryRate,
                                    mucousMembranes,
                                    hydrationStatus,
                                    currentActions,
                                    diagnosticSummary,
                                    emptyList(),
                                    selectedRedFlags
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(selectedPriority.colorHex)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("publish_emergency_case_button")
                    ) {
                        Icon(imageVector = Icons.Filled.Emergency, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Publish Emergency Case",
                            style = VetoTypography.button,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                }
            }
        },
        containerColor = VetoBackground
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(VetoBackground),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Privacy Warning Banner (Mandatory Requirement)
            Surface(
                color = VetoWarningContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Privacy Warning",
                        tint = VetoOnWarningContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Veterinary Privacy Warning",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VetoOnWarningContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Do not include animal owner names, phone numbers, addresses, financial details, identification documents, or other personal information.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VetoOnWarningContainer
                        )
                    }
                }
            }

            // Section 1: Priority Selection (Required)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "1. Emergency Priority *",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EmergencyPriority.values().forEach { priority ->
                            val isSelected = (selectedPriority == priority)
                            val pColor = Color(priority.colorHex)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 68.dp)
                                    .clickable { selectedPriority = priority }
                                    .testTag("priority_option_${priority.name}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) pColor.copy(alpha = 0.15f) else VetoSurfaceVariant,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) pColor else Color.Transparent
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (priority == EmergencyPriority.CRITICAL) Icons.Filled.Warning else Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = if (isSelected) pColor else VetoTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = priority.displayName,
                                        style = VetoTypography.badge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) pColor else VetoTextSecondary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Patient Species & Category (Required)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "2. Species & Emergency Category *",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )

                    // Species Chips
                    Text(
                        text = "Patient Species",
                        style = VetoTypography.label,
                        color = VetoTextSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Species.values().forEach { sp ->
                            val isSelected = (selectedSpecies == sp)
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedSpecies = sp },
                                label = { Text(sp.displayName.substringBefore(" "), style = VetoTypography.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("species_chip_${sp.name}")
                            )
                        }
                    }

                    // Emergency Category Chips
                    Text(
                        text = "Emergency Category",
                        style = VetoTypography.label,
                        color = VetoTextSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EmergencyCategory.values().forEach { cat ->
                            val isSelected = (selectedCategory == cat)
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.displayName.substringBefore("&").trim(), style = VetoTypography.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoPrimaryDark,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("category_chip_${cat.name}")
                            )
                        }
                    }
                }
            }

            // Section 3: Chief Emergency, History & Help Requested (Required)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "3. Clinical Presentation *",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )

                    OutlinedTextField(
                        value = chiefEmergency,
                        onValueChange = { chiefEmergency = it },
                        label = { Text("Chief Emergency Headline *") },
                        placeholder = { Text("e.g. Acute Non-Productive Retching & Gastric Bloat") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chief_emergency_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = briefHistory,
                        onValueChange = { briefHistory = it },
                        label = { Text("Brief Clinical History *") },
                        placeholder = { Text("Duration of signs, toxin exposure, trauma timeline...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("brief_history_input"),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 3,
                        maxLines = 6
                    )

                    OutlinedTextField(
                        value = clinicalSigns,
                        onValueChange = { clinicalSigns = it },
                        label = { Text("Presenting Clinical Signs") },
                        placeholder = { Text("e.g. Pale mucous membranes, weak pulse, hypothermia, dyspnea...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinical_signs_input"),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2,
                        maxLines = 4
                    )

                    OutlinedTextField(
                        value = helpRequested,
                        onValueChange = { helpRequested = it },
                        label = { Text("Help / Consultation Requested *") },
                        placeholder = { Text("Specific clinical questions (e.g. surgical approach, drug dosage, stabilization protocol)...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("help_requested_input"),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2,
                        maxLines = 5
                    )
                }
            }

            // Section 4: Optional Patient Signalment (Breed, Age, Weight, Sex)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showOptionalSignalment = !showOptionalSignalment },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Patient Signalment (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextHeading
                        )
                        Icon(
                            imageVector = if (showOptionalSignalment) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = VetoTextSecondary
                        )
                    }

                    AnimatedVisibility(visible = showOptionalSignalment) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val stackFields = maxWidth < 360.dp
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (stackFields) {
                                    OutlinedTextField(
                                        value = breed,
                                        onValueChange = { breed = it },
                                        label = { Text("Breed") },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = age,
                                        onValueChange = { age = it },
                                        label = { Text("Age") },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = weight,
                                        onValueChange = { weight = it },
                                        label = { Text("Weight (kg)") },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = sex,
                                        onValueChange = { sex = it },
                                        label = { Text("Sex / Altered") },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                } else {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = breed,
                                            onValueChange = { breed = it },
                                            label = { Text("Breed") },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = age,
                                            onValueChange = { age = it },
                                            label = { Text("Age") },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = weight,
                                            onValueChange = { weight = it },
                                            label = { Text("Weight (kg)") },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = sex,
                                            onValueChange = { sex = it },
                                            label = { Text("Sex / Altered") },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = currentMedications,
                                    onValueChange = { currentMedications = it },
                                    label = { Text("Current Medications / Anesthesia Protocols") },
                                    placeholder = { Text("e.g. Enalapril 5mg SID, Methadone 0.2mg/kg IV") },
                                    textStyle = VetoTypography.inputText,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = allergies,
                                    onValueChange = { allergies = it },
                                    label = { Text("Known Allergies & Drug Sensitivities") },
                                    placeholder = { Text("e.g. Penicillin allergy, MDR1 mutation positive") },
                                    textStyle = VetoTypography.inputText,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                            }
                        }
                    }
                }
            }

            // Section 4.5: Red Flags Selection (High-Risk Clinical Indicators)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, if (selectedRedFlags.isNotEmpty()) VetoError else VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRedFlagsSection = !showRedFlagsSection },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (selectedRedFlags.isNotEmpty()) Color(0xFFDC2626) else VetoTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Critical Red Flags (${selectedRedFlags.size} selected)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedRedFlags.isNotEmpty()) Color(0xFFB91C1C) else VetoTextHeading
                            )
                        }
                        Icon(
                            imageVector = if (showRedFlagsSection) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = VetoTextSecondary
                        )
                    }

                    AnimatedVisibility(visible = showRedFlagsSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Select any presenting critical conditions for instant priority escalation:",
                                style = MaterialTheme.typography.bodySmall,
                                color = VetoTextSecondary
                            )
                            EmergencyRedFlag.values().forEach { redFlag ->
                                val isSelected = selectedRedFlags.contains(redFlag)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedRedFlags = if (isSelected) {
                                                selectedRedFlags - redFlag
                                            } else {
                                                selectedRedFlags + redFlag
                                            }
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) VetoErrorContainer else VetoSurfaceVariant,
                                    border = BorderStroke(1.dp, if (isSelected) VetoError else Color.Transparent)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedRedFlags = if (checked) {
                                                    selectedRedFlags + redFlag
                                                } else {
                                                    selectedRedFlags - redFlag
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = Color(0xFFDC2626)
                                            )
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = redFlag.displayName,
                                                style = VetoTypography.label,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color(0xFF991B1B) else VetoTextHeading
                                            )
                                            Text(
                                                text = redFlag.description,
                                                style = VetoTypography.secondaryDescription,
                                                color = VetoTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 5: Optional Vital Signs (Temp, HR, RR, Mucous Membranes, Hydration)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showOptionalVitals = !showOptionalVitals },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Vital Signs & Triage (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextHeading
                        )
                        Icon(
                            imageVector = if (showOptionalVitals) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = VetoTextSecondary
                        )
                    }

                    AnimatedVisibility(visible = showOptionalVitals) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val stackVitals = maxWidth < 360.dp
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (stackVitals) {
                                    OutlinedTextField(
                                        value = temperature,
                                        onValueChange = { temperature = it },
                                        label = { Text("Temp (°C/°F)") },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = heartRate,
                                        onValueChange = { heartRate = it },
                                        label = { Text("Heart Rate (bpm)") },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = respiratoryRate,
                                        onValueChange = { respiratoryRate = it },
                                        label = { Text("Resp Rate (rpm)") },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = mucousMembranes,
                                        onValueChange = { mucousMembranes = it },
                                        label = { Text("Mucous Membranes") },
                                        placeholder = { Text("Pale/Cyanotic/CRT") },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                } else {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = temperature,
                                            onValueChange = { temperature = it },
                                            label = { Text("Temp (°C/°F)") },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = heartRate,
                                            onValueChange = { heartRate = it },
                                            label = { Text("Heart Rate (bpm)") },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = respiratoryRate,
                                            onValueChange = { respiratoryRate = it },
                                            label = { Text("Resp Rate (rpm)") },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = mucousMembranes,
                                            onValueChange = { mucousMembranes = it },
                                            label = { Text("Mucous Membranes") },
                                            placeholder = { Text("Pale/Cyanotic/CRT") },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = hydrationStatus,
                                    onValueChange = { hydrationStatus = it },
                                    label = { Text("Hydration Status / Shock Level") },
                                    placeholder = { Text("e.g. 7-8% dehydration with hypovolemic shock") },
                                    textStyle = VetoTypography.inputText,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                            }
                        }
                    }
                }
            }

            // Section 6: Optional Current Interventions & Diagnostics
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showOptionalDiagnostics = !showOptionalDiagnostics },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Current Actions & Diagnostics (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextHeading
                        )
                        Icon(
                            imageVector = if (showOptionalDiagnostics) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = VetoTextSecondary
                        )
                    }

                    AnimatedVisibility(visible = showOptionalDiagnostics) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = currentActions,
                                onValueChange = { currentActions = it },
                                label = { Text("Current Actions / Immediate Interventions") },
                                placeholder = { Text("e.g. IV catheter, O2 cage 40%, shock bolus fluid...") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                minLines = 2,
                                maxLines = 4
                            )

                            OutlinedTextField(
                                value = diagnosticSummary,
                                onValueChange = { diagnosticSummary = it },
                                label = { Text("Diagnostic Summary (Labs, Radiographs, POCUS)") },
                                placeholder = { Text("e.g. POCUS: free abdominal fluid, PCV 24%, Lactate 4.8...") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                minLines = 2,
                                maxLines = 4
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
        }
    }
}
