@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.util.CurrencyFormatter
import com.example.core.validation.PriceValidator
import com.example.core.validation.RequiredValidator
import com.example.models.*
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@Composable
fun CreateMarketplaceListingSheet(
    existingListing: MarketplaceListing? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        price: Double,
        condition: EquipmentCondition,
        category: MarketplaceCategory,
        location: String,
        brand: String?,
        model: String?,
        manufacturingYear: Int?,
        isNegotiable: Boolean,
        isPriceOnRequest: Boolean,
        sellerType: SellerType,
        brandModel: String?,
        contactPreference: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(existingListing?.title ?: "") }
    var description by remember { mutableStateOf(existingListing?.description ?: "") }
    var priceText by remember { mutableStateOf(if (existingListing != null && !existingListing.isPriceOnRequest) existingListing.price.toInt().toString() else "") }
    var isPriceOnRequest by remember { mutableStateOf(existingListing?.isPriceOnRequest ?: false) }
    var isNegotiable by remember { mutableStateOf(existingListing?.isNegotiable ?: false) }
    var selectedCategory by remember { mutableStateOf(if (existingListing?.category == MarketplaceCategory.ALL || existingListing?.category == null) MarketplaceCategory.ULTRASOUND else existingListing.category) }
    var selectedCondition by remember { mutableStateOf(existingListing?.condition ?: EquipmentCondition.LIKE_NEW) }
    var selectedSellerType by remember { mutableStateOf(existingListing?.sellerType ?: SellerType.VETERINARIAN) }
    var brand by remember { mutableStateOf(existingListing?.brand ?: "") }
    var modelName by remember { mutableStateOf(existingListing?.model ?: "") }
    var yearText by remember { mutableStateOf(existingListing?.manufacturingYear?.toString() ?: "") }
    var location by remember { mutableStateOf(existingListing?.location ?: "Cairo, Egypt") }
    var contactPreference by remember { mutableStateOf(existingListing?.contactPreference ?: "In-App Chat or Direct WhatsApp") }
    var imagePlaceholdersCount by remember { mutableStateOf(existingListing?.images?.size?.coerceAtLeast(1) ?: 2) }

    // Validation Errors
    var titleError by remember { mutableStateOf<String?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }
    var descriptionError by remember { mutableStateOf<String?>(null) }
    var locationError by remember { mutableStateOf<String?>(null) }

    fun validateAndSubmit() {
        val titleValidation = RequiredValidator.validate(title, "Product title")
        val descValidation = RequiredValidator.validate(description, "Description")
        val locValidation = RequiredValidator.validate(location, "Location")
        val priceValidation = if (isPriceOnRequest) {
            com.example.core.validation.ValidationResult.success()
        } else {
            PriceValidator.validate(priceText)
        }

        titleError = titleValidation.errorMessage
        descriptionError = descValidation.errorMessage
        locationError = locValidation.errorMessage
        priceError = priceValidation.errorMessage

        if (titleValidation.isValid && descValidation.isValid && locValidation.isValid && priceValidation.isValid) {
            val priceVal = if (isPriceOnRequest) 0.0 else (priceText.trim().toDoubleOrNull() ?: 0.0)
            val yearVal = yearText.trim().toIntOrNull()
            val brandVal = brand.trim().ifEmpty { null }
            val modelVal = modelName.trim().ifEmpty { null }
            val combinedBrandModel = when {
                brandVal != null && modelVal != null -> "$brandVal $modelVal"
                brandVal != null -> brandVal
                modelVal != null -> modelVal
                else -> null
            }

            onSubmit(
                title.trim(),
                description.trim(),
                priceVal,
                selectedCondition,
                selectedCategory,
                location.trim(),
                brandVal,
                modelVal,
                yearVal,
                isNegotiable,
                isPriceOnRequest,
                selectedSellerType,
                combinedBrandModel,
                contactPreference.trim()
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VetoBackground,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = VetoOutline)
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .fillMaxHeight()
            ) {
                VetoSheetHeader(
                    title = if (existingListing != null) "Edit Equipment Listing" else "List Medical Equipment",
                    subtitle = "Veterinary hardware, diagnostic tools & clinical instruments",
                    onDismiss = onDismiss
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                // Title
                item {
                    Column {
                        Text(text = "Equipment Title *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = title,
                            onValueChange = {
                                title = it
                                if (titleError != null) titleError = null
                            },
                            placeholder = { Text("e.g. GE Logiq e Vet Portable Ultrasound System", color = VetoTextSubtle) },
                            isError = titleError != null,
                            supportingText = titleError?.let { { Text(it, color = VetoError) } },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VetoPrimary,
                                unfocusedBorderColor = VetoOutline
                            ),
                            singleLine = true
                        )
                    }
                }

                // Category selector
                item {
                    Column {
                        Text(text = "Equipment Category *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MarketplaceCategory.values().filter { it != MarketplaceCategory.ALL }.forEach { cat ->
                                val isSelected = selectedCategory == cat
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VetoPrimary,
                                        selectedLabelColor = Color.White,
                                        containerColor = VetoIceTeal,
                                        labelColor = VetoTextHeading
                                    ),
                                    border = null
                                )
                            }
                        }
                    }
                }

                // Condition Selector
                item {
                    Column {
                        Text(text = "Condition *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EquipmentCondition.values().forEach { cond ->
                                val isSelected = selectedCondition == cond
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedCondition = cond },
                                    label = { Text(cond.displayName, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VetoSecondary,
                                        selectedLabelColor = Color.White,
                                        containerColor = VetoSurfaceVariant,
                                        labelColor = VetoTextHeading
                                    ),
                                    border = null
                                )
                            }
                        }
                    }
                }

                // Seller Type Selector
                item {
                    Column {
                        Text(text = "Seller Entity Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SellerType.values().forEach { st ->
                                val isSelected = selectedSellerType == st
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedSellerType = st },
                                    label = { Text(st.displayName, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VetoPrimaryDark,
                                        selectedLabelColor = Color.White,
                                        containerColor = VetoBackground,
                                        labelColor = VetoTextHeading
                                    ),
                                    border = BorderStroke(1.dp, if (isSelected) VetoPrimaryDark else VetoOutline)
                                )
                            }
                        }
                    }
                }

                // Price & Price On Request
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = VetoBackground,
                        border = BorderStroke(1.dp, VetoCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = "Pricing Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                            Spacer(modifier = Modifier.height(10.dp))

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = isPriceOnRequest,
                                        onCheckedChange = {
                                            isPriceOnRequest = it
                                            if (it) priceError = null
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = VetoPrimary)
                                    )
                                    Text("Price on Request", style = VetoTypography.body, color = VetoTextHeading)
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = isNegotiable,
                                        onCheckedChange = { isNegotiable = it },
                                        colors = CheckboxDefaults.colors(checkedColor = VetoPrimary)
                                    )
                                    Text("Negotiable", style = VetoTypography.body, color = VetoTextHeading)
                                }
                            }

                            val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
                            val displayCurrencySymbol = CurrencyFormatter.displaySymbol(CurrencyFormatter.DEFAULT_CURRENCY, isArabic)
                            AnimatedVisibility(visible = !isPriceOnRequest) {
                                Column(modifier = Modifier.padding(top = 8.dp)) {
                                    OutlinedTextField(
                                        value = priceText,
                                        onValueChange = {
                                            priceText = it
                                            if (priceError != null) priceError = null
                                        },
                                        label = { Text(stringResource(R.string.marketplace_asking_price_egp_label)) },
                                        placeholder = { Text("e.g. 45000") },
                                        leadingIcon = { Text(displayCurrencySymbol, fontWeight = FontWeight.Bold, color = VetoPrimary, modifier = Modifier.padding(start = 12.dp)) },
                                        isError = priceError != null,
                                        supportingText = priceError?.let { { Text(it, color = VetoError) } },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = VetoCardBackground,
                                            unfocusedContainerColor = VetoCardBackground,
                                            focusedBorderColor = VetoPrimary,
                                            unfocusedBorderColor = VetoOutline
                                        ),
                                        singleLine = true
                                    )
                                }
                            }
                        }
                    }
                }

                // Brand, Model & Manufacturing Year
                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = brand,
                            onValueChange = { brand = it },
                            label = { Text("Brand / Manufacturer", style = VetoTypography.inputLabel) },
                            placeholder = { Text("e.g. Mindray", style = VetoTypography.inputPlaceholder) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 135.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VetoPrimary, unfocusedBorderColor = VetoOutline),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = modelName,
                            onValueChange = { modelName = it },
                            label = { Text("Model Name", style = VetoTypography.inputLabel) },
                            placeholder = { Text("e.g. EX-20 Vet", style = VetoTypography.inputPlaceholder) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 135.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VetoPrimary, unfocusedBorderColor = VetoOutline),
                            singleLine = true
                        )
                    }
                }

                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = yearText,
                            onValueChange = { yearText = it },
                            label = { Text("Year (Optional)", style = VetoTypography.inputLabel) },
                            placeholder = { Text("e.g. 2022", style = VetoTypography.inputPlaceholder) },
                            textStyle = VetoTypography.inputText,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 135.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VetoPrimary, unfocusedBorderColor = VetoOutline),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = location,
                            onValueChange = {
                                location = it
                                if (locationError != null) locationError = null
                            },
                            label = { Text("Location *", style = VetoTypography.inputLabel) },
                            placeholder = { Text("City, Country", style = VetoTypography.inputPlaceholder) },
                            textStyle = VetoTypography.inputText,
                            isError = locationError != null,
                            supportingText = locationError?.let { { Text(it, color = VetoError, style = VetoTypography.caption) } },
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 135.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VetoPrimary, unfocusedBorderColor = VetoOutline),
                            singleLine = true
                        )
                    }
                }

                // Description
                item {
                    Column {
                        Text(text = "Detailed Equipment Description *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = description,
                            onValueChange = {
                                description = it
                                if (descriptionError != null) descriptionError = null
                            },
                            placeholder = {
                                Text("Describe included probes, accessories, software revision, warranty, maintenance history...", color = VetoTextSubtle)
                            },
                            isError = descriptionError != null,
                            supportingText = descriptionError?.let { { Text(it, color = VetoError) } },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VetoPrimary,
                                unfocusedBorderColor = VetoOutline
                            )
                        )
                    }
                }

                // Photos placeholder section
                item {
                    Column {
                        Text(text = "Equipment Photos (${imagePlaceholdersCount} attached)", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            repeat(imagePlaceholdersCount.coerceAtMost(3)) { index ->
                                Surface(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    color = VetoIceTeal,
                                    border = BorderStroke(1.dp, VetoOutlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhotoCamera,
                                            contentDescription = null,
                                            tint = VetoPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text("Photo #${index + 1}", style = VetoTypography.caption, color = VetoPrimary)
                                    }
                                }
                            }
                            if (imagePlaceholdersCount < 5) {
                                Surface(
                                    onClick = { imagePlaceholdersCount++ },
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    color = VetoBackground,
                                    border = BorderStroke(1.dp, VetoOutline)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = "Add Photo",
                                            tint = VetoTextSecondary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text("Add", style = VetoTypography.caption, color = VetoTextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Contact Preference
                item {
                    OutlinedTextField(
                        value = contactPreference,
                        onValueChange = { contactPreference = it },
                        label = { Text("Preferred Contact Method", style = VetoTypography.inputLabel) },
                        placeholder = { Text("e.g. In-App Chat, WhatsApp (+20...)", style = VetoTypography.inputPlaceholder) },
                        textStyle = VetoTypography.inputText,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VetoPrimary, unfocusedBorderColor = VetoOutline),
                        singleLine = true
                    )
                }

                // Medical Equipment Trust & Verification Disclaimer Notice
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
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = "Safety Notice",
                                tint = VetoOnWarningContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "VETO Veterinary Marketplace Policy",
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoOnWarningContainer
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Only genuine veterinary equipment, surgical tools, and clinical apparatus are permitted. Listings are subject to peer audit & verified practitioner review.",
                                    style = VetoTypography.caption,
                                    color = VetoOnWarningContainer
                                )
                            }
                        }
                    }
                }
            }

            // Bottom CTA Buttons
            Surface(
                color = VetoCardBackground,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, VetoOutlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoTextHeading)
                    ) {
                        Text("Cancel", style = VetoTypography.compactButton, textAlign = TextAlign.Center)
                    }

                    Button(
                        onClick = { validateAndSubmit() },
                        modifier = Modifier
                            .weight(1.5f)
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (existingListing != null) "Update Listing" else "Publish Listing",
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
