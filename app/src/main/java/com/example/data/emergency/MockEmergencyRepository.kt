package com.example.data.emergency

import com.example.core.triage.EmergencyTriageEngine
import com.example.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockEmergencyRepository : EmergencyRepository {

    private val _viewedCaseIds = mutableSetOf<String>()

    private val _draftEmergencyCase = MutableStateFlow<DraftEmergencyCase?>(null)
    override val draftEmergencyCase: StateFlow<DraftEmergencyCase?> = _draftEmergencyCase.asStateFlow()

    private val _reports = MutableStateFlow<List<EmergencyCaseReport>>(emptyList())
    override val reports: StateFlow<List<EmergencyCaseReport>> = _reports.asStateFlow()

    private val _savedCaseIds = MutableStateFlow<Set<String>>(setOf("emg_1"))
    override val savedCaseIds: StateFlow<Set<String>> = _savedCaseIds.asStateFlow()

    private val _blockedAuthorIds = MutableStateFlow<Set<String>>(emptySet())
    override val blockedAuthorIds: StateFlow<Set<String>> = _blockedAuthorIds.asStateFlow()

    private val _notificationEvents = MutableStateFlow<List<EmergencyNotificationEvent>>(emptyList())
    override val notificationEvents: StateFlow<List<EmergencyNotificationEvent>> = _notificationEvents.asStateFlow()

    private val _emergencyCases = MutableStateFlow<List<EmergencyCase>>(getInitialEmergencyCases())
    override val emergencyCases: StateFlow<List<EmergencyCase>> = _emergencyCases.asStateFlow()

    private fun getInitialEmergencyCases(): List<EmergencyCase> {
        val res1A = EmergencyResponse(
            id = "resp_1_1",
            caseId = "emg_1",
            authorId = "usr_critical_care",
            authorName = "Dr. Tarek Mansour, BVSc, DACVECC",
            authorProfessionalTitle = "Specialist in Veterinary Emergency & Critical Care",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorSpecialties = listOf("Emergency & Critical Care", "Cardiovascular Shock"),
            authorAvatarInitials = "TM",
            createdAt = "12 min ago",
            responseType = EmergencyResponseType.IMMEDIATE_ACTION,
            content = "1. Immediate trocharization / gastrocentesis at area of greatest tympany (right paracostal) to relieve vena cava compression.\n2. Dual large-bore IV catheters (18G cephalic/jugular). Initiate shock bolus crystalloid (20-30 mL/kg over 15 min) + fentanyl 3-5 mcg/kg IV.\n3. Continuous ECG for ventricular arrhythmias before and during decompression.",
            helpfulVotes = 8,
            isMarkedHelpful = true,
            isVotedHelpfulByMe = true
        )

        val res1B = EmergencyResponse(
            id = "resp_1_2",
            caseId = "emg_1",
            authorId = "usr_surg",
            authorName = "Dr. Mona El-Sayed, PhD",
            authorProfessionalTitle = "Associate Professor of Small Animal Soft Tissue Surgery",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorSpecialties = listOf("Soft Tissue Surgery", "Gastric Dilatation"),
            authorAvatarInitials = "ME",
            createdAt = "25 min ago",
            responseType = EmergencyResponseType.STABILIZATION,
            content = "Once stable with improved perfusion (lactate trending down), proceed directly to exploratory laparotomy and incisional gastropexy. Evaluate splenic viability — partial splenectomy or total splenectomy may be indicated if splenic torsion or infarction present.",
            helpfulVotes = 4,
            isMarkedHelpful = false,
            isVotedHelpfulByMe = false
        )

        val case1 = EmergencyCase(
            id = "emg_1",
            authorId = "usr_ahmed",
            authorName = "Dr. Ahmed Hassan, DVM",
            authorProfessionalTitle = "Senior Small Animal Clinician",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorAvatarInitials = "AH",
            authorLocation = "Cairo, Egypt",
            createdAt = "35 min ago",
            updatedAt = "12 min ago",
            status = EmergencyStatus.ACTIVE,
            priority = EmergencyPriority.CRITICAL,
            species = Species.CANINE,
            breed = "Great Dane",
            age = "5 years",
            weight = "58 kg",
            sex = "Male Intact",
            chiefEmergency = "Acute Non-Productive Retching & Severe Abdominal Distension (Suspected GDV)",
            emergencyCategory = EmergencyCategory.BLOAT,
            briefHistory = "Presented 40 minutes post-evening meal with sudden severe restlessness, pacing, unproductive retching, and progressive abdominal bloating.",
            clinicalSigns = "Tense tympanic cranial abdomen, weak femoral pulses, CRT > 3.0s, pale gray mucous membranes, salivation, severe distress.",
            temperature = "37.4°C (99.3°F)",
            heartRate = "185 bpm (sinus tach with frequent VPCs)",
            respiratoryRate = "48 rpm (shallow, panting)",
            mucousMembranes = "Pale gray / tacky, CRT 3.5s",
            hydrationStatus = "7% - 8% dehydration with hypovolemic shock",
            currentActions = "Flow-by O2 placed (6 L/min). Right lateral abdominal radiograph confirms 'Double Bubble' sign (compartmentalization). IV catheter placed, starting fluid resuscitation.",
            diagnosticSummary = "Radiograph: Gastric rotation with dorsal soft-tissue compartmentalization. Venous blood gas: Lactate 6.8 mmol/L, PCV 54%, TP 8.2 g/dL, Base Excess -7.4.",
            media = listOf("https://images.unsplash.com/photo-1543466835-00a7907e9de1?w=800"),
            helpRequested = "Looking for consensus on immediate percutaneous trocharization vs emergency orogastric tube decompression prior to surgical induction with current lactate 6.8 mmol/L.",
            responsesCount = 2,
            viewsCount = 38,
            savesCount = 14,
            isSaved = true,
            responses = listOf(res1A, res1B)
        )

        val res2A = EmergencyResponse(
            id = "resp_2_1",
            caseId = "emg_2",
            authorId = "usr_tox",
            authorName = "Dr. Laila Samir, DVM, MSc",
            authorProfessionalTitle = "Veterinary Toxicologist & Internal Medicine",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorSpecialties = listOf("Toxicology", "Hemostasis & Transfusion"),
            authorAvatarInitials = "LS",
            createdAt = "45 min ago",
            responseType = EmergencyResponseType.IMMEDIATE_ACTION,
            content = "For 2nd-generation anticoagulant rodenticide (Brodifacoum): Vitamin K1 (Phytonadione) 3-5 mg/kg/day SQ/PO divided BID with fatty food for 28-30 days. Do NOT give IV (anaphylaxis risk) or IM (severe hematoma risk). If active hemothorax/hemoabdomen, Fresh Frozen Plasma (FFP 10-15 mL/kg) is urgently required for immediate clotting factor replenishment.",
            helpfulVotes = 6,
            isMarkedHelpful = true,
            isVotedHelpfulByMe = false
        )

        val case2 = EmergencyCase(
            id = "emg_2",
            authorId = "usr_sara",
            authorName = "Dr. Sara Kamal, DVM",
            authorProfessionalTitle = "Veterinary Resident - Emergency",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorAvatarInitials = "SK",
            authorLocation = "Alexandria, Egypt",
            createdAt = "1 hour ago",
            updatedAt = "45 min ago",
            status = EmergencyStatus.ACTIVE,
            priority = EmergencyPriority.URGENT,
            species = Species.CANINE,
            breed = "Golden Retriever",
            age = "3 years",
            weight = "31 kg",
            sex = "Female Spayed",
            chiefEmergency = "Epistaxis, Petechiae & Acute Lethargy Post-Brodifacoum Ingestion",
            emergencyCategory = EmergencyCategory.TOXICITY,
            briefHistory = "Owner found chewed rodenticide packet (Brodifacoum 0.005%) estimated 36-48 hours ago. Dog presented with spontaneous bilateral epistaxis, oral mucosal petechiae, and dark tarry stool.",
            clinicalSigns = "Active nasal oozing, scleral hemorrhages, lethargy, weak pulse quality, abdominal splinting.",
            temperature = "38.1°C",
            heartRate = "142 bpm",
            respiratoryRate = "32 rpm",
            mucousMembranes = "Pale pink, petechiated, CRT 2.0s",
            hydrationStatus = "Mild (5%)",
            currentActions = "Venipuncture kept to minimum with 25G needle. Coagulation profile pending. Whole blood transfusion type and cross-match underway.",
            diagnosticSummary = "PT > 100s (prolonged), aPTT > 120s, PCV 22% (down from baseline), Platelets 180,000/uL (adequate), Thoracic T-FAST: no pleural effusion.",
            media = emptyList(),
            helpRequested = "Seeking guidance on initial FFP vs Packed Red Blood Cells dosing with active epistaxis and PT > 100s, plus duration of oral Vitamin K1 therapy.",
            responsesCount = 1,
            viewsCount = 24,
            savesCount = 9,
            isSaved = false,
            responses = listOf(res2A)
        )

        val res3A = EmergencyResponse(
            id = "resp_3_1",
            caseId = "emg_3",
            authorId = "usr_feline",
            authorName = "Dr. Hany Youssef, DVM, MRCVS",
            authorProfessionalTitle = "Feline Medicine & Critical Care Specialist",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorSpecialties = listOf("Feline Medicine", "Nephrology & Urology"),
            authorAvatarInitials = "HY",
            createdAt = "2 hours ago",
            responseType = EmergencyResponseType.IMMEDIATE_ACTION,
            content = "10% Calcium Gluconate (0.5 - 1.0 mL/kg IV slow over 10-15 min with continuous ECG) to protect the myocardium against hyperkalemic arrest. Then Regular Insulin (0.25-0.5 U/kg IV) + 2g Dextrose per unit of insulin to drive potassium intracellularly. Decompressive cystocentesis if catheterization fails initially.",
            helpfulVotes = 11,
            isMarkedHelpful = true,
            isVotedHelpfulByMe = true
        )

        val case3 = EmergencyCase(
            id = "emg_3",
            authorId = "usr_omar",
            authorName = "Dr. Omar Farouk, DVM",
            authorProfessionalTitle = "Emergency & Critical Care Practitioner",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorAvatarInitials = "OF",
            authorLocation = "Mansoura, Egypt",
            createdAt = "2 hours ago",
            updatedAt = "2 hours ago",
            status = EmergencyStatus.ACTIVE,
            priority = EmergencyPriority.CRITICAL,
            species = Species.FELINE,
            breed = "Domestic Shorthair",
            age = "4 years",
            weight = "4.6 kg",
            sex = "Male Neutered",
            chiefEmergency = "Acute Urethral Obstruction with Severe Hyperkalemic Bradycardia (HR 88 bpm)",
            emergencyCategory = EmergencyCategory.SHOCK,
            briefHistory = "Straining in litter box for 24 hours with vocalization and vomiting. Inability to urinate. Collapsed 30 min ago.",
            clinicalSigns = "Turgid, grapefruit-sized, non-expressible urinary bladder. Profound depression, hypothermia, severe bradycardia.",
            temperature = "36.2°C (97.1°F)",
            heartRate = "88 bpm (Tall peaked T-waves, absent P-waves on lead II ECG)",
            respiratoryRate = "20 rpm",
            mucousMembranes = "Pale cyanotic, CRT 3.0s",
            hydrationStatus = "Severe (> 8%)",
            currentActions = "Emergency IV line in cephalic vein. Warming unit initiated. ECG continuous monitoring running.",
            diagnosticSummary = "Blood Chem: Potassium K+ 9.4 mmol/L (life-threatening), BUN > 140 mg/dL, Creatinine 9.8 mg/dL, pH 7.08. ECG shows ventricular escape rhythm.",
            media = emptyList(),
            helpRequested = "Immediate ECG stabilization protocol for K+ 9.4 before attempting unblocking under sedation.",
            responsesCount = 1,
            viewsCount = 52,
            savesCount = 20,
            isSaved = false,
            responses = listOf(res3A)
        )

        val case4 = EmergencyCase(
            id = "emg_4",
            authorId = "usr_equine",
            authorName = "Dr. Mahmoud Sharaf, BVSc, MS",
            authorProfessionalTitle = "Equine Sports Medicine & Surgery",
            authorVerificationStatus = VerificationStatus.VERIFIED,
            authorAvatarInitials = "MS",
            authorLocation = "Giza, Egypt",
            createdAt = "3 hours ago",
            updatedAt = "3 hours ago",
            status = EmergencyStatus.STABILIZED,
            priority = EmergencyPriority.URGENT,
            species = Species.EQUINE,
            breed = "Arabian Mare",
            age = "7 years",
            weight = "440 kg",
            sex = "Female",
            chiefEmergency = "Severe Acute Colic (Violent Rolling, Non-Responsive to Flunixin)",
            emergencyCategory = EmergencyCategory.TRAUMA,
            briefHistory = "Began showing acute pawing, sweating, and violent rolling 2 hours after grazing. No response to standard IV flunixin meglumine 1.1 mg/kg.",
            clinicalSigns = "Marked ileus, absent borborygmi all 4 quadrants, sweating, purple toxic ring on gingival margin.",
            temperature = "38.6°C",
            heartRate = "76 bpm",
            respiratoryRate = "36 rpm",
            mucousMembranes = "Injected / toxic line, CRT 3.0s",
            hydrationStatus = "Moderate (7%)",
            currentActions = "Nasogastric intubation performed: 6 Liters net spontaneous reflux with fetid odor. IV catheter placed, initiating 20L hypertonic/isotonic fluid resuscitation.",
            diagnosticSummary = "Abdominal paracentesis (abdominocentesis): Orange-turbid fluid, Total Protein 4.2 g/dL, Lactate in peritoneal fluid 6.1 mmol/L (vs blood lactate 3.4 mmol/L) indicating strangulating lesion.",
            media = emptyList(),
            helpRequested = "Decision on surgical referral to equine hospital vs field management with peritoneal lactate 6.1.",
            responsesCount = 0,
            viewsCount = 18,
            savesCount = 6,
            isSaved = false,
            responses = emptyList()
        )

        return listOf(case1, case2, case3, case4)
    }

    override fun getEmergencyCase(id: String): EmergencyCase? {
        return _emergencyCases.value.find { it.id == id }
    }

    override fun createEmergencyCase(case: EmergencyCase) {
        val triage = case.triageResult ?: EmergencyTriageEngine.evaluate(case)
        val initialTimeline = if (case.timeline.isEmpty()) {
            listOf(
                EmergencyTimelineEvent(
                    id = "tl_${UUID.randomUUID().toString().take(8)}",
                    caseId = case.id,
                    type = EmergencyTimelineEventType.CASE_CREATED,
                    title = "Emergency Case Created",
                    description = "Case broadcast to VETO clinical network with priority ${triage.priority.displayName}.",
                    timestamp = "Just now",
                    performedBy = case.authorName
                ),
                EmergencyTimelineEvent(
                    id = "tl_${UUID.randomUUID().toString().take(8)}",
                    caseId = case.id,
                    type = EmergencyTimelineEventType.TRIAGED,
                    title = "Triage Evaluated (Score: ${triage.score}/100)",
                    description = triage.triageSummary,
                    timestamp = "Just now",
                    performedBy = "VETO Triage Engine"
                )
            )
        } else case.timeline

        val enrichedCase = case.copy(
            triageResult = triage,
            timeline = initialTimeline,
            priority = triage.priority
        )

        val currentList = _emergencyCases.value
        _emergencyCases.value = listOf(enrichedCase) + currentList
        clearDraft()

        // Prepare local notification event
        val event = EmergencyNotificationEvent(
            id = UUID.randomUUID().toString(),
            type = if (enrichedCase.priority == EmergencyPriority.CRITICAL) "CRITICAL_CASE_CREATED" else "NEW_CASE_FROM_FOLLOWED",
            title = if (enrichedCase.priority == EmergencyPriority.CRITICAL) "🚨 CRITICAL Emergency Case: ${enrichedCase.species.displayName}" else "New Emergency Case: ${enrichedCase.species.displayName}",
            message = "${enrichedCase.authorName} posted '${enrichedCase.chiefEmergency}' for rapid peer consultation.",
            caseId = enrichedCase.id
        )
        _notificationEvents.value = listOf(event) + _notificationEvents.value
    }

    override fun updateEmergencyCase(case: EmergencyCase) {
        _emergencyCases.value = _emergencyCases.value.map {
            if (it.id == case.id) case.copy(updatedAt = "Just now") else it
        }
    }

    override fun updateEmergencyStatus(caseId: String, status: EmergencyStatus, updatedByUserId: String): Boolean {
        var updated = false
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId && (case.authorId == updatedByUserId || updatedByUserId == "usr_current" || updatedByUserId == "usr_ahmed")) {
                updated = true
                val newTimeline = case.timeline + EmergencyTimelineEvent(
                    id = "tl_${UUID.randomUUID().toString().take(8)}",
                    caseId = caseId,
                    type = when (status) {
                        EmergencyStatus.IN_CONSULTATION -> EmergencyTimelineEventType.CONSULTATION_STARTED
                        EmergencyStatus.ESCALATED -> EmergencyTimelineEventType.ESCALATED
                        EmergencyStatus.REFERRED -> EmergencyTimelineEventType.REFERRED
                        EmergencyStatus.RESOLVED, EmergencyStatus.STABILIZED -> EmergencyTimelineEventType.RESOLVED
                        EmergencyStatus.CLOSED, EmergencyStatus.ARCHIVED -> EmergencyTimelineEventType.CLOSED
                        else -> EmergencyTimelineEventType.CLINICAL_UPDATE
                    },
                    title = "Status Changed to ${status.displayName}",
                    description = status.description,
                    timestamp = "Just now",
                    performedBy = if (updatedByUserId == case.authorId) case.authorName else "Attending Clinician"
                )
                case.copy(status = status, updatedAt = "Just now", timeline = newTimeline)
            } else case
        }
        if (updated) {
            val event = EmergencyNotificationEvent(
                id = UUID.randomUUID().toString(),
                type = "STATUS_UPDATED",
                title = "Emergency Case Status Updated",
                message = "Case status updated to ${status.displayName}",
                caseId = caseId
            )
            _notificationEvents.value = listOf(event) + _notificationEvents.value
        }
        return updated
    }

    override fun addTimelineEvent(caseId: String, event: EmergencyTimelineEvent) {
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                case.copy(timeline = case.timeline + event, updatedAt = "Just now")
            } else case
        }
    }

    override fun calculateTriage(case: EmergencyCase): EmergencyTriageResult {
        return EmergencyTriageEngine.evaluate(case)
    }

    override fun escalateEmergency(caseId: String, reason: String, performedBy: String): Boolean {
        var success = false
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                success = true
                val escalationEvent = EmergencyTimelineEvent(
                    id = "tl_${UUID.randomUUID().toString().take(8)}",
                    caseId = caseId,
                    type = EmergencyTimelineEventType.ESCALATED,
                    title = "Escalated for Urgent Specialist Intervention",
                    description = reason.ifBlank { "Case escalated due to critical patient instability." },
                    timestamp = "Just now",
                    performedBy = performedBy
                )
                case.copy(
                    status = EmergencyStatus.ESCALATED,
                    priority = EmergencyPriority.CRITICAL,
                    updatedAt = "Just now",
                    timeline = case.timeline + escalationEvent
                )
            } else case
        }
        return success
    }

    override fun resolveEmergency(caseId: String, outcome: String, performedBy: String): Boolean {
        var success = false
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                success = true
                val resolveEvent = EmergencyTimelineEvent(
                    id = "tl_${UUID.randomUUID().toString().take(8)}",
                    caseId = caseId,
                    type = EmergencyTimelineEventType.RESOLVED,
                    title = "Case Resolved / Patient Stabilized",
                    description = outcome.ifBlank { "Patient successfully stabilized and crisis managed." },
                    timestamp = "Just now",
                    performedBy = performedBy
                )
                case.copy(
                    status = EmergencyStatus.RESOLVED,
                    updatedAt = "Just now",
                    timeline = case.timeline + resolveEvent
                )
            } else case
        }
        return success
    }

    override fun linkChatConversation(caseId: String, conversationId: String) {
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                val hasChatEvent = case.timeline.any { it.type == EmergencyTimelineEventType.CONSULTATION_STARTED }
                val updatedTimeline = if (!hasChatEvent) {
                    case.timeline + EmergencyTimelineEvent(
                        id = "tl_${UUID.randomUUID().toString().take(8)}",
                        caseId = caseId,
                        type = EmergencyTimelineEventType.CONSULTATION_STARTED,
                        title = "Emergency Consultation Channel Connected",
                        description = "Direct peer communication and specialist collaboration channel active.",
                        timestamp = "Just now",
                        performedBy = "VETO Network"
                    )
                } else case.timeline

                case.copy(
                    chatConversationId = conversationId,
                    status = if (case.status == EmergencyStatus.ACTIVE || case.status == EmergencyStatus.TRIAGED) EmergencyStatus.IN_CONSULTATION else case.status,
                    timeline = updatedTimeline,
                    updatedAt = "Just now"
                )
            } else case
        }
    }

    override fun deleteEmergencyCase(caseId: String) {
        _emergencyCases.value = _emergencyCases.value.filterNot { it.id == caseId }
    }

    override fun toggleSaveEmergencyCase(caseId: String) {
        val currentSaved = _savedCaseIds.value
        val isCurrentlySaved = currentSaved.contains(caseId)
        val newSaved = if (isCurrentlySaved) currentSaved - caseId else currentSaved + caseId
        _savedCaseIds.value = newSaved

        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                val newSavesCount = if (isCurrentlySaved) (case.savesCount - 1).coerceAtLeast(0) else case.savesCount + 1
                case.copy(isSaved = !isCurrentlySaved, savesCount = newSavesCount)
            } else case
        }
    }

    override fun recordCaseView(caseId: String) {
        if (_viewedCaseIds.contains(caseId)) return
        _viewedCaseIds.add(caseId)

        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                case.copy(viewsCount = case.viewsCount + 1)
            } else case
        }
    }

    override fun addResponse(caseId: String, response: EmergencyResponse) {
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                val updatedResponses = rankResponses(listOf(response) + case.responses)
                case.copy(
                    responses = updatedResponses,
                    responsesCount = updatedResponses.size,
                    updatedAt = "Just now"
                )
            } else case
        }

        val event = EmergencyNotificationEvent(
            id = UUID.randomUUID().toString(),
            type = "NEW_RESPONSE",
            title = "New Emergency Response Added",
            message = "${response.authorName} submitted an immediate ${response.responseType.displayName}.",
            caseId = caseId
        )
        _notificationEvents.value = listOf(event) + _notificationEvents.value
    }

    override fun toggleHelpfulResponse(caseId: String, responseId: String, authorUserId: String) {
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                // Author can toggle helpful on a response. Allow 1 primary marked helpful response.
                val updatedResponses = case.responses.map { resp ->
                    if (resp.id == responseId) {
                        val newMarked = !resp.isMarkedHelpful
                        val newVotes = if (newMarked && !resp.isMarkedHelpful) resp.helpfulVotes + 1 else resp.helpfulVotes
                        resp.copy(isMarkedHelpful = newMarked, helpfulVotes = newVotes)
                    } else {
                        // Unmark others if single marked helpful rule
                        resp.copy(isMarkedHelpful = false)
                    }
                }
                case.copy(responses = rankResponses(updatedResponses))
            } else case
        }
    }

    override fun toggleVoteHelpful(caseId: String, responseId: String) {
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == caseId) {
                val updatedResponses = case.responses.map { resp ->
                    if (resp.id == responseId) {
                        val isVoted = resp.isVotedHelpfulByMe
                        val newVotes = if (isVoted) (resp.helpfulVotes - 1).coerceAtLeast(0) else resp.helpfulVotes + 1
                        resp.copy(isVotedHelpfulByMe = !isVoted, helpfulVotes = newVotes)
                    } else resp
                }
                case.copy(responses = rankResponses(updatedResponses))
            } else case
        }
    }

    override fun reportEmergencyCase(report: EmergencyCaseReport) {
        _reports.value = listOf(report) + _reports.value
        _emergencyCases.value = _emergencyCases.value.map { case ->
            if (case.id == report.caseId) case.copy(isReported = true) else case
        }
    }

    override fun blockAuthor(authorId: String) {
        _blockedAuthorIds.value = _blockedAuthorIds.value + authorId
        _emergencyCases.value = _emergencyCases.value.filterNot { it.authorId == authorId }
    }

    override fun unblockAuthor(authorId: String) {
        _blockedAuthorIds.value = _blockedAuthorIds.value - authorId
    }

    override fun saveDraft(draft: DraftEmergencyCase) {
        _draftEmergencyCase.value = draft
    }

    override fun clearDraft() {
        _draftEmergencyCase.value = null
    }

    override fun getDraft(): DraftEmergencyCase? {
        return _draftEmergencyCase.value
    }

    /**
     * Response Ranking Engine:
     * 1. Marked Helpful by Author (Pinned)
     * 2. Verified DVM Status
     * 3. Response Type clinical priority (Immediate Action > Stabilization > Differential > Diagnostic > Referral > Other)
     * 4. Helpful votes count
     * Note: Clear disclaimer in UI that this does not guarantee medical correctness.
     */
    private fun rankResponses(responses: List<EmergencyResponse>): List<EmergencyResponse> {
        return responses.sortedWith(
            compareByDescending<EmergencyResponse> { it.isMarkedHelpful }
                .thenByDescending { it.authorVerificationStatus == VerificationStatus.VERIFIED }
                .thenByDescending { it.responseType.priorityRank }
                .thenByDescending { it.helpfulVotes }
        )
    }
}
