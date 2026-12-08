package com.example.data.clinic

import com.example.data.backend.BackendResult
import com.example.models.Clinic
import com.example.models.Species
import com.example.models.VeterinaryFacilityType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Filter parameters for discovering veterinary facilities, clinics, hospitals, and emergency centers.
 */
data class ClinicFilter(
    val query: String = "",
    val governorateId: String? = null,
    val cityId: String? = null,
    val facilityType: VeterinaryFacilityType? = null,
    val emergencyOnly: Boolean = false,
    val verifiedOnly: Boolean = false,
    val serviceFilter: String? = null,
    val speciesFilter: Species? = null,
    val maxRadiusKm: Double? = null,
    val userLatitude: Double? = null,
    val userLongitude: Double? = null
)

/**
 * Unified repository interface for veterinary clinics, emergency hospitals, and medical facilities.
 */
interface ClinicRepository {
    val clinics: StateFlow<List<Clinic>>

    fun observeClinics(): Flow<List<Clinic>>
    suspend fun getClinics(): BackendResult<List<Clinic>>
    suspend fun getClinic(id: String): BackendResult<Clinic>
    suspend fun getClinicsByGovernorate(governorateId: String): BackendResult<List<Clinic>>
    suspend fun getClinicsByCity(cityId: String): BackendResult<List<Clinic>>
    suspend fun getNearbyClinics(latitude: Double, longitude: Double, radiusKm: Double): BackendResult<List<Clinic>>
    suspend fun getEmergencyClinics(latitude: Double? = null, longitude: Double? = null, radiusKm: Double? = null): BackendResult<List<Clinic>>
    suspend fun searchClinics(filter: ClinicFilter): BackendResult<List<Clinic>>
    suspend fun addClinic(clinic: Clinic): BackendResult<Clinic>
}
