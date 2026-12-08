package com.example.ui.screens.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.*
import com.example.ui.components.ProfessionalBadgeRow
import com.example.ui.components.VetoAvatar
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoSearchField
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    conversation: Conversation,
    currentUserId: String,
    replyingToMessage: Message?,
    editingMessage: Message?,
    initialDraft: String? = null,
    onBack: () -> Unit,
    onSendMessage: (content: String, replyToId: String?) -> Unit,
    onEditMessage: (messageId: String, newContent: String) -> Unit,
    onDeleteMessage: (messageId: String) -> Unit,
    onReportMessage: (messageId: String, reason: MessageReportReason, details: String) -> Unit,
    onSetReplyingMessage: (Message?) -> Unit,
    onSetEditingMessage: (Message?) -> Unit,
    onSaveDraft: (String) -> Unit,
    onMuteToggle: () -> Unit,
    onArchiveToggle: () -> Unit,
    onBlockUser: (String) -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var inputText by remember(conversation.id) { mutableStateOf(initialDraft ?: conversation.draftText ?: "") }
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMoreMenu by remember { mutableStateOf(false) }
    var selectedActionMessage by remember { mutableStateOf<Message?>(null) }
    var selectedReportMessage by remember { mutableStateOf<Message?>(null) }

    val listState = rememberLazyListState()
    val clipboardManager = LocalClipboardManager.current

    // Sync editing message into text field
    LaunchedEffect(editingMessage) {
        if (editingMessage != null) {
            inputText = editingMessage.content
        }
    }

    // Auto scroll on new messages
    LaunchedEffect(conversation.messages.size) {
        if (conversation.messages.isNotEmpty()) {
            listState.animateScrollToItem(conversation.messages.size)
        }
    }

    val displayMessages = remember(conversation.messages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            conversation.messages
        } else {
            conversation.messages.filter { it.content.lowercase().contains(q) }
        }
    }

    val isBlocked = conversation.isBlockedByMe || conversation.isBlockedByOther

    Scaffold(
        topBar = {
            Surface(
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                shadowElevation = 2.dp
            ) {
                Column {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                VetoAvatar(
                                    initials = conversation.avatarReference ?: conversation.title.take(2).uppercase(),
                                    name = conversation.participantUser?.name ?: conversation.title,
                                    avatarUrl = conversation.participantUser?.avatarUrl,
                                    size = 40,
                                    backgroundColor = when (conversation.type) {
                                        ConversationType.EMERGENCY -> VetoErrorContainer
                                        ConversationType.MARKETPLACE_INQUIRY -> VetoSuccessContainer
                                        ConversationType.CLINICAL_CASE -> VetoInfoContainer
                                        else -> VetoIceTeal
                                    },
                                    textColor = when (conversation.type) {
                                        ConversationType.EMERGENCY -> VetoOnErrorContainer
                                        ConversationType.MARKETPLACE_INQUIRY -> VetoOnSuccessContainer
                                        ConversationType.CLINICAL_CASE -> VetoOnInfoContainer
                                        else -> VetoPrimary
                                    },
                                    isVerified = conversation.participantUser?.verificationStatus == VerificationStatus.VERIFIED
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = conversation.title,
                                            style = VetoTypography.cardTitle,
                                            color = VetoTextHeading,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (conversation.participantUser?.verificationStatus == VerificationStatus.VERIFIED) {
                                            Icon(
                                                imageVector = Icons.Filled.Verified,
                                                contentDescription = "Verified Doctor",
                                                tint = VetoPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isBlocked) "Blocked" else conversation.subtitle,
                                        style = VetoTypography.secondaryDescription,
                                        color = if (isBlocked) VetoError else VetoTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    conversation.participantUser?.let { peer ->
                                        val peerBadges = badgeResolver(peer)
                                        if (peerBadges.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            ProfessionalBadgeRow(
                                                badges = peerBadges,
                                                compact = true,
                                                maxVisible = 2,
                                                onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(peer, b) } }
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = VetoTextHeading
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { isSearchActive = !isSearchActive },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isSearchActive) Icons.Filled.SearchOff else Icons.Filled.Search,
                                    contentDescription = "Search messages",
                                    tint = VetoTextHeading
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showMoreMenu = true },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "More options",
                                        tint = VetoTextHeading
                                    )
                                }

                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (conversation.isMuted) "Unmute Conversation" else "Mute Notifications") },
                                        onClick = {
                                            showMoreMenu = false
                                            onMuteToggle()
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (conversation.isMuted) Icons.Filled.Notifications else Icons.Filled.NotificationsOff,
                                                contentDescription = null
                                            )
                                        }
                                    )

                                    DropdownMenuItem(
                                        text = { Text(if (conversation.isArchived) "Unarchive Conversation" else "Archive Conversation") },
                                        onClick = {
                                            showMoreMenu = false
                                            onArchiveToggle()
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (conversation.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                                contentDescription = null
                                            )
                                        }
                                    )

                                    conversation.participantUser?.let { targetUser ->
                                        if (targetUser.id != currentUserId) {
                                            DropdownMenuItem(
                                                text = { Text(if (conversation.isBlockedByMe) "Unblock User" else "Block User", color = VetoError) },
                                                onClick = {
                                                    showMoreMenu = false
                                                    onBlockUser(targetUser.id)
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Filled.Block,
                                                        contentDescription = null,
                                                        tint = VetoError
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = VetoCardBackground)
                    )

                    // In-Conversation Search Bar
                    AnimatedVisibility(visible = isSearchActive) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            VetoSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "Search in this conversation...",
                                inputTestTag = "conversation_search_input"
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                shadowElevation = 4.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    // Replying to banner
                    if (replyingToMessage != null) {
                        ReplyPreviewBanner(
                            message = replyingToMessage,
                            onCancelReply = { onSetReplyingMessage(null) }
                        )
                    }

                    // Editing banner
                    if (editingMessage != null) {
                        Surface(
                            color = VetoWarningContainer,
                            border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, tint = VetoOnWarningContainer, modifier = Modifier.size(16.dp))
                                    Text("Editing message", style = VetoTypography.badge, color = VetoOnWarningContainer)
                                }
                                IconButton(
                                    onClick = {
                                        onSetEditingMessage(null)
                                        inputText = ""
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Cancel edit", tint = VetoOnWarningContainer, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Blocked State Warning
                    if (isBlocked) {
                        Surface(
                            color = VetoErrorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "You cannot message this user because communication is blocked.",
                                style = VetoTypography.secondaryDescription,
                                color = VetoOnErrorContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        // Message Composer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = {
                                    inputText = it
                                    onSaveDraft(it)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_input_field"),
                                placeholder = { Text("Type clinical message...", style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                maxLines = 4,
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = VetoBackground,
                                    unfocusedContainerColor = VetoBackground,
                                    focusedBorderColor = VetoPrimary,
                                    unfocusedBorderColor = VetoOutline
                                )
                            )

                            IconButton(
                                onClick = {
                                    val text = inputText.trim()
                                    if (text.isNotEmpty()) {
                                        if (editingMessage != null) {
                                            onEditMessage(editingMessage.id, text)
                                            onSetEditingMessage(null)
                                        } else {
                                            onSendMessage(text, replyingToMessage?.id)
                                            onSetReplyingMessage(null)
                                        }
                                        inputText = ""
                                        onSaveDraft("")
                                    }
                                },
                                enabled = inputText.trim().isNotEmpty(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(if (inputText.trim().isNotEmpty()) VetoPrimary else VetoSurfaceVariant, CircleShape)
                                    .testTag("chat_send_button")
                            ) {
                                Icon(
                                    imageVector = if (editingMessage != null) Icons.Filled.Check else Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = if (inputText.trim().isNotEmpty()) Color.White else VetoTextSubtle,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        containerColor = VetoBackground,
        modifier = modifier.fillMaxSize()
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 820.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp)
            ) {
                // Context Reference Card
                item {
                    ConversationContextCard(conversation = conversation)
                }

                // Medical Safety Disclaimer
                item {
                    MedicalSafetyDisclaimer()
                }

                if (displayMessages.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            VetoEmptyState(
                                title = if (searchQuery.isNotBlank()) "No matching messages" else "Start clinical dialogue",
                                message = if (searchQuery.isNotBlank()) {
                                    "Try another clinical keyword or clear the search filter."
                                } else {
                                    "Share case context, findings, or diagnostic questions below."
                                },
                                icon = Icons.Outlined.ChatBubbleOutline
                            )
                        }
                    }
                } else {
                    // Messages
                    items(
                        items = displayMessages,
                        key = { it.id }
                    ) { message ->
                        val isFromMe = message.isFromMe || message.senderId == currentUserId
                        val senderUser = remember(message.senderId, conversation.participants, conversation.participantUser) {
                            conversation.participants.firstOrNull { it.id == message.senderId }
                                ?: conversation.participantUser?.takeIf { it.id == message.senderId }
                        }
                        val senderBadges = if (!isFromMe && senderUser != null) badgeResolver(senderUser) else emptyList()

                        MessageBubble(
                            message = message,
                            isFromMe = isFromMe,
                            onLongClick = { selectedActionMessage = message },
                            senderBadges = senderBadges,
                            onBadgeClick = if (senderUser != null && onBadgeClick != null) { b -> onBadgeClick(senderUser, b) } else null
                        )
                    }
                }
            }
        }
    }

    // Message Actions Dialog
    selectedActionMessage?.let { msg ->
        val isFromMe = msg.isFromMe || msg.senderId == currentUserId
        MessageActionsDialog(
            message = msg,
            isFromMe = isFromMe,
            onDismiss = { selectedActionMessage = null },
            onReply = {
                onSetReplyingMessage(msg)
                selectedActionMessage = null
            },
            onCopy = {
                clipboardManager.setText(AnnotatedString(msg.content))
                selectedActionMessage = null
            },
            onEdit = {
                onSetEditingMessage(msg)
                selectedActionMessage = null
            },
            onDelete = {
                onDeleteMessage(msg.id)
                selectedActionMessage = null
            },
            onReport = {
                selectedReportMessage = msg
                selectedActionMessage = null
            }
        )
    }

    // Report Message Dialog
    selectedReportMessage?.let { msg ->
        ReportMessageDialog(
            message = msg,
            onDismiss = { selectedReportMessage = null },
            onConfirmReport = { reason, details ->
                onReportMessage(msg.id, reason, details)
                selectedReportMessage = null
            }
        )
    }
}
