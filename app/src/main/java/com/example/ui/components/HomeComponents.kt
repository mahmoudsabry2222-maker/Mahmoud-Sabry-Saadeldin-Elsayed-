@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.HomeFeedFilter
import com.example.core.ui.HomeStoryCategory
import com.example.core.ui.HomeStoryItem
import com.example.ui.theme.LocalVetoColors
import com.example.ui.theme.VetoBadgeGold
import com.example.ui.theme.VetoBackground
import com.example.ui.theme.VetoCardBackground
import com.example.ui.theme.VetoCardBorder
import com.example.ui.theme.VetoError
import com.example.ui.theme.VetoIceTeal
import com.example.ui.theme.VetoInfo
import com.example.ui.theme.VetoOutline
import com.example.ui.theme.VetoPrimary
import com.example.ui.theme.VetoPrimaryDark
import com.example.ui.theme.VetoPrimaryLight
import com.example.ui.theme.VetoSecondary
import com.example.ui.theme.VetoSurfaceVariant
import com.example.ui.theme.VetoTertiary
import com.example.ui.theme.VetoTextHeading
import com.example.ui.theme.VetoTextSecondary
import com.example.ui.theme.VetoTextSubtle
import com.example.ui.theme.VetoTypography

@Composable
fun HomeAppBar(
    userInitials: String,
    userName: String,
    userAvatarUrl: String?,
    unreadNotifs: Int,
    unreadChats: Int = 0,
    collapseFraction: Float = 0f,
    applyStatusBarPadding: Boolean = true,
    onAiAssistantClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit,
    onMessagesClick: () -> Unit = {},
    onEmergencyClick: () -> Unit = {},
    onClinicsDirectoryClick: () -> Unit = {},
    onCalculatorsClick: () -> Unit = {},
    onSharedCasesFeedClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val contentAlpha = (1f - (collapseFraction * 1.15f)).coerceIn(0f, 1f)

    Surface(
        color = VetoSecondary,
        shadowElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_app_bar")
    ) {
        val insetsModifier = if (applyStatusBarPadding) {
            Modifier.windowInsetsPadding(
                WindowInsets.statusBars.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                )
            )
        } else {
            Modifier.windowInsetsPadding(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(insetsModifier)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .alpha(contentAlpha),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // VETO Brand Logo & Subtitle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VetoTertiary.copy(alpha = 0.45f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.veto_mascot_icon_1794778361848),
                        contentDescription = stringResource(id = R.string.home_brand_title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.home_brand_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "MD/DVM",
                                style = VetoTypography.caption,
                                fontWeight = FontWeight.Bold,
                                color = VetoPrimaryLight,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = stringResource(id = R.string.home_brand_subtitle),
                        style = VetoTypography.caption,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // AI shortcut, Notifications with unread indicator, Profile & Menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onAiAssistantClick,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("home_appbar_ai_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(VetoPrimary.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = stringResource(id = R.string.topbar_ai_cd),
                            tint = VetoTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("home_appbar_notifications_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifs > 0) {
                                    Badge(
                                        containerColor = VetoError,
                                        contentColor = Color.White,
                                        modifier = Modifier.testTag("home_appbar_unread_badge")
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
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Profile quick access avatar (48dp minimum touch target)
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(id = R.string.home_appbar_profile_cd),
                            onClick = onProfileClick
                        )
                        .testTag("home_appbar_profile_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, VetoTertiary.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        VetoAvatar(
                            initials = userInitials,
                            name = userName,
                            avatarUrl = userAvatarUrl,
                            size = 36,
                            backgroundColor = VetoPrimaryDark,
                            textColor = Color.White,
                            isVerified = false
                        )
                    }
                }

                // Navigation Menu
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("home_appbar_menu_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(id = R.string.home_appbar_menu_cd),
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                val msgLabel = stringResource(id = R.string.home_menu_messages)
                                Text(
                                    text = if (unreadChats > 0) "$msgLabel ($unreadChats)" else msgLabel,
                                    style = VetoTypography.body
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = VetoPrimary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onMessagesClick()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(id = R.string.home_menu_emergency),
                                    style = VetoTypography.body
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Emergency,
                                    contentDescription = null,
                                    tint = VetoError
                                )
                            },
                            onClick = {
                                showMenu = false
                                onEmergencyClick()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(id = R.string.home_menu_shared_cases),
                                    style = VetoTypography.body
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.MedicalInformation,
                                    contentDescription = null,
                                    tint = VetoPrimary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onSharedCasesFeedClick()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(id = R.string.home_menu_clinics),
                                    style = VetoTypography.body
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Place,
                                    contentDescription = null,
                                    tint = VetoPrimary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onClinicsDirectoryClick()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(id = R.string.home_menu_calculators),
                                    style = VetoTypography.body
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Calculate,
                                    contentDescription = null,
                                    tint = VetoPrimary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onCalculatorsClick()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(id = R.string.home_menu_profile),
                                    style = VetoTypography.body
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = VetoPrimary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onProfileClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VetoCardBackground,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = VetoTypography.inputText,
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.home_search_placeholder),
                            style = VetoTypography.inputPlaceholder,
                            color = VetoTextSubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(id = R.string.home_search_cd),
                            tint = VetoPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("home_search_clear_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = stringResource(id = R.string.home_search_clear_cd),
                                    tint = VetoTextSubtle,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = VetoBackground,
                        unfocusedContainerColor = VetoBackground,
                        focusedTextColor = VetoTextHeading,
                        unfocusedTextColor = VetoTextHeading,
                        cursorColor = VetoPrimary,
                        focusedBorderColor = VetoPrimary,
                        unfocusedBorderColor = VetoOutline
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("home_search_input")
                )
            }
            HorizontalDivider(color = VetoCardBorder, thickness = 1.dp)
        }
    }
}

