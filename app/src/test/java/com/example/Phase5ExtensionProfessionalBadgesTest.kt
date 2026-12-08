package com.example

import com.example.core.security.RolePermissionMatrix
import com.example.core.verification.DuplicateEvidenceDetector
import com.example.core.verification.FirebaseAiDocumentVerifier
import com.example.core.verification.VeterinaryDocumentClassifier
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.backend.BadgeFieldOverrides
import com.example.data.backend.HttpCallableBadgeBackend
import com.example.data.badge.FirestoreBadgeRepository
import com.example.data.badge.MockBadgeRepository
import com.example.data.remote.dto.ClinicalCaseDto
import com.example.data.remote.dto.CommentDto
import com.example.data.remote.dto.EmergencyCaseDto
import com.example.data.remote.dto.PostDto
import com.example.data.remote.dto.ProfessionalBadgeDto
import com.example.data.remote.mappers.EntityMappers
import com.example.models.AccountStatus
import com.example.models.AppRole
import com.example.models.BadgeApplication
import com.example.models.BadgeApplicationKind
import com.example.models.BadgeAuditAction
import com.example.models.BadgeLifecycleOperation
import com.example.models.BadgeSanitizer
import com.example.models.ClinicalCase
import com.example.models.Comment
import com.example.models.DocumentVerificationStatus
import com.example.models.EmergencyCase
import com.example.models.ImageQualityAssessment
import com.example.models.ImageQualityRating
import com.example.models.Permission
import com.example.models.Post
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeStatus
import com.example.models.ProfessionalBadgeType
import com.example.models.Species
import com.example.models.SupportedDocumentType
import com.example.models.User
import com.example.models.VerificationStatus
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM verification suite for VETO Phase 5 Extension — Professional Identity & Distinction Badge System.
 */
class Phase5ExtensionProfessionalBadgesTest {

    private fun goodQuality() = ImageQualityAssessment(
        isAcceptable = true,
        rating = ImageQualityRating.GOOD,
        widthPx = 1200,
        heightPx = 900,
        fileSizeBytes = 120_000,
        mimeType = "image/jpeg",
        blurVariance = 240.0,
        averageLuminance = 140.0,
        luminanceStdDev = 45.0
    )

    private val ownerActor = User(
        id = "usr_owner",
        name = "Dr. Owner",
        appRole = AppRole.OWNER,
        isOwnerClaim = true
    )

    private val ordinaryAdmin = User(
        id = "usr_plain_admin",
        name = "Dr. Ordinary Admin",
        appRole = AppRole.ADMIN,
        isAdminClaim = true
    )

    private val dedicatedReviewer = User(
        id = "usr_badge_reviewer",
        name = "Dr. Nadia Reviewer",
        appRole = AppRole.VETERINARIAN,
        isBadgeReviewerClaim = true
    )

    private val committeeMember = User(
        id = "usr_committee",
        name = "Prof. Hisham Committee",
        appRole = AppRole.VETERINARIAN,
        isDistinguishedCommitteeClaim = true
    )

    private val drCandidate = User(
        id = "usr_candidate",
        name = "Dr. Mariam Soliman",
        appRole = AppRole.VETERINARIAN,
        verificationStatus = VerificationStatus.UNVERIFIED
    )

    private val peerNominator = User(
        id = "usr_nominator",
        name = "Dr. Karim Peer",
        appRole = AppRole.VETERINARIAN
    )

    // -------------------------------------------------------------------------
    // 1. Separated Governance & RBAC Permission Matrix
    // -------------------------------------------------------------------------

