package com.example.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.validation.EmailValidator
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgotPasswordScreen(
    isLoading: Boolean,
    onResetSubmit: (email: String) -> Unit,
    onNavigateBack: () -> Unit,
    errorMessage: String? = null
) {
    var email by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var hasRequestedReset by remember { mutableStateOf(false) }

    val isSubmitted = hasRequestedReset && !isLoading && errorMessage == null

    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    fun attemptReset() {
        val emailRes = EmailValidator.validate(email)
        emailError = emailRes.errorMessage
        if (emailRes.isValid) {
            focusManager.clearFocus()
            hasRequestedReset = true
            onResetSubmit(email.trim())
        }
    }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Reset Password",
                subtitle = "Account recovery & verification",
                onBack = onNavigateBack,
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
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(VetoPrimary.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.LockReset,
                    contentDescription = null,
                    tint = VetoPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }

            if (!isSubmitted) {
                Text(
                    text = "Forgot your account password?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = VetoTextHeading,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Enter your registered professional email address and we will send you secure instructions to reset your password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VetoTextSecondary,
                    textAlign = TextAlign.Center
                )

                AnimatedVisibility(visible = errorMessage != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = VetoErrorContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, VetoError.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = VetoError,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = VetoOnErrorContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VetoCardBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VetoBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                if (emailError != null) emailError = null
                            },
                            textStyle = VetoTypography.inputText,
                            label = { Text("Registered Email") },
                            placeholder = { Text("doctor@veto.app") },
                            leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null, tint = VetoPrimary) },
                            isError = emailError != null,
                            supportingText = emailError?.let { { Text(it, color = VetoError) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { attemptReset() }),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { attemptReset() },
                            enabled = !isLoading,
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
                                    text = "Send Reset Instructions",
                                    style = VetoTypography.button,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VetoSuccessContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VetoSuccess.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MarkEmailRead,
                            contentDescription = null,
                            tint = VetoSuccess,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Reset Link Dispatched",
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "If an account exists for $email, a password reset link has been sent. Check your inbox to choose a new password.",
                            style = VetoTypography.body,
                            color = VetoTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onNavigateBack,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VetoPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Return to Sign In",
                                style = VetoTypography.button,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
        }
    }
}
