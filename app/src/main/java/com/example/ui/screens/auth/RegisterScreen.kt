package com.example.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.validation.ConfirmPasswordValidator
import com.example.core.validation.EmailValidator
import com.example.core.validation.PasswordValidator
import com.example.core.validation.RequiredValidator
import com.example.models.RegisterParams
import com.example.models.UserType
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onRegisterSubmit: (params: RegisterParams) -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var selectedProfessionalType by remember { mutableStateOf(UserType.VETERINARIAN) }
    var specialty by remember { mutableStateOf("Small Animal Practice") }
    var country by remember { mutableStateOf("Egypt") }
    var city by remember { mutableStateOf("Cairo") }
    var agreeToPrivacy by remember { mutableStateOf(true) }

    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    var fullNameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmPasswordError by remember { mutableStateOf<String?>(null) }
    var cityError by remember { mutableStateOf<String?>(null) }

    var showTypeMenu by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    fun attemptRegister() {
        val nameRes = RequiredValidator.validate(fullName, "Full Name")
        val emailRes = EmailValidator.validate(email)
        val passRes = PasswordValidator.validate(password)
        val confirmRes = ConfirmPasswordValidator.validate(password, confirmPassword)
        val cityRes = RequiredValidator.validate(city, "City")

        fullNameError = nameRes.errorMessage
        emailError = emailRes.errorMessage
        passwordError = passRes.errorMessage
        confirmPasswordError = confirmRes.errorMessage
        cityError = cityRes.errorMessage

        if (nameRes.isValid && emailRes.isValid && passRes.isValid && confirmRes.isValid && cityRes.isValid && agreeToPrivacy) {
            focusManager.clearFocus()
            onRegisterSubmit(
                RegisterParams(
                    fullName = fullName.trim(),
                    email = email.trim(),
                    password = password,
                    confirmPassword = confirmPassword,
                    professionalType = selectedProfessionalType,
                    specialty = specialty.trim(),
                    country = country.trim(),
                    city = city.trim()
                )
            )
        }
    }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Create Professional Account",
                subtitle = "Join VETO veterinary clinical & academic network",
                onBack = onNavigateToLogin,
                applyStatusBarPadding = true
            )
        },
        containerColor = VetoBackground
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            val isCompactWidth = maxWidth < 360.dp
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = if (isCompactWidth) 16.dp else 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Description
                Text(
                    text = "Join thousands of veterinarians, specialists, and scholars collaborating on clinical cases and medical education.",
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary
                )

            // Error Message Banner
            AnimatedVisibility(visible = errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = VetoErrorContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VetoError.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = VetoError)
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = VetoOnErrorContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Card 1: Account & Contact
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
                    Text(
                        text = "1. Personal & Contact Information",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoPrimary
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            if (fullNameError != null) fullNameError = null
                        },
                        label = { Text("Full Name (e.g. Dr. Sarah Jenkins)") },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = VetoPrimary) },
                        isError = fullNameError != null,
                        supportingText = fullNameError?.let { { Text(it, color = VetoError) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            if (emailError != null) emailError = null
                        },
                        label = { Text("Professional Email") },
                        placeholder = { Text("sarah@vetclinic.com") },
                        leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null, tint = VetoPrimary) },
                        isError = emailError != null,
                        supportingText = emailError?.let { { Text(it, color = VetoError) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Card 2: Professional Details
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
                    Text(
                        text = "2. Professional Designation",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoPrimary
                    )

                    // Professional Type Dropdown
                    ExposedDropdownMenuBox(
                        expanded = showTypeMenu,
                        onExpandedChange = { showTypeMenu = !showTypeMenu }
                    ) {
                        OutlinedTextField(
                            value = selectedProfessionalType.displayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Professional Type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showTypeMenu) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                        )
                        ExposedDropdownMenu(
                            expanded = showTypeMenu,
                            onDismissRequest = { showTypeMenu = false }
                        ) {
                            UserType.values().forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(type.displayName) },
                                    onClick = {
                                        selectedProfessionalType = type
                                        showTypeMenu = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = specialty,
                        onValueChange = { specialty = it },
                        label = { Text("Primary Specialty or Clinical Focus") },
                        placeholder = { Text("e.g. Small Animal Surgery, Equine, Dermatology") },
                        leadingIcon = { Icon(Icons.Outlined.MedicalServices, contentDescription = null, tint = VetoPrimary) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isCompactWidth) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = {
                                    city = it
                                    if (cityError != null) cityError = null
                                },
                                textStyle = VetoTypography.inputText,
                                label = { Text("City") },
                                placeholder = { Text("Cairo") },
                                isError = cityError != null,
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = country,
                                onValueChange = { country = it },
                                textStyle = VetoTypography.inputText,
                                label = { Text("Country") },
                                placeholder = { Text("Egypt") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = {
                                    city = it
                                    if (cityError != null) cityError = null
                                },
                                textStyle = VetoTypography.inputText,
                                label = { Text("City") },
                                placeholder = { Text("Cairo") },
                                isError = cityError != null,
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = country,
                                onValueChange = { country = it },
                                textStyle = VetoTypography.inputText,
                                label = { Text("Country") },
                                placeholder = { Text("Egypt") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Card 3: Security & Credentials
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
                    Text(
                        text = "3. Security Credentials",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoPrimary
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            if (passwordError != null) passwordError = null
                        },
                        label = { Text("Password (min 6 characters)") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = VetoPrimary) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    tint = VetoTextSubtle
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        isError = passwordError != null,
                        supportingText = passwordError?.let { { Text(it, color = VetoError) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            if (confirmPasswordError != null) confirmPasswordError = null
                        },
                        label = { Text("Confirm Password") },
                        leadingIcon = { Icon(Icons.Outlined.LockClock, contentDescription = null, tint = VetoPrimary) },
                        trailingIcon = {
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Icon(
                                    imageVector = if (confirmPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    tint = VetoTextSubtle
                                )
                            }
                        },
                        visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        isError = confirmPasswordError != null,
                        supportingText = confirmPasswordError?.let { { Text(it, color = VetoError) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { attemptRegister() }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Veterinary Ethics & Privacy Notice
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VetoSurfaceSubtle,
                border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Checkbox(
                        checked = agreeToPrivacy,
                        onCheckedChange = { agreeToPrivacy = it },
                        colors = CheckboxDefaults.colors(checkedColor = VetoPrimary)
                    )
                    Text(
                        text = "I agree to comply with veterinary ethics, clinical confidentiality, and will not disclose patient owner PII.",
                        style = MaterialTheme.typography.labelSmall,
                        color = VetoTextHeading
                    )
                }
            }

            // Submit Button
            Button(
                onClick = { attemptRegister() },
                enabled = !isLoading && agreeToPrivacy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VetoPrimary,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = "Complete Registration",
                        style = VetoTypography.button,
                        textAlign = TextAlign.Center
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center
            ) {
                Box(modifier = Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Already have a Veto account? ",
                        style = VetoTypography.secondaryDescription,
                        color = VetoTextSecondary
                    )
                }
                TextButton(
                    onClick = onNavigateToLogin,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Sign In",
                        style = VetoTypography.label.copy(fontWeight = FontWeight.Bold),
                        color = VetoPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}
