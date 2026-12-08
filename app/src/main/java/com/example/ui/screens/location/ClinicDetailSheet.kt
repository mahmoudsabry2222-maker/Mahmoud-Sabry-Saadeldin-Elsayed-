@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens.location

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.location.GeoUtils
import com.example.models.Clinic
import com.example.models.VerificationStatus
import com.example.ui.theme.*

/**
 * Full details bottom sheet for a selected veterinary clinic or hospital.
 * Displays hours, services, species supported, address, contact numbers, and Google Maps directions.
 */
@Composable
fun ClinicDetailSheet(
    clinic: Clinic,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VetoBackground,
        dragHandle = { BottomSheetDefaults.DragHandle(color = VetoOutline) },
        modifier = modifier.testTag("clinic_detail_sheet")
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding()
        ) {
            // Header: Facility type, Verification badge & Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = VetoIceTeal,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Text(
                            text = "${clinic.facilityType.displayNameEn} • ${clinic.facilityType.displayNameAr}",
                            color = VetoPrimary,
                            style = VetoTypography.badge,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (clinic.verificationStatus == VerificationStatus.VERIFIED) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Icon(Icons.Filled.Verified, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(16.dp))
                            Text("Verified DVM Practice", style = VetoTypography.badge, color = VetoPrimary)
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = VetoTextSubtle)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clinic Name
            Text(
                text = clinic.name,
                style = VetoTypography.screenTitle,
                color = VetoTextHeading
            )
            if (clinic.nameAr.isNotBlank() && clinic.nameAr != clinic.name) {
                Text(
                    text = clinic.nameAr,
                    style = VetoTypography.cardTitle,
                    color = VetoTextSecondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Emergency Notice Banner if 24/7
            if (clinic.emergencyAvailable) {
                Surface(
                    color = VetoErrorContainer,
                    border = BorderStroke(1.dp, VetoError),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Emergency, contentDescription = null, tint = VetoError, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("24/7 Emergency & Trauma Center", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoOnErrorContainer)
                            Text("On-call triage, ICU, and resuscitation ready.", style = VetoTypography.secondaryDescription, color = VetoOnErrorContainer)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Description
            if (clinic.description.isNotBlank()) {
                Text(
                    text = clinic.description,
                    style = VetoTypography.body,
                    color = VetoTextHeading
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Location & Address Card
            Surface(
                color = VetoSurfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Location & Directions", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoPrimary)
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = clinic.location.address.ifBlank { clinic.location.formattedAddress },
                                style = VetoTypography.body,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading
                            )
                            if (clinic.location.formattedAddress.isNotBlank() && clinic.location.formattedAddress != clinic.location.address) {
                                Text(
                                    text = clinic.location.formattedAddress,
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                            }
                            if (clinic.distanceKm != null) {
                                Text(
                                    text = "Estimated distance: ${GeoUtils.formatDistance(clinic.distanceKm)}",
                                    style = VetoTypography.badge,
                                    color = VetoPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Opening Hours & Contact Phone
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                Surface(
                    color = VetoSurfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).widthIn(min = 130.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Hours", color = VetoTextSecondary, style = VetoTypography.caption, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(clinic.openingHours, color = VetoTextHeading, style = VetoTypography.label, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    color = VetoSurfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).widthIn(min = 130.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Phone", color = VetoTextSecondary, style = VetoTypography.caption, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(clinic.phone.ifBlank { "N/A" }, color = VetoTextHeading, style = VetoTypography.label, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Services List
            if (clinic.services.isNotEmpty()) {
                Text("Clinical Services", style = VetoTypography.sectionHeading, color = VetoTextHeading)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    clinic.services.forEach { service ->
                        Surface(
                            color = VetoIceTeal,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = service,
                                color = VetoPrimary,
                                style = VetoTypography.badge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Supported Species
            if (clinic.supportedSpecies.isNotEmpty()) {
                Text("Supported Patient Species", style = VetoTypography.sectionHeading, color = VetoTextHeading)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    clinic.supportedSpecies.forEach { species ->
                        Surface(
                            color = VetoSurfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = species.displayName,
                                color = VetoTextHeading,
                                style = VetoTypography.badge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Action Buttons: Open Google Maps Navigation
            Button(
                onClick = {
                    GeoUtils.launchClinicNavigation(context, clinic)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("clinic_sheet_directions_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary)
            ) {
                Icon(Icons.Filled.Directions, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Google Maps Directions", style = VetoTypography.button, textAlign = TextAlign.Center)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
        }
    }
}
