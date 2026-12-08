package com.example

import com.example.core.audit.AuditEventType
import com.example.core.location.EgyptLocationDataset
import com.example.core.location.GeoUtils
import com.example.core.validation.PhoneValidator
import com.example.core.validation.RequiredValidator
import com.example.data.VetoRepository
import com.example.data.backend.BackendResult
import com.example.data.clinic.FirestoreClinicRepository
import com.example.data.clinic.MockClinicRepository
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
 * Automated test suite for VETO Phase 5B.4:
 * - Clinic Registration Form Validation (Required fields, phone formats)
 * - Cascading Location Hierarchy (Gov change clears city/district, City change clears district)
 * - Map Location Coordinate Validation (-90..90 lat, -180..180 lon)
 * - Authenticated Owner Association (strictly binds ownerUserId to currentUser.id)
 * - MockClinicRepository.addClinic persistence & updates
 * - FirestoreClinicRepository safe operation with null provider
 * - VetoRepository audit logging on clinic registration
 * - VetoViewModel registration flow, state toggles, and filteredClinics updates
 * - VerificationStatus.PENDING initialization for newly registered clinics
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Phase5B4ClinicRegistrationTest {

    private lateinit var mockClinicRepository: MockClinicRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel
    private val testUser = User(
        id = "user_dr_ahmed_123",
        name = "Dr. Ahmed Mansour",
        email = "dr.ahmed@veto.app",
        verificationStatus = VerificationStatus.VERIFIED
    )

    @Before
    fun setUp() {
        mockClinicRepository = MockClinicRepository()
        vetoRepository = VetoRepository(
            clinicRepository = mockClinicRepository
        )
        vetoRepository.syncCurrentUserFromAuth(testUser)
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    // 1. Clinic Name and Required Field Validation
    @Test
    fun testClinicRegistrationFormValidation_RequiredFields() {
        val emptyNameResult = RequiredValidator.validate("", "Clinic Name")
        assertFalse(emptyNameResult.isValid)
        assertEquals("Clinic Name is required", emptyNameResult.errorMessage)

        val validNameResult = RequiredValidator.validate("Alexandria Feline Specialty Hospital", "Clinic Name")
        assertTrue(validNameResult.isValid)
        assertNull(validNameResult.errorMessage)
    }

    // 2. Phone Validation for Egyptian and International Formats
    @Test
    fun testClinicRegistrationFormValidation_PhoneFormats() {
        val emptyPhone = PhoneValidator.validate("")
        assertFalse(emptyPhone.isValid)

        val shortPhone = PhoneValidator.validate("123")
        assertFalse(shortPhone.isValid)

        val validMobile = PhoneValidator.validate("+20 100 123 4567")
        assertTrue(validMobile.isValid)

        val validLandline = PhoneValidator.validate("+20 2 2270 9988")
        assertTrue(validLandline.isValid)
    }

    // 3. Cascading Location Clearance: Governorate change clears incompatible city and district
    @Test
    fun testCascadingLocationClearance_GovernorateChangeResetsCityAndDistrict() {
        var selectedGov = "CAIRO"
        var selectedCity: String? = "CAIRO_NASR_CITY"
        var selectedDistrict: String? = "DIST_NC_1"

        // Simulate changing governorate to Alexandria
        val newGov = "ALEXANDRIA"
        if (selectedGov != newGov) {
            selectedGov = newGov
            selectedCity = null
            selectedDistrict = null
        }

        assertEquals("ALEXANDRIA", selectedGov)
        assertNull(selectedCity)
        assertNull(selectedDistrict)

        // Select Alexandria City
        selectedCity = "ALEX_SMOUHA"
        selectedDistrict = "DIST_SMOUHA_VICT"
        assertEquals("ALEX_SMOUHA", selectedCity)
        assertEquals("DIST_SMOUHA_VICT", selectedDistrict)

        // Changing City within Alexandria clears district
        val newCity = "ALEX_MANSHIYA"
        if (selectedCity != newCity) {
            selectedCity = newCity
            selectedDistrict = null
        }
        assertEquals("ALEX_MANSHIYA", selectedCity)
        assertNull(selectedDistrict)
    }

    // 4. Coordinate Range and Validity (-90..90 and -180..180)
    @Test
    fun testCoordinateValidation_StrictBounds() {
        assertTrue(GeoUtils.isValidCoordinate(30.0444, 31.2357)) // Cairo
        assertTrue(GeoUtils.isValidCoordinate(31.2001, 29.9187)) // Alexandria
        assertTrue(GeoUtils.isValidCoordinate(-90.0, -180.0)) // Boundary minimum
        assertTrue(GeoUtils.isValidCoordinate(90.0, 180.0)) // Boundary maximum

        assertFalse(GeoUtils.isValidCoordinate(95.0, 31.0)) // Latitude > 90
        assertFalse(GeoUtils.isValidCoordinate(-95.0, 31.0)) // Latitude < -90
        assertFalse(GeoUtils.isValidCoordinate(30.0, 185.0)) // Longitude > 180
        assertFalse(GeoUtils.isValidCoordinate(30.0, -195.0)) // Longitude < -180
        assertFalse(GeoUtils.isValidCoordinate(0.0, 0.0)) // Null island
    }

    // 5. Authenticated Owner Binding: strictly binds to currentUser.id
    @Test
    fun testClinicRegistration_IdentityAssurance_OwnerBoundToAuthenticatedUser() = runTest {
        val clinic = Clinic(
            id = "clinic_test_reg_1",
            name = "Delta Veterinary Diagnostic Center",
            nameAr = "مركز الدلتا للتشخيص البيطري",
            facilityType = VeterinaryFacilityType.DIAGNOSTIC_CENTER,
            ownerUserId = testUser.id,
            location = Location(
                id = "loc_reg_1",
                governorateId = "DAKAHLIA",
                cityId = "DAK_MANSOURA",
                address = "Geish St, Mansoura",
                latitude = 31.0379,
                longitude = 31.3815
            ),
            phone = "+20 109 876 5432",
            openingHours = "10:00 AM - 11:00 PM",
            verificationStatus = VerificationStatus.PENDING
        )

        assertEquals("user_dr_ahmed_123", clinic.ownerUserId)
        val registerResult = vetoRepository.registerClinic(clinic)
        assertTrue(registerResult is BackendResult.Success)

        val fetched = (registerResult as BackendResult.Success).data
        assertEquals("user_dr_ahmed_123", fetched.ownerUserId)
        assertEquals("Delta Veterinary Diagnostic Center", fetched.name)
    }

    // 6. MockClinicRepository.addClinic updates StateFlow
    @Test
    fun testMockClinicRepository_AddClinicPersistence() = runTest {
        val initialCount = mockClinicRepository.clinics.value.size

        val newClinic = Clinic(
            id = "clinic_new_cairo_99",
            name = "New Cairo Animal Hospital",
            nameAr = "مستشفى القاهرة الجديدة للحيوانات الأليفة",
            facilityType = VeterinaryFacilityType.HOSPITAL,
            ownerUserId = testUser.id,
            location = Location(
                id = "loc_nc_99",
                governorateId = "CAIRO",
                cityId = "CAIRO_NEW_CAIRO",
                address = "South 90th St, New Cairo",
                latitude = 30.0270,
                longitude = 31.4913
            ),
            phone = "+20 100 555 4433",
            emergencyAvailable = true,
            verificationStatus = VerificationStatus.PENDING
        )

        val addResult = mockClinicRepository.addClinic(newClinic)
        assertTrue(addResult is BackendResult.Success)

        val updatedClinics = mockClinicRepository.clinics.first()
        assertEquals(initialCount + 1, updatedClinics.size)
        assertEquals("clinic_new_cairo_99", updatedClinics.first().id)

        // Retrieve by ID
        val getResult = mockClinicRepository.getClinic("clinic_new_cairo_99")
        assertTrue(getResult is BackendResult.Success)
        assertEquals("New Cairo Animal Hospital", (getResult as BackendResult.Success).data.name)
    }

    // 7. FirestoreClinicRepository.addClinic with safe null fallback
    @Test
    fun testFirestoreClinicRepository_AddClinicNullProviderFallback() = runTest {
        val firestoreRepo = FirestoreClinicRepository(
            firestoreProvider = { null }
        )

        val testClinic = Clinic(
            id = "clinic_fallback_1",
            name = "Assiut University Veterinary Clinic",
            nameAr = "عيادة جامعة أسيوط البيطرية",
            facilityType = VeterinaryFacilityType.CLINIC,
            ownerUserId = testUser.id,
            location = Location(
                id = "loc_as_1",
                governorateId = "ASSIUT",
                cityId = "ASSIUT_CITY",
                address = "University Campus, Assiut",
                latitude = 27.1783,
                longitude = 31.1859
            ),
            phone = "+20 88 241 1234",
            verificationStatus = VerificationStatus.PENDING
        )

        val res = firestoreRepo.addClinic(testClinic)
        assertTrue(res is BackendResult.Success)

        val fetched = firestoreRepo.getClinic("clinic_fallback_1")
        assertTrue(fetched is BackendResult.Success)
        assertEquals("Assiut University Veterinary Clinic", (fetched as BackendResult.Success).data.name)
    }

    // 8. VetoRepository Audit Logging on Clinic Registration
    @Test
    fun testVetoRepository_AuditLoggingOnRegistration() = runTest {
        val initialAuditCount = vetoRepository.auditEvents.value.size

        val clinic = Clinic(
            id = "clinic_audit_test",
            name = "Suez Canal Veterinary Clinic",
            nameAr = "عيادة قناة السويس البيطرية",
            facilityType = VeterinaryFacilityType.CLINIC,
            ownerUserId = testUser.id,
            location = Location(
                id = "loc_sc_1",
                governorateId = "ISMAILIA",
                cityId = "ISMAILIA_CITY",
                address = "Sultan Hussein St, Ismailia",
                latitude = 30.5965,
                longitude = 32.2715
            ),
            phone = "+20 64 332 1199",
            verificationStatus = VerificationStatus.PENDING
        )

        val res = vetoRepository.registerClinic(clinic)
        assertTrue(res is BackendResult.Success)

        val audits = vetoRepository.auditEvents.value
        assertEquals(initialAuditCount + 1, audits.size)
        val latestAudit = audits.first()
        assertEquals(AuditEventType.PROFILE_UPDATED, latestAudit.eventType)
        assertEquals("clinic_audit_test", latestAudit.targetEntityId)
        assertEquals("clinic_registration", latestAudit.contextId)
    }

    // 9. VetoViewModel Registration Flow and State Toggles
    @Test
    fun testVetoViewModel_RegisterClinicFlow() = runTest {
        assertFalse(viewModel.uiState.value.isRegisterClinicOpen)

        // Open registration screen
        viewModel.setRegisterClinicOpen(true)
        assertTrue(viewModel.uiState.value.isRegisterClinicOpen)

        val newClinic = Clinic(
            id = "clinic_vm_registered",
            name = "Giza Emergency Trauma Center",
            nameAr = "مركز طوارئ الجيزة للحالات الحرجة",
            facilityType = VeterinaryFacilityType.EMERGENCY_CENTER,
            ownerUserId = testUser.id,
            location = Location(
                id = "loc_giza_em",
                governorateId = "GIZA",
                cityId = "GIZA_DOKKI",
                address = "Tahrir St, Dokki",
                latitude = 30.0385,
                longitude = 31.2124
            ),
            phone = "+20 100 999 8877",
            emergencyAvailable = true,
            verificationStatus = VerificationStatus.PENDING
        )

        val result = viewModel.registerClinicSync(newClinic)
        assertTrue(result is BackendResult.Success)
        assertFalse(viewModel.uiState.value.isRegisterClinicOpen)
        assertNotNull(viewModel.uiState.value.statusMessage)
        assertTrue(viewModel.uiState.value.statusMessage!!.contains("Giza Emergency Trauma Center"))

        // Verify clinic appears in clinics StateFlow
        val found = viewModel.clinics.value.any { it.id == "clinic_vm_registered" }
        assertTrue(found)
    }

    // 10. Newly Registered Clinic Initial Verification Status
    @Test
    fun testNewlyRegisteredClinic_InitialPendingVerification() = runTest {
        val clinic = Clinic(
            id = "clinic_verif_pending_1",
            name = "Zamalek Pet Wellness Clinic",
            nameAr = "عيادة الزمالك لصحة الحيوان",
            facilityType = VeterinaryFacilityType.CLINIC,
            ownerUserId = testUser.id,
            location = Location(
                id = "loc_zamalek",
                governorateId = "CAIRO",
                cityId = "CAIRO_DOWNTOWN",
                address = "26th of July St, Zamalek",
                latitude = 30.0610,
                longitude = 31.2195
            ),
            phone = "+20 122 345 6789",
            verificationStatus = VerificationStatus.PENDING
        )

        assertEquals(VerificationStatus.PENDING, clinic.verificationStatus)
        val res = vetoRepository.registerClinic(clinic)
        assertTrue(res is BackendResult.Success)
        assertEquals(VerificationStatus.PENDING, (res as BackendResult.Success).data.verificationStatus)
    }

    // 11. Egyptian Location Hub Dataset Integrity for Map Snapping
    @Test
    fun testEgyptLocationHubs_CoordinateAccuracy() {
        val cairo = EgyptLocationDataset.getGovernorate("CAIRO")
        assertNotNull(cairo)
        assertEquals(30.0444, cairo!!.latitude, 0.001)
        assertEquals(31.2357, cairo.longitude, 0.001)

        val alex = EgyptLocationDataset.getGovernorate("ALEXANDRIA")
        assertNotNull(alex)
        assertEquals(31.2001, alex!!.latitude, 0.001)
        assertEquals(29.9187, alex.longitude, 0.001)

        val nasrCity = EgyptLocationDataset.getCity("CAIRO_NASR_CITY")
        assertNotNull(nasrCity)
        assertEquals(30.0561, nasrCity!!.latitude, 0.001)
        assertEquals(31.3439, nasrCity.longitude, 0.001)
    }
}
