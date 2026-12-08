package com.example.ui.screens.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.VetoBrandHeader
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSearchField
import com.example.ui.theme.*
import com.example.ui.viewmodel.ChatListTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    conversations: List<Conversation>,
    selectedTab: ChatListTab,
    searchQuery: String,
    onTabSelected: (ChatListTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    onClose: () -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val filteredConversations = remember(conversations, selectedTab, searchQuery) {
        val q = searchQuery.trim().lowercase()
        conversations.filter { conv ->
            val matchesTab = when (selectedTab) {
                ChatListTab.ALL -> !conv.isArchived
                ChatListTab.UNREAD -> !conv.isArchived && conv.unreadCount > 0
                ChatListTab.DIRECT -> !conv.isArchived && conv.type == ConversationType.DIRECT
                ChatListTab.EMERGENCY -> !conv.isArchived && conv.type == ConversationType.EMERGENCY
                ChatListTab.MARKETPLACE -> !conv.isArchived && conv.type == ConversationType.MARKETPLACE_INQUIRY
                ChatListTab.ARCHIVED -> conv.isArchived
            }

            val matchesQuery = if (q.isBlank()) true else {
                conv.title.lowercase().contains(q) ||
                    conv.subtitle.lowercase().contains(q) ||
                    conv.lastMessage.lowercase().contains(q) ||
                    conv.messages.any { it.content.lowercase().contains(q) }
            }

            matchesTab && matchesQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VetoBackground)
    ) {
        VetoBrandHeader(
            title = "Veterinary Messaging",
            subtitle = "Unified Consultations & Case Communication",
            leadingIcon = Icons.Filled.Forum,
            trailingActions = {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .testTag("chat_list_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color.White
                    )
                }
            },
            bottomContent = {
                VetoSearchField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "Search conversations, cases, listings...",
                    containerColor = VetoCardBackground,
                    inputTestTag = "chat_list_search_input"
                )
            }
        )

        // Scrollable Category Tabs
        Surface(
            color = VetoCardBackground,
            border = BorderStroke(1.dp, VetoCardBorder)
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = VetoCardBackground,
                contentColor = VetoPrimary,
                edgePadding = 16.dp,
                divider = {}
            ) {
                ChatListTab.values().forEach { tab ->
                    val count = when (tab) {
                        ChatListTab.UNREAD -> conversations.count { !it.isArchived && it.unreadCount > 0 }
                        ChatListTab.EMERGENCY -> conversations.count { !it.isArchived && it.type == ConversationType.EMERGENCY }
                        ChatListTab.MARKETPLACE -> conversations.count { !it.isArchived && it.type == ConversationType.MARKETPLACE_INQUIRY }
                        ChatListTab.ARCHIVED -> conversations.count { it.isArchived }
                        else -> null
                    }

                    Tab(
                        selected = selectedTab == tab,
                        onClick = { onTabSelected(tab) },
                        modifier = Modifier.testTag("chat_tab_${tab.name.lowercase()}"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = VetoTypography.compactButton,
                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selectedTab == tab) VetoPrimary else VetoTextSecondary
                                )
                                if (count != null && count > 0) {
                                    Surface(
                                        color = if (tab == ChatListTab.EMERGENCY) {
                                            VetoError
                                        } else if (selectedTab == tab) {
                                            VetoPrimary
                                        } else {
                                            VetoSurfaceVariant
                                        },
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "$count",
                                            style = VetoTypography.badge,
                                            color = if (tab == ChatListTab.EMERGENCY || selectedTab == tab) Color.White else VetoTextSecondary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }

        // Conversation List or Empty State (responsive centered width on tablets)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (filteredConversations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    VetoEmptyState(
                        title = when (selectedTab) {
                            ChatListTab.UNREAD -> "No unread messages"
                            ChatListTab.DIRECT -> "No direct conversations yet"
                            ChatListTab.EMERGENCY -> "No active emergency consultations"
                            ChatListTab.MARKETPLACE -> "No marketplace inquiries"
                            ChatListTab.ARCHIVED -> "No archived conversations"
                            else -> "No messages found"
                        },
                        message = when (selectedTab) {
                            ChatListTab.UNREAD -> "All clinical discussions and inquiries are caught up."
                            ChatListTab.DIRECT -> "Start a direct consultation from any verified doctor's profile."
                            ChatListTab.EMERGENCY -> "Rapid emergency consultation channels will appear here."
                            ChatListTab.MARKETPLACE -> "Inquiries sent for veterinary equipment will be organized here."
                            ChatListTab.ARCHIVED -> "Archived conversations will be stored here."
                            else -> "Start communicating with veterinary colleagues across the network."
                        },
                        icon = when (selectedTab) {
                            ChatListTab.UNREAD -> Icons.Outlined.MarkChatRead
                            ChatListTab.DIRECT -> Icons.Outlined.Person
                            ChatListTab.EMERGENCY -> Icons.Outlined.LocalHospital
                            ChatListTab.MARKETPLACE -> Icons.Outlined.Storefront
                            ChatListTab.ARCHIVED -> Icons.Outlined.Archive
                            else -> Icons.Outlined.ChatBubbleOutline
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 820.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = filteredConversations,
                        key = { it.id }
                    ) { conversation ->
                        ConversationListItem(
                            conversation = conversation,
                            onClick = { onSelectConversation(conversation) },
                            badgeResolver = badgeResolver,
                            onBadgeClick = onBadgeClick
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ConversationListItem(
    conversation: Conversation,
    onClick: () -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val typeBadgeColor = when (conversation.type) {
        ConversationType.EMERGENCY -> VetoError
        ConversationType.MARKETPLACE_INQUIRY -> VetoSuccess
        ConversationType.CLINICAL_CASE -> VetoInfo
        ConversationType.GROUP -> VetoSecondary
        ConversationType.MENTORSHIP -> VetoWarning
        else -> VetoPrimary
    }

    val typeLabel = when (conversation.type) {
        ConversationType.EMERGENCY -> "EMERGENCY"
        ConversationType.MARKETPLACE_INQUIRY -> "MARKETPLACE"
        ConversationType.CLINICAL_CASE -> "CASE"
        ConversationType.GROUP -> "GROUP"
        ConversationType.MENTORSHIP -> "MENTORSHIP"
        else -> "DIRECT"
    }

    VetoPremiumCard(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        containerColor = if (conversation.unreadCount > 0) VetoIceTeal.copy(alpha = 0.28f) else VetoCardBackground,
        borderColor = if (conversation.unreadCount > 0) VetoPrimary.copy(alpha = 0.35f) else VetoCardBorder,
        modifier = modifier.testTag("chat_item_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Avatar with Presence
            Box {
                VetoAvatar(
                    initials = conversation.avatarReference ?: conversation.title.take(2).uppercase(),
                    name = conversation.participantUser?.name ?: conversation.title,
                    avatarUrl = conversation.participantUser?.avatarUrl,
                    size = 52,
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

                if (conversation.isOnline) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(VetoSuccess)
                            .border(BorderStroke(2.dp, VetoCardBackground), CircleShape)
                    )
                }
            }

            // Content
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = conversation.title,
                            style = VetoTypography.cardTitle,
                            fontWeight = if (conversation.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                            color = VetoTextHeading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (conversation.participantUser?.verificationStatus == VerificationStatus.VERIFIED) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified",
                                tint = VetoPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Text(
                        text = conversation.lastMessageAt.ifBlank { conversation.lastMessageTime },
                        style = VetoTypography.caption,
                        color = if (conversation.unreadCount > 0) VetoPrimary else VetoTextSecondary,
                        fontWeight = if (conversation.unreadCount > 0) FontWeight.Bold else FontWeight.Normal
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                // Type Badge + Subtitle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = typeBadgeColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.5.dp, typeBadgeColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = typeLabel,
                            style = VetoTypography.badge,
                            color = typeBadgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = conversation.subtitle,
                        style = VetoTypography.caption,
                        color = VetoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                conversation.participantUser?.let { peer ->
                    val peerBadges = badgeResolver(peer)
                    if (peerBadges.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        ProfessionalBadgeRow(
                            badges = peerBadges,
                            compact = true,
                            maxVisible = 2,
                            onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(peer, b) } }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                // Last Message or Draft Preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val previewText = if (!conversation.draftText.isNullOrBlank()) {
                        "Draft: ${conversation.draftText}"
                    } else {
                        conversation.lastMessage.ifBlank { "No messages yet" }
                    }

                    Text(
                        text = previewText,
                        style = VetoTypography.body,
                        color = if (!conversation.draftText.isNullOrBlank()) {
                            VetoWarning
                        } else if (conversation.unreadCount > 0) {
                            VetoTextHeading
                        } else {
                            VetoTextSecondary
                        },
                        fontWeight = if (conversation.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (conversation.isMuted) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = "Muted",
                                tint = VetoTextSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        if (conversation.unreadCount > 0) {
                            Surface(
                                color = VetoPrimary,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${conversation.unreadCount}",
                                    style = VetoTypography.badge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
