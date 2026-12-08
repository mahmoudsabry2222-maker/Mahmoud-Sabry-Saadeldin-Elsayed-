package com.example.ui.screens.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.*
import com.example.ui.components.ProfessionalBadgeRow
import com.example.ui.components.VetoAvatar
import com.example.ui.theme.*

@Composable
fun MedicalSafetyDisclaimer(modifier: Modifier = Modifier) {
    Surface(
        color = VetoIceTeal.copy(alpha = 0.6f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("medical_safety_disclaimer")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = "Medical Disclaimer",
                tint = VetoPrimary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Professional Consultation & Clinical Notice",
                    style = VetoTypography.label,
                    fontWeight = FontWeight.Bold,
                    color = VetoPrimaryDark
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Messages and consultations on VETO are intended for professional communication and educational discussion. They do not replace direct examination, emergency referral, current veterinary guidelines, local regulations, or professional clinical judgment.",
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConversationContextCard(
    conversation: Conversation,
    modifier: Modifier = Modifier
) {
    when (conversation.type) {
        ConversationType.MARKETPLACE_INQUIRY -> {
            Surface(
                color = VetoSuccessContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VetoSuccess.copy(alpha = 0.45f)),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("marketplace_context_card")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VetoSuccessContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = null,
                            tint = VetoOnSuccessContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FlowRow(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = VetoSuccess,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "MARKETPLACE INQUIRY",
                                    style = VetoTypography.badge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (conversation.contextId != null) {
                                Text(
                                    text = "ID: ${conversation.contextId.take(10)}",
                                    style = VetoTypography.caption,
                                    color = VetoTextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = conversation.title,
                            style = VetoTypography.body,
                            fontWeight = FontWeight.SemiBold,
                            color = VetoTextHeading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = conversation.subtitle,
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        ConversationType.EMERGENCY -> {
            Surface(
                color = VetoErrorContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VetoError.copy(alpha = 0.5f)),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("emergency_context_card")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VetoError.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalHospital,
                            contentDescription = null,
                            tint = VetoOnErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FlowRow(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = VetoError,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "EMERGENCY CONSULTATION",
                                    style = VetoTypography.badge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (conversation.contextId != null) {
                                Text(
                                    text = "CASE: ${conversation.contextId}",
                                    style = VetoTypography.caption,
                                    color = VetoOnErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = conversation.title,
                            style = VetoTypography.body,
                            fontWeight = FontWeight.SemiBold,
                            color = VetoTextHeading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = conversation.subtitle,
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        ConversationType.CLINICAL_CASE -> {
            Surface(
                color = VetoInfoContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VetoInfo.copy(alpha = 0.4f)),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("clinical_case_context_card")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VetoPrimary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Biotech,
                            contentDescription = null,
                            tint = VetoOnInfoContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FlowRow(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = VetoInfo,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "CLINICAL CASE DISCUSSION",
                                    style = VetoTypography.badge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (conversation.contextId != null || conversation.caseId != null) {
                                Text(
                                    text = conversation.caseId ?: conversation.contextId ?: "",
                                    style = VetoTypography.caption,
                                    color = VetoOnInfoContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = conversation.title,
                            style = VetoTypography.body,
                            fontWeight = FontWeight.SemiBold,
                            color = VetoTextHeading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = conversation.subtitle,
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        else -> {
            // Direct or general group
        }
    }
}

@Composable
fun DateSeparator(dateText: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = VetoCardBackground.copy(alpha = 0.94f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, VetoCardBorder),
            shadowElevation = 0.5.dp
        ) {
            Text(
                text = dateText,
                style = VetoTypography.caption,
                color = VetoTextSecondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun MessageBubble(
    message: Message,
    isFromMe: Boolean,
    onLongClick: () -> Unit,
    senderBadges: List<ProfessionalBadge> = emptyList(),
    onBadgeClick: ((ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bubbleColor = if (isFromMe) VetoPrimary else VetoCardBackground
    val textColor = if (isFromMe) Color.White else VetoTextHeading
    val timeColor = if (isFromMe) Color.White.copy(alpha = 0.75f) else VetoTextSecondary

    val bubbleShape = if (isFromMe) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("message_item_${message.id}"),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        if (!isFromMe) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
            ) {
                Text(
                    text = message.senderName,
                    style = VetoTypography.caption,
                    fontWeight = FontWeight.Bold,
                    color = VetoPrimary
                )
                if (message.senderVerificationStatus == VerificationStatus.VERIFIED) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Verified Doctor",
                        tint = VetoPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            if (senderBadges.isNotEmpty()) {
                ProfessionalBadgeRow(
                    badges = senderBadges,
                    compact = true,
                    maxVisible = 2,
                    onBadgeClick = onBadgeClick,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                )
            }
        }

        Surface(
            color = bubbleColor,
            shape = bubbleShape,
            border = if (!isFromMe) BorderStroke(1.dp, VetoCardBorder) else null,
            shadowElevation = 1.dp,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clickable { onLongClick() }
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                // Reply Quote Preview
                if (message.replyToMessageContent != null || message.replyToText != null) {
                    val replyContent = message.replyToMessageContent ?: message.replyToText ?: ""
                    val replySender = message.replyToSenderName ?: "Reply"
                    Surface(
                        color = if (isFromMe) Color.White.copy(alpha = 0.15f) else VetoIceTeal.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(24.dp)
                                    .background(if (isFromMe) Color.White else VetoPrimary, RoundedCornerShape(2.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = replySender,
                                    style = VetoTypography.badge,
                                    color = if (isFromMe) Color.White else VetoPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = replyContent,
                                    style = VetoTypography.secondaryDescription,
                                    color = if (isFromMe) Color.White.copy(alpha = 0.85f) else VetoTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Context Reference Chip (Case / Marketplace / Emergency link)
                if (!message.contextReferenceTitle.isNullOrBlank()) {
                    Surface(
                        color = if (isFromMe) Color.White.copy(alpha = 0.16f) else VetoIceTeal,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = if (isFromMe) Color.White else VetoPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = message.contextReferenceTitle,
                                style = VetoTypography.badge,
                                color = if (isFromMe) Color.White else VetoPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Media / Attachment Preview
                if (message.mediaReferences.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        message.mediaReferences.take(2).forEach { mediaRef ->
                            val isImageUrl = mediaRef.startsWith("http", ignoreCase = true) ||
                                mediaRef.startsWith("content://", ignoreCase = true) ||
                                mediaRef.startsWith("file://", ignoreCase = true)
                            if (isImageUrl && message.type == MessageType.IMAGE) {
                                AsyncImage(
                                    model = mediaRef,
                                    contentDescription = "Clinical attachment preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Surface(
                                    color = if (isFromMe) Color.White.copy(alpha = 0.16f) else VetoSurfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = when (message.type) {
                                                MessageType.IMAGE -> Icons.Filled.Image
                                                MessageType.VIDEO -> Icons.Filled.Videocam
                                                MessageType.VOICE -> Icons.Filled.Mic
                                                else -> Icons.Filled.AttachFile
                                            },
                                            contentDescription = null,
                                            tint = if (isFromMe) Color.White else VetoPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = mediaRef.substringAfterLast('/'),
                                            style = VetoTypography.caption,
                                            color = if (isFromMe) Color.White else VetoTextHeading,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Message Body
                Text(
                    text = message.content,
                    style = VetoTypography.body,
                    color = textColor
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Footer: Timestamp + Status + Edited
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.isEdited) {
                        Text(
                            text = "(edited)",
                            style = VetoTypography.caption,
                            color = timeColor
                        )
                    }

                    Text(
                        text = message.createdAt.ifBlank { message.timestamp },
                        style = VetoTypography.caption,
                        color = timeColor
                    )

                    if (isFromMe) {
                        when (message.status) {
                            MessageStatus.SENDING -> {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = "Sending",
                                    tint = timeColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            MessageStatus.SENT -> {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Sent",
                                    tint = timeColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            MessageStatus.DELIVERED -> {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = "Delivered",
                                    tint = timeColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            MessageStatus.READ -> {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = "Read",
                                    tint = if (isFromMe) Color.White.copy(alpha = 0.95f) else VetoPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            MessageStatus.FAILED -> {
                                Icon(
                                    imageVector = Icons.Filled.Error,
                                    contentDescription = "Failed",
                                    tint = VetoError,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReplyPreviewBanner(
    message: Message,
    onCancelReply: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VetoSurfaceVariant,
        border = BorderStroke(1.dp, VetoOutline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("reply_preview_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(32.dp)
                    .background(VetoPrimary, RoundedCornerShape(2.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Replying to ${message.senderName}",
                    style = VetoTypography.badge,
                    color = VetoPrimary
                )
                Text(
                    text = message.content,
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onCancelReply,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("cancel_reply_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cancel reply",
                    tint = VetoTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun MessageActionsDialog(
    message: Message,
    isFromMe: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Message Options",
                style = VetoTypography.sectionHeading,
                color = VetoTextHeading
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = VetoBackground,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Text(
                        text = "\"${message.content}\"",
                        style = VetoTypography.secondaryDescription,
                        color = VetoTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                ListItem(
                    headlineContent = { Text("Reply", style = VetoTypography.body) },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, tint = VetoPrimary) },
                    modifier = Modifier.clickable {
                        onDismiss()
                        onReply()
                    }
                )

                ListItem(
                    headlineContent = { Text("Copy Text", style = VetoTypography.body) },
                    leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = VetoPrimary) },
                    modifier = Modifier.clickable {
                        onDismiss()
                        onCopy()
                    }
                )

                if (isFromMe) {
                    ListItem(
                        headlineContent = { Text("Edit Message", style = VetoTypography.body) },
                        leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null, tint = VetoPrimary) },
                        modifier = Modifier.clickable {
                            onDismiss()
                            onEdit()
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Delete Message", style = VetoTypography.body, color = VetoError) },
                        leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null, tint = VetoError) },
                        modifier = Modifier.clickable {
                            onDismiss()
                            onDelete()
                        }
                    )
                } else {
                    ListItem(
                        headlineContent = { Text("Report Message", style = VetoTypography.body, color = VetoError) },
                        leadingContent = { Icon(Icons.Filled.Flag, contentDescription = null, tint = VetoError) },
                        modifier = Modifier.clickable {
                            onDismiss()
                            onReport()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Close", style = VetoTypography.compactButton)
            }
        }
    )
}

@Composable
fun ReportMessageDialog(
    message: Message,
    onDismiss: () -> Unit,
    onConfirmReport: (MessageReportReason, String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(MessageReportReason.MEDICAL_MISINFORMATION) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Report Message",
                style = VetoTypography.sectionHeading,
                color = VetoTextHeading
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Help maintain clinical safety and ethical communication across the VETO network.",
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))

                MessageReportReason.values().forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = reason.displayName,
                            style = VetoTypography.body,
                            color = VetoTextHeading,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Additional Clinical Context", style = VetoTypography.inputLabel) },
                    placeholder = { Text("Describe specific violation or clinical concern...", style = VetoTypography.inputPlaceholder) },
                    textStyle = VetoTypography.inputText,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReport(selectedReason, details) },
                colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Submit Report", style = VetoTypography.compactButton, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Cancel", style = VetoTypography.compactButton)
            }
        }
    )
}
