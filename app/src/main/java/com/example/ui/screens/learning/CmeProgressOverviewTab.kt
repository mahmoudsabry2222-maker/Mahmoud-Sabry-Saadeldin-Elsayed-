package com.example.ui.screens.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.CmeCertificate
import com.example.models.CmeProgress
import com.example.ui.components.SectionHeader
import com.example.ui.components.VetoEmptyState
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.learning.CmeBadge
import com.example.ui.components.learning.EducationDisclaimerBanner
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CmeProgressOverviewTab(
    cmeProgress: CmeProgress,
    onCertificateClick: (CmeCertificate) -> Unit,
    modifier: Modifier = Modifier
) {
    val progressPercentage = (cmeProgress.earnedCpdPoints.toFloat() / cmeProgress.annualGoalCpdPoints.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Annual Target Card
        item {
            VetoPremiumCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "2026 Continuing Education Progress",
                                style = VetoTypography.cardTitle,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            Text(
                                text = "Annual Veterinary Licensing Requirement",
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSubtle
                            )
                        }

                        CmeBadge(cpdPoints = cmeProgress.earnedCpdPoints)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${cmeProgress.earnedCpdPoints} / ${cmeProgress.annualGoalCpdPoints} CPD Credits",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary
                        )
                        Text(
                            text = "${(progressPercentage * 100).toInt()}% completed",
                            style = VetoTypography.compactButton,
                            color = VetoSuccess,
                            modifier = Modifier.align(Alignment.Bottom)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = { progressPercentage },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = VetoPrimary,
                        trackColor = VetoIceTeal
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        maxItemsInEachRow = 3
                    ) {
                        Column(modifier = Modifier.weight(1f).widthIn(min = 90.dp)) {
                            Text("Completed Workshops", style = VetoTypography.caption, color = VetoTextSubtle)
                            Text("${cmeProgress.completedTrainingsCount}", style = VetoTypography.statValue, color = VetoTextHeading)
                        }
                        Column(modifier = Modifier.weight(1f).widthIn(min = 90.dp)) {
                            Text("Interactive Cases", style = VetoTypography.caption, color = VetoTextSubtle)
                            Text("${cmeProgress.completedLearningCasesCount}", style = VetoTypography.statValue, color = VetoTextHeading)
                        }
                        Column(modifier = Modifier.weight(1f).widthIn(min = 90.dp)) {
                            Text("Mentorship Hours", style = VetoTypography.caption, color = VetoTextSubtle)
                            Text("${cmeProgress.completedMentorshipSessionsCount * 2} hrs", style = VetoTypography.statValue, color = VetoTextHeading)
                        }
                    }
                }
            }
        }

        // Disclaimer
        item {
            EducationDisclaimerBanner()
        }

        // Earned Certificates List
        item {
            SectionHeader(
                title = "Verified Certificates of Completion (${cmeProgress.earnedCertificates.size})"
            )
        }

        if (cmeProgress.earnedCertificates.isEmpty()) {
            item {
                VetoEmptyState(
                    title = "No certificates earned yet",
                    message = "Complete workshops or clinical cases to earn accredited CPD credits.",
                    icon = Icons.Outlined.WorkspacePremium
                )
            }
        } else {
            items(cmeProgress.earnedCertificates) { cert ->
                VetoPremiumCard(
                    onClick = { onCertificateClick(cert) },
                    shape = RoundedCornerShape(16.dp),
                    borderColor = VetoWarning
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(VetoWarningContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = VetoOnWarningContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cert.certificateTitle,
                                style = VetoTypography.body,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Issued on ${cert.issueDate} • ${cert.accreditationBody}",
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSubtle
                            )
                        }

                        Surface(
                            color = VetoWarningContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "+${cert.cpdPoints} CPD",
                                style = VetoTypography.badge,
                                color = VetoOnWarningContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
