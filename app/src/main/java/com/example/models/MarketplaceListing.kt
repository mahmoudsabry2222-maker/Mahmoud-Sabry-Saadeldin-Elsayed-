package com.example.models

enum class EquipmentCondition(val displayName: String) {
    NEW("New"),
    LIKE_NEW("Like New"),
    EXCELLENT("Excellent"),
    GOOD("Good"),
    USED("Used"),
    NEEDS_REPAIR("Needs Repair"),
    REFURBISHED("Certified Refurbished")
}

enum class MarketplaceCategory(val displayName: String) {
    ALL("All Categories"),
    ULTRASOUND("Ultrasound"),
    X_RAY("X-Ray Equipment"),
    AUTOCLAVES("Autoclaves & Sterilization"),
    LABORATORY_ANALYZERS("Laboratory Analyzers"),
    MICROSCOPES("Microscopes"),
    SURGICAL_INSTRUMENTS("Surgical Instruments"),
    ORTHOPEDIC_EQUIPMENT("Orthopedic Equipment"),
    DENTAL_EQUIPMENT("Dental Equipment"),
    ANESTHESIA_EQUIPMENT("Anesthesia Equipment"),
    PATIENT_MONITORING("Patient Monitoring"),
    CLINIC_FURNITURE("Veterinary Clinic Furniture"),
    FARM_EQUIPMENT("Farm Equipment"),
    CONSUMABLES("Veterinary Consumables"),
    OTHER("Other");

    companion object {
        // Backwards compatibility aliases
        val DENTAL = DENTAL_EQUIPMENT
        val SURGICAL = SURGICAL_INSTRUMENTS
        val ANESTHESIA = ANESTHESIA_EQUIPMENT
        val LABORATORY = LABORATORY_ANALYZERS
        val SUPPLIES = CONSUMABLES
        val EXAMINATION_TABLES = CLINIC_FURNITURE
    }
}

enum class SellerType(val displayName: String) {
    VETERINARIAN("Veterinarian"),
    CLINIC("Veterinary Clinic"),
    HOSPITAL("Veterinary Hospital"),
    COMPANY("Veterinary Company"),
    VERIFIED_VENDOR("Verified Vendor")
}

enum class ListingStatus(val displayName: String) {
    DRAFT("Draft"),
    ACTIVE("Active"),
    SOLD("Sold"),
    PAUSED("Paused"),
    ARCHIVED("Archived")
}

enum class MarketplaceSortOption(val displayName: String) {
    NEWEST("Newest"),
    PRICE_LOW_HIGH("Price: Low to High"),
    PRICE_HIGH_LOW("Price: High to Low"),
    MOST_VIEWED("Most Viewed"),
    MOST_SAVED("Most Saved")
}

enum class MarketplaceReportReason(val displayName: String) {
    FRAUD_SCAM("Fraud or Scam"),
    COUNTERFEIT("Counterfeit Equipment"),
    MISLEADING_DESCRIPTION("Misleading Description"),
    INAPPROPRIATE_CONTENT("Inappropriate Content"),
    SPAM("Spam"),
    OTHER("Other")
}

data class MarketplaceListingReport(
    val id: String,
    val listingId: String,
    val listingTitle: String,
    val reporterId: String,
    val reason: MarketplaceReportReason,
    val details: String,
    val timestamp: String = "Just now"
)

enum class InquiryStatus(val displayName: String) {
    PENDING("Pending Response"),
    REPLIED("Seller Replied"),
    CLOSED("Inquiry Closed")
}

data class SellerInquiry(
    val id: String,
    val listingId: String,
    val listingTitle: String,
    val buyerId: String,
    val buyerName: String,
    val buyerRole: String? = null,
    val buyerPhone: String? = null,
    val buyerEmail: String? = null,
    val sellerId: String,
    val message: String,
    val offeredPrice: Double? = null,
    val timestamp: String = "Just now",
    val status: InquiryStatus = InquiryStatus.PENDING
)

data class MarketplaceListing(
    val id: String,
    val sellerId: String = "usr_seller",
    val sellerName: String = "Veterinary Supplier",
    val sellerType: SellerType = SellerType.VETERINARIAN,
    val sellerVerificationStatus: VerificationStatus = VerificationStatus.VERIFIED,
    val title: String,
    val description: String,
    val category: MarketplaceCategory,
    val condition: EquipmentCondition,
    val brand: String? = null,
    val model: String? = null,
    val manufacturingYear: Int? = null,
    val price: Double,
    val currency: String = "EGP",
    val isNegotiable: Boolean = false,
    val isPriceOnRequest: Boolean = false,
    val location: String,
    val images: List<String> = emptyList(),
    val createdAt: String = "Just now",
    val updatedAt: String = "Just now",
    val status: ListingStatus = ListingStatus.ACTIVE,
    val viewsCount: Int = 0,
    val savesCount: Int = 0,
    val inquiryCount: Int = 0,
    // Compatibility fields with existing components
    val seller: User = User(
        id = sellerId,
        name = sellerName,
        title = sellerType.displayName,
        specialty = "Veterinary Equipment",
        userType = UserType.VETERINARIAN,
        location = location,
        avatarInitials = if (sellerName.isNotBlank()) sellerName.take(2).uppercase() else "VS",
        verificationStatus = sellerVerificationStatus
    ),
    val datePosted: String = createdAt,
    val brandModel: String? = if (brand != null && model != null) "$brand $model" else brand ?: model,
    val warrantyMonths: Int = 0,
    val contactPreference: String = "In-App Chat or Message",
    val isFeatured: Boolean = false,
    val isSaved: Boolean = false
)
