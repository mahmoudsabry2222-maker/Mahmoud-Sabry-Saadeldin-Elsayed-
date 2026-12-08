package com.example.data.marketplace

import com.example.models.*
import kotlinx.coroutines.flow.StateFlow

interface MarketplaceRepository {
    val listings: StateFlow<List<MarketplaceListing>>
    val inquiries: StateFlow<List<SellerInquiry>>
    val reports: StateFlow<List<MarketplaceListingReport>>
    val savedListingIds: StateFlow<Set<String>>
    val blockedSellerIds: StateFlow<Set<String>>

    fun getListings(): List<MarketplaceListing>
    fun getListingById(id: String): MarketplaceListing?

    fun createListing(listing: MarketplaceListing)
    fun updateListing(listing: MarketplaceListing)
    fun deleteListing(listingId: String)
    fun setListingStatus(listingId: String, status: ListingStatus)

    fun toggleSaveListing(listingId: String)
    fun saveListing(listingId: String)
    fun unsaveListing(listingId: String)

    fun recordListingView(listingId: String)
    fun sendSellerInquiry(inquiry: SellerInquiry)

    fun reportListing(
        listingId: String,
        reason: MarketplaceReportReason,
        details: String,
        reporterId: String
    )

    fun blockSeller(sellerId: String)
    fun unblockSeller(sellerId: String)

    fun filterAndSortListings(
        query: String = "",
        category: MarketplaceCategory = MarketplaceCategory.ALL,
        condition: EquipmentCondition? = null,
        sellerType: SellerType? = null,
        minPrice: Double? = null,
        maxPrice: Double? = null,
        location: String? = null,
        sortOption: MarketplaceSortOption = MarketplaceSortOption.NEWEST,
        onlySaved: Boolean = false,
        sellerId: String? = null
    ): List<MarketplaceListing>
}
