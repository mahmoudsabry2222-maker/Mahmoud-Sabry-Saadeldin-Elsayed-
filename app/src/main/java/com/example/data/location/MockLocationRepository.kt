package com.example.data.location

import com.example.core.location.EgyptLocationDataset
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.models.City
import com.example.models.District
import com.example.models.Governorate
import com.example.models.Location
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Robust mock/in-memory implementation of LocationRepository serving the complete
 * 27 Egyptian governorates, cities, and districts dataset.
 */
class MockLocationRepository : LocationRepository {

    override fun getGovernorates(): Flow<List<Governorate>> =
        flowOf(EgyptLocationDataset.GOVERNORATES)

    override suspend fun getGovernorate(id: String): BackendResult<Governorate> {
        val gov = EgyptLocationDataset.getGovernorate(id)
        return if (gov != null) {
            BackendResult.Success(gov)
        } else {
            BackendResult.Error(BackendError.NotFound("Governorate", id))
        }
    }

    override fun getCities(governorateId: String): Flow<List<City>> =
        flowOf(EgyptLocationDataset.getCitiesByGovernorate(governorateId))

    override suspend fun getCity(id: String): BackendResult<City> {
        val city = EgyptLocationDataset.getCity(id)
        return if (city != null) {
            BackendResult.Success(city)
        } else {
            BackendResult.Error(BackendError.NotFound("City", id))
        }
    }

    override fun getDistricts(cityId: String): Flow<List<District>> =
        flowOf(EgyptLocationDataset.getDistrictsByCity(cityId))

    override suspend fun resolveLocation(locationId: String): BackendResult<Location> {
        // Return a default Cairo veterinary headquarters location if query is arbitrary
        val defaultLoc = Location(
            id = locationId,
            countryCode = "EG",
            governorateId = "CAIRO",
            cityId = "CAIRO_NASR_CITY",
            districtId = "DIST_NC_1",
            address = "Makram Ebeid St, Nasr City",
            latitude = 30.0561,
            longitude = 31.3439,
            googlePlaceId = "ChIJw_b9K1o_WBQR29k3jK9JgXg",
            formattedAddress = "Makram Ebeid St, Nasr City, Cairo Governorate, Egypt"
        )
        return BackendResult.Success(defaultLoc)
    }
}
