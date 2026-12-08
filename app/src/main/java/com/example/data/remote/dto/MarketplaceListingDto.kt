package com.example.data.remote.dto

/**
 * Remote schema for veterinary medical equipment and marketplace items.
 */
data class MarketplaceListingDto(
    val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val sellerType: String = "VETERINARIAN",
    val sellerVerificationStatus: String = "VERIFIED",
    val title: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val currency: String = "EGP",
    val isNegotiable: Boolean = false,
    val isPriceOnRequest: Boolean = false,
    val category: String = "",
    val condition: String = "",
    val brand: String? = null,
    val model: String? = null,
    val manufacturingYear: Int? = null,
    val location: String = "",
    val images: List<String> = emptyList(),
    val createdAt: String = "Just now",
    val updatedAt: String = "Just now",
    val status: String = "ACTIVE",
    val viewsCount: Int = 0,
    val savesCount: Int = 0,
    val inquiryCount: Int = 0,
    val isSaved: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val savedByUserIds: List<String> = emptyList()
)

data class SellerInquiryDto(
    val id: String = "",
    val listingId: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val buyerEmail: String = "",
    val buyerPhone: String = "",
    val message: String = "",
    val offeredPrice: Double? = null,
    val timestamp: String = "Just now",
    val status: String = "PENDING"
)

data class MarketplaceListingReportDto(
    val id: String = "",
    val listingId: String = "",
    val reporterId: String = "",
    val reason: String = "",
    val details: String = "",
    val timestamp: String = "Just now"
)
