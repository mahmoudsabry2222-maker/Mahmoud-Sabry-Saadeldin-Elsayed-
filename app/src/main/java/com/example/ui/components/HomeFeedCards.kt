@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.models.AnimalSex
import com.example.models.BadgeSanitizer
import com.example.models.ClinicalCase
import com.example.models.Post
import com.example.models.PostType
import com.example.models.ProfessionalBadge
import com.example.models.User
import com.example.models.VerificationStatus
import com.example.ui.theme.LocalVetoColors
import com.example.ui.theme.VetoBackground
import com.example.ui.theme.VetoCardBackground
import com.example.ui.theme.VetoCardBorder
import com.example.ui.theme.VetoError
import com.example.ui.theme.VetoErrorContainer
import com.example.ui.theme.VetoIceTeal
import com.example.ui.theme.VetoInfo
import com.example.ui.theme.VetoOnErrorContainer
import com.example.ui.theme.VetoOnInfoContainer
import com.example.ui.theme.VetoOutline
import com.example.ui.theme.VetoOutlineVariant
import com.example.ui.theme.VetoPrimary
import com.example.ui.theme.VetoSecondary
import com.example.ui.theme.VetoSurfaceVariant
import com.example.ui.theme.VetoTertiary
import com.example.ui.theme.VetoTextHeading
import com.example.ui.theme.VetoTextSecondary
import com.example.ui.theme.VetoTextSubtle
import com.example.ui.theme.VetoTypography

