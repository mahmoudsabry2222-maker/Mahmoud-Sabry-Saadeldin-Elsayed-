package com.example.data.remote.dto

import com.google.firebase.firestore.PropertyName

/**
 * Firestore DTO for Egyptian Governorate documents.
 */
data class GovernorateDto(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("nameEn") @set:PropertyName("nameEn") var nameEn: String = "",
    @get:PropertyName("nameAr") @set:PropertyName("nameAr") var nameAr: String = "",
    @get:PropertyName("countryCode") @set:PropertyName("countryCode") var countryCode: String = "EG",
    @get:PropertyName("latitude") @set:PropertyName("latitude") var latitude: Double = 0.0,
    @get:PropertyName("longitude") @set:PropertyName("longitude") var longitude: Double = 0.0
)

/**
 * Firestore DTO for City documents.
 */
data class CityDto(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("governorateId") @set:PropertyName("governorateId") var governorateId: String = "",
    @get:PropertyName("nameEn") @set:PropertyName("nameEn") var nameEn: String = "",
    @get:PropertyName("nameAr") @set:PropertyName("nameAr") var nameAr: String = "",
    @get:PropertyName("latitude") @set:PropertyName("latitude") var latitude: Double = 0.0,
    @get:PropertyName("longitude") @set:PropertyName("longitude") var longitude: Double = 0.0
)

/**
 * Firestore DTO for District documents.
 */
data class DistrictDto(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("cityId") @set:PropertyName("cityId") var cityId: String = "",
    @get:PropertyName("nameEn") @set:PropertyName("nameEn") var nameEn: String = "",
    @get:PropertyName("nameAr") @set:PropertyName("nameAr") var nameAr: String = ""
)

/**
 * Firestore embedded/standalone DTO for Location objects.
 */
data class LocationDto(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("countryCode") @set:PropertyName("countryCode") var countryCode: String = "EG",
    @get:PropertyName("governorateId") @set:PropertyName("governorateId") var governorateId: String = "",
    @get:PropertyName("cityId") @set:PropertyName("cityId") var cityId: String = "",
    @get:PropertyName("districtId") @set:PropertyName("districtId") var districtId: String = "",
    @get:PropertyName("address") @set:PropertyName("address") var address: String = "",
    @get:PropertyName("latitude") @set:PropertyName("latitude") var latitude: Double = 0.0,
    @get:PropertyName("longitude") @set:PropertyName("longitude") var longitude: Double = 0.0,
    @get:PropertyName("googlePlaceId") @set:PropertyName("googlePlaceId") var googlePlaceId: String? = null,
    @get:PropertyName("formattedAddress") @set:PropertyName("formattedAddress") var formattedAddress: String = ""
)

/**
 * Firestore DTO for Veterinary Clinics and Hospitals.
 */
data class ClinicDto(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("name") @set:PropertyName("name") var name: String = "",
    @get:PropertyName("nameAr") @set:PropertyName("nameAr") var nameAr: String = "",
    @get:PropertyName("description") @set:PropertyName("description") var description: String = "",
    @get:PropertyName("facilityType") @set:PropertyName("facilityType") var facilityType: String = "CLINIC",
    @get:PropertyName("ownerUserId") @set:PropertyName("ownerUserId") var ownerUserId: String? = null,
    @get:PropertyName("location") @set:PropertyName("location") var location: LocationDto = LocationDto(),
    @get:PropertyName("phone") @set:PropertyName("phone") var phone: String = "",
    @get:PropertyName("secondaryPhone") @set:PropertyName("secondaryPhone") var secondaryPhone: String? = null,
    @get:PropertyName("website") @set:PropertyName("website") var website: String? = null,
    @get:PropertyName("services") @set:PropertyName("services") var services: List<String> = emptyList(),
    @get:PropertyName("supportedSpecies") @set:PropertyName("supportedSpecies") var supportedSpecies: List<String> = emptyList(),
    @get:PropertyName("emergencyAvailable") @set:PropertyName("emergencyAvailable") var emergencyAvailable: Boolean = false,
    @get:PropertyName("openingHours") @set:PropertyName("openingHours") var openingHours: String = "",
    @get:PropertyName("verificationStatus") @set:PropertyName("verificationStatus") var verificationStatus: String = "VERIFIED",
    @get:PropertyName("rating") @set:PropertyName("rating") var rating: Double = 5.0,
    @get:PropertyName("reviewCount") @set:PropertyName("reviewCount") var reviewCount: Int = 0,
    @get:PropertyName("createdAt") @set:PropertyName("createdAt") var createdAt: Long = 0L,
    @get:PropertyName("updatedAt") @set:PropertyName("updatedAt") var updatedAt: Long = 0L,
    @get:PropertyName("isActive") @set:PropertyName("isActive") var isActive: Boolean = true
)
