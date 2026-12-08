package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.models.*
import com.example.ui.screens.chat.ChatListScreen
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.viewmodel.ChatListTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSheet(
    chats: List<Conversation>,
    selectedChat: Conversation?,
    selectedTab: ChatListTab = ChatListTab.ALL,
    searchQuery: String = "",
    currentUserId: String = "usr_current",
    replyingToMessage: Message? = null,
    editingMessage: Message? = null,
    onSelectChat: (Conversation) -> Unit,
    onTabSelected: (ChatListTab) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onBackToList: () -> Unit,
    onSendMessage: (String, String) -> Unit,
    onEditMessage: (String, String) -> Unit = { _, _ -> },
    onDeleteMessage: (String) -> Unit = {},
    onReportMessage: (String, MessageReportReason, String) -> Unit = { _, _, _ -> },
    onSetReplyingMessage: (Message?) -> Unit = {},
    onSetEditingMessage: (Message?) -> Unit = {},
    onSaveDraft: (String) -> Unit = {},
    onMuteToggle: () -> Unit = {},
    onArchiveToggle: () -> Unit = {},
    onBlockUser: (String) -> Unit = {},
    onDismiss: () -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = com.example.ui.theme.VetoBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            if (selectedChat != null) {
                // Active Unified Chat Conversation Screen
                ChatScreen(
                    conversation = selectedChat,
                    currentUserId = currentUserId,
                    replyingToMessage = replyingToMessage,
                    editingMessage = editingMessage,
                    onBack = onBackToList,
                    onSendMessage = { content, replyToId ->
                        onSendMessage(selectedChat.id, content)
                    },
                    onEditMessage = onEditMessage,
                    onDeleteMessage = onDeleteMessage,
                    onReportMessage = onReportMessage,
                    onSetReplyingMessage = onSetReplyingMessage,
                    onSetEditingMessage = onSetEditingMessage,
                    onSaveDraft = onSaveDraft,
                    onMuteToggle = onMuteToggle,
                    onArchiveToggle = onArchiveToggle,
                    onBlockUser = onBlockUser,
                    badgeResolver = badgeResolver,
                    onBadgeClick = onBadgeClick
                )
            } else {
                // Unified Chat List Screen
                ChatListScreen(
                    conversations = chats,
                    selectedTab = selectedTab,
                    searchQuery = searchQuery,
                    onTabSelected = onTabSelected,
                    onSearchQueryChange = onSearchQueryChange,
                    onSelectConversation = onSelectChat,
                    onClose = onDismiss,
                    badgeResolver = badgeResolver,
                    onBadgeClick = onBadgeClick
                )
            }
        }
    }
}