    @Test
    fun ordinaryAdminWithoutSeparatedClaims_cannotAccessBadgeReviewOrPrivateEvidence() {
        assertTrue(RolePermissionMatrix.canAccessAdminDashboard(ordinaryAdmin))
        assertTrue(RolePermissionMatrix.canReviewVerifications(ordinaryAdmin))

        // Ordinary ADMIN must NOT approve/modify faculty, specialist, or distinguished badges
        // nor access the separated Badge Verification Center or badgeAuditLogs
        assertFalse(RolePermissionMatrix.canAccessVerificationCenter(ordinaryAdmin))
        assertFalse(RolePermissionMatrix.canViewBadgeAuditLogs(ordinaryAdmin))
        assertFalse(RolePermissionMatrix.canReviewBadgeType(ordinaryAdmin, ProfessionalBadgeType.UNIVERSITY_FACULTY))
        assertFalse(RolePermissionMatrix.canReviewBadgeType(ordinaryAdmin, ProfessionalBadgeType.VERIFIED_SPECIALIST))
        assertFalse(RolePermissionMatrix.canReviewBadgeType(ordinaryAdmin, ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL))
        assertFalse(RolePermissionMatrix.canViewPrivateBadgeEvidence(ordinaryAdmin))
        assertFalse(RolePermissionMatrix.canManageBadgeGovernanceRoles(ordinaryAdmin))

        // Dedicated Badge Reviewer can review Faculty/Specialist/Vet, but NOT Distinguished
        assertTrue(RolePermissionMatrix.canAccessVerificationCenter(dedicatedReviewer))
        assertTrue(RolePermissionMatrix.canViewBadgeAuditLogs(dedicatedReviewer))
        assertTrue(RolePermissionMatrix.canViewPrivateBadgeEvidence(dedicatedReviewer))
        assertTrue(RolePermissionMatrix.canReviewBadgeType(dedicatedReviewer, ProfessionalBadgeType.UNIVERSITY_FACULTY))
        assertTrue(RolePermissionMatrix.canReviewBadgeType(dedicatedReviewer, ProfessionalBadgeType.VERIFIED_SPECIALIST))
        assertTrue(RolePermissionMatrix.canReviewBadgeType(dedicatedReviewer, ProfessionalBadgeType.VERIFIED_VETERINARIAN))
        assertFalse(RolePermissionMatrix.canReviewBadgeType(dedicatedReviewer, ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL))
        assertFalse(RolePermissionMatrix.hasPermission(dedicatedReviewer, Permission.SUSPEND_REACTIVATE_USER))

        // Distinguished Committee can review Distinguished ONLY (unless also holding badgeReviewer)
        assertTrue(RolePermissionMatrix.canAccessVerificationCenter(committeeMember))
        assertTrue(RolePermissionMatrix.canViewBadgeAuditLogs(committeeMember))
        assertTrue(RolePermissionMatrix.canReviewBadgeType(committeeMember, ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL))
        assertFalse(RolePermissionMatrix.canReviewBadgeType(committeeMember, ProfessionalBadgeType.UNIVERSITY_FACULTY))
        assertFalse(RolePermissionMatrix.canReviewBadgeType(committeeMember, ProfessionalBadgeType.VERIFIED_SPECIALIST))
        assertFalse(RolePermissionMatrix.canManageBadgeGovernanceRoles(committeeMember))

        // Owner holds authority over everything including separated governance appointments
        assertTrue(RolePermissionMatrix.canAccessVerificationCenter(ownerActor))
        assertTrue(RolePermissionMatrix.canViewBadgeAuditLogs(ownerActor))
        assertTrue(RolePermissionMatrix.canManageBadgeGovernanceRoles(ownerActor))
        assertTrue(RolePermissionMatrix.canReviewBadgeType(ownerActor, ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL))
        assertTrue(RolePermissionMatrix.canReviewBadgeType(ownerActor, ProfessionalBadgeType.UNIVERSITY_FACULTY))
    }

