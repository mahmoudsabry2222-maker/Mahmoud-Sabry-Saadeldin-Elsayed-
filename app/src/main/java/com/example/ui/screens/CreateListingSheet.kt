package com.example.ui.screens

import androidx.compose.runtime.Composable
import com.example.models.EquipmentCondition
import com.example.models.MarketplaceCategory
import com.example.models.MarketplaceListing

@Composable
fun CreateListingSheet(
    existingListing: MarketplaceListing? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        price: Double,
        condition: EquipmentCondition,
        category: MarketplaceCategory,
        location: String,
        brandModel: String?,
        contactPreference: String
    ) -> Unit
) {
    CreateMarketplaceListingSheet(
        existingListing = existingListing,
        onDismiss = onDismiss,
        onSubmit = { title, description, price, condition, category, location, _, _, _, _, _, _, brandModel, contactPreference ->
            onSubmit(title, description, price, condition, category, location, brandModel, contactPreference)
        }
    )
}
