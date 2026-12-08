@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.models.*
import com.example.ui.theme.*

@Composable
fun PostDetailSheet(
    post: Post,
    currentUserId: String,
    replyingToComment: Comment?,
    onDismiss: () -> Unit,
    onLikePost: () -> Unit,
    onSavePost: () -> Unit,
    onVotePoll: (String) -> Unit,
    onAddComment: (String, String?, List<Reference>) -> Unit,
    onDeleteComment: (String) -> Unit,
    onToggleLikeComment: (String) -> Unit,
    onSetReplyingTo: (Comment?) -> Unit,
    onHashtagClick: (String) -> Unit,
    onFollowToggle: () -> Unit,
    onReportPost: () -> Unit,
    onBlockUser: () -> Unit,
    onMuteUser: () -> Unit,
    onDeletePost: (() -> Unit)? = null,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null
) {
    var commentInputText by remember { mutableStateOf("") }
    var showOptionsMenu by remember { mutableStateOf(false) }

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
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            VetoSheetHeader(
                title = "Discussion & Peer Insights",
                subtitle = "${post.author.name} • ${post.timestamp}",
                leadingIcon = Icons.Filled.Forum,
                onDismiss = onDismiss,
                trailingActions = {
                    Box {
                        IconButton(
                            onClick = { showOptionsMenu = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Post options", tint = VetoTextSubtle)
                        }
                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Report Post", color = VetoError) },
                                leadingIcon = { Icon(Icons.Outlined.ReportProblem, contentDescription = null, tint = VetoError) },
                                onClick = {
                                    showOptionsMenu = false
                                    onReportPost()
                                }
                            )
                            if (post.author.id != currentUserId) {
                                DropdownMenuItem(
                                    text = { Text("Mute Author") },
                                    leadingIcon = { Icon(Icons.Outlined.VolumeOff, contentDescription = null) },
                                    onClick = {
                                        showOptionsMenu = false
                                        onMuteUser()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Block User", color = VetoError) },
                                    leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null, tint = VetoError) },
                                    onClick = {
                                        showOptionsMenu = false
                                        onBlockUser()
                                    }
                                )
                            }
                            if (onDeletePost != null && post.author.id == currentUserId) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Delete Post", color = VetoError) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = VetoError) },
                                    onClick = {
                                        showOptionsMenu = false
                                        onDeletePost()
                                    }
                                )
                            }
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Main Post Content Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            // Author Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VetoAvatar(
                                        initials = post.author.avatarInitials,
                                        name = post.author.name,
                                        avatarUrl = post.author.avatarUrl,
                                        size = 46,
                                        backgroundColor = VetoIceTeal,
                                        textColor = VetoPrimary,
                                        isVerified = post.author.verificationStatus == VerificationStatus.VERIFIED
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = post.author.name,
                                            style = VetoTypography.cardTitle,
                                            color = VetoTextHeading,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${post.author.title} • ${post.timestamp}",
                                            style = VetoTypography.metadata,
                                            color = VetoTextSubtle,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val authorBadges = badgeResolver(post.author)
                                        if (authorBadges.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            ProfessionalBadgeRow(
                                                badges = authorBadges,
                                                compact = true,
                                                maxVisible = 4,
                                                onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(post.author, b) } }
                                            )
                                        }
                                    }
                                }

                                if (post.author.id != currentUserId) {
                                    OutlinedButton(
                                        onClick = onFollowToggle,
                                        shape = RoundedCornerShape(16.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 38.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = if (post.isFollowingAuthor) VetoTextSecondary else VetoPrimary
                                        )
                                    ) {
                                        Text(
                                            text = if (post.isFollowingAuthor) "Following" else "+ Follow",
                                            style = VetoTypography.compactButton,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Badges & Category
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = VetoIceTeal,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = post.category,
                                        style = VetoTypography.badge,
                                        color = VetoPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                Surface(
                                    color = VetoSurfaceVariant,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = post.postType.label,
                                        style = VetoTypography.badge,
                                        fontWeight = FontWeight.Medium,
                                        color = VetoTextSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Title & Content
                            Text(
                                text = post.title,
                                style = VetoTypography.cardTitle,
                                color = VetoTextHeading
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = post.content,
                                style = VetoTypography.body,
                                color = VetoTextSecondary
                            )

                            // Attached Clinical Media
                            val detailImages = remember(post.images, post.imageUrl) {
                                post.images.filter { it.isNotBlank() }.ifEmpty {
                                    listOfNotNull(post.imageUrl?.takeIf { it.isNotBlank() })
                                }
                            }
                            if (detailImages.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                if (detailImages.size == 1) {
                                    AsyncImage(
                                        model = detailImages.first(),
                                        contentDescription = "Clinical post attachment",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 160.dp, max = 260.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(VetoSurfaceVariant)
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        detailImages.forEachIndexed { idx, imgUrl ->
                                            AsyncImage(
                                                model = imgUrl,
                                                contentDescription = "Attachment ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(220.dp)
                                                    .height(160.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(VetoSurfaceVariant)
                                            )
                                        }
                                    }
                                }
                            }

                            // Interactive Poll Options
                            if (post.postType == PostType.POLL && post.pollOptions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                val totalVotes = post.pollOptions.sumOf { it.votesCount }.coerceAtLeast(1)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    post.pollOptions.forEach { opt ->
                                        val percent = (opt.votesCount * 100) / totalVotes
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (opt.isVotedByMe) VetoPrimary.copy(alpha = 0.1f) else VetoSurfaceVariant,
                                            border = BorderStroke(1.dp, if (opt.isVotedByMe) VetoPrimary else VetoCardBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onVotePoll(opt.id) }
                                        ) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                Box(
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .fillMaxWidth(percent / 100f)
                                                        .background(
                                                            if (opt.isVotedByMe) VetoPrimary.copy(alpha = 0.16f)
                                                            else VetoOutline.copy(alpha = 0.25f)
                                                        )
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        if (opt.isVotedByMe) {
                                                            Icon(
                                                                imageVector = Icons.Filled.CheckCircle,
                                                                contentDescription = null,
                                                                tint = VetoPrimary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = opt.text,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = if (opt.isVotedByMe) FontWeight.Bold else FontWeight.Normal,
                                                            color = VetoTextHeading
                                                        )
                                                    }
                                                    Text(
                                                        text = "$percent%",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (opt.isVotedByMe) VetoPrimary else VetoTextSubtle
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Total votes: ${post.pollOptions.sumOf { it.votesCount }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VetoTextSubtle
                                    )
                                }
                            }

                            // Evidence References Section
                            if (post.references.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    color = VetoIceTeal.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.2f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.MenuBook, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Clinical Evidence & Peer Citations:", style = VetoTypography.label, color = VetoPrimary)
                                        }
                                        post.references.forEachIndexed { i, ref ->
                                            Text(
                                                text = "${i + 1}. ${ref.title} (${ref.publicationYear ?: "N/A"}) - ${ref.journalOrBook ?: ""}",
                                                style = VetoTypography.secondaryDescription,
                                                color = VetoTextHeading
                                            )
                                        }
                                    }
                                }
                            }

                            // Hashtags
                            if (post.hashtags.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    post.hashtags.forEach { tag ->
                                        Surface(
                                            color = VetoIceTeal,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.clickable { onHashtagClick(tag) }
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = VetoTypography.badge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = VetoPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = VetoOutlineVariant)
                            Spacer(modifier = Modifier.height(10.dp))

                            // Action buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onLikePost() }
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (post.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = "Like",
                                        tint = if (post.isLiked) VetoError else VetoTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "${post.likesCount} Likes",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (post.isLiked) FontWeight.Bold else FontWeight.Medium,
                                        color = if (post.isLiked) VetoError else VetoTextSecondary
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSavePost() }
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (post.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = "Save",
                                        tint = if (post.isSaved) VetoPrimary else VetoTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (post.isSaved) "Saved" else "Save",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (post.isSaved) VetoPrimary else VetoTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Peer Responses Header
                item {
                    SectionHeader(title = "Clinical Peer Responses (${post.commentsCount})")
                }

                // Comments List (with 1-level replies)
                if (post.comments.isEmpty()) {
                    item {
                        VetoEmptyState(
                            title = "No Clinical Responses Yet",
                            message = "Be the first colleague to contribute peer insights or differential considerations.",
                            icon = Icons.Outlined.ChatBubbleOutline
                        )
                    }
                } else {
                    items(post.comments, key = { it.id }) { comment ->
                        CommentItemView(
                            comment = comment,
                            currentUserId = currentUserId,
                            onReplyClick = { onSetReplyingTo(comment) },
                            onToggleLike = { onToggleLikeComment(comment.id) },
                            onDelete = { onDeleteComment(comment.id) },
                            badgeResolver = badgeResolver,
                            onBadgeClick = onBadgeClick
                        )

                        // 1-Level Nested Replies
                        if (comment.replies.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 28.dp, top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                comment.replies.forEach { reply ->
                                    CommentItemView(
                                        comment = reply,
                                        currentUserId = currentUserId,
                                        isReply = true,
                                        onReplyClick = { onSetReplyingTo(comment) },
                                        onToggleLike = { onToggleLikeComment(reply.id) },
                                        onDelete = { onDeleteComment(reply.id) },
                                        badgeResolver = badgeResolver,
                                        onBadgeClick = onBadgeClick
                                    )
                                }
                            }
                        }
                    }
                }

                // Medical Disclaimer footer
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = VetoIceTeal.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "VETO peer discussions are intended for professional veterinary collaboration and continuing education. Always exercise independent clinical judgment.",
                                style = MaterialTheme.typography.labelSmall,
                                color = VetoTextSecondary
                            )
                        }
                    }
                }
            }

            // Replying banner & Comment Input Bar
            Surface(
                color = VetoCardBackground,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    if (replyingToComment != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Replying to Dr. ${replyingToComment.author.name.split(" ").lastOrNull() ?: ""}",
                                style = VetoTypography.caption.copy(fontWeight = FontWeight.Bold),
                                color = VetoPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSetReplyingTo(null) },
                                modifier = Modifier.sizeIn(minWidth = 36.dp, minHeight = 36.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel Reply", tint = VetoTextSubtle, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = commentInputText,
                            onValueChange = { commentInputText = it },
                            textStyle = VetoTypography.body,
                            placeholder = {
                                Text(
                                    text = if (replyingToComment != null) "Write peer reply..." else "Add clinical comment / differential...",
                                    style = VetoTypography.inputPlaceholder,
                                    color = VetoTextSubtle
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = VetoBackground,
                                unfocusedContainerColor = VetoBackground,
                                focusedBorderColor = VetoPrimary,
                                unfocusedBorderColor = VetoOutline
                            ),
                            maxLines = 3
                        )

                        IconButton(
                            onClick = {
                                if (commentInputText.isNotBlank()) {
                                    onAddComment(commentInputText, replyingToComment?.id, emptyList())
                                    commentInputText = ""
                                }
                            },
                            enabled = commentInputText.isNotBlank(),
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (commentInputText.isNotBlank()) VetoPrimary else VetoIceTeal,
                                contentColor = if (commentInputText.isNotBlank()) Color.White else VetoTextSubtle
                            )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CommentItemView(
    comment: Comment,
    currentUserId: String,
    isReply: Boolean = false,
    onReplyClick: () -> Unit,
    onToggleLike: () -> Unit,
    onDelete: () -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (isReply) VetoIceTeal.copy(alpha = 0.25f) else VetoCardBackground,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VetoCardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VetoAvatar(
                        initials = comment.author.avatarInitials,
                        name = comment.author.name,
                        avatarUrl = comment.author.avatarUrl,
                        size = if (isReply) 28 else 34,
                        backgroundColor = VetoIceTeal,
                        textColor = VetoPrimary,
                        isVerified = comment.author.verificationStatus == VerificationStatus.VERIFIED
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = comment.author.name,
                            style = VetoTypography.label,
                            color = VetoTextHeading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${comment.author.title} • ${comment.timestamp}",
                            style = VetoTypography.metadata,
                            color = VetoTextSubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val commentBadges = badgeResolver(comment.author)
                        if (commentBadges.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            ProfessionalBadgeRow(
                                badges = commentBadges,
                                compact = true,
                                maxVisible = 3,
                                onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(comment.author, b) } }
                            )
                        }
                    }
                }

                if (comment.author.id == currentUserId) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = VetoError, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = comment.content,
                style = VetoTypography.secondaryDescription,
                color = VetoTextSecondary
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleLike() }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (comment.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (comment.isLiked) VetoError else VetoTextSubtle,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (comment.likesCount > 0) "${comment.likesCount}" else "Like",
                        style = VetoTypography.caption,
                        color = if (comment.isLiked) VetoError else VetoTextSubtle
                    )
                }

                if (!isReply) {
                    Text(
                        text = "Reply",
                        style = VetoTypography.caption.copy(fontWeight = FontWeight.Bold),
                        color = VetoPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onReplyClick() }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