@Composable
fun StoriesSection(
    stories: List<HomeStoryItem>,
    onStoryClick: (HomeStoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp)
            .testTag("home_stories_section")
    ) {
        Text(
            text = stringResource(id = R.string.home_stories_title),
            style = VetoTypography.sectionHeading,
            color = VetoTextHeading,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_stories_list"),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(stories, key = { it.id }) { item ->
                StoryItem(
                    item = item,
                    onClick = { onStoryClick(item) }
                )
            }
        }
        if (stories.size <= 1) {
            Text(
                text = stringResource(id = R.string.home_stories_empty_hint),
                style = VetoTypography.caption,
                color = VetoTextSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun StoryItem(
    item: HomeStoryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ringColor = when (item.category) {
        HomeStoryCategory.ADD_STORY -> VetoOutline
        HomeStoryCategory.DOCTOR -> if (item.hasDistinctionBadge) VetoBadgeGold else VetoPrimary
        HomeStoryCategory.CLINICAL -> VetoError
        HomeStoryCategory.EDUCATIONAL -> VetoInfo
        HomeStoryCategory.EVENT -> if (item.hasDistinctionBadge) VetoBadgeGold else VetoTertiary
    }

    val categoryLabel = when (item.category) {
        HomeStoryCategory.ADD_STORY -> stringResource(id = R.string.home_story_add_label)
        HomeStoryCategory.DOCTOR -> stringResource(id = R.string.home_story_cat_doctor)
        HomeStoryCategory.CLINICAL -> stringResource(id = R.string.home_story_cat_clinical)
        HomeStoryCategory.EDUCATIONAL -> stringResource(id = R.string.home_story_cat_educational)
        HomeStoryCategory.EVENT -> stringResource(id = R.string.home_story_cat_event)
    }

    val badgeIcon = when (item.category) {
        HomeStoryCategory.ADD_STORY -> Icons.Filled.Add
        HomeStoryCategory.DOCTOR -> Icons.Filled.Person
        HomeStoryCategory.CLINICAL -> Icons.Filled.LocalHospital
        HomeStoryCategory.EDUCATIONAL -> Icons.Filled.MenuBook
        HomeStoryCategory.EVENT -> Icons.Filled.Event
    }

    Column(
        modifier = modifier
            .width(82.dp)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("home_story_${item.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .border(
                        width = if (item.category == HomeStoryCategory.ADD_STORY) 1.5.dp else 2.5.dp,
                        color = ringColor,
                        shape = CircleShape
                    )
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                VetoAvatar(
                    initials = item.initials,
                    name = item.title,
                    avatarUrl = item.avatarUrl,
                    size = 54,
                    backgroundColor = if (item.category == HomeStoryCategory.EVENT) {
                        LocalVetoColors.current.premiumGoldContainer
                    } else {
                        VetoIceTeal
                    },
                    textColor = if (item.category == HomeStoryCategory.EVENT) {
                        LocalVetoColors.current.onPremiumGoldContainer
                    } else {
                        VetoPrimary
                    },
                    isVerified = false
                )
            }

            Surface(
                shape = CircleShape,
                color = if (item.category == HomeStoryCategory.ADD_STORY) VetoPrimary else ringColor,
                border = BorderStroke(1.5.dp, VetoCardBackground),
                modifier = Modifier.size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = if (item.category == HomeStoryCategory.ADD_STORY) {
                            stringResource(id = R.string.home_story_add_cd)
                        } else {
                            categoryLabel
                        },
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.title,
            style = VetoTypography.caption,
            fontWeight = FontWeight.SemiBold,
            color = VetoTextHeading,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(2.dp))

        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (item.category == HomeStoryCategory.ADD_STORY) {
                VetoIceTeal
            } else {
                ringColor.copy(alpha = 0.12f)
            }
        ) {
            Text(
                text = categoryLabel,
                style = VetoTypography.caption,
                color = if (item.category == HomeStoryCategory.ADD_STORY) VetoPrimary else ringColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

private data class HomeQuickActionSpec(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val accentColor: Color,
    val onClick: () -> Unit
)

@Composable
fun QuickActionsSection(
    onCreateCaseClick: () -> Unit,
    onCreatePostClick: () -> Unit,
    onExploreTrainingClick: () -> Unit,
    onOpenAiClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = listOf(
        HomeQuickActionSpec(
            id = "create_case",
            title = stringResource(id = R.string.home_action_create_case),
            icon = Icons.Filled.MedicalServices,
            accentColor = VetoPrimary,
            onClick = onCreateCaseClick
        ),
        HomeQuickActionSpec(
            id = "create_post",
            title = stringResource(id = R.string.home_action_create_post),
            icon = Icons.Filled.Create,
            accentColor = VetoSecondary,
            onClick = onCreatePostClick
        ),
        HomeQuickActionSpec(
            id = "explore_training",
            title = stringResource(id = R.string.home_action_explore_training),
            icon = Icons.Filled.School,
            accentColor = VetoInfo,
            onClick = onExploreTrainingClick
        ),
        HomeQuickActionSpec(
            id = "open_ai",
            title = stringResource(id = R.string.home_action_open_ai),
            icon = Icons.Filled.AutoAwesome,
            accentColor = VetoPrimaryDark,
            onClick = onOpenAiClick
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("home_quick_actions_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(id = R.string.home_quick_actions_title),
            style = VetoTypography.sectionHeading,
            color = VetoTextHeading
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useFourColumns = maxWidth >= 560.dp
            if (useFourColumns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    actions.forEach { spec ->
                        QuickActionTile(
                            spec = spec,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(spec = actions[0], modifier = Modifier.weight(1f))
                        QuickActionTile(spec = actions[1], modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(spec = actions[2], modifier = Modifier.weight(1f))
                        QuickActionTile(spec = actions[3], modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    spec: HomeQuickActionSpec,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = spec.onClick,
        shape = RoundedCornerShape(16.dp),
        color = VetoCardBackground,
        border = BorderStroke(1.dp, VetoCardBorder),
        shadowElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 64.dp)
            .testTag("home_quick_action_${spec.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(VetoIceTeal),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = spec.title,
                    tint = spec.accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = spec.title,
                style = VetoTypography.label,
                fontWeight = FontWeight.SemiBold,
                color = VetoTextHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun FeedFilters(
    selectedFilter: HomeFeedFilter,
    onFilterSelected: (HomeFeedFilter) -> Unit,
    supportedFilters: List<HomeFeedFilter> = HomeFeedFilter.entries,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_feed_filters"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(supportedFilters, key = { it.name }) { filter ->
            val selected = filter == selectedFilter
            val label = when (filter) {
                HomeFeedFilter.FOR_YOU -> stringResource(id = R.string.home_filter_for_you)
                HomeFeedFilter.LATEST -> stringResource(id = R.string.home_filter_latest)
                HomeFeedFilter.CLINICAL_CASES -> stringResource(id = R.string.home_filter_clinical_cases)
                HomeFeedFilter.FOLLOWING -> stringResource(id = R.string.home_filter_following)
            }

            FilterChip(
                selected = selected,
                onClick = { onFilterSelected(filter) },
                label = {
                    Text(
                        text = label,
                        style = VetoTypography.label,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = VetoCardBackground,
                    labelColor = VetoTextSecondary,
                    selectedContainerColor = VetoPrimary,
                    selectedLabelColor = Color.White
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = VetoOutline,
                    selectedBorderColor = VetoPrimary
                ),
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("home_filter_${filter.name.lowercase()}")
            )
        }
    }
}