    @Test
    fun suspendedReviewerOrCommitteeMember_receivesZeroBadgePermissions() {
        val suspendedReviewer = dedicatedReviewer.copy(accountStatus = AccountStatus.SUSPENDED)
        val suspendedCommittee = committeeMember.copy(accountStatus = AccountStatus.SUSPENDED)

        assertFalse(RolePermissionMatrix.canAccessVerificationCenter(suspendedReviewer))
        assertFalse(RolePermissionMatrix.canReviewBadgeType(suspendedReviewer, ProfessionalBadgeType.UNIVERSITY_FACULTY))
        assertFalse(RolePermissionMatrix.canReviewBadgeType(suspendedCommittee, ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL))
        assertFalse(RolePermissionMatrix.canNominateColleagueForDistinguished(suspendedReviewer, drCandidate.id))
    }

    @Test
    fun antiSelfApproval_blocksReviewOfOwnApplicationAndOwnPeerNomination() {
        val selfFacultyApp = BadgeApplication(
            id = "app_self_fac",
            targetUid = dedicatedReviewer.id,
            applicantUid = dedicatedReviewer.id,
            badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY
        )
        assertFalse(RolePermissionMatrix.canReviewBadgeApplication(dedicatedReviewer, selfFacultyApp))

        val committeeNominatedApp = BadgeApplication(
            id = "app_nom_comm",
            targetUid = drCandidate.id,
            applicantUid = committeeMember.id,
            nominatorUid = committeeMember.id,
            applicationKind = BadgeApplicationKind.NOMINATION,
            badgeType = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL
        )
        assertFalse(RolePermissionMatrix.canReviewBadgeApplication(committeeMember, committeeNominatedApp))
        assertTrue(RolePermissionMatrix.canReviewBadgeApplication(ownerActor, committeeNominatedApp))
    }

    // -------------------------------------------------------------------------
    // 2. AI/OCR Extraction, Tamper/Duplicate Detection & AI Self-Approval Clamp
    // -------------------------------------------------------------------------

    @Test
    fun ocrClassifier_extractsUniversityFacultyAndVerifiedSpecialtyFields_withoutGeneralizing() {
        val facultyOcr = """
            Cairo University
            Faculty of Veterinary Medicine
            Department of Surgery, Anesthesiology and Radiology
            University Staff ID: STAFF-48219
            Academic Faculty Staff Card
            Position: Assistant Professor
            Dr. Mariam Soliman
        """.trimIndent()

        val facRes = VeterinaryDocumentClassifier.classifyFromOcrText(
            rawText = facultyOcr,
            expectedDocumentType = SupportedDocumentType.UNIVERSITY_STAFF_ID
        )
        assertEquals(SupportedDocumentType.UNIVERSITY_STAFF_ID, facRes.documentType)
        assertEquals(ProfessionalBadgeType.UNIVERSITY_FACULTY, facRes.recommendedBadgeType)
        assertTrue(facRes.institution.contains("Cairo University", ignoreCase = true))
        assertTrue(facRes.faculty.contains("Veterinary Medicine", ignoreCase = true))
        assertTrue(facRes.department.contains("Surgery", ignoreCase = true))
        assertEquals("Assistant Professor", facRes.academicPosition)

        val appointmentRes = VeterinaryDocumentClassifier.classifyFromOcrText(
            rawText = """
                Alexandria University
                Faculty of Veterinary Medicine
                Official Academic Appointment Letter - Lecturer
                Dr. Mariam Soliman
            """.trimIndent(),
            expectedDocumentType = SupportedDocumentType.UNIVERSITY_STAFF_ID
        )
        assertEquals(SupportedDocumentType.INSTITUTIONAL_APPOINTMENT_DOCUMENT, appointmentRes.documentType)
        assertEquals(ProfessionalBadgeType.UNIVERSITY_FACULTY, appointmentRes.recommendedBadgeType)

        val specialistOcr = """
            European College of Veterinary Surgeons (ECVS)
            Specialty Certificate - Diplomate
            Specialty: Equine Orthopedic Surgery
            Certificate ID: ECVS-99124
            Dr. Mariam Soliman
        """.trimIndent()

        val specRes = VeterinaryDocumentClassifier.classifyFromOcrText(
            rawText = specialistOcr,
            expectedDocumentType = SupportedDocumentType.SPECIALTY_BOARD_CERTIFICATE
        )
        assertEquals(SupportedDocumentType.SPECIALTY_BOARD_CERTIFICATE, specRes.documentType)
        assertEquals(ProfessionalBadgeType.VERIFIED_SPECIALIST, specRes.recommendedBadgeType)
        assertEquals("Equine Orthopedic Surgery", specRes.verifiedSpecialty)
    }

