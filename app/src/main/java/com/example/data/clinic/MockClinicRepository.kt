package com.example.data.clinic

import com.example.core.location.GeoUtils
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.models.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Realistic Egyptian veterinary demo data across Cairo, Giza, Alexandria, Delta, Upper Egypt,
 * Canal cities, and Red Sea/Sinai.
 * Explicitly marked as demo/educational records.
 */
class MockClinicRepository : ClinicRepository {

    private val demoClinics = listOf(
        Clinic(
            id = "clinic_cairo_1",
            name = "Cairo Vet Specialty Hospital & Intensive Care",
            nameAr = "مستشفى القاهرة البيطري التخصصي والعناية المركزة",
            description = "24/7 advanced multi-disciplinary veterinary trauma, surgical theater, and diagnostic imaging center.",
            facilityType = VeterinaryFacilityType.HOSPITAL,
            location = Location(
                id = "loc_cairo_1",
                governorateId = "CAIRO",
                cityId = "CAIRO_NASR_CITY",
                districtId = "DIST_NC_1",
                address = "14 Makram Ebeid St, Nasr City",
                latitude = 30.0561,
                longitude = 31.3439,
                googlePlaceId = "ChIJw_b9K1o_WBQR29k3jK9JgXg",
                formattedAddress = "14 Makram Ebeid St, Nasr City, Cairo, Egypt"
            ),
            phone = "+20 100 123 4567",
            secondaryPhone = "+20 2 2270 9988",
            website = "https://cairovet.example.com",
            services = listOf("Emergency & Critical Care", "Orthopedic Surgery", "CT / MRI Imaging", "Blood Transfusion Bank", "Internal Medicine"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE, Species.EXOTIC),
            emergencyAvailable = true,
            openingHours = "Open 24/7 (Emergency Service)",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.9,
            reviewCount = 142
        ),
        Clinic(
            id = "clinic_cairo_2",
            name = "Maadi Feline & Canine Medical Center",
            nameAr = "مركز المعادي الطبي للقطط والكلاب",
            description = "Boutique small animal medicine and dentistry with specialized feline-friendly hospitalization ward.",
            facilityType = VeterinaryFacilityType.CLINIC,
            location = Location(
                id = "loc_cairo_2",
                governorateId = "CAIRO",
                cityId = "CAIRO_MAADI",
                districtId = "DIST_MAADI_DEG",
                address = "Road 216, Degla Maadi",
                latitude = 29.9602,
                longitude = 31.2569,
                googlePlaceId = "ChIJ38L6q30XWBQRrZJ5s_m34u0",
                formattedAddress = "Road 216, Degla, Maadi, Cairo, Egypt"
            ),
            phone = "+20 102 345 6789",
            services = listOf("Preventive Medicine", "Dentistry", "Soft Tissue Surgery", "Dermatology", "Vaccinations"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE),
            emergencyAvailable = false,
            openingHours = "10:00 AM - 10:00 PM (Daily)",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.8,
            reviewCount = 89
        ),
        Clinic(
            id = "clinic_cairo_3",
            name = "New Cairo Veterinary Emergency Clinic",
            nameAr = "عيادة طوارئ القاهرة الجديدة البيطرية",
            description = "Rapid response triage and emergency care serving Fifth Settlement and surrounding areas.",
            facilityType = VeterinaryFacilityType.EMERGENCY_CENTER,
            location = Location(
                id = "loc_cairo_3",
                governorateId = "CAIRO",
                cityId = "CAIRO_NEW_CAIRO",
                districtId = "DIST_NC_5TH",
                address = "South 90th St, Fifth Settlement",
                latitude = 30.0270,
                longitude = 31.4913,
                googlePlaceId = "ChIJK0M9P10_WBQRvP5_T_4y8A",
                formattedAddress = "South 90th St, Fifth Settlement, New Cairo, Egypt"
            ),
            phone = "+20 109 888 7766",
            services = listOf("Triage & Resuscitation", "Trauma Surgery", "Oxygen Therapy", "Toxicology Management"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE),
            emergencyAvailable = true,
            openingHours = "24 Hours Emergency",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.7,
            reviewCount = 64
        ),
        Clinic(
            id = "clinic_giza_1",
            name = "Dokki Companion Animal Hospital",
            nameAr = "مستشفى الدقي للحيوانات الأليفة",
            description = "State-of-the-art veterinary clinic equipped with digital radiography, ultrasound, and dedicated sterile surgical suite.",
            facilityType = VeterinaryFacilityType.HOSPITAL,
            location = Location(
                id = "loc_giza_1",
                governorateId = "GIZA",
                cityId = "GIZA_DOKKI",
                districtId = "DIST_DOKKI_MOSS",
                address = "22 Mossadaq St, Dokki",
                latitude = 30.0385,
                longitude = 31.2124,
                googlePlaceId = "ChIJrS3hFhEZWBQRGv66Yk36_7s",
                formattedAddress = "22 Mossadaq St, Dokki, Giza, Egypt"
            ),
            phone = "+20 111 987 6543",
            services = listOf("Emergency 24/7", "Soft Tissue Surgery", "Digital Radiography", "Cardiology", "In-House Lab"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE, Species.AVIAN),
            emergencyAvailable = true,
            openingHours = "24/7 Emergency Care",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.85,
            reviewCount = 110
        ),
        Clinic(
            id = "clinic_giza_2",
            name = "Zayed & 6th October Veterinary Specialist Center",
            nameAr = "مركز زايد وأكتوبر البيطري التخصصي",
            description = "Specialized surgical, laparoscopic, and neurological referral hospital for West Cairo and Giza.",
            facilityType = VeterinaryFacilityType.CLINIC,
            location = Location(
                id = "loc_giza_2",
                governorateId = "GIZA",
                cityId = "GIZA_SHEIKH_ZAYED",
                address = "Central Spine, Sheikh Zayed City",
                latitude = 30.0463,
                longitude = 30.9859,
                googlePlaceId = "ChIJl9p41a8bWBQR1vQ3u_mN7v4",
                formattedAddress = "Central Spine, Sheikh Zayed, Giza, Egypt"
            ),
            phone = "+20 122 334 4556",
            services = listOf("Endoscopy & Laparoscopy", "Ophthalmology", "Orthopedics", "Rehabilitation & Physio"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE, Species.EXOTIC),
            emergencyAvailable = false,
            openingHours = "9:00 AM - 11:00 PM",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.9,
            reviewCount = 95
        ),
        Clinic(
            id = "clinic_alex_1",
            name = "Alexandria Mediterranean Veterinary Hospital",
            nameAr = "مستشفى الإسكندرية للبحر المتوسط البيطري",
            description = "Leading coastal emergency and trauma referral hospital in Smouha with 24/7 ICU and intensive care monitoring.",
            facilityType = VeterinaryFacilityType.HOSPITAL,
            location = Location(
                id = "loc_alex_1",
                governorateId = "ALEXANDRIA",
                cityId = "ALEX_SMOUHA",
                districtId = "DIST_SMOUHA_VICT",
                address = "Victor Emmanuel Sq, Smouha",
                latitude = 31.2156,
                longitude = 29.9553,
                googlePlaceId = "ChIJF8n96y82_BQR8k4_sL637_M",
                formattedAddress = "Victor Emmanuel Square, Smouha, Alexandria, Egypt"
            ),
            phone = "+20 100 555 4433",
            secondaryPhone = "+20 3 425 6677",
            services = listOf("24/7 Emergency", "Critical Care", "Surgical Theater", "Diagnostic Ultrasound", "Canine Blood Bank"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE, Species.EXOTIC),
            emergencyAvailable = true,
            openingHours = "Open 24 Hours",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.92,
            reviewCount = 178
        ),
        Clinic(
            id = "clinic_alex_2",
            name = "Loran Animal Care & Wellness Clinic",
            nameAr = "عيادة لوران لرعاية الحيوانات الأليفة",
            description = "Family veterinary practice dedicated to high quality preventive medicine, vaccinations, and grooming hygiene.",
            facilityType = VeterinaryFacilityType.CLINIC,
            location = Location(
                id = "loc_alex_2",
                governorateId = "ALEXANDRIA",
                cityId = "ALEX_LORAN",
                address = "Abou Kir St, Loran",
                latitude = 31.2483,
                longitude = 29.9727,
                formattedAddress = "Abou Kir St, Loran, Alexandria, Egypt"
            ),
            phone = "+20 114 777 8899",
            services = listOf("General Consultations", "Microchipping", "Dental Scaling", "Spay / Neuter Surgery"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE),
            emergencyAvailable = false,
            openingHours = "11:00 AM - 10:00 PM",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.75,
            reviewCount = 52
        ),
        Clinic(
            id = "clinic_dak_1",
            name = "Mansoura University Veterinary Diagnostic & Care Center",
            nameAr = "مركز المنصورة للتشخيص والرعاية البيطرية",
            description = "Advanced Delta referral practice providing clinical diagnostics, livestock and companion animal emergency consults.",
            facilityType = VeterinaryFacilityType.DIAGNOSTIC_CENTER,
            location = Location(
                id = "loc_dak_1",
                governorateId = "DAKAHLIA",
                cityId = "DAK_MANSOURA",
                address = "Gomhoria St, Mansoura",
                latitude = 31.0379,
                longitude = 31.3815,
                formattedAddress = "Gomhoria St, Mansoura, Dakahlia, Egypt"
            ),
            phone = "+20 106 112 2334",
            services = listOf("Diagnostic Lab & Pathology", "Equine & Bovine Consultations", "Soft Tissue Surgery", "Emergency Triage"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE, Species.BOVINE, Species.EQUINE),
            emergencyAvailable = true,
            openingHours = "8:00 AM - Midnight (Emergency On-Call)",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.88,
            reviewCount = 76
        ),
        Clinic(
            id = "clinic_ghar_1",
            name = "Tanta Central Veterinary Clinic",
            nameAr = "عيادة طنطا المركزية البيطرية",
            description = "Comprehensive Delta clinic providing companion animal surgery, herd health advisory, and farm visits.",
            facilityType = VeterinaryFacilityType.CLINIC,
            location = Location(
                id = "loc_ghar_1",
                governorateId = "GHARBIA",
                cityId = "GHAR_TANTA",
                address = "El Geish St, Tanta",
                latitude = 30.7865,
                longitude = 31.0004,
                formattedAddress = "El Geish St, Tanta, Gharbia, Egypt"
            ),
            phone = "+20 120 445 5667",
            services = listOf("Vaccinations", "Surgery", "Livestock Veterinary Care", "Emergency"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE, Species.BOVINE),
            emergencyAvailable = false,
            openingHours = "9:00 AM - 9:00 PM",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.7,
            reviewCount = 43
        ),
        Clinic(
            id = "clinic_red_1",
            name = "Red Sea Veterinary & Marine Animal Emergency Clinic",
            nameAr = "عيادة البحر الأحمر للطوارئ البيطرية ورعاية الحيوانات",
            description = "Hurghada companion and wildlife veterinary station with multi-language emergency support (Arabic, English, German).",
            facilityType = VeterinaryFacilityType.EMERGENCY_CENTER,
            location = Location(
                id = "loc_red_1",
                governorateId = "RED_SEA",
                cityId = "RED_HURGHADA",
                address = "Sheraton Road, Hurghada",
                latitude = 27.2579,
                longitude = 33.8116,
                formattedAddress = "Sheraton Road, Hurghada, Red Sea Governorate, Egypt"
            ),
            phone = "+20 101 223 3445",
            services = listOf("Emergency 24/7", "Trauma & Wounds", "Pet Travel Certificates", "Surgeries"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE, Species.EXOTIC),
            emergencyAvailable = true,
            openingHours = "24/7 Emergency",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.95,
            reviewCount = 68
        ),
        Clinic(
            id = "clinic_assiut_1",
            name = "Upper Egypt Veterinary Specialty Hospital",
            nameAr = "مستشفى صعيد مصر التخصصي البيطري",
            description = "Tertiary referral facility in Assiut serving Upper Egypt governorates with advanced surgical and livestock medicine.",
            facilityType = VeterinaryFacilityType.HOSPITAL,
            location = Location(
                id = "loc_ass_1",
                governorateId = "ASSIUT",
                cityId = "ASS_CITY",
                address = "University St, Assiut",
                latitude = 27.1783,
                longitude = 31.1859,
                formattedAddress = "University St, Assiut Governorate, Egypt"
            ),
            phone = "+20 109 334 4556",
            services = listOf("Large Animal Hospital", "Companion Animal Surgery", "Emergency ICU", "Field Ambulatory Unit"),
            supportedSpecies = listOf(Species.CANINE, Species.FELINE, Species.BOVINE, Species.EQUINE, Species.OVINE),
            emergencyAvailable = true,
            openingHours = "Open 24/7",
            verificationStatus = VerificationStatus.VERIFIED,
            rating = 4.82,
            reviewCount = 88
        )
    )

