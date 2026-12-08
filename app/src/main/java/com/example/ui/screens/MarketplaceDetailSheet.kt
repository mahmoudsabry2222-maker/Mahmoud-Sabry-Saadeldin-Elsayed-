@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.util.CurrencyFormatter
import com.example.models.*
import com.example.ui.components.VerificationBadge
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@Composable
fun MarketplaceDetailSheet(
    listing: MarketplaceListing,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSaveClick: () -> Unit,
    onContactSeller: () -> Unit,
    onReportListing: () -> Unit,
    onBlockSeller: () -> Unit,
    onEditListing: (() -> Unit)? = null,
    onDeleteListing: (() -> Unit)? = null,
    onToggleStatus: ((ListingStatus) -> Unit)? = null
) {
    var selectedImageIndex by remember { mutableStateOf(0) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val isOwnListing = listing.sellerId == currentUserId
    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")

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
                title = "Equipment Overview",
                subtitle = listing.category.displayName,
                leadingIcon = Icons.Filled.MedicalServices,
                onDismiss = onDismiss,
                trailingActions = {
                    IconButton(
                        onClick = onSaveClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (listing.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Save",
                            tint = if (listing.isSaved) VetoPrimary else VetoTextSubtle
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "More Options",
                                tint = VetoTextSubtle
                            )
                        }

                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            if (isOwnListing) {
                                DropdownMenuItem(
                                    text = { Text("Edit Listing") },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onEditListing?.invoke()
                                    }
                                )
                                if (listing.status == ListingStatus.ACTIVE) {
                                    DropdownMenuItem(
                                        text = { Text("Pause Listing") },
                                        leadingIcon = { Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleStatus?.invoke(ListingStatus.PAUSED)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Mark as Sold") },
                                        leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleStatus?.invoke(ListingStatus.SOLD)
                                        }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Activate Listing") },
                                        leadingIcon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleStatus?.invoke(ListingStatus.ACTIVE)
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Delete Listing", color = VetoError) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = VetoError, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onDeleteListing?.invoke()
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Report Listing", color = VetoError) },
                                    leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null, tint = VetoError, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onReportListing()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Block Seller", color = VetoError) },
                                    leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null, tint = VetoError, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onBlockSeller()
                                    }
                                )
                            }
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Multi-Image Gallery Carousel
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val currentImageUrl = listing.images.getOrNull(selectedImageIndex)
                        val hasRemoteImage = !currentImageUrl.isNullOrBlank() && (
                            currentImageUrl.startsWith("http", ignoreCase = true) ||
                                currentImageUrl.startsWith("content://", ignoreCase = true) ||
                                currentImageUrl.startsWith("file://", ignoreCase = true)
                            )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(VetoIceTeal),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasRemoteImage) {
                                AsyncImage(
                                    model = currentImageUrl,
                                    contentDescription = listing.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = when (listing.category) {
                                            MarketplaceCategory.ULTRASOUND -> Icons.Outlined.GraphicEq
                                            MarketplaceCategory.X_RAY -> Icons.Outlined.Sensors
                                            MarketplaceCategory.SURGICAL_INSTRUMENTS -> Icons.Outlined.ContentCut
                                            MarketplaceCategory.DENTAL_EQUIPMENT -> Icons.Outlined.CleaningServices
                                            MarketplaceCategory.ANESTHESIA_EQUIPMENT -> Icons.Outlined.Air
                                            MarketplaceCategory.LABORATORY_ANALYZERS -> Icons.Outlined.Biotech
                                            MarketplaceCategory.MICROSCOPES -> Icons.Outlined.Search
                                            MarketplaceCategory.AUTOCLAVES -> Icons.Outlined.LocalLaundryService
                                            MarketplaceCategory.PATIENT_MONITORING -> Icons.Outlined.MonitorHeart
                                            else -> Icons.Outlined.MedicalServices
                                        },
                                        contentDescription = null,
                                        tint = VetoPrimary,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = listing.brandModel ?: listing.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoPrimary
                                    )
                                    Text(
                                        text = "Photo #${selectedImageIndex + 1} of 3 • Hardware Overview",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VetoTextSubtle
                                    )
                                }
                            }

                            // Status badge on top of image
                            if (listing.status != ListingStatus.ACTIVE) {
                                Surface(
                                    color = when (listing.status) {
                                        ListingStatus.SOLD -> VetoError
                                        ListingStatus.PAUSED -> VetoWarning
                                        else -> VetoTextMuted
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = listing.status.displayName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Thumbnail selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(3) { index ->
                                val isSelected = selectedImageIndex == index
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(if (isSelected) 10.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) VetoPrimary else VetoOutlineVariant)
                                        .clickable { selectedImageIndex = index }
                                )
                            }
                        }
                    }
                }

                // Category & Condition Header
                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VetoIceTeal,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = listing.category.displayName,
                                style = VetoTypography.badge,
                                color = VetoPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        val (condBg, condFg) = when (listing.condition) {
                            EquipmentCondition.NEW -> VetoSuccessContainer to VetoOnSuccessContainer
                            EquipmentCondition.LIKE_NEW -> VetoInfoContainer to VetoOnInfoContainer
                            EquipmentCondition.EXCELLENT -> VetoIceTeal to VetoPrimary
                            EquipmentCondition.USED -> VetoWarningContainer to VetoOnWarningContainer
                            EquipmentCondition.NEEDS_REPAIR -> VetoErrorContainer to VetoOnErrorContainer
                            else -> VetoSurfaceVariant to VetoTextSecondary
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = condBg,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = "Condition: ${listing.condition.displayName}",
                                style = VetoTypography.badge,
                                color = condFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Text(
                            text = listing.datePosted,
                            style = VetoTypography.caption,
                            color = VetoTextSubtle,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }

                // Title & Price Section
                item {
                    Column {
                        Text(
                            text = listing.title,
                            style = VetoTypography.screenTitle,
                            color = VetoTextHeading
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f).widthIn(min = 160.dp)) {
                                Text(text = "Asking Price", style = VetoTypography.caption, color = VetoTextMuted)
                                Text(
                                    text = CurrencyFormatter.formatPrice(
                                        amount = listing.price,
                                        currency = listing.currency,
                                        isArabic = isArabic,
                                        isPriceOnRequest = listing.isPriceOnRequest
                                    ),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (listing.isPriceOnRequest) VetoOnPrimaryContainer else VetoPrimary
                                )
                            }

                            if (listing.isNegotiable) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = VetoSuccessContainer,
                                    border = BorderStroke(1.dp, VetoSuccess.copy(alpha = 0.4f)),
                                    modifier = Modifier.align(Alignment.Bottom)
                                ) {
                                    Text(
                                        text = "Price Negotiable",
                                        style = VetoTypography.badge,
                                        color = VetoOnSuccessContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Specifications Matrix Grid
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = VetoBackground,
                        border = BorderStroke(1.dp, VetoCardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Technical Specifications",
                                style = VetoTypography.sectionHeading,
                                color = VetoTextHeading
                            )

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SpecItem(label = "Brand", value = listing.brand ?: "Not Specified", modifier = Modifier.weight(1f))
                                SpecItem(label = "Model", value = listing.model ?: "Standard", modifier = Modifier.weight(1f))
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SpecItem(label = "Year", value = listing.manufacturingYear?.toString() ?: "N/A", modifier = Modifier.weight(1f))
                                SpecItem(label = "Location", value = listing.location, modifier = Modifier.weight(1f))
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SpecItem(label = "Warranty", value = if (listing.warrantyMonths > 0) "${listing.warrantyMonths} Months" else "As-Is / Inspection", modifier = Modifier.weight(1f))
                                SpecItem(label = "Engagement", value = "${listing.viewsCount} views • ${listing.savesCount} saves", modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Detailed Description
                item {
                    Column {
                        Text(
                            text = "Equipment Description & Included Accessories",
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = listing.description,
                            style = VetoTypography.body,
                            color = VetoTextPrimary
                        )
                    }
                }

                // Seller Information Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = VetoCardBackground,
                        border = BorderStroke(1.dp, VetoOutlineVariant),
                        shadowElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Seller Profile & Verification",
                                style = VetoTypography.sectionHeading,
                                color = VetoTextHeading
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(VetoIceTeal),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = listing.sellerName.take(2).uppercase(),
                                            style = VetoTypography.cardTitle,
                                            fontWeight = FontWeight.Bold,
                                            color = VetoPrimary
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = listing.sellerName,
                                                style = VetoTypography.label,
                                                fontWeight = FontWeight.Bold,
                                                color = VetoTextHeading
                                            )
                                            VerificationBadge(status = listing.sellerVerificationStatus, size = 14)
                                        }

                                        Text(
                                            text = "${listing.sellerType.displayName} • ${listing.location}",
                                            style = VetoTypography.secondaryDescription,
                                            color = VetoTextSecondary
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = VetoBackground,
                                    border = BorderStroke(1.dp, VetoOutline)
                                ) {
                                    Text(
                                        text = listing.sellerType.displayName,
                                        style = VetoTypography.badge,
                                        color = VetoOnPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Preferred contact: ${listing.contactPreference}",
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSubtle
                            )
                        }
                    }
                }

                // Safety Notice
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = VetoWarningContainer,
                        border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = "Safety Notice",
                                tint = VetoOnWarningContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Buyer Safety & Independent Testing Notice",
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoOnWarningContainer
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "VETO recommends conducting on-site physical inspection and biomedical testing before finalizing medical device acquisitions. Never wire unverified third-party funds.",
                                    style = VetoTypography.caption,
                                    color = VetoOnWarningContainer
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Floating CTA Bar
            Surface(
                color = VetoCardBackground,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, VetoOutlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onSaveClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (listing.isSaved) VetoPrimary else VetoTextHeading
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (listing.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (listing.isSaved) "Saved" else "Save", style = VetoTypography.compactButton)
                        }

                        Button(
                            onClick = onContactSeller,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isOwnListing) "Manage Inquiries (${listing.inquiryCount})" else "Contact Seller / Inquire",
                                style = VetoTypography.button,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = label, style = VetoTypography.caption, color = VetoTextMuted)
        Text(text = value, style = VetoTypography.body, fontWeight = FontWeight.SemiBold, color = VetoTextHeading)
    }
}
