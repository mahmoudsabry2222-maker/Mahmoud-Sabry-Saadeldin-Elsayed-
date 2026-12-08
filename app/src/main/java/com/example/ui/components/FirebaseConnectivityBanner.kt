package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.network.FirebaseConnectivityState
import com.example.core.network.FirebaseConnectivityStatus
import com.example.ui.theme.VetoError
import com.example.ui.theme.VetoErrorContainer
import com.example.ui.theme.VetoOnErrorContainer
import com.example.ui.theme.VetoOnWarningContainer
import com.example.ui.theme.VetoTypography
import com.example.ui.theme.VetoWarning
import com.example.ui.theme.VetoWarningContainer

@Composable
fun FirebaseConnectivityBanner(
    status: FirebaseConnectivityStatus,
    visible: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shouldShow = visible && status.state != FirebaseConnectivityState.ONLINE

    AnimatedVisibility(
        visible = shouldShow,
        enter = expandVertically(animationSpec = spring()) + fadeIn(),
        exit = shrinkVertically(animationSpec = spring()) + fadeOut(),
        modifier = modifier
    ) {
        val isOffline = status.state == FirebaseConnectivityState.OFFLINE
        val containerColor = if (isOffline) VetoErrorContainer else VetoWarningContainer
        val borderColor = if (isOffline) VetoError else VetoWarning
        val contentColor = if (isOffline) VetoOnErrorContainer else VetoOnWarningContainer
        val icon = if (isOffline) Icons.Filled.CloudOff else Icons.Filled.SyncProblem
        val title = if (isOffline) {
            stringResource(R.string.connectivity_offline_title)
        } else {
            val latencyMs = status.latencyMs
            if (latencyMs != null && latencyMs >= 1000L) {
                stringResource(R.string.connectivity_latency_title_with_ms, latencyMs)
            } else {
                stringResource(R.string.connectivity_latency_title)
            }
        }
        val body = if (isOffline) {
            stringResource(R.string.connectivity_offline_message)
        } else {
            stringResource(R.string.connectivity_latency_message)
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("firebase_connectivity_banner"),
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = borderColor,
                    modifier = Modifier.size(22.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                    Text(
                        text = body,
                        style = VetoTypography.caption,
                        color = contentColor.copy(alpha = 0.92f)
                    )
                }
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("connectivity_banner_retry_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.connectivity_retry),
                        style = VetoTypography.compactButton,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("connectivity_banner_dismiss_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.connectivity_dismiss_cd),
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