    private val _clinics = MutableStateFlow(demoClinics)
    override val clinics: StateFlow<List<Clinic>> = _clinics.asStateFlow()

    override fun observeClinics(): Flow<List<Clinic>> = clinics

    override suspend fun getClinics(): BackendResult<List<Clinic>> =
        BackendResult.Success(_clinics.value)

    override suspend fun getClinic(id: String): BackendResult<Clinic> {
        val clinic = _clinics.value.firstOrNull { it.id == id }
        return if (clinic != null) {
            BackendResult.Success(clinic)
        } else {
            BackendResult.Error(BackendError.NotFound("Clinic", id))
        }
    }

    override suspend fun getClinicsByGovernorate(governorateId: String): BackendResult<List<Clinic>> {
        val filtered = _clinics.value.filter {
            it.location.governorateId.equals(governorateId, ignoreCase = true)
        }
        return BackendResult.Success(filtered)
    }

    override suspend fun getClinicsByCity(cityId: String): BackendResult<List<Clinic>> {
        val filtered = _clinics.value.filter {
            it.location.cityId.equals(cityId, ignoreCase = true)
        }
        return BackendResult.Success(filtered)
    }

    override suspend fun getNearbyClinics(
        latitude: Double,
        longitude: Double,
        radiusKm: Double
    ): BackendResult<List<Clinic>> {
        if (!GeoUtils.isValidCoordinate(latitude, longitude)) {
            return BackendResult.Success(emptyList())
        }

        val enriched = _clinics.value.mapNotNull { clinic ->
            val dist = GeoUtils.calculateDistanceToClinic(latitude, longitude, clinic)
            if (dist != null && dist <= radiusKm) {
                clinic.copy(distanceKm = dist)
            } else null
        }.sortedBy { it.distanceKm }

        return BackendResult.Success(enriched)
    }

