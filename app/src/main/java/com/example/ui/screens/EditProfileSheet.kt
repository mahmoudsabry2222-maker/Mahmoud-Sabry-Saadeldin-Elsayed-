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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.validation.RequiredValidator
import com.example.models.User
import com.example.models.UserType
import com.example.ui.components.VetoAvatar
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileSheet(
    user: User,
    onDismiss: () -> Unit,
    onSaveProfile: (User) -> Unit,
    onEditPhotoClick: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(user.name) }
    var title by remember { mutableStateOf(user.title) }
    var specialty by remember { mutableStateOf(user.specialty) }
    var clinicName by remember { mutableStateOf(user.clinicName ?: "") }
    var location by remember { mutableStateOf(user.location) }
    var bio by remember { mutableStateOf(user.bio) }
    var education by remember { mutableStateOf(user.education) }
    var experienceYears by remember { mutableStateOf(user.experienceYears.toString()) }
    var skills by remember { mutableStateOf(user.skills.toMutableList()) }
    var certifications by remember { mutableStateOf(user.certifications.toMutableList()) }
    var languages by remember { mutableStateOf(user.languages.joinToString(", ")) }

    var newSkillInput by remember { mutableStateOf("") }
    var newCertInput by remember { mutableStateOf("") }

    var nameError by remember { mutableStateOf<String?>(null) }
    var titleError by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()

    fun attemptSave() {
        val nameRes = RequiredValidator.validate(name, "Name")
        val titleRes = RequiredValidator.validate(title, "Professional Title")

        nameError = nameRes.errorMessage
        titleError = titleRes.errorMessage

        if (nameRes.isValid && titleRes.isValid) {
            val initials = name.trim().split(" ")
                .mapNotNull { it.firstOrNull()?.toString() }
                .take(2)
                .joinToString("")
                .uppercase()
                .ifEmpty { "DR" }

            val parsedExp = experienceYears.toIntOrNull() ?: user.experienceYears
            val parsedLangs = languages.split(",").map { it.trim() }.filter { it.isNotBlank() }

            val updatedUser = user.copy(
                name = name.trim(),
                title = title.trim(),
                specialty = specialty.trim(),
                clinicName = clinicName.trim().ifBlank { null },
                location = location.trim(),
                bio = bio.trim(),
                education = education.trim(),
                experienceYears = parsedExp,
                skills = skills.toList(),
                certifications = certifications.toList(),
                languages = if (parsedLangs.isNotEmpty()) parsedLangs else user.languages,
                avatarInitials = initials
            )
            onSaveProfile(updatedUser)
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = VetoBackground,
        dragHandle = { BottomSheetDefaults.DragHandle(color = VetoOutline) }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 20.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", style = VetoTypography.compactButton, color = VetoTextSubtle)
                }
                Text(
                    text = "Edit Doctor Profile",
                    style = VetoTypography.sectionHeading,
                    color = VetoTextHeading,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { attemptSave() },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Save", style = VetoTypography.compactButton)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = VetoBorder)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Avatar Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = if (onEditPhotoClick != null) {
                            Modifier.clickable { onEditPhotoClick() }
                        } else {
                            Modifier
                        }
                    ) {
                        VetoAvatar(
                            initials = name.take(2).uppercase().ifBlank { "VP" },
                            name = name,
                            avatarUrl = user.avatarUrl,
                            size = 72,
                            backgroundColor = VetoIceTeal,
                            textColor = VetoPrimary
                        )
                        Text(
                            text = if (onEditPhotoClick != null) "Tap to change profile photo" else "Initials updated from Name",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (onEditPhotoClick != null) VetoPrimary else VetoTextSubtle
                        )
                    }
                }

                // Section 1: Core Profile
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Basic Information",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                if (nameError != null) nameError = null
                            },
                            label = { Text("Full Name") },
                            isError = nameError != null,
                            supportingText = nameError?.let { { Text(it, color = VetoError) } },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = title,
                            onValueChange = {
                                title = it
                                if (titleError != null) titleError = null
                            },
                            label = { Text("Professional Title") },
                            placeholder = { Text("e.g. Senior Small Animal Surgeon") },
                            isError = titleError != null,
                            supportingText = titleError?.let { { Text(it, color = VetoError) } },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = specialty,
                            onValueChange = { specialty = it },
                            label = { Text("Primary Specialty") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = clinicName,
                            onValueChange = { clinicName = it },
                            label = { Text("Veterinary Clinic / Hospital Name (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it },
                            label = { Text("Location (City, Country)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Section 2: Bio & Experience
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Professional Biography & Experience",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = { Text("About / Clinical Bio") },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (maxWidth < 360.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = experienceYears,
                                        onValueChange = { experienceYears = it },
                                        textStyle = VetoTypography.inputText,
                                        label = { Text("Experience (Years)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = languages,
                                        onValueChange = { languages = it },
                                        textStyle = VetoTypography.inputText,
                                        label = { Text("Languages (comma-separated)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = experienceYears,
                                        onValueChange = { experienceYears = it },
                                        textStyle = VetoTypography.inputText,
                                        label = { Text("Experience (Years)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = languages,
                                        onValueChange = { languages = it },
                                        textStyle = VetoTypography.inputText,
                                        label = { Text("Languages (comma-separated)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(2f)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = education,
                            onValueChange = { education = it },
                            label = { Text("University & Degree") },
                            placeholder = { Text("e.g. B.V.Sc, Cairo University • M.Sc Surgery") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Section 3: Skills & Competencies
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Clinical Skills & Competencies",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )

                        // Add Skill input
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newSkillInput,
                                onValueChange = { newSkillInput = it },
                                placeholder = { Text("Add skill (e.g. Echocardiography)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (newSkillInput.isNotBlank()) {
                                        skills.add(newSkillInput.trim())
                                        newSkillInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(VetoPrimary)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add Skill", tint = Color.White)
                            }
                        }

                        // Skills chips
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            skills.forEachIndexed { index, skill ->
                                InputChip(
                                    selected = false,
                                    onClick = {},
                                    label = { Text(skill, style = MaterialTheme.typography.labelSmall) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { skills.removeAt(index) }
                                        )
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }
                }

                // Section 4: Certifications & Fellowships
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Board Certifications & Fellowships",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newCertInput,
                                onValueChange = { newCertInput = it },
                                placeholder = { Text("Add certification (e.g. ECVS Diploma)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (newCertInput.isNotBlank()) {
                                        certifications.add(newCertInput.trim())
                                        newCertInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(VetoPrimary)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add Certification", tint = Color.White)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            certifications.forEachIndexed { index, cert ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = VetoIceTeal.copy(alpha = 0.5f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = cert, style = MaterialTheme.typography.bodySmall, color = VetoTextHeading, modifier = Modifier.weight(1f))
                                        IconButton(
                                            onClick = { certifications.removeAt(index) },
                                            modifier = Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove", tint = VetoTextSubtle, modifier = Modifier.size(16.dp))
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
    }
}
