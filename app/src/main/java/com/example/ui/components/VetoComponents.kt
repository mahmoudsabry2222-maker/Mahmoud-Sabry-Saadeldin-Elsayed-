package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.models.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.VetoTab

@Composable
fun VetoTopBar(
    title: String = "Veto",
    userInitials: String = "VT",
    userName: String = "",
    userAvatarUrl: String? = null,
    unreadNotifs: Int = 0,
    unreadChats: Int = 0,
    onNotificationsClick: () -> Unit,
    onChatClick: () -> Unit,
    onAiAssistantClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedInitials = remember(userInitials, userName) {
        val cleaned = userInitials.trim().uppercase()
        if (cleaned.isNotEmpty() && cleaned != "DR" && cleaned != "VT") {
            cleaned.take(2)
        } else {
            val parts = userName
                .trim()
                .removePrefix("Dr.")
                .removePrefix("د.")
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
            when {
                parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
                parts.size == 1 -> parts.first().take(2).uppercase()
                cleaned.isNotEmpty() -> cleaned.take(2)
                else -> "VT"
            }
        }
    }

    // Flush edge-to-edge container prevents black notch/corner cutout gaps against scrolling content
    Surface(
        color = VetoPrimary,
        shadowElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("veto_top_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Logo & Brand
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "V",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            fontSize = 18.sp
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        color = Color.White,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Action Buttons with accessible touch sizing and refined 18dp icons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // AI Assistant button
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { onAiAssistantClick() }
                            .testTag("topbar_ai_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = stringResource(id = R.string.topbar_ai_cd),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Chat icon with badge
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { onChatClick() }
                            .testTag("topbar_chat_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadChats > 0) {
                                    Badge(
                                        containerColor = Color.White,
                                        contentColor = VetoPrimary
                                    ) {
                                        Text(
                                            text = if (unreadChats > 99) "99+" else "$unreadChats",
                                            style = VetoTypography.badge
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = stringResource(id = R.string.topbar_messages_cd),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Notifications icon with badge
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { onNotificationsClick() }
                            .testTag("topbar_notifications_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifs > 0) {
                                    Badge(
                                        containerColor = VetoError,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (unreadNotifs > 99) "99+" else "$unreadNotifs",
                                            style = VetoTypography.badge
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = stringResource(id = R.string.topbar_notifications_cd),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Doctor profile avatar with real photo or user initials
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            .clickable { onProfileClick() }
                            .testTag("topbar_profile_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        VetoAvatar(
                            initials = resolvedInitials,
                            name = userName,
                            avatarUrl = userAvatarUrl,
                            size = 40,
                            backgroundColor = VetoPrimaryDark,
                            textColor = Color.White,
                            isVerified = false
                        )
                    }
                }
            }
        }
    }
}

private data class BottomNavItemSpec(
    val tag: String,
    val labelRes: Int,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val tab: VetoTab? = null,
    val isAiDestination: Boolean = false
)

@Composable
fun VetoBottomBar(
    currentTab: VetoTab,
    onTabSelected: (VetoTab) -> Unit,
    modifier: Modifier = Modifier
) {
    VetoBottomNavigation(
        currentTab = currentTab,
        onTabSelected = onTabSelected,
        onAiAssistantClick = {},
        isAiOpen = false,
        modifier = modifier
    )
}

@Composable
fun VetoBottomNavigation(
    currentTab: VetoTab,
    onTabSelected: (VetoTab) -> Unit,
    onAiAssistantClick: () -> Unit = {},
    isAiOpen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val navItems = remember {
        listOf(
            BottomNavItemSpec("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, tab = VetoTab.HOME),
            BottomNavItemSpec("community", R.string.nav_community, Icons.Filled.Forum, Icons.Outlined.Forum, tab = VetoTab.COMMUNITY),
            BottomNavItemSpec("training", R.string.nav_training, Icons.Filled.School, Icons.Outlined.School, tab = VetoTab.TRAINING),
            BottomNavItemSpec("veto_ai", R.string.nav_veto_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, isAiDestination = true),
            BottomNavItemSpec("marketplace", R.string.nav_marketplace, Icons.Filled.Storefront, Icons.Outlined.Storefront, tab = VetoTab.MARKETPLACE),
            BottomNavItemSpec("profile", R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, tab = VetoTab.PROFILE)
        )
    }

    Surface(
        color = VetoBottomBarSurface,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("veto_bottom_navigation")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = VetoCardBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                        )
                    )
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                navItems.forEach { item ->
                    val label = stringResource(id = item.labelRes)
                    val isSelected = if (item.isAiDestination) isAiOpen else (!isAiOpen && currentTab == item.tab)
                    val tint = if (isSelected) VetoPrimary else VetoTextSubtle
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (item.isAiDestination) onAiAssistantClick()
                                else item.tab?.let(onTabSelected)
                            }
                            .padding(horizontal = 1.dp, vertical = 4.dp)
                            .testTag("bottom_nav_${item.tag}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) VetoIceTeal else Color.Transparent)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = label,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            style = VetoTypography.navLabel,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(VetoPrimary)
            )
            Text(
                text = title,
                style = VetoTypography.sectionHeading,
                color = VetoTextHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionText != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = actionText,
                    style = VetoTypography.compactButton,
                    color = VetoPrimary
                )
            }
        }
    }
}

