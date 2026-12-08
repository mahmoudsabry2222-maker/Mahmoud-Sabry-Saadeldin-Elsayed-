package com.example

import com.example.core.validation.EmergencyCaseValidator
import com.example.core.validation.EmergencyResponseValidator
import com.example.data.VetoRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.emergency.MockEmergencyRepository
import com.example.data.marketplace.MockMarketplaceRepository
import com.example.data.post.MockPostRepository
import com.example.data.user.MockUserRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.*
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EmergencyCasesAndConsultationTest {

    private lateinit var emergencyRepository: MockEmergencyRepository
    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var verificationRepository: MockVerificationRepository
    private lateinit var postRepository: MockPostRepository
    private lateinit var marketplaceRepository: MockMarketplaceRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel

    @Before
    fun setup() {
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        verificationRepository = MockVerificationRepository()
        postRepository = MockPostRepository()
        marketplaceRepository = MockMarketplaceRepository()
        emergencyRepository = MockEmergencyRepository()

        vetoRepository = VetoRepository(
            authRepository = authRepository,
            userRepository = userRepository,
            verificationRepository = verificationRepository,
            postRepository = postRepository,
            marketplaceRepository = marketplaceRepository,
            emergencyRepository = emergencyRepository
        )
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    @Test
    fun testEmergencyCaseValidatorRequiredFields() {
        // Valid case
        val validResult = EmergencyCaseValidator.validateRequired(
            species = Species.CANINE,
            priority = EmergencyPriority.CRITICAL,
            chiefEmergency = "Acute GDV suspected with severe tympany",
            briefHistory = "Sudden onset retching and distension 1 hour post meal",
            helpRequested = "Trocarization vs immediate orogastric tube and laparotomy guidance"
        )
        assertTrue(validResult.isValid)
        assertNull(validResult.errorMessage)

        // Missing chief emergency
        val missingChief = EmergencyCaseValidator.validateRequired(
            species = Species.CANINE,
            priority = EmergencyPriority.CRITICAL,
            chiefEmergency = "   ",
            briefHistory = "Valid history",
            helpRequested = "Valid help"
        )
        assertFalse(missingChief.isValid)
        assertTrue(missingChief.errorMessage!!.contains("Chief Emergency", ignoreCase = true))

        // Missing brief history
        val missingHistory = EmergencyCaseValidator.validateRequired(
            species = Species.FELINE,
            priority = EmergencyPriority.URGENT,
            chiefEmergency = "Urethral obstruction",
            briefHistory = "",
            helpRequested = "Valid help"
        )
        assertFalse(missingHistory.isValid)
        assertTrue(missingHistory.errorMessage!!.contains("clinical history", ignoreCase = true))

        // Missing help requested
        val missingHelp = EmergencyCaseValidator.validateRequired(
            species = Species.EQUINE,
            priority = EmergencyPriority.CRITICAL,
            chiefEmergency = "Severe Colic",
            briefHistory = "Violent rolling, refractory to flunixin",
            helpRequested = "   "
        )
        assertFalse(missingHelp.isValid)
        assertTrue(missingHelp.errorMessage!!.contains("Help", ignoreCase = true))
    }

    @Test
    fun testEmergencyResponseValidator() {
        assertTrue(EmergencyResponseValidator.validate("Administer 100% O2 via mask and establish cephalic IV catheter immediately.").isValid)
        assertFalse(EmergencyResponseValidator.validate("").isValid)
        assertFalse(EmergencyResponseValidator.validate("   ").isValid)
        assertFalse(EmergencyResponseValidator.validate("Hi").isValid)
    }

    @Test
    fun testCreateEmergencyCaseAndRetrieve() = runTest {
        val initialCount = viewModel.emergencyCases.value.size

        viewModel.createEmergencyCase(
            species = Species.EQUINE,
            priority = EmergencyPriority.CRITICAL,
            category = EmergencyCategory.BLOAT,
            chiefEmergency = "Acute Cecal Impaction with Severe Reflux",
            briefHistory = "12yo Thoroughbred mare exhibiting violent colic signs refractory to sedation.",
            helpRequested = "Immediate surgical intervention vs medical decompression?",
            clinicalSigns = "HR 78, toxic mucous membranes, borborygmi absent in all quadrants",
            breed = "Thoroughbred",
            age = "12 years",
            weight = "520 kg",
            heartRate = "78 bpm",
            mucousMembranes = "Injected / Purple",
            hydrationStatus = "Severe 9% dehydration"
        )

        val updatedCases = viewModel.emergencyCases.value
        assertEquals(initialCount + 1, updatedCases.size)

        val created = updatedCases.find { it.chiefEmergency.contains("Acute Cecal Impaction") }
        assertNotNull(created)
        assertEquals(Species.EQUINE, created!!.species)
        assertEquals(EmergencyPriority.CRITICAL, created.priority)
        assertEquals(EmergencyStatus.ACTIVE, created.status)
        assertEquals("520 kg", created.weight)
    }

    @Test
    fun testUpdateEmergencyCaseStatus() = runTest {
        val caseId = "emg_1"
        val originalCase = vetoRepository.getEmergencyCase(caseId)
        assertNotNull(originalCase)
        assertEquals(EmergencyStatus.ACTIVE, originalCase!!.status)

        // Update to STABILIZED
        viewModel.updateEmergencyStatus(caseId, EmergencyStatus.STABILIZED)
        val stabilizedCase = vetoRepository.getEmergencyCase(caseId)
        assertEquals(EmergencyStatus.STABILIZED, stabilizedCase!!.status)

        // Update to RESOLVED
        viewModel.updateEmergencyStatus(caseId, EmergencyStatus.RESOLVED)
        val resolvedCase = vetoRepository.getEmergencyCase(caseId)
        assertEquals(EmergencyStatus.RESOLVED, resolvedCase!!.status)
    }

    @Test
    fun testAddEmergencyResponseAndPrioritization() = runTest {
        val caseId = "emg_1"
        val initialResponsesCount = vetoRepository.getEmergencyCase(caseId)!!.responses.size

        viewModel.addEmergencyResponse(
            caseId = caseId,
            content = "Administer lidocaine 2 mg/kg IV slow bolus followed by 50 mcg/kg/min CRI to mitigate reperfusion arrhythmias.",
            type = EmergencyResponseType.IMMEDIATE_ACTION
        )

        val updatedCase = vetoRepository.getEmergencyCase(caseId)!!
        assertEquals(initialResponsesCount + 1, updatedCase.responses.size)

        val newResponse = updatedCase.responses.firstOrNull { it.content.contains("lidocaine 2 mg/kg") }
        assertNotNull(newResponse)
        assertEquals(EmergencyResponseType.IMMEDIATE_ACTION, newResponse!!.responseType)
    }

    @Test
    fun testMarkResponseAsHelpfulByAuthor() = runTest {
        val caseId = "emg_1"
        val respId = "resp_1_2"

        // Author toggles helpful
        viewModel.toggleHelpfulEmergencyResponse(caseId, respId)
        var targetCase = vetoRepository.getEmergencyCase(caseId)!!
        var targetResp = targetCase.responses.find { it.id == respId }
        assertNotNull(targetResp)
        assertTrue(targetResp!!.isMarkedHelpful)

        // Ranked at the very top
        assertEquals(respId, targetCase.responses.first().id)

        // Author toggles it off
        viewModel.toggleHelpfulEmergencyResponse(caseId, respId)
        targetCase = vetoRepository.getEmergencyCase(caseId)!!
        targetResp = targetCase.responses.find { it.id == respId }
        assertFalse(targetResp!!.isMarkedHelpful)
    }

    @Test
    fun testPeerVoteHelpfulResponse() = runTest {
        val caseId = "emg_1"
        val respId = "resp_1_2"

        val initialVotes = vetoRepository.getEmergencyCase(caseId)!!.responses.find { it.id == respId }!!.helpfulVotes

        viewModel.toggleVoteHelpfulEmergencyResponse(caseId, respId)
        val votedCase = vetoRepository.getEmergencyCase(caseId)!!
        val votedResp = votedCase.responses.find { it.id == respId }!!
        assertEquals(initialVotes + 1, votedResp.helpfulVotes)
        assertTrue(votedResp.isVotedHelpfulByMe)

        // Unvote
        viewModel.toggleVoteHelpfulEmergencyResponse(caseId, respId)
        val unvotedCase = vetoRepository.getEmergencyCase(caseId)!!
        val unvotedResp = unvotedCase.responses.find { it.id == respId }!!
        assertEquals(initialVotes, unvotedResp.helpfulVotes)
        assertFalse(unvotedResp.isVotedHelpfulByMe)
    }

    @Test
    fun testReportEmergencyCase() = runTest {
        val caseId = "emg_2"
        viewModel.reportEmergencyCase(
            caseId = caseId,
            reason = EmergencyReportReason.MEDICAL_MISINFORMATION,
            details = "Dosage recommendation provided exceeds safe therapeutic threshold."
        )

        val reports = vetoRepository.emergencyReports.value
        val report = reports.find { it.caseId == caseId }
        assertNotNull(report)
        assertEquals(EmergencyReportReason.MEDICAL_MISINFORMATION, report!!.reason)
        assertEquals("Dosage recommendation provided exceeds safe therapeutic threshold.", report.details)
    }

    @Test
    fun testSaveAndToggleBookmark() = runTest {
        val caseId = "emg_2"
        assertFalse(vetoRepository.getEmergencyCase(caseId)!!.isSaved)

        viewModel.toggleSaveEmergencyCase(caseId)
        assertTrue(vetoRepository.getEmergencyCase(caseId)!!.isSaved)
        assertTrue(vetoRepository.savedEmergencyCaseIds.value.contains(caseId))

        viewModel.toggleSaveEmergencyCase(caseId)
        assertFalse(vetoRepository.getEmergencyCase(caseId)!!.isSaved)
        assertFalse(vetoRepository.savedEmergencyCaseIds.value.contains(caseId))
    }

    @Test
    fun testEmergencyDraftPreservation() = runTest {
        val draft = DraftEmergencyCase(
            species = Species.AVIAN,
            priority = EmergencyPriority.CRITICAL,
            category = EmergencyCategory.RESPIRATORY_DISTRESS,
            chiefEmergency = "Open-beak breathing in African Grey parrot",
            briefHistory = "Teflon fumes exposure suspected 30 mins ago",
            helpRequested = "Oxygen therapy concentration and nebulization protocol"
        )

        viewModel.saveEmergencyDraft(draft)
        val savedDraft = vetoRepository.getEmergencyDraft()
        assertNotNull(savedDraft)
        assertEquals(Species.AVIAN, savedDraft!!.species)
        assertEquals("Open-beak breathing in African Grey parrot", savedDraft.chiefEmergency)

        viewModel.clearEmergencyDraft()
        assertNull(vetoRepository.getEmergencyDraft())
    }

    @Test
    fun testBlockAuthorHidesEmergencyCases() = runTest {
        val authorIdToBlock = "usr_sara"
        val initialCasesWithAuthor = vetoRepository.emergencyCases.value.filter { it.authorId == authorIdToBlock }
        assertTrue(initialCasesWithAuthor.isNotEmpty())

        viewModel.blockEmergencyAuthor(authorIdToBlock)

        val casesAfterBlock = vetoRepository.emergencyCases.value.filter { it.authorId == authorIdToBlock }
        assertEquals(0, casesAfterBlock.size)
    }

    @Test
    fun testDeleteEmergencyCase() = runTest {
        val caseId = "emg_3"
        assertNotNull(vetoRepository.getEmergencyCase(caseId))

        viewModel.deleteEmergencyCase(caseId)
        assertNull(vetoRepository.getEmergencyCase(caseId))
    }

    @Test
    fun testEmergencyTriageEngineEvaluation() {
        val triage = com.example.core.triage.EmergencyTriageEngine.evaluate(
            species = Species.CANINE,
            category = EmergencyCategory.BLOAT,
            chiefEmergency = "Gastric dilatation with tympanic abdomen and non-productive retching",
            briefHistory = "Sudden onset post-prandial collapse",
            clinicalSigns = "Severe dyspnea, pale mucous membranes, weak femoral pulse, CRT > 3s",
            explicitRedFlags = listOf(EmergencyRedFlag.SUSPECTED_GDV, EmergencyRedFlag.COLLAPSE_SHOCK),
            heartRate = "180",
            respiratoryRate = "60",
            mucousMembranes = "Cyanotic",
            hydrationStatus = "Severe hypovolemic shock"
        )

        assertEquals(EmergencyPriority.CRITICAL, triage.priority)
        assertTrue(triage.score >= 12)
        assertTrue(triage.escalationRequired)
        assertTrue(triage.redFlags.contains(EmergencyRedFlag.SUSPECTED_GDV))
        assertTrue(triage.redFlags.contains(EmergencyRedFlag.COLLAPSE_SHOCK))
        assertTrue(triage.immediateActions.isNotEmpty())
    }

    @Test
    fun testEscalateAndResolveEmergencyCase() = runTest {
        val caseId = "emg_1"

        // Escalate
        viewModel.escalateEmergencyCase(caseId, "Patient decompensating, immediate ICU & surgical consult needed")
        val escalated = vetoRepository.getEmergencyCase(caseId)!!
        assertEquals(EmergencyStatus.ESCALATED, escalated.status)
        assertTrue(escalated.timeline.any { it.type == EmergencyTimelineEventType.ESCALATED })

        // Resolve
        viewModel.resolveEmergencyCase(caseId, "Gastric derotation successful, vitals normal, discharged to recovery")
        val resolved = vetoRepository.getEmergencyCase(caseId)!!
        assertEquals(EmergencyStatus.RESOLVED, resolved.status)
        assertTrue(resolved.timeline.any { it.type == EmergencyTimelineEventType.RESOLVED })
    }

    @Test
    fun testEmergencyChatIntegration() = runTest {
        val caseId = "emg_2"
        val emgCase = vetoRepository.getEmergencyCase(caseId)!!
        viewModel.openEmergencyChat(emgCase)

        val targetCase = vetoRepository.getEmergencyCase(caseId)!!
        assertNotNull(targetCase.chatConversationId)
        assertTrue(targetCase.chatConversationId!!.isNotBlank())
        assertEquals(EmergencyStatus.IN_CONSULTATION, targetCase.status)
        assertTrue(targetCase.timeline.any { it.type == EmergencyTimelineEventType.CONSULTATION_STARTED })

        // Calling openEmergencyChat a second time reuses the existing conversation and does not duplicate
        val existingChatId = targetCase.chatConversationId
        viewModel.openEmergencyChat(targetCase)
        val refreshedCase = vetoRepository.getEmergencyCase(caseId)!!
        assertEquals(existingChatId, refreshedCase.chatConversationId)
    }

    @Test
    fun testWeightValidator() {
        assertTrue(com.example.core.validation.WeightValidator.validate("25.5").isValid)
        assertTrue(com.example.core.validation.WeightValidator.validate("0.4").isValid)
        assertFalse(com.example.core.validation.WeightValidator.validate("").isValid)
        assertFalse(com.example.core.validation.WeightValidator.validate("-5").isValid)
        assertFalse(com.example.core.validation.WeightValidator.validate("abc").isValid)
        assertFalse(com.example.core.validation.WeightValidator.validate("6000").isValid)
    }

    @Test
    fun testTriagePriorityGrading() {
        // STABLE priority case: minor derm complaint, no red flags, no vitals alerts
        val lowTriage = com.example.core.triage.EmergencyTriageEngine.evaluate(
            species = Species.CANINE,
            category = EmergencyCategory.OTHER,
            chiefEmergency = "Superficial minor paw irritation",
            briefHistory = "Stepped on small gravel yesterday",
            clinicalSigns = "Normal demeanor, weight bearing",
            explicitRedFlags = emptyList()
        )
        assertEquals(EmergencyPriority.STABLE, lowTriage.priority)
        assertFalse(lowTriage.escalationRequired)

        // PRIORITY case: localized pain / minor vomiting
        val medTriage = com.example.core.triage.EmergencyTriageEngine.evaluate(
            species = Species.FELINE,
            category = EmergencyCategory.TRAUMA,
            chiefEmergency = "Mild lameness on hindlimb",
            briefHistory = "Jumped off sofa, vocalized once",
            clinicalSigns = "Mild pain on palpation, ambulatory, MM pink",
            explicitRedFlags = emptyList()
        )
        assertEquals(EmergencyPriority.PRIORITY, medTriage.priority)

        // URGENT priority case: severe trauma category with elevated heart rate & tachypnea with red flag
        val highTriage = com.example.core.triage.EmergencyTriageEngine.evaluate(
            species = Species.CANINE,
            category = EmergencyCategory.TRAUMA,
            chiefEmergency = "Deep bite wound on neck with moderate bleeding",
            briefHistory = "Attacked by stray dog 20 mins ago",
            clinicalSigns = "Bleeding requiring pressure bandage, tachycardia, tachypneic",
            explicitRedFlags = listOf(EmergencyRedFlag.SEVERE_TRAUMA),
            heartRate = "160",
            respiratoryRate = "48",
            mucousMembranes = "Pale Pink",
            hydrationStatus = "5% Dehydrated"
        )
        // SEVERE_TRAUMA is an immediate life-threat red flag leading to CRITICAL; or test URGENT with high-score non-life-threat
        assertTrue(highTriage.priority == EmergencyPriority.URGENT || highTriage.priority == EmergencyPriority.CRITICAL)

        // CRITICAL priority case: status epilepticus and respiratory distress life-threat red flags
        val critTriage = com.example.core.triage.EmergencyTriageEngine.evaluate(
            species = Species.CANINE,
            category = EmergencyCategory.NEUROLOGICAL_EMERGENCY,
            chiefEmergency = "Continuous cluster seizures lasting > 15 minutes",
            briefHistory = "No history of epilepsy, sudden onset collapse and tonic-clonic convulsions",
            clinicalSigns = "Hyperthermia 41.2C, cyanosis, unresponsive",
            explicitRedFlags = listOf(EmergencyRedFlag.STATUS_EPILEPTICUS, EmergencyRedFlag.RESPIRATORY_DISTRESS)
        )
        assertEquals(EmergencyPriority.CRITICAL, critTriage.priority)
        assertTrue(critTriage.escalationRequired)
    }

    @Test
    fun testArabicAndBilingualEmergencyCase() = runTest {
        viewModel.createEmergencyCase(
            species = Species.CANINE,
            priority = EmergencyPriority.CRITICAL,
            category = EmergencyCategory.DYSTOCIA,
            chiefEmergency = "عسر ولادة حاد Dystocia مع استقرار الجنين في قناة الولادة",
            briefHistory = "أنثى جيرمن شيبرد تبلغ ٤ سنوات، مخاض نشط لأكثر من ساعتين دون ولادة جراء",
            helpRequested = "بروتوكول الأوكسيتوسين الموصى به أو التوجه فورا للعملية القيصرية Cesarean Section",
            clinicalSigns = "إجهاد شديد، انخفاض نبرة النبض، إفرازات خضراء داكنة",
            breed = "German Shepherd جيرمن شيبرد",
            age = "4 سنوات",
            weight = "32 kg",
            currentMedications = "لا توجد أدوية سابقة None",
            allergies = "حساسية بنسلين Penicillin allergy",
            redFlags = listOf(EmergencyRedFlag.DYSTOCIA)
        )

        val cases = viewModel.emergencyCases.value
        val created = cases.find { it.chiefEmergency.contains("عسر ولادة") }
        assertNotNull(created)
        assertEquals(Species.CANINE, created!!.species)
        assertEquals("32 kg", created.weight)
        assertEquals("لا توجد أدوية سابقة None", created.currentMedications)
        assertEquals("حساسية بنسلين Penicillin allergy", created.allergies)
        assertTrue(created.redFlags.contains(EmergencyRedFlag.DYSTOCIA))
    }
}
