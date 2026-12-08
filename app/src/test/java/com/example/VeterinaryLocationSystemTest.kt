package com.example

import com.example.core.location.EgyptLocationDataset
import com.example.core.location.GeoUtils
import com.example.data.clinic.ClinicFilter
import com.example.data.clinic.MockClinicRepository
import com.example.data.location.MockLocationRepository
import com.example.data.remote.dto.ClinicDto
import com.example.data.remote.dto.GovernorateDto
import com.example.data.remote.dto.LocationDto
import com.example.data.remote.mappers.EntityMappers
import com.example.data.MockData
import com.example.models.*
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Comprehensive automated test suite for VETO Phase 5B.3:
 * - Egyptian governorate dataset integrity (27 governorates)
 * - City -> Governorate relationships
 * - District -> City relationships
 * - DTO bidirectional mappings
 * - Arabic & English localization presentation
 * - Filtering (Governorate, City, Facility type, Emergency, Verified, Search)
 * - Haversine distance calculations & radius filtering
 * - Malformed / invalid coordinates handling
 * - Directions URL generation (Google Maps URLs)
 * - Emergency -> nearby clinics workflow
 * - Training -> venue location workflow
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class VeterinaryLocationSystemTest {

    private lateinit var locationRepository: MockLocationRepository
    private lateinit var clinicRepository: MockClinicRepository
    private lateinit var viewModel: VetoViewModel

    @Before
    fun setUp() {
        locationRepository = MockLocationRepository()
        clinicRepository = MockClinicRepository()
        viewModel = VetoViewModel()
    }

    // 1. Governorate Dataset Integrity
    @Test
    fun testAll27GovernoratesPresentWithStableIds() = runTest {
        val govs = locationRepository.getGovernorates().first()
        assertEquals(27, govs.size)

        // Validate top representative governorates exist
        val ids = govs.map { it.id }.toSet()
        assertTrue(ids.contains("CAIRO"))
        assertTrue(ids.contains("GIZA"))
        assertTrue(ids.contains("ALEXANDRIA"))
        assertTrue(ids.contains("QALYUBIA"))
        assertTrue(ids.contains("SHARQIA"))
        assertTrue(ids.contains("DAKAHLIA"))
        assertTrue(ids.contains("ASSIUT"))
        assertTrue(ids.contains("LUXOR"))
        assertTrue(ids.contains("ASWAN"))
        assertTrue(ids.contains("RED_SEA"))
        assertTrue(ids.contains("NORTH_SINAI"))
        assertTrue(ids.contains("SOUTH_SINAI"))
        assertTrue(ids.contains("MATROUH"))

        govs.forEach { gov ->
            assertEquals("EG", gov.countryCode)
            assertTrue("Governorate ${gov.id} should have English name", gov.nameEn.isNotBlank())
            assertTrue("Governorate ${gov.id} should have Arabic name", gov.nameAr.isNotBlank())
            assertTrue("Governorate ${gov.id} latitude must be in Egypt range", gov.latitude in 22.0..32.0)
            assertTrue("Governorate ${gov.id} longitude must be in Egypt range", gov.longitude in 24.0..37.0)
        }
    }

    // 2. City -> Governorate Relationship
    @Test
    fun testCityGovernorateRelationship() = runTest {
        val cairoCities = locationRepository.getCities("CAIRO").first()
        assertTrue(cairoCities.isNotEmpty())
        cairoCities.forEach { city ->
            assertEquals("CAIRO", city.governorateId)
            assertTrue(city.nameEn.isNotBlank())
            assertTrue(city.nameAr.isNotBlank())
        }

        val gizaCities = locationRepository.getCities("GIZA").first()
        assertTrue(gizaCities.any { it.nameEn.contains("October") || it.nameEn.contains("Dokki") })

        val alexCities = locationRepository.getCities("ALEXANDRIA").first()
        assertTrue(alexCities.any { it.nameEn.contains("Smouha") })
    }

    // 3. District -> City Relationship
    @Test
    fun testDistrictCityRelationship() = runTest {
        val nasrCityDistricts = locationRepository.getDistricts("CAIRO_NASR_CITY").first()
        assertTrue(nasrCityDistricts.isNotEmpty())
        nasrCityDistricts.forEach { dist ->
            assertEquals("CAIRO_NASR_CITY", dist.cityId)
            assertTrue(dist.nameAr.isNotBlank())
        }
    }

    // 4. Location DTO Bidirectional Mapping
    @Test
    fun testLocationDtoBidirectionalMapping() {
        val domain = Location(
            id = "loc_test_1",
            countryCode = "EG",
            governorateId = "CAIRO",
            cityId = "CAIRO_MAADI",
            districtId = "DIST_MAADI_DEG",
            address = "Road 216",
            latitude = 29.9602,
            longitude = 31.2569,
            googlePlaceId = "ChIJ38L6q30XWBQRrZJ5s_m34u0",
            formattedAddress = "Road 216, Degla, Maadi, Cairo, Egypt"
        )

        val dto = EntityMappers.toDto(domain)
        assertEquals("loc_test_1", dto.id)
        assertEquals(29.9602, dto.latitude, 0.0001)
        assertEquals(31.2569, dto.longitude, 0.0001)
        assertEquals("ChIJ38L6q30XWBQRrZJ5s_m34u0", dto.googlePlaceId)

        val mappedBack = EntityMappers.toDomain(dto)
        assertEquals(domain, mappedBack)
    }

    // 5. Clinic DTO Bidirectional Mapping
    @Test
    fun testClinicDtoBidirectionalMapping() {
        val domain = Clinic(
            id = "clinic_map_test",
            name = "Test Veterinary Center",
            nameAr = "مركز بيطري تجريبي",
            description = "Surgical and emergency care",
            facilityType = VeterinaryFacilityType.HOSPITAL,
            location = Location(
                id = "loc_1",
                governorateId = "GIZA",
                cityId = "GIZA_DOKKI",
                address = "Mossadaq St",
                latitude = 30.0385,
                longitude = 31.2124
            ),
            phone = "+20 100 000 0000",
            services = listOf("Surgery", "ICU"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE),
            emergencyAvailable = true,
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.95,
            reviewCount = 25
        )

        val dto = EntityMappers.toDto(domain)
        assertEquals("HOSPITAL", dto.facilityType)
        assertEquals(true, dto.emergencyAvailable)
        assertEquals(listOf("CANINE", "FELINE"), dto.supportedSpecies)

        val mappedBack = EntityMappers.toDomain(dto)
        assertEquals(domain.id, mappedBack.id)
        assertEquals(domain.name, mappedBack.name)
        assertEquals(domain.facilityType, mappedBack.facilityType)
        assertEquals(domain.emergencyAvailable, mappedBack.emergencyAvailable)
        assertEquals(domain.supportedSpecies, mappedBack.supportedSpecies)
        assertEquals(domain.location.latitude, mappedBack.location.latitude, 0.0001)
    }

    // 6. Training Location Extension Mapping
    @Test
    fun testTrainingLocationMapping() {
        val trainer = MockData.currentUser
        val training = Training(
            id = "tr_loc_1",
            title = "Advanced Orthopedic Wet-Lab",
            trainer = trainer,
            description = "Hands-on surgical fixation",
            venueName = "Cairo Veterinary Surgical Training Academy",
            location = "Cairo, Egypt",
            locationDetail = Location(
                id = "loc_tr_1",
                governorateId = "CAIRO",
                cityId = "CAIRO_NASR_CITY",
                address = "Makram Ebeid",
                latitude = 30.0561,
                longitude = 31.3439,
                googlePlaceId = "ChIJw_b9K1o_WBQR29k3jK9JgXg"
            )
        )

        assertEquals("Cairo Veterinary Surgical Training Academy", training.venueName)
        assertNotNull(training.locationDetail)
        assertEquals(30.0561, training.locationDetail!!.latitude, 0.0001)
        assertTrue(training.locationDetail!!.hasValidCoordinates)
    }

    // 7. Arabic & English Presentation Localization
    @Test
    fun testBilingualPresentation() {
        val cairo = EgyptLocationDataset.getGovernorate("CAIRO")
        assertNotNull(cairo)
        assertEquals("Cairo", cairo!!.nameEn)
        assertEquals("القاهرة", cairo.nameAr)

        val hospital = VeterinaryFacilityType.HOSPITAL
        assertEquals("Veterinary Hospital", hospital.displayNameEn)
        assertEquals("مستشفى بيطري", hospital.displayNameAr)

        val emergencyCenter = VeterinaryFacilityType.EMERGENCY_CENTER
        assertEquals("Emergency Veterinary Facility", emergencyCenter.displayNameEn)
        assertEquals("مركز طوارئ بيطري", emergencyCenter.displayNameAr)
    }

    // 8. Governorate Filtering
    @Test
    fun testGovernorateFiltering() = runTest {
        val resultCairo = clinicRepository.getClinicsByGovernorate("CAIRO")
        assertTrue(resultCairo.isSuccess)
        val cairoClinics = (resultCairo as com.example.data.backend.BackendResult.Success).data
        assertTrue(cairoClinics.isNotEmpty())
        cairoClinics.forEach {
            assertEquals("CAIRO", it.location.governorateId)
        }

        val resultAlex = clinicRepository.getClinicsByGovernorate("ALEXANDRIA")
        assertTrue(resultAlex.isSuccess)
        val alexClinics = (resultAlex as com.example.data.backend.BackendResult.Success).data
        assertTrue(alexClinics.isNotEmpty())
        alexClinics.forEach {
            assertEquals("ALEXANDRIA", it.location.governorateId)
        }
    }

    // 9. City Filtering
    @Test
    fun testCityFiltering() = runTest {
        val result = clinicRepository.getClinicsByCity("GIZA_DOKKI")
        assertTrue(result.isSuccess)
        val dokkiClinics = (result as com.example.data.backend.BackendResult.Success).data
        assertTrue(dokkiClinics.isNotEmpty())
        dokkiClinics.forEach {
            assertEquals("GIZA_DOKKI", it.location.cityId)
        }
    }

    // 10. Hierarchical Invalidation UX (Governorate change clears City)
    @Test
    fun testHierarchicalFilterInvalidationInViewModel() {
        viewModel.selectGovernorate("CAIRO")
        viewModel.selectCity("CAIRO_NASR_CITY")
        viewModel.selectDistrict("DIST_NC_1")

        assertEquals("CAIRO", viewModel.uiState.value.selectedGovernorateId)
        assertEquals("CAIRO_NASR_CITY", viewModel.uiState.value.selectedCityId)
        assertEquals("DIST_NC_1", viewModel.uiState.value.selectedDistrictId)

        // Changing governorate must reset city and district
        viewModel.selectGovernorate("GIZA")
        assertEquals("GIZA", viewModel.uiState.value.selectedGovernorateId)
        assertNull(viewModel.uiState.value.selectedCityId)
        assertNull(viewModel.uiState.value.selectedDistrictId)
    }

    // 11. Facility Type Filtering
    @Test
    fun testFacilityTypeFiltering() = runTest {
        val result = clinicRepository.searchClinics(ClinicFilter(facilityType = VeterinaryFacilityType.HOSPITAL))
        assertTrue(result.isSuccess)
        val hospitals = (result as com.example.data.backend.BackendResult.Success).data
        assertTrue(hospitals.isNotEmpty())
        hospitals.forEach {
            assertEquals(VeterinaryFacilityType.HOSPITAL, it.facilityType)
        }
    }

    // 12. Emergency Only Filtering
    @Test
    fun testEmergencyOnlyFiltering() = runTest {
        val result = clinicRepository.getEmergencyClinics()
        assertTrue(result.isSuccess)
        val emergencies = (result as com.example.data.backend.BackendResult.Success).data
        assertTrue(emergencies.isNotEmpty())
        emergencies.forEach {
            assertTrue(it.emergencyAvailable || it.facilityType == VeterinaryFacilityType.EMERGENCY_CENTER)
        }
    }

    // 13. Search by Query (Bilingual & Services)
    @Test
    fun testSearchQuery() = runTest {
        val searchOrthopedic = clinicRepository.searchClinics(ClinicFilter(query = "Orthopedic"))
        assertTrue(searchOrthopedic.isSuccess)
        val list = (searchOrthopedic as com.example.data.backend.BackendResult.Success).data
        assertTrue(list.isNotEmpty())

        val searchArabic = clinicRepository.searchClinics(ClinicFilter(query = "المعادي"))
        assertTrue(searchArabic.isSuccess)
        val listAr = (searchArabic as com.example.data.backend.BackendResult.Success).data
        assertTrue(listAr.isNotEmpty())
    }

    // 14. Haversine Distance Calculation
    @Test
    fun testHaversineDistanceCalculation() {
        // Cairo (Tahrir) ~30.0444, 31.2357 to Giza (Dokki) ~30.0385, 31.2124 is approx ~2.3 km
        val distance = GeoUtils.calculateDistanceKm(30.0444, 31.2357, 30.0385, 31.2124)
        assertNotNull(distance)
        assertTrue("Distance between downtown Cairo and Dokki should be around 2-3km", distance!! in 2.0..3.0)

        // Cairo to Alexandria is ~180-220 km
        val cairoToAlex = GeoUtils.calculateDistanceKm(30.0444, 31.2357, 31.2001, 29.9187)
        assertNotNull(cairoToAlex)
        assertTrue("Cairo to Alex distance should be between 170km and 230km", cairoToAlex!! in 170.0..230.0)
    }

    // 15. Nearby Clinics & Radius Filtering
    @Test
    fun testNearbyRadiusFiltering() = runTest {
        // User at Dokki, Giza: 30.0385, 31.2124
        val result5km = clinicRepository.getNearbyClinics(30.0385, 31.2124, 5.0)
        assertTrue(result5km.isSuccess)
        val clinics5km = (result5km as com.example.data.backend.BackendResult.Success).data
        assertTrue(clinics5km.isNotEmpty())
        clinics5km.forEach {
            assertNotNull(it.distanceKm)
            assertTrue(it.distanceKm!! <= 5.0)
        }

        // Must be sorted ascending by distance
        val distances = clinics5km.map { it.distanceKm!! }
        assertEquals(distances, distances.sorted())
    }

    // 16. Invalid Coordinates Handling (Zero Crashes)
    @Test
    fun testInvalidCoordinatesHandledSafely() {
        assertFalse(GeoUtils.isValidCoordinate(0.0, 0.0))
        assertFalse(GeoUtils.isValidCoordinate(95.0, 31.0)) // Invalid lat > 90
        assertFalse(GeoUtils.isValidCoordinate(30.0, 190.0)) // Invalid lon > 180
        assertFalse(GeoUtils.isValidCoordinate(Double.NaN, 31.0))
        assertFalse(GeoUtils.isValidCoordinate(30.0, Double.POSITIVE_INFINITY))

        val dist = GeoUtils.calculateDistanceKm(0.0, 0.0, 30.0444, 31.2357)
        assertNull(dist)
    }

    // 17. Empty Results Handling
    @Test
    fun testEmptyResults() = runTest {
        val result = clinicRepository.searchClinics(ClinicFilter(query = "NonExistentSpecialty12345"))
        assertTrue(result.isSuccess)
        val data = (result as com.example.data.backend.BackendResult.Success).data
        assertTrue(data.isEmpty())
    }

    // 18. Google Maps Directions URL Generation
    @Test
    fun testDirectionsUrlGeneration() {
        val url = GeoUtils.generateDirectionsUrl(
            latitude = 30.0561,
            longitude = 31.3439,
            placeId = "ChIJw_b9K1o_WBQR29k3jK9JgXg"
        )
        assertTrue(url.startsWith("https://www.google.com/maps/dir/?api=1"))
        assertTrue(url.contains("destination=30.0561,31.3439"))
        assertTrue(url.contains("destination_place_id=ChIJw_b9K1o_WBQR29k3jK9JgXg"))

        // Without place ID
        val urlNoPlaceId = GeoUtils.generateDirectionsUrl(30.0385, 31.2124)
        assertTrue(urlNoPlaceId.contains("destination=30.0385,31.2124"))
        assertFalse(urlNoPlaceId.contains("destination_place_id"))
    }

    // 19. Emergency Case -> Find Nearby Facilities Workflow
    @Test
    fun testEmergencyToNearbyClinicsWorkflow() {
        assertFalse(viewModel.uiState.value.isClinicDirectoryOpen)
        assertFalse(viewModel.uiState.value.isEmergencyClinicsOnlyFilter)

        viewModel.openNearbyEmergencyClinics()

        assertTrue(viewModel.uiState.value.isClinicDirectoryOpen)
        assertTrue(viewModel.uiState.value.isEmergencyClinicsOnlyFilter)
    }

    // 20. Map Mode Toggle & Selection State
    @Test
    fun testMapModeAndSelectionState() {
        assertFalse(viewModel.uiState.value.isVeterinaryMapOpen)
        viewModel.setVeterinaryMapOpen(true)
        assertTrue(viewModel.uiState.value.isVeterinaryMapOpen)

        val demoClinic = clinicRepository.clinics.value.first()
        viewModel.setSelectedClinicForDetail(demoClinic)
        assertEquals(demoClinic, viewModel.uiState.value.selectedClinicForDetail)

        viewModel.setSelectedClinicForDetail(null)
        assertNull(viewModel.uiState.value.selectedClinicForDetail)
    }

    // 21. Google Maps Platform API Key Security and Non-Crash Failure Safety
    @Test
    fun testGoogleMapsApiKeyConfigurationAndFailureSafety() {
        // Verify BuildConfig contains MAPS_API_KEY field
        val mapsKey = com.example.BuildConfig.MAPS_API_KEY
        assertNotNull(mapsKey)
        // Key must never be hard-coded into git tracked files or empty
        assertTrue("MAPS_API_KEY must be populated or fallback default", mapsKey.isNotBlank())
        // Verify that even with missing/default key, directions URLs and coordinates remain valid
        val directionsUrl = GeoUtils.generateDirectionsUrl(30.0444, 31.2357)
        assertTrue(directionsUrl.startsWith("https://www.google.com/maps/dir/"))
    }
}
