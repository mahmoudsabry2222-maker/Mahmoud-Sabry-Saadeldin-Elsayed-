package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.security.RolePermissionMatrix
import com.example.models.AccountStatus
import com.example.models.AppRole
import com.example.models.User
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoSearchField
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUsersTab(
    actor: User,
    users: List<User>,
    onSuspendUser: (User, String) -> Unit,
    onReactivateUser: (User) -> Unit,
    onAssignRole: (User, AppRole) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedRoleFilter by remember { mutableStateOf<AppRole?>(null) }
    var suspendTarget by remember { mutableStateOf<User?>(null) }
    var suspendReason by remember { mutableStateOf("") }
    var roleTarget by remember { mutableStateOf<User?>(null) }

    val filteredUsers = remember(users, searchQuery, selectedRoleFilter) {
        users.filter { u ->
            val matchesQuery = searchQuery.isBlank() ||
                u.name.contains(searchQuery, ignoreCase = true) ||
                u.email.contains(searchQuery, ignoreCase = true) ||
                u.city.contains(searchQuery, ignoreCase = true)
            val matchesRole = selectedRoleFilter == null || u.appRole == selectedRoleFilter
            matchesQuery && matchesRole
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_users_tab")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VetoSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Search users by name, email, or city",
                inputTestTag = "admin_users_search"
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedRoleFilter == null,
                        onClick = { selectedRoleFilter = null },
                        label = { Text("All (${users.size})", style = VetoTypography.caption) }
                    )
                }
                items(AppRole.entries) { role ->
                    FilterChip(
                        selected = selectedRoleFilter == role,
                        onClick = { selectedRoleFilter = if (selectedRoleFilter == role) null else role },
                        label = { Text(role.displayName, style = VetoTypography.caption) }
                    )
                }
            }
        }

        if (filteredUsers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                VetoEmptyState(
                    title = "No matching user accounts",
                    message = "Try adjusting your search query or role filter.",
                    icon = Icons.Outlined.PeopleOutline
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredUsers, key = { it.id }) { target ->
                    val isProtectedOwner = RolePermissionMatrix.isTargetProtectedOwner(target)
                    val canSuspend = RolePermissionMatrix.canSuspendOrReactivateTarget(actor, target)
                    val canChangeAnyRole = AppRole.entries.any { candidate ->
                        RolePermissionMatrix.canAssignRole(actor, target, candidate)
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_user_card_${target.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.name.ifBlank { target.email.ifBlank { target.id } },
                                        style = VetoTypography.cardTitle,
                                        color = VetoTextHeading
                                    )
                                    Text(
                                        text = target.email,
                                        style = VetoTypography.secondaryDescription,
                                        color = VetoTextSecondary
                                    )
                                }
                                StatusChip(
                                    label = target.accountStatus.displayName,
                                    color = if (target.accountStatus == AccountStatus.ACTIVE) VetoSuccess else VetoError
                                )
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusChip(
                                    label = "Role: ${target.appRole.displayName}",
                                    color = if (isProtectedOwner) VetoPrimaryDark else VetoPrimary
                                )
                                StatusChip(
                                    label = "Doc: ${target.documentVerificationStatus.displayName}",
                                    color = VetoTealAccent
                                )
                            }

                            if (!target.suspensionReason.isNullOrBlank()) {
                                Text(
                                    text = "Suspension reason: ${target.suspensionReason}",
                                    style = VetoTypography.caption,
                                    color = VetoError
                                )
                            }

                            if (isProtectedOwner) {
                                Text(
                                    text = stringResource(id = R.string.admin_owner_protected),
                                    style = VetoTypography.badge,
                                    color = VetoPrimaryDark,
                                    modifier = Modifier.testTag("owner_protected_badge_${target.id}")
                                )
                            } else if (canSuspend || canChangeAnyRole) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    maxItemsInEachRow = 2
                                ) {
                                    if (canChangeAnyRole) {
                                        OutlinedButton(
                                            onClick = { roleTarget = target },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .widthIn(min = 128.dp)
                                                .heightIn(min = 48.dp)
                                                .testTag("assign_role_btn_${target.id}")
                                        ) {
                                            Text(stringResource(id = R.string.admin_assign_role), style = VetoTypography.compactButton)
                                        }
                                    }
                                    if (canSuspend) {
                                        if (target.accountStatus == AccountStatus.ACTIVE) {
                                            OutlinedButton(
                                                onClick = {
                                                    suspendTarget = target
                                                    suspendReason = ""
                                                },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoError),
                                                border = BorderStroke(1.dp, VetoError.copy(alpha = 0.5f)),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .widthIn(min = 128.dp)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("suspend_btn_${target.id}")
                                            ) {
                                                Text(stringResource(id = R.string.admin_suspend), style = VetoTypography.compactButton)
                                            }
                                        } else {
                                            Button(
                                                onClick = { onReactivateUser(target) },
                                                colors = ButtonDefaults.buttonColors(containerColor = VetoSuccess),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .widthIn(min = 128.dp)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("reactivate_btn_${target.id}")
                                            ) {
                                                Text(stringResource(id = R.string.admin_reactivate), style = VetoTypography.compactButton, color = Color.White)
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

    // Suspend Reason Dialog
    suspendTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { suspendTarget = null },
            containerColor = VetoCardBackground,
            title = { Text("Suspend ${target.name}?", style = VetoTypography.sectionHeading) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Suspended accounts lose all community & login permissions immediately.", style = VetoTypography.secondaryDescription)
                    OutlinedTextField(
                        value = suspendReason,
                        onValueChange = { suspendReason = it },
                        label = { Text("Mandatory Suspension Reason", style = VetoTypography.inputLabel) },
                        textStyle = VetoTypography.inputText,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSuspendUser(target, suspendReason.trim())
                        suspendTarget = null
                    },
                    enabled = suspendReason.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Confirm Suspension", style = VetoTypography.compactButton, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { suspendTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", style = VetoTypography.compactButton)
                }
            }
        )
    }

    // Assign Role Dialog (filtered strictly by RolePermissionMatrix)
    roleTarget?.let { target ->
        val assignableRoles = AppRole.entries.filter { RolePermissionMatrix.canAssignRole(actor, target, it) }
        AlertDialog(
            onDismissRequest = { roleTarget = null },
            containerColor = VetoCardBackground,
            title = { Text("Assign Role for ${target.name}", style = VetoTypography.sectionHeading) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    assignableRoles.forEach { role ->
                        OutlinedButton(
                            onClick = {
                                onAssignRole(target, role)
                                roleTarget = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("${role.displayName} (${role.name})", style = VetoTypography.compactButton)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { roleTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", style = VetoTypography.compactButton)
                }
            }
        )
    }
}

@Composable
internal fun StatusChip(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = label,
            style = VetoTypography.badge,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