private fun launchSystemShareSheet(
    context: Context,
    subject: String,
    body: String
) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, "$subject\n\n$body\n\n— VETO Veterinary Network")
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(shareIntent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Composable
fun StandardPostCard(
    post: Post,
    onLikeClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onCommentSubmit: (String) -> Unit,
    onShareClick: (() -> Unit)? = null,
    onPostClick: (() -> Unit)? = null,
    onVotePoll: ((String) -> Unit)? = null,
    onHashtagClick: ((String) -> Unit)? = null,
    onReportClick: (() -> Unit)? = null,
    onBlockUser: (() -> Unit)? = null,
    onMuteUser: (() -> Unit)? = null,
    onDeletePost: (() -> Unit)? = null,
    badgeResolver: (User) -> List<ProfessionalBadge> = {
        BadgeSanitizer.filterActivePublicBadges(it.professionalBadges)
    },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    PostFeedCardShell(
        post = post,
        cardBadgeLabel = stringResource(id = R.string.home_card_discussion_badge),
        cardBadgeContainer = VetoIceTeal,
        cardBadgeContent = VetoPrimary,
        highlightBorder = false,
        onLikeClick = onLikeClick,
        onBookmarkClick = onBookmarkClick,
        onCommentSubmit = onCommentSubmit,
        onShareClick = onShareClick,
        onPostClick = onPostClick,
        onVotePoll = onVotePoll,
        onHashtagClick = onHashtagClick,
        onReportClick = onReportClick,
        onBlockUser = onBlockUser,
        onMuteUser = onMuteUser,
        onDeletePost = onDeletePost,
        badgeResolver = badgeResolver,
        onBadgeClick = onBadgeClick,
        modifier = modifier.testTag("home_standard_post_${post.id}")
    )
}

@Composable
fun EducationalPostCard(
    post: Post,
    onLikeClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onCommentSubmit: (String) -> Unit,
    onShareClick: (() -> Unit)? = null,
    onPostClick: (() -> Unit)? = null,
    onHashtagClick: ((String) -> Unit)? = null,
    onReportClick: (() -> Unit)? = null,
    onBlockUser: (() -> Unit)? = null,
    onMuteUser: (() -> Unit)? = null,
    onDeletePost: (() -> Unit)? = null,
    badgeResolver: (User) -> List<ProfessionalBadge> = {
        BadgeSanitizer.filterActivePublicBadges(it.professionalBadges)
    },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalVetoColors.current
    PostFeedCardShell(
        post = post,
        cardBadgeLabel = stringResource(id = R.string.home_card_educational_badge),
        cardBadgeContainer = palette.infoContainer,
        cardBadgeContent = palette.onInfoContainer,
        cardBadgeIcon = Icons.Filled.School,
        highlightBorder = false,
        onLikeClick = onLikeClick,
        onBookmarkClick = onBookmarkClick,
        onCommentSubmit = onCommentSubmit,
        onShareClick = onShareClick,
        onPostClick = onPostClick,
        onVotePoll = null,
        onHashtagClick = onHashtagClick,
        onReportClick = onReportClick,
        onBlockUser = onBlockUser,
        onMuteUser = onMuteUser,
        onDeletePost = onDeletePost,
        badgeResolver = badgeResolver,
        onBadgeClick = onBadgeClick,
        modifier = modifier.testTag("home_educational_post_${post.id}")
    )
}

@Composable
fun ClinicalCasePostCard(
    clinicalCase: ClinicalCase,
    onCaseClick: () -> Unit,
    onLikeClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: (() -> Unit)? = null,
    onCaseChatClick: (() -> Unit)? = null,
    badgeResolver: (User) -> List<ProfessionalBadge> = {
        BadgeSanitizer.filterActivePublicBadges(it.professionalBadges)
    },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onCaseClick)
            .testTag("home_clinical_case_${clinicalCase.id}"),
        shape = RoundedCornerShape(22.dp),
        color = VetoCardBackground,
        shadowElevation = 1.5.dp,
        border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeedAuthorHeader(
                author = clinicalCase.author,
                timestamp = clinicalCase.timestamp,
                isSaved = clinicalCase.isSaved,
                onBookmarkClick = onBookmarkClick,
                badgeResolver = badgeResolver,
                onBadgeClick = onBadgeClick
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VetoSecondary
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalHospital,
                            contentDescription = null,
                            tint = VetoTertiary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${stringResource(id = R.string.home_card_clinical_case_badge)} • ${clinicalCase.id}",
                            style = VetoTypography.badge,
                            color = Color.White
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VetoIceTeal
                ) {
                    Text(
                        text = "${clinicalCase.species.displayName} • ${clinicalCase.breed}",
                        style = VetoTypography.badge,
                        color = VetoPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = clinicalCase.title,
                style = VetoTypography.cardTitle,
                color = VetoTextHeading
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VetoIceTeal)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Age: ${clinicalCase.age}",
                    style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium),
                    color = VetoTextSecondary
                )
                Text(
                    text = stringResource(
                        id = R.string.case_sex_display_prefix,
                        AnimalSex.formatDisplay(clinicalCase.sex, isArabic)
                    ),
                    style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium),
                    color = VetoTextSecondary
                )
                clinicalCase.weight?.takeIf { it.isNotBlank() }?.let { weight ->
                    Text(
                        text = "Weight: $weight",
                        style = VetoTypography.caption.copy(fontWeight = FontWeight.Medium),
                        color = VetoTextSecondary
                    )
                }
            }

            Text(
                text = clinicalCase.chiefComplaint,
                style = VetoTypography.body,
                color = VetoTextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            val attachmentUrls = remember(clinicalCase.diagnosticAttachments) {
                clinicalCase.diagnosticAttachments
                    .mapNotNull { it.attachmentUrl?.takeIf { url -> url.isNotBlank() } }
            }
            if (attachmentUrls.isNotEmpty()) {
                FeedMediaSection(
                    imageUrls = attachmentUrls,
                    contentTitle = clinicalCase.title
                )
            }

            if (clinicalCase.discussionQuestion.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VetoTertiary.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HelpOutline,
                            contentDescription = null,
                            tint = VetoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = clinicalCase.discussionQuestion,
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextHeading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeedEngagementBar(
                    likesCount = clinicalCase.likesCount,
                    commentsCount = clinicalCase.commentsCount,
                    sharesCount = clinicalCase.sharesCount,
                    isLiked = clinicalCase.isLiked,
                    isBookmarked = clinicalCase.isSaved,
                    onLikeClick = onLikeClick,
                    onCommentClick = onCaseClick,
                    onShareClick = {
                        onShareClick?.invoke() ?: launchSystemShareSheet(
                            context = context,
                            subject = clinicalCase.title,
                            body = "${clinicalCase.species.displayName} • ${clinicalCase.chiefComplaint}"
                        )
                    },
                    onBookmarkClick = onBookmarkClick
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onCaseChatClick != null) {
                        OutlinedButton(
                            onClick = onCaseChatClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Chat,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = VetoPrimary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Chat",
                                style = VetoTypography.compactButton,
                                color = VetoPrimary
                            )
                        }
                    }

                    Button(
                        onClick = onCaseClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.home_card_review_case),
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
fun ClinicalCasePostCard(
    post: Post,
    onLikeClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onCommentSubmit: (String) -> Unit,
    onShareClick: (() -> Unit)? = null,
    onPostClick: (() -> Unit)? = null,
    onVotePoll: ((String) -> Unit)? = null,
    onHashtagClick: ((String) -> Unit)? = null,
    onReportClick: (() -> Unit)? = null,
    onBlockUser: (() -> Unit)? = null,
    onMuteUser: (() -> Unit)? = null,
    onDeletePost: (() -> Unit)? = null,
    badgeResolver: (User) -> List<ProfessionalBadge> = {
        BadgeSanitizer.filterActivePublicBadges(it.professionalBadges)
    },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    PostFeedCardShell(
        post = post,
        cardBadgeLabel = stringResource(id = R.string.home_card_clinical_case_badge),
        cardBadgeContainer = VetoSecondary,
        cardBadgeContent = Color.White,
        cardBadgeIcon = Icons.Filled.LocalHospital,
        highlightBorder = true,
        onLikeClick = onLikeClick,
        onBookmarkClick = onBookmarkClick,
        onCommentSubmit = onCommentSubmit,
        onShareClick = onShareClick,
        onPostClick = onPostClick,
        onVotePoll = onVotePoll,
        onHashtagClick = onHashtagClick,
        onReportClick = onReportClick,
        onBlockUser = onBlockUser,
        onMuteUser = onMuteUser,
        onDeletePost = onDeletePost,
        badgeResolver = badgeResolver,
        onBadgeClick = onBadgeClick,
        modifier = modifier.testTag("home_clinical_post_${post.id}")
    )
}

@Composable
private fun PostFeedCardShell(
    post: Post,
    cardBadgeLabel: String,
    cardBadgeContainer: Color,
    cardBadgeContent: Color,
    highlightBorder: Boolean,
    onLikeClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onCommentSubmit: (String) -> Unit,
    onShareClick: (() -> Unit)?,
    onPostClick: (() -> Unit)?,
    onVotePoll: ((String) -> Unit)?,
    onHashtagClick: ((String) -> Unit)?,
    onReportClick: (() -> Unit)?,
    onBlockUser: (() -> Unit)?,
    onMuteUser: (() -> Unit)?,
    onDeletePost: (() -> Unit)?,
    badgeResolver: (User) -> List<ProfessionalBadge>,
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)?,
    cardBadgeIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showComments by remember { mutableStateOf(false) }
    var showReferences by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onPostClick != null) Modifier.clickable(role = Role.Button, onClick = onPostClick) else Modifier),
        shape = RoundedCornerShape(22.dp),
        color = VetoCardBackground,
        shadowElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlightBorder) VetoPrimary.copy(alpha = 0.25f) else VetoCardBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeedAuthorHeader(
                author = post.author,
                timestamp = post.timestamp,
                isSaved = post.isSaved,
                onBookmarkClick = onBookmarkClick,
                onReportClick = onReportClick,
                onMuteUser = onMuteUser,
                onBlockUser = onBlockUser,
                onDeletePost = onDeletePost,
                badgeResolver = badgeResolver,
                onBadgeClick = onBadgeClick
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = cardBadgeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (cardBadgeIcon != null) {
                            Icon(
                                imageVector = cardBadgeIcon,
                                contentDescription = null,
                                tint = cardBadgeContent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = cardBadgeLabel,
                            style = VetoTypography.badge,
                            color = cardBadgeContent
                        )
                    }
                }

                if (post.species != null || !post.patientBreed.isNullOrBlank() || !post.patientAge.isNullOrBlank()) {
                    val patientSummary = listOfNotNull(
                        post.species?.iconName,
                        post.patientBreed?.takeIf { it.isNotBlank() },
                        post.patientAge?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (patientSummary.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VetoIceTeal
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
                        shape = RoundedCornerShape(8.dp),
                        color = VetoErrorContainer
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
                        shape = RoundedCornerShape(8.dp),
                        color = VetoIceTeal,
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clickable { showReferences = !showReferences }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MenuBook,
                                contentDescription = null,
                                tint = VetoPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    id = R.string.home_card_references_count,
                                    post.references.size
                                ),
                                style = VetoTypography.badge,
                                color = VetoPrimary
                            )
                        }
                    }
                }
            }

            if (post.title.isNotBlank()) {
                Text(
                    text = post.title,
                    style = VetoTypography.cardTitle,
                    color = VetoTextHeading
                )
            }

            if (post.content.isNotBlank()) {
                Text(
                    text = post.content,
                    style = VetoTypography.body,
                    color = VetoTextSecondary
                )
            }

            val resolvedImages = remember(post.images, post.imageUrl) {
                post.images.filter { it.isNotBlank() }.ifEmpty {
                    listOfNotNull(post.imageUrl?.takeIf { it.isNotBlank() })
                }
            }
            if (resolvedImages.isNotEmpty()) {
                FeedMediaSection(
                    imageUrls = resolvedImages,
                    contentTitle = post.title.ifBlank { post.author.name }
                )
            }

            if (post.postType == PostType.POLL && post.pollOptions.isNotEmpty()) {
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
                                .heightIn(min = 48.dp)
                                .clickable { onVotePoll?.invoke(opt.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = opt.text,
                                    style = VetoTypography.body,
                                    fontWeight = if (opt.isVotedByMe) FontWeight.Bold else FontWeight.Normal,
                                    color = VetoTextHeading,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$percent%",
                                    style = VetoTypography.label,
                                    color = if (opt.isVotedByMe) VetoPrimary else VetoTextSubtle
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showReferences && post.references.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VetoSurfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    post.references.forEachIndexed { idx, ref ->
                        Text(
                            text = "${idx + 1}. ${ref.title} (${ref.publicationYear ?: "N/A"})",
                            style = VetoTypography.caption,
                            fontWeight = FontWeight.SemiBold,
                            color = VetoTextHeading
                        )
                        ref.authors?.takeIf { it.isNotBlank() }?.let { authors ->
                            Text(text = authors, style = VetoTypography.caption, color = VetoTextSubtle)
                        }
                    }
                }
            }

            if (post.hashtags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    post.hashtags.take(4).forEach { rawTag ->
                        val tag = if (rawTag.startsWith("#")) rawTag else "#$rawTag"
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VetoIceTeal,
                            modifier = if (onHashtagClick != null) {
                                Modifier.clickable { onHashtagClick(rawTag) }
                            } else {
                                Modifier
                            }
                        ) {
                            Text(
                                text = tag,
                                style = VetoTypography.badge,
                                color = VetoPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)

            FeedEngagementBar(
                likesCount = post.likesCount,
                commentsCount = post.commentsCount,
                sharesCount = post.sharesCount,
                isLiked = post.isLiked,
                isBookmarked = post.isSaved,
                onLikeClick = onLikeClick,
                onCommentClick = { showComments = !showComments },
                onShareClick = {
                    onShareClick?.invoke() ?: launchSystemShareSheet(
                        context = context,
                        subject = post.title.ifBlank { post.author.name },
                        body = post.content
                    )
                },
                onBookmarkClick = onBookmarkClick
            )

            AnimatedVisibility(visible = showComments) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)
                    post.comments.takeLast(3).forEach { comment ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VetoAvatar(
                                initials = comment.author.avatarInitials,
                                name = comment.author.name,
                                avatarUrl = comment.author.avatarUrl,
                                size = 30
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VetoSurfaceVariant)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = comment.author.name,
                                    style = VetoTypography.caption,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                Text(
                                    text = comment.content,
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            textStyle = VetoTypography.body,
                            placeholder = {
                                Text(
                                    text = "Write clinical response…",
                                    style = VetoTypography.inputPlaceholder,
                                    color = VetoTextSubtle
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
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
                            enabled = commentText.isNotBlank(),
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(id = R.string.case_discussion_send),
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
private fun FeedAuthorHeader(
    author: User,
    timestamp: String,
    isSaved: Boolean,
    onBookmarkClick: () -> Unit,
    onReportClick: (() -> Unit)? = null,
    onMuteUser: (() -> Unit)? = null,
    onBlockUser: (() -> Unit)? = null,
    onDeletePost: (() -> Unit)? = null,
    badgeResolver: (User) -> List<ProfessionalBadge>,
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)?
) {
    var showMenu by remember { mutableStateOf(false) }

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
                initials = author.avatarInitials,
                name = author.name,
                avatarUrl = author.avatarUrl,
                size = 44,
                backgroundColor = VetoIceTeal,
                textColor = VetoPrimary,
                isVerified = author.verificationStatus == VerificationStatus.VERIFIED
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = author.name,
                    style = VetoTypography.cardTitle,
                    color = VetoTextHeading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        author.title.takeIf { it.isNotBlank() },
                        timestamp.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = VetoTypography.metadata,
                    color = VetoTextSubtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val activeBadges = badgeResolver(author)
                if (activeBadges.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ProfessionalBadgeRow(
                        badges = activeBadges,
                        compact = true,
                        maxVisible = 3,
                        onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(author, b) } }
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBookmarkClick,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = stringResource(id = R.string.home_card_bookmark_cd),
                    tint = if (isSaved) VetoPrimary else VetoTextSubtle
                )
            }

            if (onReportClick != null || onMuteUser != null || onBlockUser != null || onDeletePost != null) {
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Options",
                            tint = VetoTextSubtle
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (onReportClick != null) {
                            DropdownMenuItem(
                                text = { Text("Report Post", color = VetoError) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.ReportProblem, contentDescription = null, tint = VetoError)
                                },
                                onClick = {
                                    showMenu = false
                                    onReportClick()
                                }
                            )
                        }
                        if (onMuteUser != null) {
                            DropdownMenuItem(
                                text = { Text("Mute Author") },
                                leadingIcon = { Icon(Icons.Outlined.VolumeOff, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onMuteUser()
                                }
                            )
                        }
                        if (onBlockUser != null) {
                            DropdownMenuItem(
                                text = { Text("Block Author") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onBlockUser()
                                }
                            )
                        }
                        if (onDeletePost != null) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Delete Post", color = VetoError) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = VetoError) },
                                onClick = {
                                    showMenu = false
                                    onDeletePost()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedMediaSection(
    imageUrls: List<String>,
    contentTitle: String
) {
    val context = LocalContext.current
    if (imageUrls.size == 1) {
        AsyncImage(
            model = remember(imageUrls.first()) {
                ImageRequest.Builder(context)
                    .data(imageUrls.first())
                    .crossfade(true)
                    .build()
            },
            contentDescription = contentTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 230.dp)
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
            imageUrls.forEachIndexed { index, url ->
                AsyncImage(
                    model = remember(url) {
                        ImageRequest.Builder(context)
                            .data(url)
                            .crossfade(true)
                            .build()
                    },
                    contentDescription = "$contentTitle (${index + 1})",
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

@Composable
private fun FeedEngagementBar(
    likesCount: Int,
    commentsCount: Int,
    sharesCount: Int,
    isLiked: Boolean,
    isBookmarked: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onBookmarkClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = onLikeClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(id = R.string.home_card_like_cd),
                tint = if (isLiked) VetoError else VetoTextSecondary,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = "$likesCount",
                style = VetoTypography.label,
                color = if (isLiked) VetoError else VetoTextSecondary
            )
        }

        Row(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = onCommentClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ModeComment,
                contentDescription = stringResource(id = R.string.home_card_comment_cd),
                tint = VetoTextSecondary,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = "$commentsCount",
                style = VetoTypography.label,
                color = VetoTextSecondary
            )
        }

        Row(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = onShareClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = stringResource(id = R.string.home_card_share_cd),
                tint = VetoTextSecondary,
                modifier = Modifier.size(19.dp)
            )
            if (sharesCount > 0) {
                Text(
                    text = "$sharesCount",
                    style = VetoTypography.label,
                    color = VetoTextSecondary
                )
            }
        }

        IconButton(
            onClick = onBookmarkClick,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(
                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = stringResource(id = R.string.home_card_bookmark_cd),
                tint = if (isBookmarked) VetoPrimary else VetoTextSecondary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
