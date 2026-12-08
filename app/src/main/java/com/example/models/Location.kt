package com.example.models

/**
 * Facility type for veterinary centers, hospitals, and specialized practices.
 */
enum class VeterinaryFacilityType(val displayNameEn: String, val displayNameAr: String) {
    CLINIC("Veterinary Clinic", "عيادة بيطرية"),
    HOSPITAL("Veterinary Hospital", "مستشفى بيطري"),
    EMERGENCY_CENTER("Emergency Veterinary Facility", "مركز طوارئ بيطري"),
    DIAGNOSTIC_CENTER("Veterinary Diagnostic Center", "مركز تشخيص وتحاليل بيطرية"),
    MOBILE_VET("Mobile Veterinary Unit", "وحدة بيطرية متنقلة"),
    OTHER("Veterinary Facility", "منشأة بيطرية")
}

/**
 * Unified representation of a geographic location in VETO.
 * Independent of Google Maps SDK classes (pure Kotlin domain model).
 * Uses Double for coordinates (never strings).
 */
data class Location(
    val id: String = "",
    val countryCode: String = "EG",
    val governorateId: String = "",
    val cityId: String = "",
    val districtId: String = "",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val googlePlaceId: String? = null,
    val formattedAddress: String = ""
) {
    val hasValidCoordinates: Boolean
        get() = latitude != 0.0 && longitude != 0.0 &&
                latitude in -90.0..90.0 && longitude in -180.0..180.0
}

/**
 * Egyptian Governorate entity with bilingual display names and stable identifier.
 */
data class Governorate(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val countryCode: String = "EG",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
)

/**
 * Egyptian City entity belonging to a Governorate.
 */
data class City(
    val id: String,
    val governorateId: String,
    val nameEn: String,
    val nameAr: String,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
)

/**
 * Egyptian District entity belonging to a City.
 */
data class District(
    val id: String,
    val cityId: String,
    val nameEn: String,
    val nameAr: String
)

/**
 * Primary domain model for veterinary clinics, hospitals, and emergency practices.
 */
data class Clinic(
    val id: String,
    val name: String,
    val nameAr: String = name,
    val description: String = "",
    val facilityType: VeterinaryFacilityType = VeterinaryFacilityType.CLINIC,
    val ownerUserId: String? = null,
    val location: Location = Location(),
    val phone: String = "",
    val secondaryPhone: String? = null,
    val website: String? = null,
    val services: List<String> = emptyList(),
    val supportedSpecies: List<Species> = emptyList(),
    val emergencyAvailable: Boolean = false,
    val openingHours: String = "9:00 AM - 10:00 PM",
    val verificationStatus: VerificationStatus = VerificationStatus.VERIFIED,
    val rating: Double = 4.8,
    val reviewCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true,
    val distanceKm: Double? = null
)