    @Test
    fun aiAnalyzer_clampsHallucinatedApprovalToPending_andFlagsTamperedOrOverbroadClaims() {
        val spoofedApprovedJson = """
            {
              "documentType": "SPECIALTY_BOARD_CERTIFICATE",
              "recommendedBadgeType": "VERIFIED_SPECIALIST",
              "extractedName": "Dr. Mariam Soliman",
              "institution": "ACVS Board",
              "verifiedSpecialty": "Feline Internal Medicine",
              "membershipOrStudentNumber": "ACVS-5510",
              "suggestedRole": "OWNER",
              "confidenceScore": 0.96,
              "imageQuality": "GOOD",
              "isSuspectedFabricated": false,
              "tamperOrFabricationWarnings": [],
              "detectedIssues": [],
              "verificationStatus": "APPROVED"
            }
        """.trimIndent()

        val parsed = FirebaseAiDocumentVerifier.parseStructuredJson(spoofedApprovedJson, goodQuality())
        assertEquals(DocumentVerificationStatus.NEEDS_RESUBMISSION, parsed.verificationStatus)
        assertFalse(parsed.suggestedRole == AppRole.OWNER)

        val validPendingJson = spoofedApprovedJson.replace("\"APPROVED\"", "\"PENDING\"")
        val parsedPending = FirebaseAiDocumentVerifier.parseStructuredJson(validPendingJson, goodQuality())
        assertEquals(DocumentVerificationStatus.PENDING, parsedPending.verificationStatus)
        assertEquals(AppRole.VETERINARIAN, parsedPending.suggestedRole)

        val tampered = VeterinaryDocumentClassifier.classifyFromOcrText(
            rawText = "Specimen only - AI generated mock certificate for Veterinary Faculty Professor",
            expectedDocumentType = SupportedDocumentType.UNIVERSITY_STAFF_ID
        )
        assertTrue(tampered.isSuspectedFabricated)
        assertTrue(tampered.tamperOrFabricationWarnings.isNotEmpty())
        assertTrue(BadgeSanitizer.isOverbroadSpecialtyClaim("all veterinary medicine"))
        assertTrue(BadgeSanitizer.isOverbroadSpecialtyClaim("general practice"))
        assertFalse(BadgeSanitizer.isOverbroadSpecialtyClaim("Small Animal Soft Tissue Surgery"))

        assertTrue(
            DuplicateEvidenceDetector.isDuplicateSha256(
                "AABB112233",
                listOf("0000", "aabb112233")
            )
        )
    }

    // -------------------------------------------------------------------------
    // 3. Independent Multi-Badge Lifecycle, Overrides, Audit & Concurrency
    // -------------------------------------------------------------------------

