@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.util.CurrencyFormatter
import com.example.models.*
import com.example.ui.theme.*

@Composable
fun PostCard(
    post: Post,
    onLikeClick: () -> Unit,
    onSaveClick: () -> Unit,
    onVotePoll: ((String) -> Unit)? = null,
    onCommentSubmit: (String) -> Unit,
    onReportClick: (() -> Unit)? = null,
    onBlockUser: (() -> Unit)? = null,
    onMuteUser: (() -> Unit)? = null,
    onDeletePost: (() -> Unit)? = null,
    onHashtagClick: ((String) -> Unit)? = null,
    onPostClick: (() -> Unit)? = null,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showComments by remember { mutableStateOf(false) }
    var showReferences by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }

    val postTypeColor = when (post.postType) {
        PostType.CLINICAL_DISCUSSION -> VetoPrimary
        PostType.EDUCATIONAL -> Color(0xFF0284C7)
        PostType.POLL -> Color(0xFF7C3AED)
        PostType.RESEARCH_DISCUSSION -> Color(0xFF059669)
        PostType.QUESTION -> Color(0xFFD97706)
        PostType.ANNOUNCEMENT -> Color(0xFFDC2626)
        else -> VetoSecondary
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onPostClick != null) Modifier.clickable { onPostClick() } else Modifier),
        shape = RoundedCornerShape(24.dp),
        color = VetoCardBackground,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, VetoCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Author header & options
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                                maxVisible = 3,
                                onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(post.author, b) } }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onSaveClick) {
                        Icon(
                            imageVector = if (post.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Save Post",
                            tint = if (post.isSaved) VetoPrimary else VetoTextSubtle
                        )
                    }

                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(imageVector = Icons.Filled.MoreVert, contentDescription = "Options", tint = VetoTextSubtle)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Report Post", color = VetoError) },
                                leadingIcon = { Icon(Icons.Outlined.ReportProblem, contentDescription = null, tint = VetoError) },
                                onClick = {
                                    showMenu = false
                                    onReportClick?.invoke()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Mute Dr. ${post.author.name.split(" ").lastOrNull() ?: ""}") },
                                leadingIcon = { Icon(Icons.Outlined.VolumeOff, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onMuteUser?.invoke()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Block User") },
                                leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onBlockUser?.invoke()
                                }
                            )
                            if (onDeletePost != null) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Delete Post", color = VetoError) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = VetoError) },
                                    onClick = {
                                        showMenu = false
                                        onDeletePost.invoke()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Post Type Badge
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = postTypeColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = post.postType.label,
                        style = VetoTypography.badge,
                        color = postTypeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (post.species != null || !post.patientBreed.isNullOrBlank() || !post.patientAge.isNullOrBlank()) {
                    val patientSummary = listOfNotNull(
                        post.species?.iconName,
                        post.patientBreed?.takeIf { it.isNotBlank() },
                        post.patientAge?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (patientSummary.isNotBlank()) {
                        Surface(
                            color = VetoIceTeal,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = patientSummary,
                                style = VetoTypography.badge,
                                color = VetoPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (post.urgencyLevel.equals("URGENT", ignoreCase = true) ||
                    post.urgencyLevel.equals("CRITICAL", ignoreCase = true)
                ) {
                    Surface(
                        color = VetoErrorContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = post.urgencyLevel.uppercase(),
                            style = VetoTypography.badge,
                            color = VetoOnErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (post.references.isNotEmpty()) {
                    Surface(
                        color = VetoIceTeal,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { showReferences = !showReferences }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.MenuBook, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${post.references.size} Reference${if (post.references.size > 1) "s" else ""}",
                                style = VetoTypography.badge,
                                color = VetoPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Post Title
            if (post.title.isNotBlank()) {
                Text(
                    text = post.title,
                    style = VetoTypography.cardTitle,
                    color = VetoTextHeading
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Post Content
            Text(
                text = post.content,
                style = VetoTypography.body,
                color = VetoTextSecondary
            )

            // Post Images (when present in Firestore post)
            val resolvedImages = remember(post.images, post.imageUrl) {
                post.images.filter { it.isNotBlank() }.ifEmpty {
                    listOfNotNull(post.imageUrl?.takeIf { it.isNotBlank() })
                }
            }
            if (resolvedImages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                if (resolvedImages.size == 1) {
                    AsyncImage(
                        model = resolvedImages.first(),
                        contentDescription = "Clinical attachment image for ${post.title.ifBlank { "post" }}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 240.dp)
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
                        resolvedImages.forEachIndexed { idx, imgUrl ->
                            AsyncImage(
                                model = imgUrl,
                                contentDescription = "Clinical attachment image ${idx + 1}",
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

            // Interactive Poll UI
            if (post.postType == PostType.POLL && post.pollOptions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                val totalVotes = post.pollOptions.sumOf { it.votesCount }.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    post.pollOptions.forEach { opt ->
                        val percent = (opt.votesCount * 100) / totalVotes
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (opt.isVotedByMe) VetoPrimary.copy(alpha = 0.1f) else VetoSurfaceVariant,
                            border = BorderStroke(1.dp, if (opt.isVotedByMe) VetoPrimary else Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onVotePoll?.invoke(opt.id) }
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Progress fill
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(percent / 100f)
                                        .background(if (opt.isVotedByMe) VetoPrimary.copy(alpha = 0.2f) else VetoOutline.copy(alpha = 0.3f))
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
                                            Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(16.dp))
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
                        color = VetoTextSubtle,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            // Evidence references accordion
            AnimatedVisibility(visible = showReferences && post.references.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VetoSurfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Evidence References:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = VetoPrimary)
                    post.references.forEachIndexed { i, ref ->
                        Column {
                            Text(
                                text = "${i + 1}. ${ref.title} (${ref.publicationYear ?: "N/A"})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading
                            )
                            if (ref.authors != null) {
                                Text(text = ref.authors, style = MaterialTheme.typography.labelSmall, color = VetoTextSubtle)
                            }
                            if (ref.doi != null) {
                                Text(text = "DOI: ${ref.doi}", style = MaterialTheme.typography.labelSmall, color = VetoPrimary)
                            }
                        }
                    }
                }
            }

            // Hashtags Flow
            if (post.hashtags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    post.hashtags.take(3).forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(VetoIceTeal)
                                .then(if (onHashtagClick != null) Modifier.clickable { onHashtagClick(tag) } else Modifier)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "#$tag",
                                style = VetoTypography.badge,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))

            // Engagement Actions
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Like
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onLikeClick() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (post.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (post.isLiked) VetoError else VetoTextMuted,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "${post.likesCount}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (post.isLiked) FontWeight.Bold else FontWeight.Medium,
                        color = if (post.isLiked) VetoError else VetoTextSecondary
                    )
                }

                // Comment
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showComments = !showComments }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ModeComment,
                        contentDescription = "Comment",
                        tint = VetoTextMuted,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "${post.commentsCount} Comments",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VetoTextSecondary
                    )
                }

                // Share
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { /* share */ }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Share",
                        tint = VetoTextMuted,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "${post.sharesCount}",
                        style = VetoTypography.label,
                        color = VetoTextSecondary
                    )
                }
            }

            // Expanded comments section
            AnimatedVisibility(visible = showComments) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                ) {
                    HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(10.dp))

                    post.comments.forEach { comment ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VetoAvatar(
                                initials = comment.author.avatarInitials,
                                name = comment.author.name,
                                avatarUrl = comment.author.avatarUrl,
                                size = 32,
                                backgroundColor = VetoIceTeal,
                                textColor = VetoPrimary
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(VetoSurfaceVariant)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = comment.author.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoTextHeading
                                    )
                                    Text(
                                        text = comment.timestamp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VetoTextSubtle
                                    )
                                }
                                val commentBadges = badgeResolver(comment.author)
                                if (commentBadges.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    ProfessionalBadgeRow(
                                        badges = commentBadges,
                                        compact = true,
                                        maxVisible = 2,
                                        onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(comment.author, b) } }
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = comment.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoTextSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Comment Input Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            textStyle = VetoTypography.body,
                            placeholder = { Text("Write clinical response...", style = VetoTypography.inputPlaceholder, color = VetoTextSubtle) },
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
                                if (commentText.isNotBlank()) {
                                    onCommentSubmit(commentText)
                                    commentText = ""
                                }
                            },
                            enabled = commentText.isNotBlank()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send Comment",
                                tint = if (commentText.isNotBlank()) VetoPrimary else VetoTextSubtle
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClinicalCaseCard(
    case: ClinicalCase,
    onCaseClick: () -> Unit,
    onLikeClick: () -> Unit,
    onSaveClick: () -> Unit,
    onCaseChatClick: (() -> Unit)? = null,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val speciesColor = when (case.species) {
        Species.CANINE -> Color(0xFF0284C7)
        Species.FELINE -> Color(0xFF0D9488)
        Species.EQUINE -> Color(0xFFD97706)
        Species.BOVINE -> Color(0xFF16A34A)
        else -> VetoPrimary
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCaseClick() },
        shape = RoundedCornerShape(24.dp),
        color = VetoCardBackground,
        shadowElevation = 1.5.dp,
        border = BorderStroke(1.dp, VetoCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Case ID & Species Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(VetoSecondary)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = case.id,
                            style = VetoTypography.badge,
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(speciesColor.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${case.species.displayName} • ${case.breed}",
                            style = VetoTypography.badge,
                            fontWeight = FontWeight.SemiBold,
                            color = speciesColor
                        )
                    }
                }
                IconButton(
                    onClick = onSaveClick,
                    modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                ) {
                    Icon(
                        imageVector = if (case.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save Case",
                        tint = if (case.isSaved) VetoPrimary else VetoTextSubtle,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Case Title
            Text(
                text = case.title,
                style = VetoTypography.cardTitle,
                color = VetoTextHeading
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Patient Summary Row
            val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VetoIceTeal)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "Age: ${case.age}", style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium), color = VetoTextSecondary)
                Text(text = "${stringResource(R.string.case_sex_display_prefix)}: ${AnimalSex.formatDisplay(case.sex, isArabic)}", style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium), color = VetoTextSecondary)
                case.weight?.let { Text(text = "Weight: $it", style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium), color = VetoTextSecondary) }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Chief Complaint
            Column {
                Text(
                    text = "Chief Complaint:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = VetoPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = case.chiefComplaint,
                    style = MaterialTheme.typography.bodySmall,
                    color = VetoTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Discussion Question Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VetoTertiary.copy(alpha = 0.15f))
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.HelpOutline,
                        contentDescription = "Discussion Question",
                        tint = VetoPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = case.discussionQuestion,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = VetoTextHeading,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Author & Case CTA Footer
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VetoAvatar(
                        initials = case.author.avatarInitials,
                        name = case.author.name,
                        avatarUrl = case.author.avatarUrl,
                        size = 32,
                        backgroundColor = VetoIceTeal,
                        textColor = VetoPrimary
                    )
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = case.author.name,
                            style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium),
                            color = VetoTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val caseAuthorBadges = badgeResolver(case.author)
                        if (caseAuthorBadges.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            ProfessionalBadgeRow(
                                badges = caseAuthorBadges,
                                compact = true,
                                maxVisible = 2,
                                onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(case.author, b) } }
                            )
                        }
                    }
                }

                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onCaseChatClick != null) {
                        OutlinedButton(
                            onClick = onCaseChatClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) {
                            Icon(imageVector = Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(14.dp), tint = VetoPrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Chat", style = VetoTypography.compactButton, color = VetoPrimary, textAlign = TextAlign.Center)
                        }
                    }

                    // Like button
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onLikeClick() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (case.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (case.isLiked) VetoError else VetoTextSubtle,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${case.likesCount}",
                            style = VetoTypography.caption,
                            color = if (case.isLiked) VetoError else VetoTextSubtle
                        )
                    }

                    Button(
                        onClick = onCaseClick,
                        colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Text(
                            text = "Review Case",
                            style = VetoTypography.compactButton,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrainingCard(
    training: Training,
    onBookClick: () -> Unit,
    onSaveClick: () -> Unit,
    onCardClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = { onCardClick?.invoke() ?: onBookClick() },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = VetoCardBackground,
        shadowElevation = 1.5.dp,
        border = BorderStroke(1.dp, VetoCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header: Category & Online/Offline Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(VetoIceTeal)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = training.category.displayName,
                            style = VetoTypography.badge,
                            color = VetoPrimary
                        )
                    }

                    if (training.distanceKm != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(VetoIceTeal)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "%.1f km".format(training.distanceKm),
                                style = VetoTypography.badge,
                                color = VetoPrimary
                            )
                        }
                    }

                    val isOnlineFormat = training.isOnline || training.format == TrainingFormat.ONLINE
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isOnlineFormat) VetoInfoContainer else VetoWarningContainer)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = training.format.displayNameEn,
                            style = VetoTypography.badge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isOnlineFormat) VetoOnInfoContainer else VetoOnWarningContainer
                        )
                    }
                }

                IconButton(
                    onClick = onSaveClick,
                    modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                ) {
                    Icon(
                        imageVector = if (training.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save Training",
                        tint = if (training.isSaved) VetoPrimary else VetoTextSubtle,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Title
            Text(
                text = training.title,
                style = VetoTypography.cardTitle,
                color = VetoTextHeading
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Trainer info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VetoAvatar(
                    initials = training.trainer.avatarInitials,
                    name = training.trainer.name,
                    avatarUrl = training.trainer.avatarUrl,
                    size = 28,
                    backgroundColor = VetoIceTeal,
                    textColor = VetoPrimary
                )
                Text(
                    text = "Instructor: ${training.trainer.name}",
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "★ ${training.rating}",
                    style = VetoTypography.badge,
                    color = VetoBadgeGold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dates & Duration & Seats info
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VetoSurfaceVariant)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(text = "Starts", style = VetoTypography.caption, color = VetoTextMuted)
                    Text(text = training.startDate, style = VetoTypography.label, color = VetoTextHeading)
                }
                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(text = "Duration", style = VetoTypography.caption, color = VetoTextMuted)
                    Text(text = training.duration, style = VetoTypography.label, color = VetoTextHeading)
                }
                Column {
                    Text(text = "Seats Left", style = VetoTypography.caption, color = VetoTextMuted)
                    Text(
                        text = "${training.seatsLeft} of ${training.seatsTotal}",
                        style = VetoTypography.label,
                        color = if (training.seatsLeft <= 3) VetoError else VetoSuccess
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Price & Book CTA
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val isArabicTraining = LocalConfiguration.current.locales[0].language.startsWith("ar")
                Column(modifier = Modifier.align(Alignment.CenterVertically)) {
                    Text(text = "Tuition & CPD", style = VetoTypography.caption, color = VetoTextMuted)
                    Text(
                        text = CurrencyFormatter.formatTrainingFee(training.price, training.currency, isArabicTraining),
                        style = VetoTypography.cardTitle,
                        color = VetoPrimary
                    )
                }

                Button(
                    onClick = onBookClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (training.isBooked) VetoSuccess else VetoPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Icon(
                        imageVector = if (training.isBooked) Icons.Filled.CheckCircle else Icons.Filled.EventAvailable,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (training.isBooked) "Seat Reserved" else "Book Training",
                        style = VetoTypography.compactButton,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun MarketplaceCard(
    listing: MarketplaceListing,
    onSaveClick: () -> Unit,
    onContactSeller: () -> Unit,
    onCardClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = { onCardClick?.invoke() ?: onContactSeller() },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = VetoCardBackground,
        shadowElevation = 1.5.dp,
        border = BorderStroke(1.dp, VetoCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            // Top Image / Device Graphic Banner
            val primaryImageUri = listing.images.firstOrNull {
                it.startsWith("http", ignoreCase = true) ||
                    it.startsWith("content://", ignoreCase = true) ||
                    it.startsWith("file://", ignoreCase = true)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(VetoIceTeal),
                contentAlignment = Alignment.Center
            ) {
                if (primaryImageUri != null) {
                    AsyncImage(
                        model = primaryImageUri,
                        contentDescription = listing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when (listing.category) {
                                MarketplaceCategory.ULTRASOUND -> Icons.Outlined.GraphicEq
                                MarketplaceCategory.X_RAY -> Icons.Outlined.Sensors
                                MarketplaceCategory.SURGICAL_INSTRUMENTS -> Icons.Outlined.ContentCut
                                MarketplaceCategory.DENTAL_EQUIPMENT -> Icons.Outlined.CleaningServices
                                MarketplaceCategory.ANESTHESIA_EQUIPMENT -> Icons.Outlined.Air
                                MarketplaceCategory.LABORATORY_ANALYZERS -> Icons.Outlined.Biotech
                                MarketplaceCategory.MICROSCOPES -> Icons.Outlined.Search
                                MarketplaceCategory.AUTOCLAVES -> Icons.Outlined.LocalLaundryService
                                MarketplaceCategory.PATIENT_MONITORING -> Icons.Outlined.MonitorHeart
                                else -> Icons.Outlined.MedicalServices
                            },
                            contentDescription = null,
                            tint = VetoPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = listing.brandModel ?: listing.category.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )
                    }
                }

                // Save Icon Button at Top Right
                IconButton(
                    onClick = onSaveClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                        .background(VetoCardBackground.copy(alpha = 0.9f), RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = if (listing.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save Listing",
                        tint = if (listing.isSaved) VetoPrimary else VetoTextSubtle,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Status pill if not ACTIVE
                if (listing.status != ListingStatus.ACTIVE) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when (listing.status) {
                                    ListingStatus.SOLD -> VetoError
                                    ListingStatus.PAUSED -> VetoWarning
                                    ListingStatus.DRAFT -> VetoTextMuted
                                    else -> VetoSecondary
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = listing.status.displayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Header: Category & Condition
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(VetoIceTeal)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = listing.category.displayName,
                            style = VetoTypography.badge,
                            color = VetoPrimary
                        )
                    }

                    val (condContainer, condTextColor) = when (listing.condition) {
                        EquipmentCondition.NEW -> VetoSuccessContainer to VetoOnSuccessContainer
                        EquipmentCondition.LIKE_NEW -> VetoInfoContainer to VetoOnInfoContainer
                        EquipmentCondition.EXCELLENT -> VetoIceTeal to VetoPrimary
                        EquipmentCondition.USED -> VetoWarningContainer to VetoOnWarningContainer
                        EquipmentCondition.NEEDS_REPAIR -> VetoErrorContainer to VetoOnErrorContainer
                        else -> VetoSurfaceVariant to VetoTextSecondary
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(condContainer)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = listing.condition.displayName,
                            style = VetoTypography.badge,
                            fontWeight = FontWeight.SemiBold,
                            color = condTextColor
                        )
                    }
                }

                Text(
                    text = listing.datePosted,
                    style = VetoTypography.metadata,
                    color = VetoTextSubtle,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Title
            Text(
                text = listing.title,
                style = VetoTypography.cardTitle,
                color = VetoTextHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Description snippet
            Text(
                text = listing.description,
                style = VetoTypography.secondaryDescription,
                color = VetoTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Location & Seller with Verification Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = "Location",
                        tint = VetoTextSubtle,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = listing.location,
                        style = VetoTypography.metadata,
                        color = VetoTextSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.widthIn(max = 170.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = listing.sellerName,
                        style = VetoTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = VetoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    VerificationBadge(status = listing.sellerVerificationStatus, size = 12)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Price & Contact Seller CTA
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val isArabicMarket = LocalConfiguration.current.locales[0].language.startsWith("ar")
                Column(modifier = Modifier.align(Alignment.CenterVertically)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "Asking Price", style = VetoTypography.caption, color = VetoTextMuted)
                        if (listing.isNegotiable) {
                            Text(
                                text = "• Negotiable",
                                style = VetoTypography.badge,
                                color = VetoPrimary
                            )
                        }
                    }
                    Text(
                        text = CurrencyFormatter.formatPrice(
                            amount = listing.price,
                            currency = listing.currency,
                            isArabic = isArabicMarket,
                            isPriceOnRequest = listing.isPriceOnRequest
                        ),
                        style = VetoTypography.cardTitle,
                        color = if (listing.isPriceOnRequest) VetoOnPrimaryContainer else VetoPrimary
                    )
                }

                Button(
                    onClick = onContactSeller,
                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 42.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Inquire",
                        style = VetoTypography.compactButton,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
