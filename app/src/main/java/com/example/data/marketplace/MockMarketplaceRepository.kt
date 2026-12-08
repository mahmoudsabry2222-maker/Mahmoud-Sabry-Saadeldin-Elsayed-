package com.example.data.marketplace

import com.example.data.MockData
import com.example.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockMarketplaceRepository(
    initialData: List<MarketplaceListing>? = null
) : MarketplaceRepository {

    private val _listings = MutableStateFlow<List<MarketplaceListing>>(
        initialData ?: MockData.initialMarketplaceListings
    )
    override val listings: StateFlow<List<MarketplaceListing>> = _listings.asStateFlow()

    private val _inquiries = MutableStateFlow<List<SellerInquiry>>(emptyList())
    override val inquiries: StateFlow<List<SellerInquiry>> = _inquiries.asStateFlow()

    private val _reports = MutableStateFlow<List<MarketplaceListingReport>>(emptyList())
    override val reports: StateFlow<List<MarketplaceListingReport>> = _reports.asStateFlow()

    private val _savedListingIds = MutableStateFlow<Set<String>>(
        (initialData ?: MockData.initialMarketplaceListings)
            .filter { it.isSaved }
            .map { it.id }
            .toSet()
    )
    override val savedListingIds: StateFlow<Set<String>> = _savedListingIds.asStateFlow()

    private val _blockedSellerIds = MutableStateFlow<Set<String>>(emptySet())
    override val blockedSellerIds: StateFlow<Set<String>> = _blockedSellerIds.asStateFlow()

    // Protected set for session-level view tracking to prevent repeated increments on recomposition
    private val sessionViewedListingIds = mutableSetOf<String>()

    override fun getListings(): List<MarketplaceListing> {
        val blocked = _blockedSellerIds.value
        return _listings.value.filterNot { it.sellerId in blocked }
    }

    override fun getListingById(id: String): MarketplaceListing? {
        val blocked = _blockedSellerIds.value
        return _listings.value.find { it.id == id && it.sellerId !in blocked }
    }

    override fun createListing(listing: MarketplaceListing) {
        _listings.value = listOf(listing) + _listings.value
    }

    override fun updateListing(listing: MarketplaceListing) {
        _listings.value = _listings.value.map {
            if (it.id == listing.id) listing.copy(updatedAt = "Just now") else it
        }
    }

    override fun deleteListing(listingId: String) {
        _listings.value = _listings.value.filterNot { it.id == listingId }
        _savedListingIds.value = _savedListingIds.value - listingId
    }

    override fun setListingStatus(listingId: String, status: ListingStatus) {
        _listings.value = _listings.value.map {
            if (it.id == listingId) it.copy(status = status, updatedAt = "Just now") else it
        }
    }

    override fun toggleSaveListing(listingId: String) {
        val currentSaved = _savedListingIds.value.contains(listingId)
        if (currentSaved) {
            unsaveListing(listingId)
        } else {
            saveListing(listingId)
        }
    }

    override fun saveListing(listingId: String) {
        _savedListingIds.value = _savedListingIds.value + listingId
        _listings.value = _listings.value.map {
            if (it.id == listingId && !it.isSaved) {
                it.copy(isSaved = true, savesCount = it.savesCount + 1)
            } else if (it.id == listingId) {
                it.copy(isSaved = true)
            } else it
        }
    }

    override fun unsaveListing(listingId: String) {
        _savedListingIds.value = _savedListingIds.value - listingId
        _listings.value = _listings.value.map {
            if (it.id == listingId && it.isSaved) {
                it.copy(isSaved = false, savesCount = (it.savesCount - 1).coerceAtLeast(0))
            } else if (it.id == listingId) {
                it.copy(isSaved = false)
            } else it
        }
    }

    override fun recordListingView(listingId: String) {
        // Prevent duplicate increments within the same session/recomposition lifecycle
        if (sessionViewedListingIds.add(listingId)) {
            _listings.value = _listings.value.map {
                if (it.id == listingId) {
                    it.copy(viewsCount = it.viewsCount + 1)
                } else it
            }
        }
    }

    override fun sendSellerInquiry(inquiry: SellerInquiry) {
        _inquiries.value = listOf(inquiry) + _inquiries.value
        _listings.value = _listings.value.map {
            if (it.id == inquiry.listingId) {
                it.copy(inquiryCount = it.inquiryCount + 1)
            } else it
        }
    }

    override fun reportListing(
        listingId: String,
        reason: MarketplaceReportReason,
        details: String,
        reporterId: String
    ) {
        val listing = _listings.value.find { it.id == listingId }
        val report = MarketplaceListingReport(
            id = "rep_m_${UUID.randomUUID().toString().take(8)}",
            listingId = listingId,
            listingTitle = listing?.title ?: "Listing #$listingId",
            reporterId = reporterId,
            reason = reason,
            details = details,
            timestamp = "Just now"
        )
        _reports.value = listOf(report) + _reports.value
    }

    override fun blockSeller(sellerId: String) {
        _blockedSellerIds.value = _blockedSellerIds.value + sellerId
        _listings.value = _listings.value.filterNot { it.sellerId == sellerId }
    }

    override fun unblockSeller(sellerId: String) {
        _blockedSellerIds.value = _blockedSellerIds.value - sellerId
    }

    override fun filterAndSortListings(
        query: String,
        category: MarketplaceCategory,
        condition: EquipmentCondition?,
        sellerType: SellerType?,
        minPrice: Double?,
        maxPrice: Double?,
        location: String?,
        sortOption: MarketplaceSortOption,
        onlySaved: Boolean,
        sellerId: String?
    ): List<MarketplaceListing> {
        val blocked = _blockedSellerIds.value
        val saved = _savedListingIds.value

        var result = _listings.value.filterNot { it.sellerId in blocked }

        if (sellerId != null) {
            result = result.filter { it.sellerId == sellerId }
        } else {
            // Default view shows only active listings unless looking at own sellerId
            result = result.filter { it.status == ListingStatus.ACTIVE }
        }

        if (onlySaved) {
            result = result.filter { it.id in saved || it.isSaved }
        }

        if (category != MarketplaceCategory.ALL) {
            result = result.filter { it.category == category }
        }

        if (condition != null) {
            result = result.filter { it.condition == condition }
        }

        if (sellerType != null) {
            result = result.filter { it.sellerType == sellerType }
        }

        if (minPrice != null && minPrice > 0) {
            result = result.filter { it.price >= minPrice }
        }

        if (maxPrice != null && maxPrice > 0) {
            result = result.filter { it.price <= maxPrice }
        }

        if (!location.isNullOrBlank()) {
            result = result.filter { it.location.contains(location, ignoreCase = true) }
        }

        if (query.isNotBlank()) {
            val q = query.trim()
            result = result.filter { item ->
                item.title.contains(q, ignoreCase = true) ||
                        item.description.contains(q, ignoreCase = true) ||
                        (item.brand?.contains(q, ignoreCase = true) == true) ||
                        (item.model?.contains(q, ignoreCase = true) == true) ||
                        item.sellerName.contains(q, ignoreCase = true) ||
                        item.location.contains(q, ignoreCase = true) ||
                        item.category.displayName.contains(q, ignoreCase = true)
            }
        }

        return when (sortOption) {
            MarketplaceSortOption.NEWEST -> result // Default mock order is already newest first
            MarketplaceSortOption.PRICE_LOW_HIGH -> result.sortedBy { it.price }
            MarketplaceSortOption.PRICE_HIGH_LOW -> result.sortedByDescending { it.price }
            MarketplaceSortOption.MOST_VIEWED -> result.sortedByDescending { it.viewsCount }
            MarketplaceSortOption.MOST_SAVED -> result.sortedByDescending { it.savesCount }
        }
    }
}