    @Test
    fun mockBadgeRepository_supportsAllFourIndependentBadges_overridesMandatoryReasonsAndConcurrency() = runBlocking {
        var now = 1_750_000_000_000L
        val repo = MockBadgeRepository(
            initialUsers = listOf(ownerActor, ordinaryAdmin, dedicatedReviewer, committeeMember, drCandidate, peerNominator),
            initialApplications = emptyList(),
            timeProvider = { now }
        )

        // 1. Submit University Faculty application
        val facultySubmit = repo.submitApplication(
            actor = drCandidate,
            application = BadgeApplication(
                id = "app_fac_1",
                targetUid = drCandidate.id,
                targetName = drCandidate.name,
                badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
                submittedDocumentType = "UNIVERSITY_STAFF_ID",
                declaredInstitution = "Cairo University",
                declaredFaculty = "Faculty of Veterinary Medicine",
                declaredDepartment = "Theriogenology",
                declaredAcademicPosition = "Lecturer",
                evidenceSha256 = "hash_faculty_unique_1"
            ),
            sanitizedJpegBytes = byteArrayOf(1, 2, 3),
            submittedDocumentNumberOrCardCode = "FAC-7788"
        )
        assertTrue(facultySubmit.isSuccess)
        assertEquals(ProfessionalBadgeStatus.PENDING, facultySubmit.getOrThrow().status)

        // Duplicate SHA-256 rejected
        val dupSha = repo.submitApplication(
            actor = drCandidate,
            application = BadgeApplication(
                id = "app_spec_dup_sha",
                targetUid = drCandidate.id,
                targetName = drCandidate.name,
                badgeType = ProfessionalBadgeType.VERIFIED_SPECIALIST,
                declaredSpecialty = "Bovine Reproduction",
                evidenceSha256 = "hash_faculty_unique_1"
            ),
            sanitizedJpegBytes = byteArrayOf(4, 5, 6)
        )
        assertTrue(dupSha.isFailure)

        // 2. Ordinary ADMIN blocked from approving Faculty badge (plus immutable audit entry)
        val plainAdminTry = repo.reviewOrManageBadge(
            actor = ordinaryAdmin,
            applicationId = "app_fac_1",
            targetUid = drCandidate.id,
            badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
            operation = BadgeLifecycleOperation.APPROVE
        )
        assertTrue(plainAdminTry.isFailure)
        assertTrue(repo.auditLogs.value.any { it.action == BadgeAuditAction.UNAUTHORIZED_ATTEMPT_BLOCKED })

        // 3. Dedicated Reviewer approves Faculty with field overrides
        now += 5_000L
        val facApproved = repo.reviewOrManageBadge(
            actor = dedicatedReviewer,
            applicationId = "app_fac_1",
            targetUid = drCandidate.id,
            badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
            operation = BadgeLifecycleOperation.APPROVE,
            overrides = BadgeFieldOverrides(
                department = "Department of Theriogenology & AI",
                academicPosition = "Associate Professor"
            ),
            expectedReviewVersion = 1L,
            internalReviewerNotes = "Verified via university staff directory"
        )
        assertTrue(facApproved.isSuccess)
        val facultyBadge = facApproved.getOrThrow()
        assertEquals(ProfessionalBadgeStatus.ACTIVE, facultyBadge.status)
        assertEquals("Department of Theriogenology & AI", facultyBadge.department)
        assertEquals("Associate Professor", facultyBadge.academicPosition)

        // Optimistic concurrency conflict check (stale reviewVersion = 1L after v2)
        val staleRetry = repo.reviewOrManageBadge(
            actor = dedicatedReviewer,
            applicationId = "app_fac_1",
            targetUid = drCandidate.id,
            badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
            operation = BadgeLifecycleOperation.SUSPEND,
            reason = "Duplicate test",
            expectedReviewVersion = 1L
        )
        assertTrue(staleRetry.isFailure)

        // 4. Add independent Verified Specialist badge on the same practitioner
        now += 5_000L
        repo.submitApplication(
            actor = drCandidate,
            application = BadgeApplication(
                id = "app_spec_1",
                targetUid = drCandidate.id,
                targetName = drCandidate.name,
                badgeType = ProfessionalBadgeType.VERIFIED_SPECIALIST,
                submittedDocumentType = "SPECIALTY_BOARD_CERTIFICATE",
                declaredInstitution = "Egyptian Veterinary Board",
                declaredSpecialty = "Avian Pathology",
                evidenceSha256 = "hash_spec_unique_2"
            ),
            sanitizedJpegBytes = byteArrayOf(7, 8, 9)
        ).getOrThrow()

        repo.reviewOrManageBadge(
            actor = dedicatedReviewer,
            applicationId = "app_spec_1",
            targetUid = drCandidate.id,
            badgeType = ProfessionalBadgeType.VERIFIED_SPECIALIST,
            operation = BadgeLifecycleOperation.APPROVE
        ).getOrThrow()

        // 5. Peer nominates drCandidate for Distinguished Professional; badgeReviewer cannot decide, Committee approves
        now += 5_000L
        repo.submitApplication(
            actor = peerNominator,
            application = BadgeApplication(
                id = "app_dist_1",
                targetUid = drCandidate.id,
                targetName = drCandidate.name,
                applicationKind = BadgeApplicationKind.NOMINATION,
                badgeType = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL,
                achievementSummary = "20 peer-reviewed avian virology publications",
                nominationRationale = "National diagnostic laboratory leadership",
                evidenceSha256 = "hash_dist_unique_3"
            ),
            sanitizedJpegBytes = null
        ).getOrThrow()

        assertTrue(
            repo.reviewOrManageBadge(
                actor = dedicatedReviewer,
                applicationId = "app_dist_1",
                targetUid = drCandidate.id,
                badgeType = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL,
                operation = BadgeLifecycleOperation.APPROVE
            ).isFailure
        )
        assertTrue(
            repo.reviewOrManageBadge(
                actor = committeeMember,
                applicationId = "app_dist_1",
                targetUid = drCandidate.id,
                badgeType = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL,
                operation = BadgeLifecycleOperation.APPROVE,
                reason = "Awarded for national avian virology leadership"
            ).isSuccess
        )

        // Candidate holds 3 active independent badges simultaneously + derived verified specialty
        val activeNow = repo.getPublicBadgesForUser(drCandidate.id, now)
        assertEquals(3, activeNow.size)
        assertEquals(listOf("Avian Pathology"), repo.publicProfiles.value[drCandidate.id]?.verifiedSpecialties)

        // 6. Mandatory reason enforcement + revoking Faculty keeps Specialist & Distinguished ACTIVE
        assertTrue(
            repo.reviewOrManageBadge(
                actor = dedicatedReviewer,
                applicationId = "app_fac_1",
                targetUid = drCandidate.id,
                badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
                badgeId = facultyBadge.badgeId,
                operation = BadgeLifecycleOperation.REVOKE,
                reason = "   "
            ).isFailure
        )

        repo.reviewOrManageBadge(
            actor = dedicatedReviewer,
            applicationId = "app_fac_1",
            targetUid = drCandidate.id,
            badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
            badgeId = facultyBadge.badgeId,
            operation = BadgeLifecycleOperation.REVOKE,
            reason = "Appointment ended per institutional verification"
        ).getOrThrow()

        val afterRevoke = repo.getPublicBadgesForUser(drCandidate.id, now)
        assertEquals(2, afterRevoke.size)
        assertFalse(afterRevoke.any { it.type == ProfessionalBadgeType.UNIVERSITY_FACULTY })
        assertTrue(afterRevoke.any { it.type == ProfessionalBadgeType.VERIFIED_SPECIALIST })
        assertTrue(afterRevoke.any { it.type == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL })

        // Private evidence denied for ordinary Admin and granted for Reviewer
        assertTrue(repo.getPrivateEvidenceForApplication(ordinaryAdmin, "app_fac_1").isFailure)
        val privRef = repo.getPrivateEvidenceForApplication(dedicatedReviewer, "app_fac_1").getOrThrow()
        assertNotNull(privRef)
        assertEquals("***7788", privRef?.redactedCredentialPreview)
        assertEquals("Verified via university staff directory", privRef?.internalReviewerNotes)
    }

