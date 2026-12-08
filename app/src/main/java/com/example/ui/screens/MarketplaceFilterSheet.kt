package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.util.CurrencyFormatter
import com.example.models.EquipmentCondition
import com.example.models.MarketplaceCategory
import com.example.models.MarketplaceSortOption
import com.example.models.SellerType
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarketplaceFilterSheet(
    selectedCategory: MarketplaceCategory,
    selectedCondition: EquipmentCondition?,
    selectedSort: MarketplaceSortOption,
    selectedSellerType: SellerType?,
    minPrice: Double?,
    maxPrice: Double?,
    onDismiss: () -> Unit,
    onApplyFilters: (
        category: MarketplaceCategory,
        condition: EquipmentCondition?,
        sort: MarketplaceSortOption,
        sellerType: SellerType?,
        minPrice: Double?,
        maxPrice: Double?
    ) -> Unit,
    onResetFilters: () -> Unit
) {
    var category by remember { mutableStateOf(selectedCategory) }
    var condition by remember { mutableStateOf(selectedCondition) }
    var sort by remember { mutableStateOf(selectedSort) }
    var sellerType by remember { mutableStateOf(selectedSellerType) }
    var minPriceText by remember { mutableStateOf(minPrice?.toInt()?.toString() ?: "") }
    var maxPriceText by remember { mutableStateOf(maxPrice?.toInt()?.toString() ?: "") }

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
                title = "Filter & Sort Equipment",
                leadingIcon = Icons.Outlined.Tune,
                onDismiss = onDismiss
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Sort by
                item {
                    Column {
                        Text(text = "Sort By", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MarketplaceSortOption.values().forEach { opt ->
                                val isSelected = sort == opt
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { sort = opt },
                                    label = { Text(opt.displayName, style = VetoTypography.caption, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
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

                // Condition
                item {
                    Column {
                        Text(text = "Equipment Condition", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = condition == null,
                                onClick = { condition = null },
                                label = { Text("Any Condition", style = VetoTypography.caption, fontWeight = if (condition == null) FontWeight.Bold else FontWeight.Normal) },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoSecondary,
                                    selectedLabelColor = Color.White,
                                    containerColor = VetoSurfaceVariant,
                                    labelColor = VetoTextHeading
                                ),
                                border = null
                            )
                            EquipmentCondition.values().forEach { cond ->
                                val isSelected = condition == cond
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { condition = if (isSelected) null else cond },
                                    label = { Text(cond.displayName, style = VetoTypography.caption, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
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

                // Seller Type
                item {
                    Column {
                        Text(text = "Seller Entity", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = sellerType == null,
                                onClick = { sellerType = null },
                                label = { Text("All Sellers", style = VetoTypography.caption, fontWeight = if (sellerType == null) FontWeight.Bold else FontWeight.Normal) },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoPrimaryDark,
                                    selectedLabelColor = Color.White,
                                    containerColor = VetoBackground,
                                    labelColor = VetoTextHeading
                                ),
                                border = BorderStroke(1.dp, if (sellerType == null) VetoPrimaryDark else VetoOutline)
                            )
                            SellerType.values().forEach { st ->
                                val isSelected = sellerType == st
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { sellerType = if (isSelected) null else st },
                                    label = { Text(st.displayName, style = VetoTypography.caption, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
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

                // Price Range
                item {
                    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
                    val symbol = CurrencyFormatter.displaySymbol(CurrencyFormatter.DEFAULT_CURRENCY, isArabic)
                    Column {
                        Text(text = stringResource(R.string.marketplace_price_range_egp), style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            maxItemsInEachRow = 2
                        ) {
                            OutlinedTextField(
                                value = minPriceText,
                                onValueChange = { minPriceText = it },
                                label = { Text("Min Price", style = VetoTypography.inputLabel) },
                                placeholder = { Text("0", style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                leadingIcon = { Text(symbol, style = VetoTypography.label, color = VetoPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 130.dp),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = maxPriceText,
                                onValueChange = { maxPriceText = it },
                                label = { Text("Max Price", style = VetoTypography.inputLabel) },
                                placeholder = { Text("500000", style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                leadingIcon = { Text(symbol, style = VetoTypography.label, color = VetoPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 130.dp),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            // Bottom Actions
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onResetFilters()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Reset All", style = VetoTypography.button)
                        }

                        Button(
                            onClick = {
                                val minVal = minPriceText.trim().toDoubleOrNull()
                                val maxVal = maxPriceText.trim().toDoubleOrNull()
                                onApplyFilters(category, condition, sort, sellerType, minVal, maxVal)
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1.5f)
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Apply Filters", style = VetoTypography.button)
                        }
                    }
                }
            }
        }
    }
}