@Composable
fun VetoAvatar(
    initials: String = "VT",
    name: String? = null,
    avatarUrl: String? = null,
    size: Int = 44,
    backgroundColor: Color = VetoIceTeal,
    textColor: Color = VetoPrimary,
    isVerified: Boolean = false,
    modifier: Modifier = Modifier
) {
    val displayInitials = if (initials.isNotBlank() && initials != "VT") {
        initials.take(2).uppercase()
    } else if (!name.isNullOrBlank()) {
        name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.let { parts ->
            if (parts.size >= 2) "${parts.first().first()}${parts.last().first()}".uppercase()
            else parts.firstOrNull()?.take(2)?.uppercase() ?: "VT"
        }
    } else {
        "VT"
    }

    val resolvedAvatarUrl = avatarUrl?.trim()?.takeIf { it.isNotEmpty() }
    var imageLoadFailed by remember(resolvedAvatarUrl) { mutableStateOf(false) }

    Box(
        modifier = modifier.size(size.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(CircleShape)
                .background(backgroundColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = displayInitials,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textColor,
                fontSize = (size * 0.36).sp
            )
            if (resolvedAvatarUrl != null && !imageLoadFailed) {
                val context = LocalContext.current
                AsyncImage(
                    model = remember(resolvedAvatarUrl) {
                        ImageRequest.Builder(context)
                            .data(resolvedAvatarUrl)
                            .crossfade(true)
                            .build()
                    },
                    contentDescription = name?.takeIf { it.isNotBlank() } ?: "Profile photo",
                    contentScale = ContentScale.Crop,
                    onError = { imageLoadFailed = true },
                    onSuccess = { imageLoadFailed = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }
        if (isVerified) {
            Box(
                modifier = Modifier
                    .size((size * 0.38).dp)
                    .clip(CircleShape)
                    .background(VetoCardBackground)
                    .padding(1.dp)
                    .clip(CircleShape)
                    .background(VetoVerifiedBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Verified Doctor",
                    tint = Color.White,
                    modifier = Modifier.size((size * 0.24).dp)
                )
            }
        }
    }
}

@Composable
fun VerificationBadge(
    modifier: Modifier = Modifier,
    status: VerificationStatus = VerificationStatus.VERIFIED,
    size: Int = 12
) {
    if (status != VerificationStatus.VERIFIED) return

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(VetoVerifiedBlue.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = "Verified Veterinarian",
            tint = VetoVerifiedBlue,
            modifier = Modifier.size(size.dp)
        )
        Text(
            text = "Verified DVM",
            style = VetoTypography.badge,
            color = VetoVerifiedBlue
        )
    }
}