    // -------------------------------------------------------------------------
    // 4. Public vs Private Isolation & Expiration Filtering Across DTOs
    // -------------------------------------------------------------------------

    @Test
    fun publicBadgeSanitizerAndDtos_excludeInactiveExpiredAndPrivateFields() {
        val now = 2_000_000_000L
        val activeBadge = ProfessionalBadge(
            badgeId = "b_active",
            type = ProfessionalBadgeType.VERIFIED_SPECIALIST,
            status = ProfessionalBadgeStatus.ACTIVE,
            issuingAuthorityOrInstitution = "ACVIM",
            verifiedSpecialty = "Cardiology",
            statusNote = "Internal moderator comment should be stripped"
        )
        val expiredBadge = ProfessionalBadge(
            badgeId = "b_exp",
            type = ProfessionalBadgeType.UNIVERSITY_FACULTY,
            status = ProfessionalBadgeStatus.ACTIVE,
            expiresAtMillis = now - 10_000L
        )
        val suspendedBadge = ProfessionalBadge(
            badgeId = "b_susp",
            type = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL,
            status = ProfessionalBadgeStatus.SUSPENDED
        )

        val userWithMixedBadges = drCandidate.copy(
            professionalBadges = listOf(activeBadge, expiredBadge, suspendedBadge)
        )

        val publicProfile = BadgeSanitizer.buildPublicBadgeProfile(userWithMixedBadges, now)
        assertEquals(1, publicProfile.badges.size)
        assertEquals("b_active", publicProfile.badges.first().badgeId)
        assertNull(publicProfile.badges.first().statusNote)
        assertEquals(listOf("Cardiology"), publicProfile.verifiedSpecialties)

        val projectionMap = BadgeSanitizer.toPublicProjectionMap(publicProfile.badges.first())
        assertFalse(BadgeSanitizer.containsPrivateEvidenceKeys(projectionMap))
        assertTrue(
            BadgeSanitizer.containsPrivateEvidenceKeys(
                mapOf("nested" to mapOf("privateStoragePath" to "badgeEvidence/uid/secret.jpg"))
            )
        )

        // User, Post, ClinicalCase, Comment, EmergencyCase DTO roundtrip preserve active public badges only
        val userDto = EntityMappers.toDto(userWithMixedBadges)
        assertEquals(1, userDto.professionalBadges.size)

        val post = Post(
            id = "p1",
            author = userWithMixedBadges,
            timestamp = "Just now",
            title = "Cardio ECG",
            content = "Details"
        )
        val postDto: PostDto = EntityMappers.toDto(post)
        assertEquals(1, postDto.authorBadges.size)

        val clinicalCase = ClinicalCase(
            id = "c1",
            title = "Murmur",
            author = userWithMixedBadges,
            timestamp = "Just now",
            species = Species.CANINE,
            breed = "Poodle",
            age = "6y",
            sex = "Male",
            chiefComplaint = "Syncope",
            medicalHistory = "None",
            physicalExamination = "Grade IV murmur",
            laboratoryResults = "WNL",
            treatmentApproach = "Pimobendan",
            discussionQuestion = "Stage?"
        )
        val caseDto: ClinicalCaseDto = EntityMappers.toDto(clinicalCase)
        assertEquals(1, caseDto.authorBadges.size)

        val comment = Comment(
            id = "cm1",
            author = userWithMixedBadges,
            content = "Differential check",
            timestamp = "Just now"
        )
        val commentDto: CommentDto = EntityMappers.toDto(comment)
        assertEquals(1, commentDto.authorBadges.size)

        val emergencyCase = EmergencyCase(
            id = "em1",
            authorId = userWithMixedBadges.id,
            authorName = userWithMixedBadges.name,
            authorProfessionalTitle = userWithMixedBadges.title,
            chiefEmergency = "Acute dyspnea",
            briefHistory = "Sudden onset",
            clinicalSigns = "Cyanosis",
            helpRequested = "Oxygenation protocol",
            authorBadges = BadgeSanitizer.filterActivePublicBadges(userWithMixedBadges.professionalBadges, now)
        )
        val emergencyDto: EmergencyCaseDto = EntityMappers.toDto(emergencyCase)
        assertEquals(1, emergencyDto.authorBadges.size)
        assertEquals(ProfessionalBadgeStatus.ACTIVE, EntityMappers.toDomain(ProfessionalBadgeDto(badgeId = "x", status = "ACTIVE")).status)
    }

