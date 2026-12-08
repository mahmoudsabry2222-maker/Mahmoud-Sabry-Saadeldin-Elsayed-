@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.components.location

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.location.GeoUtils
import com.example.models.Clinic
import com.example.models.VerificationStatus
import com.example.models.VeterinaryFacilityType
import com.example.ui.theme.*

@Composable
fun ClinicCard(
    clinic: Clinic,
    onClinicClick: (Clinic) -> Unit,
    onDirectionsClick: (Clinic) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClinicClick(clinic) }
            .testTag("clinic_card_${clinic.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, if (clinic.emergencyAvailable) Color(0xFFFECACA) else VetoOutline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row: Facility Type Pill + Emergency Badge + Verification
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val typeColor = when (clinic.facilityType) {
                        VeterinaryFacilityType.HOSPITAL -> Color(0xFF2563EB)
                        VeterinaryFacilityType.EMERGENCY_CENTER -> Color(0xFFDC2626)
                        VeterinaryFacilityType.DIAGNOSTIC_CENTER -> Color(0xFF7C3AED)
                        else -> VetoPrimary
                    }
                    Surface(
                        color = typeColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = clinic.facilityType.displayNameEn,
                            style = VetoTypography.badge,
                            color = typeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    if (clinic.emergencyAvailable) {
                        Surface(
                            color = Color(0xFFDC2626),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Emergency,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "24/7",
                                    style = VetoTypography.badge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Verification Badge
                if (clinic.verificationStatus == VerificationStatus.VERIFIED) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified Practice",
                            tint = VetoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Verified",
                            style = VetoTypography.badge,
                            color = VetoPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clinic Name (Bilingual)
            Text(
                text = clinic.name,
                style = VetoTypography.cardTitle.copy(fontWeight = FontWeight.Bold),
                color = VetoTextHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (clinic.nameAr.isNotBlank() && clinic.nameAr != clinic.name) {
                Text(
                    text = clinic.nameAr,
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Address & Distance Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = VetoTextSubtle,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = clinic.location.address.ifBlank { clinic.location.formattedAddress },
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (clinic.distanceKm != null) {
                    Surface(
                        color = VetoIceTeal,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = GeoUtils.formatDistance(clinic.distanceKm),
                            style = VetoTypography.badge,
                            color = VetoPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Services Chip Row
            if (clinic.services.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    clinic.services.take(4).forEach { service ->
                        Surface(
                            color = VetoSurfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = service,
                                style = VetoTypography.caption,
                                color = VetoTextHeading,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            HorizontalDivider(color = VetoOutline.copy(alpha = 0.4f), thickness = 0.8.dp)

            Spacer(modifier = Modifier.height(10.dp))

            // Footer Actions: Rating + View Details + Directions
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Rating
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Rating",
                        tint = VetoBadgeGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = String.format(java.util.Locale.US, "%.1f", clinic.rating),
                        style = VetoTypography.label.copy(fontWeight = FontWeight.Bold),
                        color = VetoTextHeading
                    )
                    if (clinic.reviewCount > 0) {
                        Text(
                            text = "(${clinic.reviewCount})",
                            style = VetoTypography.caption,
                            color = VetoTextSubtle
                        )
                    }
                }

                // Action Buttons: View + Directions
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onClinicClick(clinic) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("view_clinic_btn_${clinic.id}")
                    ) {
                        Text(
                            text = "View",
                            style = VetoTypography.compactButton,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = { onDirectionsClick(clinic) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("directions_clinic_btn_${clinic.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Directions,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Directions",
                            style = VetoTypography.compactButton,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
