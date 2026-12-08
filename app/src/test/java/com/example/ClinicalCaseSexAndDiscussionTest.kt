package com.example

import com.example.data.VetoRepository
import com.example.data.calculators.FirestoreDrugReferenceRepository
import com.example.data.cases.MockClinicalCaseRepository
import com.example.data.chat.MockChatRepository
import com.example.data.notification.MockNotificationRepository
import com.example.models.AnimalSex
import com.example.models.ClinicalCase
import com.example.models.ConversationType
import com.example.models.DiscussionAccessMode
import com.example.models.NotificationType
import com.example.models.Species
import com.example.models.User
import com.example.models.VerificationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClinicalCaseSexAndDiscussionTest {

    private fun createTestRepository(
        cases: List<ClinicalCase>,
        currentUser: User
    ): VetoRepository {
        val repo = VetoRepository(
            clinicalCaseRepository = MockClinicalCaseRepository(initialCases = cases),
            chatRepository = MockChatRepository(),
            notificationRepository = MockNotificationRepository(initialNotifications = emptyList()),
            drugReferenceRepository = FirestoreDrugReferenceRepository(
                firestoreProvider = { null }
            )
        )
        repo.syncCurrentUserFromAuth(currentUser)
        return repo
    }

    private fun sampleCase(
        id: String = "case_100",
        owner: User = User(id = "owner_1", name = "Dr. Owner", verificationStatus = VerificationStatus.VERIFIED),
        accessMode: DiscussionAccessMode = DiscussionAccessMode.OPEN,
        allowedIds: List<String> = emptyList()
    ): ClinicalCase {
        return ClinicalCase(
            id = id,
            title = "Canine Parvovirus ICU Case",
            author = owner,
            timestamp = "Just now",
            species = Species.CANINE,
            breed = "German Shepherd",
            age = "6 months",
            sex = AnimalSex.MALE.storageValue,
            chiefComplaint = "Hemorrhagic diarrhea",
            medicalHistory = "Unvaccinated",
            physicalExamination = "Lethargic",
            laboratoryResults = "Leukopenia",
            treatmentApproach = "IV crystalloids",
            discussionQuestion = "Would you add maropitant?",
            discussionAccessMode = accessMode,
            discussionAllowedUserIds = allowedIds
        )
    }

    @Test
    fun animalSex_normalizesEnglishArabicAndLegacyValues() {
        assertEquals(AnimalSex.MALE, AnimalSex.normalize("Male"))
        assertEquals(AnimalSex.MALE, AnimalSex.normalize("m"))
        assertEquals(AnimalSex.MALE, AnimalSex.normalize("Male Neutered"))
        assertEquals(AnimalSex.MALE, AnimalSex.normalize("ذكر"))

        assertEquals(AnimalSex.FEMALE, AnimalSex.normalize("Female"))
        assertEquals(AnimalSex.FEMALE, AnimalSex.normalize("f"))
        assertEquals(AnimalSex.FEMALE, AnimalSex.normalize("Female Spayed"))
        assertEquals(AnimalSex.FEMALE, AnimalSex.normalize("أنثى"))

        assertNull(AnimalSex.normalize(""))
        assertNull(AnimalSex.normalize("Unknown"))

        assertEquals("Male", AnimalSex.formatDisplay("Male", isArabic = false))
        assertEquals("ذكر", AnimalSex.formatDisplay("Male", isArabic = true))
        assertEquals("Female", AnimalSex.formatDisplay("أنثى", isArabic = false))
        assertEquals("أنثى", AnimalSex.formatDisplay("Female", isArabic = true))
        assertEquals("Unspecified", AnimalSex.formatDisplay(null, isArabic = false))
        assertEquals("غير محدد", AnimalSex.formatDisplay("", isArabic = true))
        assertEquals("Hermaphrodite", AnimalSex.formatDisplay("Hermaphrodite", isArabic = false))
    }

    @Test
    fun discussionAccess_restrictsUnauthorizedUsersAndAllowsApprovedAndOwner() {
        val owner = User(id = "owner_1", name = "Dr. Owner")
        val clinicalCase = sampleCase(
            owner = owner,
            accessMode = DiscussionAccessMode.RESTRICTED,
            allowedIds = listOf("vet_approved")
        )

        assertTrue(clinicalCase.canUserAccessDiscussion("owner_1"))
        assertTrue(clinicalCase.canUserAccessDiscussion("vet_approved"))
        assertFalse(clinicalCase.canUserAccessDiscussion("vet_stranger"))
        assertFalse(clinicalCase.canUserAccessDiscussion(""))
    }

    @Test
    fun openAndSendCaseDiscussion_enforcesAccessAndEmitsCaseNotification() {
        val owner = User(id = "owner_1", name = "Dr. Owner", verificationStatus = VerificationStatus.VERIFIED)
        val stranger = User(id = "vet_stranger", name = "Dr. Stranger")
        val approved = User(id = "vet_approved", name = "Dr. Approved", verificationStatus = VerificationStatus.VERIFIED)

        val restrictedCase = sampleCase(
            owner = owner,
            accessMode = DiscussionAccessMode.RESTRICTED,
            allowedIds = listOf(approved.id)
        )

        val repo = createTestRepository(listOf(restrictedCase), currentUser = stranger)

        // Stranger cannot update access or open/send discussion
        assertFalse(repo.updateCaseDiscussionAccess(restrictedCase.id, DiscussionAccessMode.OPEN, emptyList()))
        assertTrue(repo.openCaseDiscussionChat(restrictedCase).isFailure)
        assertTrue(repo.sendCaseDiscussionMessage(restrictedCase.id, "chat_1", "Hello").isFailure)

        // Approved participant can open dedicated thread & send reply with CASE_UPDATE notification
        repo.syncCurrentUserFromAuth(approved)
        val opened = repo.openCaseDiscussionChat(restrictedCase)
        assertTrue(opened.isSuccess)
        val conversation = opened.getOrThrow()
        assertEquals(ConversationType.CLINICAL_CASE, conversation.type)

        val msgResult = repo.sendCaseDiscussionMessage(restrictedCase.id, conversation.id, "Recommend isotonic fluids first.")
        assertTrue(msgResult.isSuccess)

        val notifications = repo.notifications.value
        assertEquals(1, notifications.size)
        assertEquals(NotificationType.CASE_UPDATE, notifications.first().type)
        assertEquals(restrictedCase.id, notifications.first().referenceId)

        // General chat filtering must exclude CLINICAL_CASE discussions
        val generalChats = repo.chats.value.filter { it.type != ConversationType.CLINICAL_CASE }
        assertTrue(generalChats.none { it.id == conversation.id })

        // Owner can switch access mode to OPEN and stranger gains access
        repo.syncCurrentUserFromAuth(owner)
        assertTrue(repo.updateCaseDiscussionAccess(restrictedCase.id, DiscussionAccessMode.OPEN, emptyList()))
        val updatedCase = repo.clinicalCases.value.first { it.id == restrictedCase.id }
        assertEquals(DiscussionAccessMode.OPEN, updatedCase.discussionAccessMode)
        assertTrue(updatedCase.canUserAccessDiscussion(stranger.id))
    }
}