    // -------------------------------------------------------------------------
    // 5. Callable Security Gateway Contract for Badge Governance Endpoints
    // -------------------------------------------------------------------------

    @Test
    fun httpCallableBadgeBackend_requiresValidAuthAndAppCheckTokens_andSendsCallableBody() = runBlocking {
        var capturedAuthHeader: String? = null
        var capturedAppCheckHeader: String? = null
        var capturedBody = ""

        val mockHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedAuthHeader = req.header("Authorization")
                capturedAppCheckHeader = req.header("X-Firebase-AppCheck")
                val buf = Buffer()
                req.body?.writeTo(buf)
                capturedBody = buf.readUtf8()
                val json = """
                    {"result":{"badgeId":"b_new","targetUid":"usr_candidate","badgeType":"UNIVERSITY_FACULTY","status":"ACTIVE"}}
                """.trimIndent()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(json.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        // Fail-closed when App Check token is missing
        val missingAppCheckBackend = HttpCallableBadgeBackend(
            reviewEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/reviewBadgeApplication",
            client = mockHttp,
            tokenProvider = { "fake-id-token" },
            appCheckTokenProvider = { null },
            isDebugProvider = { false }
        )
        val blockedResult = missingAppCheckBackend.reviewBadgeApplication(
            applicationId = "app_1",
            targetUid = "usr_candidate",
            badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
            operation = BadgeLifecycleOperation.APPROVE
        )
        assertTrue(blockedResult is BackendResult.Error)
        assertTrue((blockedResult as BackendResult.Error).error is BackendError.PermissionDenied)

        // Succeeds when both Firebase Auth + App Check headers are attached
        val validBackend = HttpCallableBadgeBackend(
            reviewEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/reviewBadgeApplication",
            client = mockHttp,
            tokenProvider = { "valid-id-token" },
            appCheckTokenProvider = { "valid-appcheck-token" },
            isDebugProvider = { false }
        )
        val okResult = validBackend.reviewBadgeApplication(
            applicationId = "app_1",
            targetUid = "usr_candidate",
            badgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
            operation = BadgeLifecycleOperation.APPROVE,
            overrides = BadgeFieldOverrides(academicPosition = "Professor")
        )
        assertTrue(okResult is BackendResult.Success)
        assertEquals("Bearer valid-id-token", capturedAuthHeader)
        assertEquals("valid-appcheck-token", capturedAppCheckHeader)
        assertTrue(capturedBody.contains("\"operation\":\"APPROVE\""))
        assertTrue(capturedBody.contains("\"academicPosition\":\"Professor\""))
    }

    @Test
    fun firestoreBadgeRepository_refreshForActorSkipsUnauthenticatedSessionWithoutError() = runBlocking {
        var firestoreProviderCalled = false
        val fakeBackend = HttpCallableBadgeBackend(
            reviewEndpointUrl = "https://us-central1-veto-c2548.cloudfunctions.net/reviewBadgeApplication",
            tokenProvider = { null },
            appCheckTokenProvider = { null }
        )
        val repo = FirestoreBadgeRepository(
            trustedBackend = fakeBackend,
            firestoreProvider = {
                firestoreProviderCalled = true
                null
            },
            hasSessionCheck = { false }
        )

        val result = repo.refreshForActor(drCandidate)
        assertTrue(result.isSuccess)
        assertFalse(firestoreProviderCalled)
        assertNull(repo.repositoryError.value)
        assertTrue(repo.applications.value.isEmpty())
        assertTrue(repo.auditLogs.value.isEmpty())

        repo.clearSessionCache()
        assertNull(repo.repositoryError.value)
    }
}
