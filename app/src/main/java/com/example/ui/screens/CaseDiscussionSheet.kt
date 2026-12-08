package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.models.*
import com.example.ui.components.ProfessionalBadgeRow
import com.example.ui.components.VetoAvatar
import com.example.ui.components.VetoEmptyState
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CaseDiscussionSheet(
    clinicalCase: ClinicalCase,
    conversation: Conversation,
    currentUser: User,
    onDismiss: () -> Unit,
    onSendMessage: (String) -> Unit,
    onUpdateAccess: (DiscussionAccessMode, List<String>) -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null
) {
    var messageText by remember { mutableStateOf("") }
    var collaboratorInput by remember { mutableStateOf("") }
    var showAccessControls by remember { mutableStateOf(false) }

    val isOwner = currentUser.id == clinicalCase.author.id
    val canParticipate = clinicalCase.canUserAccessDiscussion(currentUser.id)
    val orderedMessages = conversation.messages
    val listState = rememberLazyListState()

    LaunchedEffect(orderedMessages.size) {
        if (orderedMessages.isNotEmpty()) {
            listState.animateScrollToItem(orderedMessages.lastIndex)
        }
    }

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
            // Header
            Surface(
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            FlowRow(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.case_discussion_title),
                                    style = VetoTypography.sectionHeading,
                                    color = VetoTextHeading
                                )
                                Surface(
                                    color = if (clinicalCase.discussionAccessMode == DiscussionAccessMode.OPEN) {
                                        VetoSuccessContainer
                                    } else {
                                        VetoWarningContainer
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (clinicalCase.discussionAccessMode == DiscussionAccessMode.OPEN) {
                                                Icons.Outlined.LockOpen
                                            } else {
                                                Icons.Outlined.Lock
                                            },
                                            contentDescription = null,
                                            tint = if (clinicalCase.discussionAccessMode == DiscussionAccessMode.OPEN) {
                                                VetoOnSuccessContainer
                                            } else {
                                                VetoOnWarningContainer
                                            },
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (clinicalCase.discussionAccessMode == DiscussionAccessMode.OPEN) {
                                                stringResource(R.string.case_discussion_open)
                                            } else {
                                                stringResource(R.string.case_discussion_restricted)
                                            },
                                            style = VetoTypography.badge,
                                            color = if (clinicalCase.discussionAccessMode == DiscussionAccessMode.OPEN) {
                                                VetoOnSuccessContainer
                                            } else {
                                                VetoOnWarningContainer
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = clinicalCase.title,
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val caseAuthorBadges = badgeResolver(clinicalCase.author)
                            if (caseAuthorBadges.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                ProfessionalBadgeRow(
                                    badges = caseAuthorBadges,
                                    compact = true,
                                    maxVisible = 3,
                                    onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(clinicalCase.author, b) } }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isOwner) {
                                IconButton(
                                    onClick = { showAccessControls = !showAccessControls },
                                    modifier = Modifier.testTag("case_discussion_access_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AdminPanelSettings,
                                        contentDescription = stringResource(R.string.case_discussion_access_controls),
                                        tint = VetoPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = VetoTextSubtle
                                )
                            }
                        }
                    }

                    // Owner-Only Discussion Access Governance
                    if (isOwner && showAccessControls) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = VetoSurfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, VetoCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.case_discussion_access_controls),
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = clinicalCase.discussionAccessMode == DiscussionAccessMode.OPEN,
                                        onClick = {
                                            onUpdateAccess(
                                                DiscussionAccessMode.OPEN,
                                                clinicalCase.discussionAllowedUserIds
                                            )
                                        },
                                        label = { Text(stringResource(R.string.case_discussion_open), style = VetoTypography.caption) },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        modifier = Modifier.testTag("case_access_open_chip")
                                    )
                                    FilterChip(
                                        selected = clinicalCase.discussionAccessMode == DiscussionAccessMode.RESTRICTED,
                                        onClick = {
                                            onUpdateAccess(
                                                DiscussionAccessMode.RESTRICTED,
                                                clinicalCase.discussionAllowedUserIds
                                            )
                                        },
                                        label = { Text(stringResource(R.string.case_discussion_restricted), style = VetoTypography.caption) },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        modifier = Modifier.testTag("case_access_restricted_chip")
                                    )
                                }

                                if (clinicalCase.discussionAccessMode == DiscussionAccessMode.RESTRICTED) {
                                    Text(
                                        text = stringResource(R.string.case_discussion_approved_users_hint),
                                        style = VetoTypography.caption,
                                        color = VetoTextSecondary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = collaboratorInput,
                                            onValueChange = { collaboratorInput = it },
                                            label = { Text(stringResource(R.string.case_discussion_collaborator_uid_label), style = VetoTypography.inputLabel) },
                                            textStyle = VetoTypography.inputText,
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        Button(
                                            onClick = {
                                                val uid = collaboratorInput.trim()
                                                if (uid.isNotBlank()) {
                                                    val updated = (clinicalCase.discussionAllowedUserIds + uid).distinct()
                                                    onUpdateAccess(DiscussionAccessMode.RESTRICTED, updated)
                                                    collaboratorInput = ""
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 44.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(stringResource(R.string.action_add), style = VetoTypography.compactButton)
                                        }
                                    }

                                    if (clinicalCase.discussionAllowedUserIds.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            clinicalCase.discussionAllowedUserIds.forEach { allowedId ->
                                                Surface(
                                                    color = VetoCardBackground,
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, VetoCardBorder)
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            text = allowedId,
                                                            style = VetoTypography.label,
                                                            color = VetoTextHeading,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                val updated = clinicalCase.discussionAllowedUserIds.filterNot { it == allowedId }
                                                                onUpdateAccess(DiscussionAccessMode.RESTRICTED, updated)
                                                            },
                                                            modifier = Modifier.size(36.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Filled.Close,
                                                                contentDescription = "Remove",
                                                                tint = VetoError,
                                                                modifier = Modifier.size(16.dp)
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
                }
            }

            if (!canParticipate) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = VetoWarningContainer,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = VetoOnWarningContainer,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = stringResource(R.string.case_discussion_restricted_notice),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoOnWarningContainer
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            color = VetoIceTeal,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = stringResource(R.string.case_discussion_question_label),
                                    style = VetoTypography.badge,
                                    color = VetoPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = clinicalCase.discussionQuestion,
                                    style = VetoTypography.body,
                                    color = VetoTextHeading
                                )
                            }
                        }
                    }

                    if (orderedMessages.isEmpty()) {
                        item {
                            VetoEmptyState(
                                title = "Case Discussion Open",
                                message = stringResource(R.string.case_discussion_empty),
                                icon = Icons.Outlined.Forum
                            )
                        }
                    } else {
                        items(orderedMessages, key = { it.id }) { msg ->
                            val isOwnMsg = msg.senderId == currentUser.id
                            CaseDiscussionMessageBubble(
                                message = msg,
                                isOwnMessage = isOwnMsg
                            )
                        }
                    }
                }

                // Message Input Bar
                Surface(
                    color = VetoCardBackground,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.case_discussion_input_hint),
                                    style = VetoTypography.inputPlaceholder,
                                    color = VetoTextSubtle
                                )
                            },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("case_discussion_input"),
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = VetoBackground,
                                unfocusedContainerColor = VetoBackground,
                                focusedBorderColor = VetoPrimary,
                                unfocusedBorderColor = VetoOutline
                            ),
                            maxLines = 4
                        )

                        FilledIconButton(
                            onClick = {
                                val trimmed = messageText.trim()
                                if (trimmed.isNotEmpty()) {
                                    onSendMessage(trimmed)
                                    messageText = ""
                                }
                            },
                            enabled = messageText.isNotBlank(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = VetoPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("case_discussion_send_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.case_discussion_send),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaseDiscussionMessageBubble(
    message: Message,
    isOwnMessage: Boolean
) {
    val isVerifiedSender = message.senderVerificationStatus == VerificationStatus.VERIFIED
    val timeLabel = message.timestamp.ifBlank { "Just now" }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isOwnMessage) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isOwnMessage) VetoPrimary.copy(alpha = 0.14f) else VetoCardBackground,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (isOwnMessage) VetoPrimary.copy(alpha = 0.35f) else VetoCardBorder
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VetoAvatar(
                        initials = "",
                        name = message.senderName.ifBlank { "Vet" },
                        size = 24,
                        isVerified = isVerifiedSender
                    )
                    Text(
                        text = message.senderName.ifBlank { "Veterinarian" },
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isVerifiedSender) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified Veterinarian",
                            tint = VetoVerifiedBlue,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.content,
                    style = VetoTypography.body,
                    color = VetoTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = timeLabel,
                    style = VetoTypography.caption,
                    color = VetoTextSubtle
                )
            }
        }
    }
}
