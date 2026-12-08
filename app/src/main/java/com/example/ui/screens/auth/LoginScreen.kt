package com.example.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.validation.EmailValidator
import com.example.core.validation.PasswordValidator
import com.example.ui.theme.*

// Theme tokens used for error containers and card borders in both Light & Dark Mode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onLoginSubmit: (email: String, pass: String) -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    onQuickDemoLogin: (email: String) -> Unit,
    showDemoAccounts: Boolean = false
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    val loginFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = VetoTextPrimary,
        unfocusedTextColor = VetoTextPrimary,
        disabledTextColor = VetoTextSecondary,
        errorTextColor = VetoTextPrimary,
        focusedContainerColor = VetoCardBackground,
        unfocusedContainerColor = VetoSurfaceSubtle,
        disabledContainerColor = VetoSurfaceSubtle,
        errorContainerColor = VetoErrorContainer,
        cursorColor = VetoPrimary,
        focusedBorderColor = VetoPrimary,
        unfocusedBorderColor = VetoOutline,
        errorBorderColor = VetoError,
        focusedLabelColor = VetoPrimary,
        unfocusedLabelColor = VetoTextSecondary,
        errorLabelColor = VetoError,
        focusedPlaceholderColor = VetoTextMuted,
        unfocusedPlaceholderColor = VetoTextSecondary,
        focusedLeadingIconColor = VetoPrimary,
        unfocusedLeadingIconColor = VetoPrimary,
        errorLeadingIconColor = VetoError,
        focusedTrailingIconColor = VetoTextPrimary,
        unfocusedTrailingIconColor = VetoTextSecondary,
        errorTrailingIconColor = VetoError,
        focusedSupportingTextColor = VetoTextSecondary,
        unfocusedSupportingTextColor = VetoTextSecondary,
        errorSupportingTextColor = VetoError
    )

    fun attemptLogin() {
        val emailRes = EmailValidator.validate(email)
        val passRes = PasswordValidator.validate(password)

        emailError = emailRes.errorMessage
        passwordError = passRes.errorMessage

        if (emailRes.isValid && passRes.isValid) {
            focusManager.clearFocus()
            onLoginSubmit(email.trim(), password)
        }
    }

    Scaffold(
        containerColor = VetoBackground,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VetoIceTeal.copy(alpha = 0.7f),
                            VetoBackground,
                            VetoBackground
                        )
                    )
                )
                .padding(paddingValues)
                .imePadding()
        ) {
            val isCompactWidth = maxWidth < 360.dp
            val isCompactHeight = maxHeight < 640.dp
            val minViewportHeight = maxHeight
            val outerHorizontalPadding = if (isCompactWidth) 16.dp else 24.dp
            val cardInnerPadding = if (isCompactWidth) 16.dp else 20.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .testTag("login_scroll_container")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minViewportHeight)
                        .padding(
                            horizontal = outerHorizontalPadding,
                            vertical = if (isCompactHeight) 14.dp else 24.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 14.dp else 20.dp)
                    ) {
                        Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 10.dp))

                        // Branding Header
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isCompactHeight) 64.dp else 74.dp)
                                    .background(VetoCardBackground, CircleShape)
                                    .border(
                                        width = 1.5.dp,
                                        color = VetoPrimary.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Pets,
                                    contentDescription = "VETO Logo",
                                    tint = VetoPrimary,
                                    modifier = Modifier.size(if (isCompactHeight) 32.dp else 38.dp)
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "VETO",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Black,
                                    color = VetoTextHeading,
                                    letterSpacing = 2.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Veterinary Professional Network",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = VetoTextHeading,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Error Banner if present
                        AnimatedVisibility(visible = errorMessage != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_error_banner"),
                                shape = RoundedCornerShape(12.dp),
                                color = VetoErrorContainer,
                                border = BorderStroke(1.dp, VetoError.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = "Error",
                                        tint = VetoError,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = errorMessage ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VetoOnErrorContainer,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Login Card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = VetoCardBackground,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, VetoBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(cardInnerPadding),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Sign In to Your Account",
                                    style = VetoTypography.screenTitle,
                                    color = VetoTextPrimary
                                )

                                // Email Field
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = {
                                        email = it
                                        if (emailError != null) emailError = null
                                    },
                                    label = {
                                        Text(
                                            text = "Email Address",
                                            style = VetoTypography.inputLabel
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = "doctor@veto.app",
                                            style = VetoTypography.inputPlaceholder
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Email,
                                            contentDescription = null
                                        )
                                    },
                                    isError = emailError != null,
                                    supportingText = emailError?.let { error ->
                                        {
                                            Text(
                                                text = error,
                                                style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium),
                                                color = VetoError
                                            )
                                        }
                                    },
                                    textStyle = VetoTypography.inputText.copy(color = VetoTextPrimary),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = loginFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_email_field")
                                )

                                // Password Field
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        if (passwordError != null) passwordError = null
                                    },
                                    label = {
                                        Text(
                                            text = "Password",
                                            style = VetoTypography.inputLabel
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = "Enter your password",
                                            style = VetoTypography.inputPlaceholder
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { passwordVisible = !passwordVisible },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("login_password_toggle")
                                        ) {
                                            Icon(
                                                imageVector = if (passwordVisible) {
                                                    Icons.Outlined.VisibilityOff
                                                } else {
                                                    Icons.Outlined.Visibility
                                                },
                                                contentDescription = if (passwordVisible) {
                                                    "Hide password"
                                                } else {
                                                    "Show password"
                                                },
                                                tint = VetoTextSecondary
                                            )
                                        }
                                    },
                                    visualTransformation = if (passwordVisible) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    isError = passwordError != null,
                                    supportingText = passwordError?.let { error ->
                                        {
                                            Text(
                                                text = error,
                                                style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium),
                                                color = VetoError
                                            )
                                        }
                                    },
                                    textStyle = VetoTypography.inputText.copy(color = VetoTextPrimary),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { attemptLogin() }
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = loginFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_password_field")
                                )

                                // Forgot Password Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = onNavigateToForgotPassword,
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = VetoPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("login_forgot_password_button")
                                    ) {
                                        Text(
                                            text = "Forgot Password?",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = VetoPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                // Sign In Button
                                Button(
                                    onClick = { attemptLogin() },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VetoPrimary,
                                        contentColor = Color.White,
                                        disabledContainerColor = VetoPrimaryDark,
                                        disabledContentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("login_submit_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "Sign In",
                                            style = VetoTypography.button,
                                            color = Color.White,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        if (showDemoAccounts) {
                            // Quick Demo Accounts Switcher (Explicit testing/demo mode only)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = VetoSurfaceSubtle,
                                border = BorderStroke(1.dp, VetoBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Quick Demo Accounts",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoTextPrimary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                email = "dr.sarah@veto.app"
                                                password = "veto123"
                                                onQuickDemoLogin("dr.sarah@veto.app")
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = VetoOnPrimaryContainer
                                            ),
                                            border = BorderStroke(1.dp, VetoPrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = "Dr. Sarah (Surgeon)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = VetoOnPrimaryContainer,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                email = "dr.karim@veto.app"
                                                password = "veto123"
                                                onQuickDemoLogin("dr.karim@veto.app")
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = VetoOnPrimaryContainer
                                            ),
                                            border = BorderStroke(1.dp, VetoPrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = "Dr. Karim (Equine)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = VetoOnPrimaryContainer,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Register Navigation
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "New to Veto? ",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VetoTextHeading
                                )
                            }
                            TextButton(
                                onClick = onNavigateToRegister,
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = VetoPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("login_register_button")
                            ) {
                                Text(
                                    text = "Create an Account",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.height(16.dp))

                    // Bottom Branding Footer
                    Column(
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.width(48.dp),
                            thickness = 1.5.dp,
                            color = VetoPrimary.copy(alpha = 0.3f)
                        )
                        Text(
                            text = stringResource(R.string.login_branding_credit),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = VetoTextHeading,
                            letterSpacing = 0.25.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_branding_credit")
                        )
                    }
                }
            }
        }
    }
}