    override suspend fun getEmergencyClinics(
        latitude: Double?,
        longitude: Double?,
        radiusKm: Double?
    ): BackendResult<List<Clinic>> {
        val emergencyFacilities = _clinics.value.filter {
            it.emergencyAvailable || it.facilityType == VeterinaryFacilityType.EMERGENCY_CENTER
        }

        val result = if (latitude != null && longitude != null && GeoUtils.isValidCoordinate(latitude, longitude)) {
            emergencyFacilities.map { clinic ->
                val dist = GeoUtils.calculateDistanceToClinic(latitude, longitude, clinic)
                clinic.copy(distanceKm = dist)
            }.let { list ->
                if (radiusKm != null) list.filter { (it.distanceKm ?: Double.MAX_VALUE) <= radiusKm }
                else list
            }.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
        } else {
            emergencyFacilities
        }

        return BackendResult.Success(result)
    }

    override suspend fun searchClinics(filter: ClinicFilter): BackendResult<List<Clinic>> {
        val userLat = filter.userLatitude
        val userLon = filter.userLongitude
        val hasUserLocation = userLat != null && userLon != null && GeoUtils.isValidCoordinate(userLat, userLon)

        val filtered = _clinics.value.filter { clinic ->
            val matchesQuery = filter.query.isBlank() ||
                    clinic.name.contains(filter.query, ignoreCase = true) ||
                    clinic.nameAr.contains(filter.query, ignoreCase = true) ||
                    clinic.description.contains(filter.query, ignoreCase = true) ||
                    clinic.services.any { it.contains(filter.query, ignoreCase = true) }

            val matchesGov = filter.governorateId.isNullOrBlank() ||
                    clinic.location.governorateId.equals(filter.governorateId, ignoreCase = true)

            val matchesCity = filter.cityId.isNullOrBlank() ||
                    clinic.location.cityId.equals(filter.cityId, ignoreCase = true)

            val matchesType = filter.facilityType == null || clinic.facilityType == filter.facilityType

            val matchesEmergency = !filter.emergencyOnly || clinic.emergencyAvailable || clinic.facilityType == VeterinaryFacilityType.EMERGENCY_CENTER

            val matchesVerified = !filter.verifiedOnly || clinic.verificationStatus == VerificationStatus.VERIFIED

            val matchesSpecies = filter.speciesFilter == null || clinic.supportedSpecies.contains(filter.speciesFilter)

            val matchesService = filter.serviceFilter.isNullOrBlank() ||
                    clinic.services.any { it.contains(filter.serviceFilter, ignoreCase = true) }

            matchesQuery && matchesGov && matchesCity && matchesType && matchesEmergency && matchesVerified && matchesSpecies && matchesService
        }.map { clinic ->
            if (hasUserLocation) {
                val dist = GeoUtils.calculateDistanceToClinic(userLat!!, userLon!!, clinic)
                clinic.copy(distanceKm = dist)
            } else {
                clinic
            }
        }.filter { clinic ->
            if (hasUserLocation && filter.maxRadiusKm != null) {
                (clinic.distanceKm ?: Double.MAX_VALUE) <= filter.maxRadiusKm
            } else {
                true
            }
        }.sortedWith(compareBy<Clinic> { it.distanceKm ?: Double.MAX_VALUE }
            .thenByDescending { it.verificationStatus == VerificationStatus.VERIFIED }
            .thenByDescending { it.emergencyAvailable }
            .thenByDescending { it.rating }
        )

        return BackendResult.Success(filtered)
    }

    override suspend fun addClinic(clinic: Clinic): BackendResult<Clinic> {
        _clinics.value = listOf(clinic) + _clinics.value.filterNot { it.id == clinic.id }
        return BackendResult.Success(clinic)
    }
}
