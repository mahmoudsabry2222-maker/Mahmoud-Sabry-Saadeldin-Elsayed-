package com.example.data.learning

import com.example.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockLearningCaseRepository : LearningCaseRepository {

    private val _learningCases = MutableStateFlow(createInitialLearningCases())
    override val learningCases: StateFlow<List<ClinicalLearningCase>> = _learningCases.asStateFlow()

    private val _userProgress = MutableStateFlow<Map<String, LearningCaseProgress>>(
        mapOf(
            "learn_case_1" to LearningCaseProgress(
                caseId = "learn_case_1",
                userId = "usr_current",
                currentStepIndex = 1,
                selectedAnswers = mapOf("step_1" to "opt_1_2"),
                stepResults = mapOf("step_1" to true),
                score = 100,
                isCompleted = false,
                startedAt = "Today"
            )
        )
    )
    override val userProgress: StateFlow<Map<String, LearningCaseProgress>> = _userProgress.asStateFlow()

    override fun getCase(id: String): ClinicalLearningCase? {
        return _learningCases.value.find { it.id == id }
    }

    override fun getProgress(caseId: String, userId: String): LearningCaseProgress? {
        return _userProgress.value[caseId]
    }

    override fun startCase(caseId: String, userId: String): LearningCaseProgress {
        val existing = _userProgress.value[caseId]
        if (existing != null && !existing.isCompleted) {
            return existing
        }

        val initial = LearningCaseProgress(
            caseId = caseId,
            userId = userId,
            currentStepIndex = 0,
            selectedAnswers = emptyMap(),
            stepResults = emptyMap(),
            score = 0,
            isCompleted = false,
            startedAt = "Just now"
        )
        _userProgress.value = _userProgress.value + (caseId to initial)
        return initial
    }

    override fun submitStepAnswer(
        caseId: String,
        userId: String,
        stepId: String,
        selectedOptionId: String
    ): Pair<Boolean, LearningCaseProgress> {
        val c = getCase(caseId) ?: return Pair(false, startCase(caseId, userId))
        val currentProgress = _userProgress.value[caseId] ?: startCase(caseId, userId)
        val step = c.steps.find { it.stepId == stepId } ?: return Pair(false, currentProgress)

        val isCorrect = (step.correctOptionId == selectedOptionId)
        val updatedAnswers = currentProgress.selectedAnswers + (stepId to selectedOptionId)
        val updatedResults = currentProgress.stepResults + (stepId to isCorrect)

        // Calculate score
        val correctCount = updatedResults.values.count { it }
        val totalAnswered = updatedResults.size
        val scorePercent = if (totalAnswered > 0) (correctCount * 100) / totalAnswered else 0

        val updatedProgress = currentProgress.copy(
            selectedAnswers = updatedAnswers,
            stepResults = updatedResults,
            score = scorePercent
        )

        _userProgress.value = _userProgress.value + (caseId to updatedProgress)
        return Pair(isCorrect, updatedProgress)
    }

    override fun moveToNextStep(caseId: String, userId: String): LearningCaseProgress {
        val c = getCase(caseId) ?: return startCase(caseId, userId)
        val current = _userProgress.value[caseId] ?: startCase(caseId, userId)

        val nextIndex = (current.currentStepIndex + 1).coerceAtMost(c.steps.size - 1)
        val updated = current.copy(currentStepIndex = nextIndex)
        _userProgress.value = _userProgress.value + (caseId to updated)
        return updated
    }

    override fun completeCase(caseId: String, user: User): Pair<Int, CmeCertificate?> {
        val c = getCase(caseId) ?: return Pair(0, null)
        val current = _userProgress.value[caseId] ?: return Pair(0, null)

        val correctCount = current.stepResults.values.count { it }
        val totalSteps = c.steps.size.coerceAtLeast(1)
        val finalScore = (correctCount * 100) / totalSteps

        val completedProgress = current.copy(
            isCompleted = true,
            score = finalScore,
            completedAt = "Today"
        )
        _userProgress.value = _userProgress.value + (caseId to completedProgress)

        val certificate = if (finalScore >= 70) {
            CmeCertificate(
                certificateId = "cert_case_${UUID.randomUUID().toString().take(8)}",
                caseId = c.id,
                userId = user.id,
                certificateTitle = "Interactive Case Mastery: ${c.title}",
                recipientName = user.name,
                issueDate = "Today",
                cpdPoints = c.cpdPoints,
                verificationCode = "VETO-CASE-2026-${(1000..9999).random()}C",
                issuingOrganization = "VETO Clinical Decision Academy",
                specialty = c.specialty
            )
        } else null

        return Pair(finalScore, certificate)
    }

    override fun resetCaseProgress(caseId: String, userId: String) {
        _userProgress.value = _userProgress.value - caseId
    }

    companion object {
        fun createInitialLearningCases(): List<ClinicalLearningCase> {
            return listOf(
                ClinicalLearningCase(
                    id = "learn_case_1",
                    title = "Acute Obstructive Uropathy & Hyperkalemic Bradycardia in a Male Cat",
                    species = Species.FELINE,
                    breed = "Domestic Shorthair",
                    age = "4 Years",
                    sex = "Male Neutered",
                    specialty = "Emergency & Critical Care",
                    difficulty = TrainingDifficulty.INTERMEDIATE,
                    summary = "A 4-year-old male neutered DSH presents obtunded with vocalization, vocal straining in the litter box for 24h, profound hypothermia (36.1°C), and heart rate of 100 bpm.",
                    learningObjectives = listOf(
                        "Recognize life-threatening ECG changes secondary to severe hyperkalemia in feline urethral obstruction",
                        "Prioritize calcium gluconate cardioprotection before anesthesia or unblocking",
                        "Formulate an aseptic atraumatic de-obstruction protocol and post-obstructive diuresis management plan"
                    ),
                    steps = listOf(
                        LearningCaseStep(
                            stepId = "step_1",
                            stepType = LearningCaseStepType.HISTORY,
                            title = "Initial Triage & Physical Examination",
                            clinicalData = "Patient is laterally recumbent, rectal temperature is 36.1°C (97.0°F), HR is 100 bpm (bradycardia for feline), RR 42 bpm with shallow respirations. Turgid, painful, non-expressible urinary bladder the size of a large orange.",
                            findings = listOf(
                                "Hypothermia (36.1°C)",
                                "Severe bradycardia (100 bpm)",
                                "Extremely tense, distended urinary bladder",
                                "Weak peripheral pulses and CRT > 3 seconds"
                            ),
                            question = "What is your immediate primary clinical diagnostic and stabilization priority?",
                            options = listOf(
                                CaseStepOption("opt_1_1", "Immediately administer ketamine/diazepam to catheterize the urethra", "Giving general anesthesia to a severely hyperkalemic, hypothermic, bradycardic cat carries a high risk of fatal arrest."),
                                CaseStepOption("opt_1_2", "Attach ECG, obtain rapid venous blood gas/electrolytes, and prepare 10% Calcium Gluconate", "ECG and cardioprotection against lethal hyperkalemia are paramount before any sedation or unblocking attempt."),
                                CaseStepOption("opt_1_3", "Administer high-dose subcutaneous fluids and place under a heating blanket", "Subcutaneous fluids are poorly absorbed in shock states and do not resolve life-threatening hyperkalemia rapidly.")
                            ),
                            correctOptionId = "opt_1_2",
                            explanation = "In feline urethral obstruction with bradycardia (HR < 140 bpm), severe hyperkalemia (> 7.5 mmol/L) is presumed until proven otherwise. Cardioprotection with 10% Calcium Gluconate (0.5-1.0 mL/kg IV slow over 10 min under ECG) stabilizes myocardial membranes without lowering serum potassium.",
                            referenceNote = "EVECCS Guidelines for Feline Urethral Obstruction Triage (2024)"
                        ),
                        LearningCaseStep(
                            stepId = "step_2",
                            stepType = LearningCaseStepType.LABORATORY,
                            title = "Point-of-Care Blood Gas & Electrolytes",
                            clinicalData = "i-STAT results: Potassium (K+) = 8.9 mmol/L (Ref: 3.5-5.0), pH = 7.12 (Ref: 7.35-7.45), Creatinine = 9.4 mg/dL (Ref: 0.8-2.0), BUN = 112 mg/dL. ECG shows absent P-waves, widened QRS complexes, and tall tented T-waves (ventricular escape rhythm).",
                            findings = listOf(
                                "Severe Hyperkalemia (K+ = 8.9 mmol/L)",
                                "Severe Metabolic Acidemia (pH = 7.12)",
                                "Acute Post-Renal Azotemia (Creatinine = 9.4 mg/dL)",
                                "ECG: Atrial standstill / widened QRS"
                            ),
                            question = "After IV Calcium Gluconate restored normal P-QRS complex rhythm, which treatment will actively drive potassium intracellularly while preparing for catheterization?",
                            options = listOf(
                                CaseStepOption("opt_2_1", "Regular Insulin (0.25 IU/kg IV) followed by 2g Dextrose per unit of insulin IV", "Insulin stimulates Na+/K+-ATPase, shifting potassium intracellularly within 15-30 minutes."),
                                CaseStepOption("opt_2_2", "Furosemide 4 mg/kg IV bolus", "Loop diuretics are contraindicated in anuria / mechanical urethral obstruction."),
                                CaseStepOption("opt_2_3", "Oral sodium polystyrene sulfonate resin via feeding tube", "Oral resins have slow onset (> 2-4 hours) and are unsuitable for acute stabilization.")
                            ),
                            correctOptionId = "opt_2_1",
                            explanation = "Regular insulin plus dextrose rapidly shifts potassium from the extracellular space to the intracellular compartment. Terbutaline or sodium bicarbonate may also be used as adjuncts.",
                            referenceNote = "Veterinary Clinics of North America: Small Animal Practice - Acute Renal Emergencies"
                        ),
                        LearningCaseStep(
                            stepId = "step_3",
                            stepType = LearningCaseStepType.TREATMENT,
                            title = "Aseptic Urethral De-obstruction & Catheterization",
                            clinicalData = "The patient's heart rate has improved to 170 bpm with sinus rhythm, temperature warmed to 37.8°C. Under light sacral/coccygeal epidural and low-dose alfentanil, urethral retropulsion is performed with sterile saline and a soft 3.5 Fr polytetrafluoroethylene catheter.",
                            findings = listOf(
                                "Urethral plug composed of struvite crystals and proteinaceous matrix flushed back into bladder",
                                "Over 120 mL of dark port-wine urine evacuated",
                                "Closed sterile collection system attached"
                            ),
                            question = "During the first 6-12 hours post-unblocking, what critical complication must be anticipated and aggressively managed?",
                            options = listOf(
                                CaseStepOption("opt_3_1", "Post-Obstructive Diuresis (POD) with massive polyuria, hypokalemia, and dehydration", "Relief of obstruction can trigger severe osmotic/solute diuresis (often > 5-15 mL/kg/hr) requiring matched ins-and-outs IV fluid therapy."),
                                CaseStepOption("opt_3_2", "Severe acute hypercalcemia from calcium gluconate", "Calcium gluconate has a transient half-life and rarely causes persistent hypercalcemia if dosed properly."),
                                CaseStepOption("opt_3_3", "Systemic arterial hypertension requiring nitroprusside infusion", "Post-obstructive cats more commonly experience hypotension secondary to hypovolemia from diuresis.")
                            ),
                            correctOptionId = "opt_3_1",
                            explanation = "Post-obstructive diuresis (POD) can cause severe fluid and electrolyte depletion. Urine production should be quantified every 2-4 hours and replacement IV fluids (e.g. Plasmalyte or 0.9% NaCl with potassium supplementation) matched closely.",
                            referenceNote = "Journal of Veterinary Emergency and Critical Care (JVECC)"
                        ),
                        LearningCaseStep(
                            stepId = "step_4",
                            stepType = LearningCaseStepType.OUTCOME,
                            title = "Discharge Strategy & Long-Term Prevention",
                            clinicalData = "After 48 hours of closed collection, azotemia resolved (Creatinine 1.2 mg/dL), urine output normalized (1.8 mL/kg/hr), and catheter was safely removed without straining.",
                            findings = listOf(
                                "Smooth spontaneous urination with clear urine",
                                "Normal renal biochemistry panel and serum electrolytes",
                                "Negative bacterial urine culture"
                            ),
                            question = "What is the evidence-based recommendation to prevent recurrent idiopathic cystitis and obstruction?",
                            options = listOf(
                                CaseStepOption("opt_4_1", "High-moisture therapeutic urinary diet, environmental enrichment (MEMO), pheromones, and analgesia", "Multimodal environmental modification (MEMO) and increased water intake are the most proven interventions for feline idiopathic cystitis."),
                                CaseStepOption("opt_4_2", "Lifelong prophylactic amoxicillin-clavulanate therapy", "Antibiotics are contraindicated in sterile feline idiopathic cystitis and breed resistance."),
                                CaseStepOption("opt_4_3", "Immediate prophylactic perineal urethrostomy surgery within 1 week", "PU surgery is reserved for recurrent or refractory obstructions, not first-time uncomplicated cases.")
                            ),
                            correctOptionId = "opt_4_1",
                            explanation = "Feline idiopathic cystitis (FIC) is a psycho-neuro-endocrine disease. Multimodal environmental modification (MEMO), canned wet food for urine specific gravity < 1.030, and stress reduction provide the best long-term outcomes.",
                            referenceNote = "ISFM Consensus Guidelines on Feline Urinary Tract Health"
                        )
                    ),
                    references = listOf(
                        Reference(
                            title = "ISFM Consensus Guidelines on the Diagnosis and Management of Feline Lower Urinary Tract Disease",
                            authors = "Sparkes AH, et al.",
                            source = "Journal of Feline Medicine and Surgery",
                            year = 2024
                        )
                    ),
                    cpdPoints = 4,
                    tags = listOf("Feline", "Emergency", "Hyperkalemia", "FLUTD", "CriticalCare")
                ),
                ClinicalLearningCase(
                    id = "learn_case_2",
                    title = "Canine Immune-Mediated Hemolytic Anemia (IMHA): Acute Triage & Immunosuppression",
                    species = Species.CANINE,
                    breed = "Cocker Spaniel",
                    age = "5 Years",
                    sex = "Female Spayed",
                    specialty = "Internal Medicine & Hematology",
                    difficulty = TrainingDifficulty.ADVANCED,
                    summary = "A 5-year-old female spayed Cocker Spaniel presents with acute lethargy, icteric sclera, dark pigmenturia (bilirubinuria), tachypnea, and PCV of 14% with strong in-saline autoagglutination.",
                    learningObjectives = listOf(
                        "Differentiate primary vs secondary IMHA causes using ACVIM Consensus Criteria",
                        "Evaluate slide agglutination test, Coombs' test, and spherocytosis on blood smear",
                        "Implement initial dual-target immunosuppression and essential antithrombotic thromboprophylaxis"
                    ),
                    steps = listOf(
                        LearningCaseStep(
                            stepId = "step_2_1",
                            stepType = LearningCaseStepType.HISTORY,
                            title = "Clinical Presentation & In-Clinic Hematology",
                            clinicalData = "Patient has severe pallor, lemon-yellow icteric mucous membranes, systolic flow murmur grade II/VI, PCV 14% (Ref: 37-55%), total solids 7.2 g/dL. Blood smear shows marked polychromasia, nucleated RBCs, and numerous spherocytes.",
                            findings = listOf(
                                "Severe regenerative anemia (PCV 14%)",
                                "Clinical jaundice / hyperbilirubinemia",
                                "Marked spherocytosis on fresh blood smear",
                                "Positive macroscopic saline agglutination test (1:4 dilution)"
                            ),
                            question = "According to the ACVIM consensus, what definitive diagnostic criteria confirms immune-mediated RBC destruction?",
                            options = listOf(
                                CaseStepOption("opt_2_1_1", "Low PCV alone without regenerative signs", "Anemia alone does not prove immune destruction."),
                                CaseStepOption("opt_2_1_2", "Evidence of anemia plus ≥2 signs of immune destruction (positive agglutination after 4x wash, marked spherocytosis, or positive Coombs test)", "ACVIM diagnostic algorithm requires anemia + at least two hallmarks of immune-mediated destruction."),
                                CaseStepOption("opt_2_1_3", "Elevated ALT and elevated bile acids", "Liver enzymes reflect hypoxic damage or jaundice, not specific immune-mediated hemolysis.")
                            ),
                            correctOptionId = "opt_2_1_2",
                            explanation = "Definitive diagnosis of IMHA requires acute anemia accompanied by at least two positive immune-mediated indicators (true persistent saline autoagglutination, marked spherocytosis, or positive direct antiglobulin test).",
                            referenceNote = "ACVIM Consensus Statement on Diagnosis of Immune-Mediated Hemolytic Anemia in Dogs (2025 update)"
                        ),
                        LearningCaseStep(
                            stepId = "step_2_2",
                            stepType = LearningCaseStepType.TREATMENT,
                            title = "Emergency Medical Therapy & Thromboprophylaxis",
                            clinicalData = "Vector-borne PCR and thoracic/abdominal imaging rule out secondary triggers. Packed red blood cells (pRBC) transfusion is initiated with strict crossmatch. Immunosuppressive therapy is ordered.",
                            findings = listOf(
                                "No evidence of neoplasia or tick-borne infection",
                                "Major crossmatch compatible unit identified"
                            ),
                            question = "What dual pharmaceutical regimen represents current standard of care for canine IMHA?",
                            options = listOf(
                                CaseStepOption("opt_2_2_1", "Prednisolone (2 mg/kg/day) or Dexamethasone + Second agent (Cyclosporine or Mycophenolate Mofetil) AND Antithrombotic (Clopidogrel / Rivaroxaban)", "Thromboprophylaxis is crucial because pulmonary thromboembolism (PTE) is the #1 cause of mortality in canine IMHA."),
                                CaseStepOption("opt_2_2_2", "Aspirin low-dose monotherapy with no steroids", "Steroids are required for immunosuppression; aspirin alone is insufficient."),
                                CaseStepOption("opt_2_2_3", "Cyclophosphamide bolus with prophylactic enrofloxacin", "Cyclophosphamide showed inferior outcomes in clinical trials for canine IMHA.")
                            ),
                            correctOptionId = "opt_2_2_1",
                            explanation = "Glucocorticoids (Prednisone/Prednisolone 2 mg/kg/day) form the backbone of immunosuppression. Adding a second agent (Mycophenolate Mofetil or Cyclosporine) plus aggressive antithrombotics (Clopidogrel 2-3 mg/kg or Rivaroxaban) significantly reduces thromboembolic mortality.",
                            referenceNote = "ACVIM Consensus Guidelines on the Treatment of Immune-Mediated Hemolytic Anemia"
                        )
                    ),
                    references = listOf(
                        Reference(
                            title = "ACVIM Consensus Statement on the Diagnosis and Treatment of Canine IMHA",
                            authors = "Garden O, Swann JW, et al.",
                            source = "Journal of Veterinary Internal Medicine",
                            year = 2025
                        )
                    ),
                    cpdPoints = 3,
                    tags = listOf("Canine", "InternalMedicine", "Hematology", "IMHA", "Immunology")
                )
            )
        }
    }
}
