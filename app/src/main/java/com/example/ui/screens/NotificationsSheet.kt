@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.NotificationType
import com.example.models.VetoNotification
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@Composable
fun NotificationsSheet(
    notifications: List<VetoNotification>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit
) {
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
                .fillMaxSize()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
            ) {
                VetoSheetHeader(
                    title = "Notifications",
                    subtitle = if (notifications.any { !it.isRead }) {
                        "${notifications.count { !it.isRead }} unread updates"
                    } else {
                        "All clinical & community updates"
                    },
                    onDismiss = onDismiss,
                    trailingActions = {
                        if (notifications.isNotEmpty()) {
                            TextButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Mark all read", style = VetoTypography.compactButton, color = VetoPrimary)
                            }
                        }
                    }
                )

                if (notifications.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        VetoEmptyState(
                            title = "You're all caught up",
                            message = "New case replies, verification updates, CME alerts, and equipment inquiries will appear here.",
                            icon = Icons.Outlined.NotificationsNone
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onMarkRead(notif.id) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (notif.isRead) VetoCardBackground else VetoIceTeal.copy(alpha = 0.72f),
                                border = BorderStroke(
                                    1.dp,
                                    if (notif.isRead) VetoCardBorder else VetoPrimary.copy(alpha = 0.25f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (notif.type) {
                                                    NotificationType.COMMENT -> VetoPrimary
                                                    NotificationType.LIKE -> VetoError
                                                    NotificationType.CASE_UPDATE -> VetoSecondary
                                                    NotificationType.TRAINING_REMINDER -> VetoTertiary
                                                    NotificationType.CME_CERTIFICATE -> VetoInfo
                                                    NotificationType.MARKETPLACE_OFFER -> VetoSuccess
                                                    NotificationType.FOLLOW -> VetoPrimaryLight
                                                    NotificationType.SYSTEM -> VetoPrimaryDark
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when (notif.type) {
                                                NotificationType.COMMENT -> Icons.Filled.ModeComment
                                                NotificationType.LIKE -> Icons.Filled.Favorite
                                                NotificationType.CASE_UPDATE -> Icons.Filled.MedicalServices
                                                NotificationType.TRAINING_REMINDER -> Icons.Filled.School
                                                NotificationType.CME_CERTIFICATE -> Icons.Filled.WorkspacePremium
                                                NotificationType.MARKETPLACE_OFFER -> Icons.Filled.Storefront
                                                NotificationType.FOLLOW -> Icons.Filled.PersonAdd
                                                NotificationType.SYSTEM -> Icons.Filled.Info
                                            },
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = notif.title,
                                                style = VetoTypography.label,
                                                fontWeight = FontWeight.Bold,
                                                color = VetoTextHeading,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = notif.timestamp,
                                                style = VetoTypography.caption,
                                                color = VetoTextMuted
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = notif.message,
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
    }
}
