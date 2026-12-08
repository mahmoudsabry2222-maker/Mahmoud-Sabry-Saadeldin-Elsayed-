package com.example.data.training

import com.example.core.location.GeoUtils
import com.example.core.validation.TrainingEnrollmentValidator
import com.example.data.MockData
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.backend.CmeProgressMutationOutcome
import com.example.data.backend.CmeProgressUpdateRequest
import com.example.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockTrainingRepository : TrainingRepository {

    private val _trainings = MutableStateFlow(createInitialTrainings())
    override val trainings: StateFlow<List<Training>> = _trainings.asStateFlow()

    private val _enrolledTrainingIds = MutableStateFlow<Set<String>>(setOf("train_2"))
    override val enrolledTrainingIds: StateFlow<Set<String>> = _enrolledTrainingIds.asStateFlow()

    private val _savedTrainingIds = MutableStateFlow<Set<String>>(setOf("train_1", "train_3"))
    override val savedTrainingIds: StateFlow<Set<String>> = _savedTrainingIds.asStateFlow()

    private val _certificates = MutableStateFlow<List<CmeCertificate>>(listOf(
        CmeCertificate(
            certificateId = "cert_veto_9821",
            trainingId = "train_prev_1",
            userId = "usr_current",
            certificateTitle = "Principles of Small Animal Fracture Management (AO Vet)",
            recipientName = "Dr. Mahmoud Behary",
            issueDate = "Jan 18, 2026",
            cpdPoints = 16,
            verificationCode = "VETO-CPD-2026-8819X",
            issuingOrganization = "VETO Continuing Veterinary Education Board",
            specialty = "Orthopedic Surgery"
        ),
        CmeCertificate(
            certificateId = "cert_veto_9822",
            trainingId = "train_prev_2",
            userId = "usr_current",
            certificateTitle = "Canine Blood Transfusion & Critical Care Fluid Therapy",
            recipientName = "Dr. Mahmoud Behary",
            issueDate = "May 04, 2026",
            cpdPoints = 8,
            verificationCode = "VETO-CPD-2026-4412B",
            issuingOrganization = "Emergency & Critical Care Veterinary Society",
            specialty = "Emergency & Critical Care"
        )
    ))

    private val _cmeProgress = MutableStateFlow(
        CmeProgress(
            totalCpdPoints = 24,
            completedTrainingsCount = 2,
            completedClinicalCasesCount = 5,
            certificates = _certificates.value,
            learningMinutes = 720,
            currentStreakDays = 6,
            longestStreakDays = 14,
            targetAnnualPoints = 30
        )
    )
    override val cmeProgress: StateFlow<CmeProgress> = _cmeProgress.asStateFlow()

    override fun getTraining(id: String): Training? {
        return _trainings.value.find { it.id == id }
    }

    override fun enrollInTraining(trainingId: String, user: User): Boolean {
        val training = getTraining(trainingId) ?: return false
        val isAlreadyEnrolled = _enrolledTrainingIds.value.contains(trainingId)
        val validation = TrainingEnrollmentValidator.validateEnrollment(training, isAlreadyEnrolled)
        if (!validation.isValid) return false

        _enrolledTrainingIds.value = _enrolledTrainingIds.value + trainingId
        _trainings.value = _trainings.value.map { item ->
            if (item.id == trainingId) {
                val newSeatsLeft = (item.seatsLeft - 1).coerceAtLeast(0)
                item.copy(
                    isBooked = true,
                    seatsLeft = newSeatsLeft,
                    seatsReserved = item.seatsTotal - newSeatsLeft
                )
            } else item
        }
        return true
    }

    override fun cancelEnrollment(trainingId: String, userId: String): Boolean {
        if (!_enrolledTrainingIds.value.contains(trainingId)) return false

        _enrolledTrainingIds.value = _enrolledTrainingIds.value - trainingId
        _trainings.value = _trainings.value.map { item ->
            if (item.id == trainingId) {
                val newSeatsLeft = (item.seatsLeft + 1).coerceAtMost(item.seatsTotal)
                item.copy(
                    isBooked = false,
                    seatsLeft = newSeatsLeft,
                    seatsReserved = item.seatsTotal - newSeatsLeft
                )
            } else item
        }
        return true
    }

    override fun completeTraining(trainingId: String, user: User): CmeCertificate? {
        val training = getTraining(trainingId) ?: return null

        val certificate = CmeCertificate(
            certificateId = "cert_${UUID.randomUUID().toString().take(8)}",
            trainingId = training.id,
            userId = user.id,
            certificateTitle = training.title,
            recipientName = user.name,
            issueDate = "Today",
            cpdPoints = training.cpdPoints,
            verificationCode = "VETO-CPD-2026-${(1000..9999).random()}K",
            issuingOrganization = training.organization,
            specialty = training.specialty
        )

        _certificates.value = listOf(certificate) + _certificates.value
        _trainings.value = _trainings.value.map { item ->
            if (item.id == trainingId) item.copy(isCompleted = true) else item
        }

        addCpdPoints(training.cpdPoints, "Completed Training: ${training.title}")
        return certificate
    }

    override fun toggleSaveTraining(trainingId: String) {
        val currentlySaved = _savedTrainingIds.value.contains(trainingId)
        if (currentlySaved) {
            _savedTrainingIds.value = _savedTrainingIds.value - trainingId
        } else {
            _savedTrainingIds.value = _savedTrainingIds.value + trainingId
        }

        _trainings.value = _trainings.value.map { item ->
            if (item.id == trainingId) {
                item.copy(isSaved = !currentlySaved)
            } else item
        }
    }

    override fun addCpdPoints(points: Int, reason: String) {
        val current = _cmeProgress.value
        val updatedCerts = _certificates.value
        _cmeProgress.value = current.copy(
            totalCpdPoints = current.totalCpdPoints + points,
            completedTrainingsCount = current.completedTrainingsCount + 1,
            certificates = updatedCerts
        )
    }

    override fun addCertificate(certificate: CmeCertificate) {
        _certificates.value = listOf(certificate) + _certificates.value
        val current = _cmeProgress.value
        _cmeProgress.value = current.copy(
            certificates = _certificates.value
        )
    }

    override fun incrementLearningMinutes(minutes: Int) {
        val current = _cmeProgress.value
        _cmeProgress.value = current.copy(
            learningMinutes = current.learningMinutes + minutes
        )
    }

    override fun getCertificate(certificateId: String): CmeCertificate? {
        return _certificates.value.find { it.certificateId == certificateId }
    }

    override suspend fun addTraining(training: Training): BackendResult<Training> {
        val assignedId = if (training.id.isBlank()) "train_${UUID.randomUUID().toString().take(8)}" else training.id
        val finalTraining = training.copy(id = assignedId)
        _trainings.value = listOf(finalTraining) + _trainings.value
        return BackendResult.Success(finalTraining)
    }

    override suspend fun searchTrainings(filter: TrainingFilter): List<Training> {
        return _trainings.value.mapNotNull { item ->
            // Text search
            if (filter.query.isNotBlank()) {
                val q = filter.query.trim()
                val matchesText = item.title.contains(q, ignoreCase = true) ||
                    item.titleAr.contains(q, ignoreCase = true) ||
                    item.description.contains(q, ignoreCase = true) ||
                    item.specialty.contains(q, ignoreCase = true) ||
                    item.organization.contains(q, ignoreCase = true)
                if (!matchesText) return@mapNotNull null
            }

            // Category filter
            if (filter.category != TrainingCategory.ALL && item.category != filter.category) {
                return@mapNotNull null
            }

            // Specialty filter
            if (!filter.specialty.isNullOrBlank() && !item.specialty.contains(filter.specialty, ignoreCase = true)) {
                return@mapNotNull null
            }

            // Format filter (IN_PERSON, ONLINE, HYBRID)
            if (filter.format != null && item.format != filter.format) {
                return@mapNotNull null
            }

            // Administrative location filters (for in-person and hybrid sessions)
            if (!filter.governorateId.isNullOrBlank()) {
                if (item.format == TrainingFormat.ONLINE) {
                    if (item.locationDetail?.governorateId != filter.governorateId) return@mapNotNull null
                } else if (item.locationDetail?.governorateId != filter.governorateId) {
                    return@mapNotNull null
                }
            }
            if (!filter.cityId.isNullOrBlank()) {
                if (item.locationDetail?.cityId != filter.cityId) return@mapNotNull null
            }

            // Free only
            if (filter.freeOnly && item.price > 0.0) {
                return@mapNotNull null
            }

            // Available seats only
            if (filter.availableSeatsOnly && item.seatsLeft <= 0) {
                return@mapNotNull null
            }

            // Approved only
            if (filter.approvedOnly && item.approvalStatus != TrainingApprovalStatus.APPROVED) {
                return@mapNotNull null
            }

            // Location coordinates & distance
            val distance = if (filter.userLatitude != null && filter.userLongitude != null &&
                item.locationDetail?.hasValidCoordinates == true
            ) {
                GeoUtils.calculateDistanceKm(
                    filter.userLatitude,
                    filter.userLongitude,
                    item.locationDetail.latitude,
                    item.locationDetail.longitude
                )
            } else null

            // Max radius filter:
            // Online courses must NOT be excluded by distance radius
            if (filter.maxRadiusKm != null) {
                val isOnline = item.format == TrainingFormat.ONLINE
                if (!isOnline && (distance == null || distance > filter.maxRadiusKm)) {
                    return@mapNotNull null
                }
            }

            item.copy(distanceKm = distance)
        }.sortedWith(
            compareBy<Training> { it.distanceKm ?: Double.MAX_VALUE }
                .thenByDescending { it.rating }
        )
    }

    override suspend fun enrollInTrainingSecure(trainingId: String, user: User): BackendResult<TrainingEnrollment> {
        if (_enrolledTrainingIds.value.contains(trainingId)) {
            return BackendResult.Error(BackendError.ValidationError(mapOf("enrollment" to "You are already enrolled in this training session")))
        }

        val training = getTraining(trainingId)
            ?: return BackendResult.Error(BackendError.NotFound("Training", trainingId))

        if (training.seatsLeft <= 0) {
            return BackendResult.Error(BackendError.ValidationError(mapOf("seats" to "This training session is fully booked")))
        }

        if (training.status == TrainingStatus.CANCELLED) {
            return BackendResult.Error(BackendError.ValidationError(mapOf("status" to "This training session has been cancelled")))
        }

        _enrolledTrainingIds.value = _enrolledTrainingIds.value + trainingId
        _trainings.value = _trainings.value.map { item ->
            if (item.id == trainingId) {
                val newSeatsLeft = (item.seatsLeft - 1).coerceAtLeast(0)
                item.copy(
                    isBooked = true,
                    seatsLeft = newSeatsLeft,
                    seatsReserved = item.seatsTotal - newSeatsLeft
                )
            } else item
        }

        val enrollment = TrainingEnrollment(
            id = "enroll_${UUID.randomUUID().toString().take(8)}",
            trainingId = trainingId,
            userId = user.id,
            userName = user.name,
            userEmail = user.email,
            status = TrainingEnrollmentStatus.CONFIRMED,
            timestamp = System.currentTimeMillis()
        )
        return BackendResult.Success(enrollment)
    }

    override suspend fun approveTraining(trainingId: String, adminUser: User): BackendResult<Training> {
        val isAuthorized = adminUser.userType == UserType.SPECIALIST ||
            adminUser.userType == UserType.TRAINER ||
            adminUser.verificationStatus == VerificationStatus.VERIFIED

        if (!isAuthorized) {
            return BackendResult.Error(
                BackendError.PermissionDenied(
                    action = "approveTraining",
                    requiredRole = "SPECIALIST, TRAINER, or VERIFIED"
                )
            )
        }

        val training = getTraining(trainingId)
            ?: return BackendResult.Error(BackendError.NotFound("Training", trainingId))

        // Application-level self-approval prevention: An independent reviewer must approve
        val isSelfApproval = (training.providerUserId != null && training.providerUserId == adminUser.id) ||
            training.trainer.id == adminUser.id
        if (isSelfApproval) {
            return BackendResult.Error(
                BackendError.PermissionDenied(
                    action = "approveTraining",
                    message = "Self-approval is prohibited. An independent reviewer must approve this training session."
                )
            )
        }

        val updated = training.copy(approvalStatus = TrainingApprovalStatus.APPROVED)
        _trainings.value = _trainings.value.map {
            if (it.id == trainingId) updated else it
        }
        return BackendResult.Success(updated)
    }

    override suspend fun completeTrainingSecure(
        trainingId: String,
        user: User,
        completionConfirmed: Boolean
    ): BackendResult<CmeCertificate> {
        if (!completionConfirmed) {
            return BackendResult.Error(
                BackendError.ValidationError(mapOf("completion" to "Training completion criteria not satisfied"))
            )
        }
        val training = getTraining(trainingId)
            ?: return BackendResult.Error(BackendError.NotFound("Training", trainingId))
        if (!_enrolledTrainingIds.value.contains(trainingId)) {
            return BackendResult.Error(
                BackendError.ValidationError(mapOf("enrollment" to "Confirmed enrollment is required before completion"))
            )
        }
        if (training.isCompleted || _certificates.value.any { it.trainingId == trainingId && it.userId == user.id }) {
            return BackendResult.Error(
                BackendError.ValidationError(mapOf("completion" to "Training course already completed"))
            )
        }
        val cert = completeTraining(trainingId, user)
            ?: return BackendResult.Error(BackendError.UnknownError("Unable to complete training"))
        return BackendResult.Success(cert)
    }

    override suspend fun updateCmeProgressSecure(
        request: CmeProgressUpdateRequest
    ): BackendResult<CmeProgressMutationOutcome> {
        val current = _cmeProgress.value
        return when (request) {
            is CmeProgressUpdateRequest.UpdateAnnualGoal -> {
                if (request.targetAnnualPoints !in 5..200) {
                    BackendResult.Error(BackendError.ValidationError(mapOf("goal" to "Target annual points must be between 5 and 200")))
                } else {
                    val updated = current.copy(targetAnnualPoints = request.targetAnnualPoints)
                    _cmeProgress.value = updated
                    BackendResult.Success(CmeProgressMutationOutcome(updated))
                }
            }
            is CmeProgressUpdateRequest.RecordStudyMinutes -> {
                if (request.minutes !in 1..180) {
                    BackendResult.Error(BackendError.ValidationError(mapOf("minutes" to "Study minutes must be between 1 and 180")))
                } else {
                    incrementLearningMinutes(request.minutes)
                    BackendResult.Success(CmeProgressMutationOutcome(_cmeProgress.value))
                }
            }
            is CmeProgressUpdateRequest.CompleteClinicalCase -> {
                BackendResult.Success(CmeProgressMutationOutcome(_cmeProgress.value))
            }
        }
    }

    companion object {
        fun createInitialTrainings(): List<Training> {
            return listOf(
                Training(
                    id = "train_1",
                    title = "Advanced Small Animal Laparoscopy & Minimally Invasive Surgery Workshop",
                    trainer = MockData.currentUser,
                    description = "Intensive 3-day practical wet-lab workshop covering laparoscopic ovariectomy, gastropexy, liver biopsy, cryptorchidectomy, and cystoscopy in dogs and cats. Each participant operates their own surgical tower with real-time HD camera telemetry.",
                    category = TrainingCategory.SURGERY,
                    location = "Veto Surgical Skills Training Center, Cairo",
                    isOnline = false,
                    duration = "3 Days (24 CPD Hours)",
                    seatsTotal = 14,
                    seatsLeft = 3,
                    seatsReserved = 11,
                    price = 650.0,
                    currency = "EGP",
                    startDate = "Sep 15, 2026",
                    endDate = "Sep 17, 2026",
                    requirements = listOf(
                        "Valid Veterinary Degree (DVM/BVM)",
                        "Minimum 1 year general surgical experience",
                        "Basic knowledge of abdominal surgical anatomy"
                    ),
                    learningObjectives = listOf(
                        "Safely establish pneumoperitoneum with Veress needle and Hasson technique",
                        "Perform 2-port laparoscopic ovariectomy with bipolar vessel sealing devices",
                        "Master extracorporeal and intracorporeal endoscopic knot tying",
                        "Troubleshoot laparoscopic equipment and manage intraoperative bleeding"
                    ),
                    certificateAvailable = true,
                    cpdPoints = 24,
                    rating = 4.95,
                    reviewsCount = 42,
                    isBooked = false,
                    isSaved = true,
                    instructorProfessionalTitle = "Veterinary Surgeon & Clinic Director",
                    specialty = "Small Animal Soft Tissue & Orthopedic Surgery",
                    species = Species.CANINE,
                    trainingType = TrainingType.WET_LAB,
                    difficulty = TrainingDifficulty.ADVANCED,
                    status = TrainingStatus.UPCOMING,
                    accreditationStatus = "Accredited by WSAVA & FECAVA",
                    organization = "VETO Veterinary Surgical Institute",
                    tags = listOf("Surgery", "Laparoscopy", "WetLab", "MinimallyInvasive")
                ),
                Training(
                    id = "train_2",
                    title = "Emergency Abdominal & Thoracic Ultrasound (AFAST / TFAST / VetBLUE) Masterclass",
                    trainer = MockData.drSara,
                    description = "Master point-of-care ultrasound (POCUS) in trauma and critical emergencies. Learn targeted quadrant scanning for free fluid, pneumothorax, pulmonary edema (B-lines), and gallbladder halo sign with high-resolution Doppler clips.",
                    category = TrainingCategory.EMERGENCY,
                    location = "Live Online Masterclass + Virtual Simulator",
                    isOnline = true,
                    duration = "2 Weeks (8 Live Sessions)",
                    seatsTotal = 30,
                    seatsLeft = 8,
                    seatsReserved = 22,
                    price = 220.0,
                    currency = "EGP",
                    startDate = "Oct 02, 2026",
                    endDate = "Oct 16, 2026",
                    requirements = listOf(
                        "Veterinary students in final years, interns, or practicing clinicians",
                        "Basic ultrasound knobology familiarity"
                    ),
                    learningObjectives = listOf(
                        "Execute complete 4-quadrant AFAST scan within 3 minutes",
                        "Identify slide sign, glide sign, and lung points for pneumothorax",
                        "Perform US-guided abdominocentesis and pericardiocentesis safely"
                    ),
                    certificateAvailable = true,
                    cpdPoints = 16,
                    rating = 4.88,
                    reviewsCount = 67,
                    isBooked = true,
                    isSaved = false,
                    instructorProfessionalTitle = "Head of Internal Medicine & Diagnostic Imaging",
                    specialty = "Feline Medicine & Doppler Ultrasonography",
                    species = Species.FELINE,
                    trainingType = TrainingType.WEBINAR,
                    difficulty = TrainingDifficulty.INTERMEDIATE,
                    status = TrainingStatus.UPCOMING,
                    accreditationStatus = "Accredited (EVECCS Guidelines Compliant)",
                    organization = "VETO Critical Care Imaging Academy",
                    tags = listOf("Emergency", "Ultrasound", "POCUS", "Radiology")
                ),
                Training(
                    id = "train_3",
                    title = "Equine Lameness Diagnostic Anesthesia & Intra-Articular Injections Protocol",
                    trainer = MockData.drAhmed,
                    description = "Hands-on masterclass on equine diagnostic nerve blocks (palmar digital, abaxial sesamoid, low 4-point) and intra-articular therapies (PRP, IRAP, and stem cell injection techniques) on live sport horses.",
                    category = TrainingCategory.EQUINE,
                    location = "Al-Fursan Equine Clinic Wet Lab, Giza",
                    isOnline = false,
                    duration = "2 Days (16 CPD Hours)",
                    seatsTotal = 10,
                    seatsLeft = 2,
                    seatsReserved = 8,
                    price = 480.0,
                    currency = "EGP",
                    startDate = "Oct 20, 2026",
                    endDate = "Oct 21, 2026",
                    requirements = listOf(
                        "Veterinarians with interest in equine sports medicine and lameness"
                    ),
                    learningObjectives = listOf(
                        "Accurately interpret dynamic flexion tests and gait asymmetry",
                        "Perform sterile perineural and intra-synovial local anesthetic blocks",
                        "Avoid critical anatomical pitfalls and synovial sepsis"
                    ),
                    certificateAvailable = true,
                    cpdPoints = 16,
                    rating = 4.98,
                    reviewsCount = 35,
                    isBooked = false,
                    isSaved = true,
                    instructorProfessionalTitle = "Equine Sports Medicine & Surgery Consultant",
                    specialty = "Equine Lameness & Colic Surgery",
                    species = Species.EQUINE,
                    trainingType = TrainingType.WET_LAB,
                    difficulty = TrainingDifficulty.EXPERT,
                    status = TrainingStatus.UPCOMING,
                    accreditationStatus = "Accredited (WEVA / British Equine Veterinary Standards)",
                    organization = "Al-Fursan Equine Academy",
                    tags = listOf("Equine", "Lameness", "Anesthesia", "JointInjections")
                ),
                Training(
                    id = "train_4",
                    title = "Veterinary Dentistry: Canine & Feline Surgical Extractions & Flap Techniques",
                    trainer = MockData.currentUser,
                    description = "Practical step-by-step masterclass on dental radiology interpretation, crown sectioning, mucoperiosteal flap design, alveolar bone buccal ostectomy, and tension-free closure.",
                    category = TrainingCategory.DENTISTRY,
                    location = "Online Interactive Masterclass",
                    isOnline = true,
                    duration = "1 Day (6 CPD Hours)",
                    seatsTotal = 40,
                    seatsLeft = 15,
                    seatsReserved = 25,
                    price = 140.0,
                    currency = "EGP",
                    startDate = "Nov 05, 2026",
                    endDate = "Nov 05, 2026",
                    requirements = listOf(
                        "Veterinary practitioners looking to refine extraction safety and reduce root breakage"
                    ),
                    learningObjectives = listOf(
                        "Design envelope and triangular mucoperiosteal flaps without tearing",
                        "Perform multi-rooted maxillary fourth premolar extraction cleanly",
                        "Handle fractured root tips safely with luxators and round burs"
                    ),
                    certificateAvailable = true,
                    cpdPoints = 6,
                    rating = 4.92,
                    reviewsCount = 28,
                    isBooked = false,
                    isSaved = false,
                    instructorProfessionalTitle = "Veterinary Surgeon",
                    specialty = "Veterinary Dentistry & Soft Tissue Surgery",
                    species = Species.CANINE,
                    trainingType = TrainingType.CASE_BASED,
                    difficulty = TrainingDifficulty.INTERMEDIATE,
                    status = TrainingStatus.UPCOMING,
                    accreditationStatus = "Accredited (EVDS Guidelines)",
                    organization = "VETO Dentistry Collaborative",
                    tags = listOf("Dentistry", "Surgery", "OralFlaps", "CanineDental")
                )
            )
        }
    }
}
