@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.models.AnimalSex
import com.example.models.Species
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@Composable
fun CreateCaseSheet(
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        species: Species,
        breed: String,
        age: String,
        sex: String,
        chiefComplaint: String,
        medicalHistory: String,
        clinicalSigns: List<String>,
        physicalExam: String,
        labResults: String,
        differentialDiagnosis: List<String>,
        treatmentApproach: String,
        discussionQuestion: String,
        hashtags: List<String>
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedSpecies by remember { mutableStateOf(Species.CANINE) }
    var breed by remember { mutableStateOf("German Shepherd") }
    var age by remember { mutableStateOf("3 years") }
    var selectedSex by remember { mutableStateOf<AnimalSex?>(null) }
    var sexValidationAttempted by remember { mutableStateOf(false) }
    var chiefComplaint by remember { mutableStateOf("") }
    var medicalHistory by remember { mutableStateOf("") }
    var clinicalSignsInput by remember { mutableStateOf("Vomiting, Lethargy, Bloody diarrhea, Dehydration") }
    var physicalExam by remember { mutableStateOf("") }
    var labResults by remember { mutableStateOf("") }
    var differentialInput by remember { mutableStateOf("Parvovirus Enteritis, Intussusception, Foreign Body") }
    var treatmentApproach by remember { mutableStateOf("") }
    var discussionQuestion by remember { mutableStateOf("") }
    var tagsInput by remember { mutableStateOf("#CanineMedicine #EmergencyCriticalCare") }

    val canSubmit = title.isNotBlank() &&
        selectedSex != null &&
        chiefComplaint.isNotBlank() &&
        discussionQuestion.isNotBlank()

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
                .navigationBarsPadding()
        ) {
            VetoSheetHeader(
                title = stringResource(R.string.create_case_title),
                subtitle = "Structured Veterinary Medical Record",
                leadingIcon = Icons.Filled.MedicalServices,
                onDismiss = onDismiss
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Case Title *", style = VetoTypography.inputLabel) },
                        placeholder = { Text("e.g. Acute Hemorrhagic Enteritis in 6mo Puppy", style = VetoTypography.inputPlaceholder) },
                        textStyle = VetoTypography.inputText,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true
                    )
                }

                item {
                    Text(
                        text = "Species *",
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Species.values().forEach { sp ->
                            FilterChip(
                                selected = selectedSpecies == sp,
                                onClick = { selectedSpecies = sp },
                                label = { Text(sp.iconName, style = VetoTypography.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = breed,
                            onValueChange = { breed = it },
                            label = { Text("Breed", style = VetoTypography.inputLabel) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 135.dp),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = age,
                            onValueChange = { age = it },
                            label = { Text("Age", style = VetoTypography.inputLabel) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 120.dp),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true
                        )
                    }
                }

                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.case_sex_label),
                            style = VetoTypography.label,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextHeading
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(
                                Triple(AnimalSex.MALE, stringResource(R.string.case_sex_male), Icons.Filled.Male),
                                Triple(AnimalSex.FEMALE, stringResource(R.string.case_sex_female), Icons.Filled.Female)
                            ).forEach { (sexOption, label, icon) ->
                                val isSelected = selectedSex == sexOption
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            selectedSex = sexOption
                                            sexValidationAttempted = false
                                        }
                                        .testTag(
                                            if (sexOption == AnimalSex.MALE) "case_sex_male" else "case_sex_female"
                                        ),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) VetoPrimary else VetoSurfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            isSelected -> VetoPrimary
                                            sexValidationAttempted && selectedSex == null -> VetoError
                                            else -> VetoCardBorder
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (isSelected) Color.White else VetoPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            style = VetoTypography.compactButton,
                                            color = if (isSelected) Color.White else VetoTextHeading
                                        )
                                    }
                                }
                            }
                        }
                        if (sexValidationAttempted && selectedSex == null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.case_sex_required_error),
                                style = VetoTypography.caption,
                                color = VetoError,
                                modifier = Modifier.testTag("case_sex_error")
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = chiefComplaint,
                        onValueChange = { chiefComplaint = it },
                        label = { Text("Chief Complaint *") },
                        placeholder = { Text("Primary presenting symptoms and duration") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = medicalHistory,
                        onValueChange = { medicalHistory = it },
                        label = { Text("Medical History & Vaccination Status") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = clinicalSignsInput,
                        onValueChange = { clinicalSignsInput = it },
                        label = { Text("Clinical Signs (comma-separated)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = physicalExam,
                        onValueChange = { physicalExam = it },
                        label = { Text("Physical Examination Findings") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = labResults,
                        onValueChange = { labResults = it },
                        label = { Text("Laboratory / Imaging Results") },
                        placeholder = { Text("CBC, Biochemical panel, US/X-ray...") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = differentialInput,
                        onValueChange = { differentialInput = it },
                        label = { Text("Differential Diagnoses (comma-separated)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = treatmentApproach,
                        onValueChange = { treatmentApproach = it },
                        label = { Text("Treatment Approach / Protocol") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = discussionQuestion,
                        onValueChange = { discussionQuestion = it },
                        label = { Text("Discussion Question for Peers *") },
                        placeholder = { Text("What is your approach? Would you recommend surgery?") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = tagsInput,
                        onValueChange = { tagsInput = it },
                        label = { Text("Hashtags") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true
                    )
                }
            }

            Surface(
                color = VetoCardBackground,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    Button(
                        onClick = {
                            if (selectedSex == null) {
                                sexValidationAttempted = true
                                return@Button
                            }
                            if (canSubmit) {
                                val signs = clinicalSignsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                val diffs = differentialInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                val tags = tagsInput.split(" ").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
                                onSubmit(
                                    title, selectedSpecies, breed, age, selectedSex!!.storageValue,
                                    chiefComplaint, medicalHistory, signs,
                                    physicalExam, labResults, diffs,
                                    treatmentApproach, discussionQuestion, tags
                                )
                            }
                        },
                        enabled = title.isNotBlank() && chiefComplaint.isNotBlank() && discussionQuestion.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("publish_case_submit_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary)
                    ) {
                        Text(
                            text = stringResource(R.string.create_case_submit_btn),
                            style = VetoTypography.button,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
