package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.diagnostics.AuthSessionStateKind
import com.example.core.diagnostics.FirebaseSessionDiagnosticReport
import com.example.ui.theme.*

@Composable
fun SessionDiagnosticsDialog(
    report: FirebaseSessionDiagnosticReport?,
    isRunning: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onReportCopied: () -> Unit = {}
) {
    val clipboardManager = LocalClipboardManager.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 640.dp)
                .testTag("diagnostics_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = VetoCardBackground,
            border = BorderStroke(1.dp, VetoCardBorder),
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VetoIceTeal,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = VetoPrimary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.diagnostics_dialog_title),
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading
                        )
                        Text(
                            text = stringResource(R.string.diagnostics_dialog_subtitle),
                            style = VetoTypography.label,
                            color = VetoTextSecondary
                        )
                    }
                }

                if (isRunning && report == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = VetoPrimary,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.diagnostics_running),
                            style = VetoTypography.body,
                            color = VetoTextSecondary
                        )
                    }
                } else if (report != null) {
                    // Quick Status Badges
                    val isSignedIn = report.authSession.sessionState == AuthSessionStateKind.SIGNED_IN
                    val rulesPermitted = report.firestoreReadCheck.rulesPermittingRead

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagnosticStatusPill(
                            label = if (isSignedIn) "Auth: ${report.authSession.sessionState.label}" else "Auth: ${report.authSession.sessionState.label}",
                            isPositive = isSignedIn,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("diagnostics_auth_pill")
                        )
                        DiagnosticStatusPill(
                            label = if (rulesPermitted) "Rules: Read Permitted" else "Rules: Blocked / Unchecked",
                            isPositive = rulesPermitted,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("diagnostics_rules_pill")
                        )
                    }

                    // Key Auth Fields Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VetoSurfaceSubtle,
                        border = BorderStroke(1.dp, VetoOutlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DiagnosticRow(
                                "FirebaseApp Init",
                                if (report.authSession.isFirebaseAppInitialized) "Initialized (${report.authSession.firebaseProjectId ?: "unknown"})" else "Not Initialized"
                            )
                            DiagnosticRow(
                                "FirebaseAuth Init",
                                if (report.authSession.isFirebaseAuthInitialized) "Initialized" else "Unavailable"
                            )
                            DiagnosticRow("Auth Session", report.authSession.sessionState.label)
                            DiagnosticRow("Auth UID", report.authSession.uid ?: "<none>")
                            report.authSession.maskedEmail?.let { masked ->
                                DiagnosticRow("Email", masked)
                            }
                            DiagnosticRow(
                                "Email Verified",
                                if (report.authSession.isEmailVerified) "Verified" else "Not Verified"
                            )
                            DiagnosticRow(
                                "Primary Provider",
                                report.authSession.primaryProviderId ?: "<none>"
                            )
                            val providerIds = report.authSession.providerDetails
                                .map { it.providerId }
                                .distinct()
                                .ifEmpty { listOf("<none>") }
                                .joinToString(", ")
                            DiagnosticRow("Providers", providerIds)
                            DiagnosticRow(
                                "Firestore Database",
                                report.firestoreReadCheck.firestoreDatabaseId ?: "<unconfigured>"
                            )
                            DiagnosticRow(
                                "Target Document",
                                report.firestoreReadCheck.documentPath
                            )
                            DiagnosticRow(
                                "Profile Read Status",
                                report.firestoreReadCheck.status.label
                            )
                            report.firestoreReadCheck.schemaStatus?.let { schema ->
                                DiagnosticRow("Profile Schema", schema)
                            }
                            report.appCheckCheck?.let { appCheck ->
                                val ttlText = appCheck.expiresInMillis?.let { ms -> "${ms / 1000L}s" } ?: "<unavailable>"
                                val appCheckLabel = when {
                                    !appCheck.sdkAvailable -> "SDK Unavailable"
                                    appCheck.tokenObtained -> "Token OK (TTL: $ttlText)"
                                    else -> "Failed (${appCheck.errorCode ?: "Error"})"
                                }
                                DiagnosticRow("App Check Provider", appCheck.providerKind)
                                DiagnosticRow("App Check Token", appCheckLabel)
                            }
                            report.callableBackendCheck?.let { callable ->
                                DiagnosticRow("Functions Region", callable.functionsRegion)
                                DiagnosticRow(
                                    "Callable Backends",
                                    "${callable.status.label} (${callable.configuredEndpointsCount}/${callable.totalExpectedEndpoints})"
                                )
                            }
                            report.diagnosticsCollectionReadCheck?.let { diagCheck ->
                                val optLabel = if (diagCheck.rulesPermittingRead && diagCheck.documentExists == false) {
                                    "Optional (Absent — Rules OK)"
                                } else {
                                    "${diagCheck.documentPath} • ${diagCheck.status.label}"
                                }
                                DiagnosticRow("Optional Probe", optLabel)
                            }
                        }
                    }

                    // Full Printable Report Output (matches VetoLogger print output)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VetoBackground,
                        border = BorderStroke(1.dp, VetoOutlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diagnostics_report_output")
                    ) {
                        Text(
                            text = report.formatReport(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = VetoTextHeading,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !isRunning,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("diagnostics_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRunning) "Checking…" else stringResource(R.string.diagnostics_rerun),
                            style = VetoTypography.compactButton,
                            maxLines = 1
                        )
                    }

                    if (report != null) {
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(report.formatReport()))
                                onReportCopied()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("diagnostics_copy_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.diagnostics_copy),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.diagnostics_copy),
                                style = VetoTypography.compactButton
                            )
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("diagnostics_close_btn")
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        style = VetoTypography.button,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticStatusPill(
    label: String,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (isPositive) VetoIceTeal else VetoErrorContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isPositive) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (isPositive) VetoPrimary else VetoError,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isPositive) VetoPrimary else VetoError
            )
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = VetoTextSecondary,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = VetoTextHeading
        )
    }
}
