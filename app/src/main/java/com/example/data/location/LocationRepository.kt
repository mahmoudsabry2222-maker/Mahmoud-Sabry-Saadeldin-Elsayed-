package com.example.data.location

import com.example.data.backend.BackendResult
import com.example.models.City
import com.example.models.District
import com.example.models.Governorate
import com.example.models.Location
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for managing Egypt geographic dataset, governorates, cities, districts,
 * and location resolution.
 */
interface LocationRepository {
    fun getGovernorates(): Flow<List<Governorate>>
    suspend fun getGovernorate(id: String): BackendResult<Governorate>
    fun getCities(governorateId: String): Flow<List<City>>
    suspend fun getCity(id: String): BackendResult<City>
    fun getDistricts(cityId: String): Flow<List<District>>
    suspend fun resolveLocation(locationId: String): BackendResult<Location>
}
