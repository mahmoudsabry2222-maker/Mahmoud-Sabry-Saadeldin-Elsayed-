package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.AdminDashboardStats
import com.example.ui.theme.*

private data class OverviewMetric(
    val title: String,
    val count: Int,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
    val targetSection: AdminSection? = null
)

@Composable
fun AdminOverviewTab(
    stats: AdminDashboardStats,
    isWideScreen: Boolean,
    onNavigateSection: (AdminSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = listOf(
        OverviewMetric("Total Users", stats.totalUsers, Icons.Outlined.Group, VetoPrimary, "metric_total_users", AdminSection.USERS),
        OverviewMetric("Verified Vets", stats.verifiedVets, Icons.Outlined.VerifiedUser, VetoSuccess, "metric_verified_vets", AdminSection.USERS),
        OverviewMetric("Verified Students", stats.verifiedStudents, Icons.Outlined.School, VetoPrimaryLight, "metric_verified_students", AdminSection.USERS),
        OverviewMetric("Pending Verifications", stats.pendingVerifications, Icons.Outlined.PendingActions, VetoWarning, "metric_pending_verifs", AdminSection.VERIFICATIONS),
        OverviewMetric("Rejected / Resubmit", stats.rejectedVerifications, Icons.Outlined.ReportProblem, VetoError, "metric_rejected_verifs", AdminSection.VERIFICATIONS),
        OverviewMetric("Reported Content", stats.reportedContentCount, Icons.Outlined.Flag, VetoError, "metric_reported_content", AdminSection.MODERATION),
        OverviewMetric("Active Clinics", stats.activeClinics, Icons.Outlined.LocalHospital, VetoPrimaryDark, "metric_active_clinics", null),
        OverviewMetric("Training Providers", stats.trainingProviders, Icons.Outlined.WorkspacePremium, VetoTealAccent, "metric_training_providers", AdminSection.USERS),
        OverviewMetric("Suspended Accounts", stats.suspendedUsers, Icons.Outlined.Block, VetoTextMuted, "metric_suspended_users", AdminSection.USERS)
    )

    val columns = if (isWideScreen) 3 else 2

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_overview_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Platform Governance Metrics",
                style = VetoTypography.sectionHeading,
                color = VetoTextHeading
            )
            Text(
                text = "Live counts across users, credentials, clinics, and moderation queues.",
                style = VetoTypography.secondaryDescription,
                color = VetoTextSecondary
            )
        }

        val chunked = metrics.chunked(columns)
        items(chunked.size) { rowIdx ->
            val rowItems = chunked[rowIdx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { metric ->
                    OverviewMetricCard(
                        metric = metric,
                        onClick = { metric.targetSection?.let(onNavigateSection) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun OverviewMetricCard(
    metric: OverviewMetric,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = metric.targetSection != null,
        shape = RoundedCornerShape(16.dp),
        color = VetoCardBackground,
        border = BorderStroke(1.dp, VetoCardBorder),
        modifier = modifier
            .heightIn(min = 104.dp)
            .testTag(metric.tag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = metric.icon,
                    contentDescription = metric.title,
                    tint = metric.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = metric.count.toString(),
                    style = VetoTypography.statValue,
                    color = VetoTextHeading
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = metric.title,
                style = VetoTypography.statLabel,
                fontWeight = FontWeight.SemiBold,
                color = VetoTextSecondary
            )
        }
    }
}
