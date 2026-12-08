package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.security.RolePermissionMatrix
import com.example.models.ModerationReportItem
import com.example.models.ModerationReportStatus
import com.example.models.User
import com.example.ui.components.VetoEmptyState
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminModerationTab(
    actor: User,
    reports: List<ModerationReportItem>,
    onModerateContent: (ModerationReportItem, Boolean, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var openOnly by remember { mutableStateOf(true) }
    val canModerate = RolePermissionMatrix.canModerateContent(actor)

    val filtered = remember(reports, openOnly) {
        if (openOnly) reports.filter { it.status == ModerationReportStatus.OPEN } else reports
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_moderation_tab")
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = openOnly,
                onClick = { openOnly = true },
                label = { Text("Open (${reports.count { it.status == ModerationReportStatus.OPEN }})", style = VetoTypography.caption) }
            )
            FilterChip(
                selected = !openOnly,
                onClick = { openOnly = false },
                label = { Text("All (${reports.size})", style = VetoTypography.caption) }
            )
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                VetoEmptyState(
                    title = if (openOnly) "No open moderation reports" else "No moderation reports logged",
                    message = "Reported community posts, comments, and listings awaiting audit will appear here.",
                    icon = Icons.Outlined.Shield
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { report ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("moderation_report_card_${report.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusChip(label = report.contentType.name, color = VetoPrimary)
                                StatusChip(
                                    label = report.status.name,
                                    color = when (report.status) {
                                        ModerationReportStatus.OPEN -> VetoError
                                        ModerationReportStatus.REMOVED -> VetoWarning
                                        ModerationReportStatus.DISMISSED -> VetoSuccess
                                    }
                                )
                            }

                            Text(
                                text = report.titleOrPreview,
                                style = VetoTypography.cardTitle,
                                color = VetoTextHeading
                            )
                            Text(
                                text = "Reason: ${report.reason}",
                                style = VetoTypography.secondaryDescription,
                                color = VetoError,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (report.details.isNotBlank()) {
                                Text(
                                    text = report.details,
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                            }

                            if (canModerate && report.status == ModerationReportStatus.OPEN) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    maxItemsInEachRow = 2
                                ) {
                                    Button(
                                        onClick = { onModerateContent(report, true, "Removed by VETO moderation") },
                                        colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .widthIn(min = 130.dp)
                                            .heightIn(min = 48.dp)
                                            .testTag("remove_content_btn_${report.id}")
                                    ) {
                                        Text(stringResource(id = R.string.admin_remove_content), style = VetoTypography.compactButton, color = Color.White)
                                    }
                                    OutlinedButton(
                                        onClick = { onModerateContent(report, false, "Dismissed after review") },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .widthIn(min = 130.dp)
                                            .heightIn(min = 48.dp)
                                            .testTag("dismiss_report_btn_${report.id}")
                                    ) {
                                        Text(stringResource(id = R.string.admin_dismiss_report), style = VetoTypography.compactButton)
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
