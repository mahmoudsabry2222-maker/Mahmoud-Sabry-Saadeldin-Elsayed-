package com.example.ui.screens.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.CmeCertificate
import com.example.ui.components.VetoSheetHeader
import com.example.ui.components.learning.EducationDisclaimerBanner
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CmeCertificateViewerSheet(
    certificate: CmeCertificate,
    onDismiss: () -> Unit
) {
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
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VetoSheetHeader(
                title = "Accredited CPD/CME Certificate",
                leadingIcon = Icons.Filled.WorkspacePremium,
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .weight(1f)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Certificate Frame
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(2.dp, VetoBadgeGold, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Gold Seal
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(VetoWarningContainer)
                                .border(2.dp, VetoBadgeGold, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = VetoOnWarningContainer,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "VETO CONTINUING VETERINARY MEDICAL EDUCATION",
                            style = VetoTypography.badge,
                            color = VetoOnWarningContainer,
                            letterSpacing = 0.8.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Certificate of Completion",
                            style = VetoTypography.screenTitle,
                            color = VetoTextHeading,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "This is to certify that",
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSubtle,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Dr. ${certificate.recipientName}",
                            style = VetoTypography.cardTitle,
                            fontWeight = FontWeight.Bold,
                            color = VetoPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "has successfully completed the accredited clinical program:",
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSubtle,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = certificate.certificateTitle,
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // CPD Points Pill
                        Surface(
                            color = VetoWarningContainer,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, VetoWarning)
                        ) {
                            Text(
                                text = "${certificate.cpdPoints} Continuing Professional Development (CPD) Credits",
                                style = VetoTypography.badge,
                                color = VetoOnWarningContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        HorizontalDivider(color = VetoOutlineVariant)

                        Spacer(modifier = Modifier.height(12.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 2
                        ) {
                            Column(modifier = Modifier.weight(1f).widthIn(min = 120.dp)) {
                                Text(text = "Date Issued", style = VetoTypography.caption, color = VetoTextSubtle)
                                Text(text = certificate.issueDate, style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                            }
                            Column(modifier = Modifier.weight(1f).widthIn(min = 120.dp)) {
                                Text(text = "Accreditation Authority", style = VetoTypography.caption, color = VetoTextSubtle)
                                Text(text = certificate.accreditationBody, style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Digital Verification Hash: ${certificate.verificationCode}",
                            style = VetoTypography.caption,
                            color = VetoTextSubtle,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                EducationDisclaimerBanner()

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary)
                ) {
                    Text("Done", style = VetoTypography.button)
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
