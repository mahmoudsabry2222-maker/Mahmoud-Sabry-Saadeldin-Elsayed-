package com.example

import com.example.core.security.RolePermissionMatrix
import com.example.data.admin.FirestoreAdminRepository
import com.example.data.chat.FirestoreChatRepository
import com.example.data.remote.dto.ConversationDto
import com.example.data.remote.dto.EmergencyCaseDto
import com.example.data.remote.dto.EmergencyResponseDto
import com.example.data.remote.mappers.EntityMappers
import com.example.data.verification.FirestoreVerificationRepository
import com.example.data.verification.VerificationDocumentStorage
import com.example.models.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase1SecurityRemediationTest {

    private val stubStorage = object : VerificationDocumentStorage {
        override suspend fun uploadPrivateDocument(
            userId: String,
            requestId: String,
            jpegBytes: ByteArray,
            sha256Hex: String,
            documentType: String
        ): Result<String> = Result.success("verificationDocuments/$userId/$requestId/document.jpg")

        override suspend fun downloadPrivateDocumentBytes(storagePath: String): Result<ByteArray> =
            Result.failure(UnsupportedOperationException("Not used"))
    }

    @Test
    fun p0_06_verificationRepository_failsClosedAndRollsBackWhenCloudFunctionsUnavailable() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repo = FirestoreVerificationRepository(
            firestoreProvider = { null },
            documentStorage = stubStorage,
            functionsProvider = { null },
            ioDispatcher = dispatcher
        )
        repo.setActiveUserId("vet_applicant_1")

        val fakeImageBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val submission = VerificationSubmission(
            id = "req_fail_closed_1",
            userId = "vet_applicant_1",
            type = VerificationType.VETERINARIAN,
            fullNameOrEntity = "Dr. Amina Hassan",
            licenseOrRegistrationNumber = "VET-44120",
            issuingAuthorityOrCountry = "Egyptian Veterinary Syndicate",
            graduationOrEstablishmentYear = "2018",
            documentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
            submittedTimestamp = "Just now",
            documentVerificationStatus = DocumentVerificationStatus.PENDING,
            status = VerificationStatus.PENDING
        )

        val submitResult = repo.submitVerifiedDocument(
            submission = submission,
            sanitizedJpegBytes = fakeImageBytes
        )

        assertTrue("Verification submit must fail closed when Cloud Functions unavailable", submitResult.isFailure)
        assertTrue(
            "Local optimistic submission must roll back on Cloud Function failure",
            repo.submissions.value.none { it.id == submission.id }
        )
        assertNotNull("Repository error should be surfaced", repo.repositoryError.value)
        assertNull("No submission should be cached after rollback", repo.getSubmissionForUser("vet_applicant_1"))

        repo.updateSubmissionStatus(
            submissionId = "req_fail_closed_1",
            newStatus = VerificationStatus.VERIFIED
        )
        assertTrue(
            "Direct client status mutation must fail closed with explicit error",
            repo.repositoryError.value.orEmpty().contains("disabled", ignoreCase = true)
        )
    }

    @Test
    fun p0_06_adminRepository_failsClosedWithoutCloudFunctions() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repo = FirestoreAdminRepository(
            firestoreProvider = { null },
            functionsProvider = { null },
            documentStorage = stubStorage,
            ioDispatcher = dispatcher
        )

        val ownerActor = User(
            id = "owner_1",
            name = "Dr. Mahmoud Sabry",
            title = "Owner",
            appRole = AppRole.OWNER,
            isOwnerClaim = true,
            isAdminClaim = true,
            isModeratorClaim = true
        )
        val regularAdminActor = User(
            id = "admin_1",
            name = "Dr. Admin",
            title = "Admin",
            appRole = AppRole.ADMIN,
            isAdminClaim = true
        )

        val pendingSubmission = VerificationSubmission(
            id = "verif_p1",
            userId = "vet_target",
            type = VerificationType.VETERINARIAN,
            fullNameOrEntity = "Dr. Target",
            licenseOrRegistrationNumber = "VET-1010",
            issuingAuthorityOrCountry = "Syndicate",
            graduationOrEstablishmentYear = "2020",
            documentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
            submittedTimestamp = "Just now",
            documentVerificationStatus = DocumentVerificationStatus.PENDING,
            status = VerificationStatus.PENDING
        )

        assertTrue(
            "Direct client reviewVerification must fail closed when Cloud Functions unavailable",
            repo.reviewVerification(
                actor = regularAdminActor,
                submission = pendingSubmission,
                decision = DocumentVerificationStatus.APPROVED,
                rejectionReason = null
            ).isFailure
        )
        assertNotNull(repo.repositoryError.value)

        val reportItem = ModerationReportItem(
            id = "rep_1",
            targetCollection = "posts",
            targetId = "post_reported_1",
            contentType = ModeratedContentType.POST,
            titleOrPreview = "Reported Post",
            authorId = "vet_target",
            authorName = "Dr. Target",
            reporterId = "vet_reporter",
            reason = "Misinformation",
            details = "Unverified claim"
        )
        assertTrue(
            "Direct client moderateContent must fail closed when Cloud Functions unavailable",
            repo.moderateContent(
                actor = regularAdminActor,
                report = reportItem,
                removeContent = true,
                note = "Removed during test"
            ).isFailure
        )

        assertTrue(
            "Direct client updateAppSettings must fail closed when Cloud Functions unavailable",
            repo.updateAppSettings(
                actor = ownerActor,
                settings = AdminAppSettings(verificationRequiredForPublishing = true)
            ).isFailure
        )
        assertFalse(
            "Regular admin cannot pass RBAC guard for updateAppSettings",
            RolePermissionMatrix.canEditAppSettings(regularAdminActor)
        )
    }

    @Test
    fun p0_05_entityMappers_isolatePerUserConversationEmergencyAndResponseState() {
        val convDto = ConversationDto(
            id = "conv_shared_1",
            type = "DIRECT",
            participantIds = listOf("uid_a", "uid_b"),
            title = "Consult",
            lastMessage = "Please check radiograph",
            unreadCountByUser = mapOf("uid_a" to 0, "uid_b" to 4),
            archivedByUser = mapOf("uid_a" to true, "uid_b" to false),
            mutedByUser = mapOf("uid_a" to false, "uid_b" to true),
            unreadCount = 99,
            isArchived = false,
            isMuted = false
        )

        val convA = EntityMappers.toDomain(convDto, currentUserId = "uid_a")
        val convB = EntityMappers.toDomain(convDto, currentUserId = "uid_b")

        assertEquals(0, convA.unreadCount)
        assertTrue(convA.isArchived)
        assertFalse(convA.isMuted)

        assertEquals(4, convB.unreadCount)
        assertFalse(convB.isArchived)
        assertTrue(convB.isMuted)

        val emergencyCaseDto = EmergencyCaseDto(
            id = "emg_sec_1",
            authorId = "uid_owner",
            savesCount = 1,
            savedByUserIds = listOf("uid_a"),
            isSaved = true // Poisoned shared boolean on remote doc
        )
        assertTrue(EntityMappers.toDomain(emergencyCaseDto, currentUserId = "uid_a").isSaved)
        assertFalse(EntityMappers.toDomain(emergencyCaseDto, currentUserId = "uid_b").isSaved)

        val responseDto = EmergencyResponseDto(
            id = "resp_sec_1",
            caseId = "emg_sec_1",
            authorId = "uid_responder",
            helpfulVotes = 1,
            helpfulVotedByUserIds = listOf("uid_b"),
            isVotedHelpfulByMe = true // Poisoned shared boolean on remote doc
        )
        assertFalse(EntityMappers.toDomain(responseDto, currentUserId = "uid_a").isVotedHelpfulByMe)
        assertTrue(EntityMappers.toDomain(responseDto, currentUserId = "uid_b").isVotedHelpfulByMe)
    }

    @Test
    fun p0_05_chatRepository_updatesLocalParticipantStateWithoutCrashingWhenFirestoreNull() {
        val conv = Conversation(
            id = "conv_local_1",
            type = ConversationType.DIRECT,
            participantIds = listOf("uid_1", "uid_2"),
            title = "Consult",
            subtitle = "Radiology review",
            unreadCount = 3,
            isArchived = false,
            isMuted = false
        )
        val chatRepo = FirestoreChatRepository(
            initialChats = listOf(conv),
            firestoreProvider = { null }
        )

        chatRepo.markConversationAsRead("conv_local_1")
        chatRepo.archiveConversation("conv_local_1")
        chatRepo.muteConversation("conv_local_1")

        val updated = chatRepo.getConversation("conv_local_1")!!
        assertEquals(0, updated.unreadCount)
        assertTrue(updated.isArchived)
        assertTrue(updated.isMuted)
    }
}
