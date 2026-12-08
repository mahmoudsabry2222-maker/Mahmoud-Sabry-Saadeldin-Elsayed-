package com.example.core.triage

import com.example.models.*

/**
 * Isolated Clinical Decision Support Engine for Veterinary Emergency Triage.
 *
 * NOTE: This is an assistive tool for clinical prioritization and never substitutes
 * for direct professional veterinary evaluation and judgment.
 */
object EmergencyTriageEngine {

    const val DISCLAIMER = "Clinical decision support tool only. Consider and confirm according to professional veterinary judgment."

    /**
     * Evaluate an emergency case and calculate triage priority, score, red flags,
     * and immediate recommended stabilization steps.
     */
    fun evaluate(case: EmergencyCase): EmergencyTriageResult {
        return evaluate(
            species = case.species,
            category = case.emergencyCategory,
            chiefEmergency = case.chiefEmergency,
            briefHistory = case.briefHistory,
            clinicalSigns = case.clinicalSigns,
            temperature = case.temperature,
            heartRate = case.heartRate,
            respiratoryRate = case.respiratoryRate,
            mucousMembranes = case.mucousMembranes,
            hydrationStatus = case.hydrationStatus,
            explicitRedFlags = case.redFlags
        )
    }

    /**
     * Overload for evaluating raw clinical inputs before/during case creation.
     */
    fun evaluate(
        species: Species,
        category: EmergencyCategory,
        chiefEmergency: String,
        briefHistory: String,
        clinicalSigns: String,
        temperature: String? = null,
        heartRate: String? = null,
        respiratoryRate: String? = null,
        mucousMembranes: String? = null,
        hydrationStatus: String? = null,
        explicitRedFlags: List<EmergencyRedFlag> = emptyList()
    ): EmergencyTriageResult {
        val detectedRedFlags = mutableSetOf<EmergencyRedFlag>()
        detectedRedFlags.addAll(explicitRedFlags)

        val combinedText = "$chiefEmergency $briefHistory $clinicalSigns".lowercase()

        // 1. Text & Category Pattern Matching for Red Flags
        if (category == EmergencyCategory.BLOAT || combinedText.contains("gdv") || combinedText.contains("bloat") || combinedText.contains("tympany") || combinedText.contains("retching")) {
            detectedRedFlags.add(EmergencyRedFlag.SUSPECTED_GDV)
        }
        if (category == EmergencyCategory.RESPIRATORY_DISTRESS || combinedText.contains("dyspnea") || combinedText.contains("cyanosis") || combinedText.contains("orthopnea") || combinedText.contains("apnea") || combinedText.contains("stridor")) {
            detectedRedFlags.add(EmergencyRedFlag.RESPIRATORY_DISTRESS)
        }
        if (category == EmergencyCategory.SHOCK || combinedText.contains("shock") || combinedText.contains("collapse") || combinedText.contains("unresponsive") || combinedText.contains("moribund")) {
            detectedRedFlags.add(EmergencyRedFlag.COLLAPSE_SHOCK)
        }
        if (category == EmergencyCategory.HEMORRHAGE || combinedText.contains("bleeding") || combinedText.contains("hemorrhage") || combinedText.contains("hemoabdomen") || combinedText.contains("arterial")) {
            detectedRedFlags.add(EmergencyRedFlag.SEVERE_HEMORRHAGE)
        }
        if (category == EmergencyCategory.NEUROLOGICAL_EMERGENCY || combinedText.contains("seizure") || combinedText.contains("epilepticus") || combinedText.contains("cluster seizures") || combinedText.contains("convulsion")) {
            detectedRedFlags.add(EmergencyRedFlag.STATUS_EPILEPTICUS)
        }
        if (category == EmergencyCategory.TOXICITY || combinedText.contains("poison") || combinedText.contains("toxic") || combinedText.contains("rodenticide") || combinedText.contains("lily") || combinedText.contains("snakebite")) {
            detectedRedFlags.add(EmergencyRedFlag.ACUTE_TOXICITY)
        }
        if (category == EmergencyCategory.DYSTOCIA || combinedText.contains("dystocia") || combinedText.contains("labor") || combinedText.contains("prolonged straining") || combinedText.contains("uterine")) {
            detectedRedFlags.add(EmergencyRedFlag.DYSTOCIA)
        }
        if (category == EmergencyCategory.HEAT_STROKE || combinedText.contains("heat stroke") || combinedText.contains("hyperthermia")) {
            detectedRedFlags.add(EmergencyRedFlag.HEAT_STROKE_HYPERTHERMIA)
        }
        if (combinedText.contains("blocked") || combinedText.contains("anuria") || combinedText.contains("stranguria") || combinedText.contains("urethral obstruction") || combinedText.contains("distended bladder")) {
            detectedRedFlags.add(EmergencyRedFlag.URINARY_OBSTRUCTION)
        }
        if (category == EmergencyCategory.TRAUMA && (combinedText.contains("flail") || combinedText.contains("evisceration") || combinedText.contains("fracture") || combinedText.contains("hbc") || combinedText.contains("hit by car"))) {
            detectedRedFlags.add(EmergencyRedFlag.SEVERE_TRAUMA)
        }
        if (combinedText.contains("anaphylaxis") || combinedText.contains("angioedema") || combinedText.contains("acute swelling") || combinedText.contains("allergic shock")) {
            detectedRedFlags.add(EmergencyRedFlag.ANAPHYLAXIS)
        }

        // 2. Vitals Analysis for Red Flags
        temperature?.let { tempStr ->
            val tempValue = extractNumeric(tempStr)
            if (tempValue != null) {
                if (tempValue >= 41.0 || tempValue > 105.8) {
                    detectedRedFlags.add(EmergencyRedFlag.HEAT_STROKE_HYPERTHERMIA)
                }
                if (tempValue < 36.0 || (tempValue in 90.0..96.8)) {
                    detectedRedFlags.add(EmergencyRedFlag.COLLAPSE_SHOCK) // Severe hypothermia
                }
            }
        }

        mucousMembranes?.let { mm ->
            val mmLower = mm.lowercase()
            if (mmLower.contains("cyanotic") || mmLower.contains("blue")) {
                detectedRedFlags.add(EmergencyRedFlag.RESPIRATORY_DISTRESS)
            }
            if (mmLower.contains("white") || mmLower.contains("pale gray") || mmLower.contains("crt > 3") || mmLower.contains("crt > 2.5")) {
                detectedRedFlags.add(EmergencyRedFlag.COLLAPSE_SHOCK)
            }
        }

        // 3. Triage Scoring Calculation (0 to 100)
        var score = 15 // Baseline consultation score

        // Category weighting
        score += when (category) {
            EmergencyCategory.CARDIAC_EMERGENCY,
            EmergencyCategory.RESPIRATORY_DISTRESS,
            EmergencyCategory.BLOAT,
            EmergencyCategory.SHOCK -> 30
            EmergencyCategory.HEMORRHAGE,
            EmergencyCategory.TRAUMA,
            EmergencyCategory.NEUROLOGICAL_EMERGENCY,
            EmergencyCategory.HEAT_STROKE -> 25
            EmergencyCategory.DYSTOCIA,
            EmergencyCategory.SEVERE_INFECTION,
            EmergencyCategory.TOXICITY -> 20
            EmergencyCategory.BURN -> 15
            EmergencyCategory.OTHER -> 10
        }

        // Red Flags weighting (+15 per unique red flag, capped)
        score += (detectedRedFlags.size * 15).coerceAtMost(45)

        // Vitals abnormalities
        if (!heartRate.isNullOrBlank()) score += 5
        if (!respiratoryRate.isNullOrBlank()) score += 5
        if (!temperature.isNullOrBlank()) score += 5
        if (!hydrationStatus.isNullOrBlank()) score += 5

        score = score.coerceIn(10, 100)

        // 4. Priority Determination
        val priority: EmergencyPriority = when {
            detectedRedFlags.any { it.isImmediateLifeThreat } || score >= 75 -> EmergencyPriority.CRITICAL
            detectedRedFlags.isNotEmpty() || score >= 55 -> EmergencyPriority.URGENT
            score >= 35 -> EmergencyPriority.PRIORITY
            else -> EmergencyPriority.STABLE
        }

        // 5. Immediate Recommended Stabilization Actions
        val immediateActions = mutableListOf<String>()

        if (detectedRedFlags.contains(EmergencyRedFlag.RESPIRATORY_DISTRESS)) {
            immediateActions.add("Provide flow-by or oxygen cage support (40-60% FiO2); minimize stress and restraint.")
            immediateActions.add("Evaluate upper airway patency; prepare for emergency endotracheal intubation / tracheostomy if obstructed.")
        }
        if (detectedRedFlags.contains(EmergencyRedFlag.SUSPECTED_GDV)) {
            immediateActions.add("Place dual large-bore IV catheters (cephalic / jugular); avoid hind limb IVs.")
            immediateActions.add("Initiate aggressive crystalloid shock boluses & analgesic support; perform immediate trocharization/gastrocentesis if distension compromises ventilation.")
        }
        if (detectedRedFlags.contains(EmergencyRedFlag.COLLAPSE_SHOCK)) {
            immediateActions.add("Establish immediate large-bore IV access; administer balanced isotonic crystalloid bolus (10-20 mL/kg over 15 min in dogs; 5-10 mL/kg in cats).")
            immediateActions.add("Monitor blood pressure, ECG, serum lactate, and blood glucose immediately.")
        }
        if (detectedRedFlags.contains(EmergencyRedFlag.SEVERE_HEMORRHAGE)) {
            immediateActions.add("Apply direct pressure / pressure bandage to external hemorrhage sites.")
            immediateActions.add("Obtain blood crossmatch / baseline PCV & Total Solids; prepare for blood component transfusion if internal bleeding.")
        }
        if (detectedRedFlags.contains(EmergencyRedFlag.STATUS_EPILEPTICUS)) {
            immediateActions.add("Administer first-line anticonvulsant (Midazolam 0.2-0.5 mg/kg IV/IN or Diazepam 0.5-1.0 mg/kg IV/rectal).")
            immediateActions.add("Check instantaneous blood glucose; secure airway and maintain temperature control.")
        }
        if (detectedRedFlags.contains(EmergencyRedFlag.URINARY_OBSTRUCTION)) {
            immediateActions.add("Check serum potassium immediately to rule out life-threatening hyperkalemia (ECG monitoring).")
            immediateActions.add("Decompress bladder via gentle aseptic cystocentesis or perform urethral unblocking under safe sedation.")
        }
        if (detectedRedFlags.contains(EmergencyRedFlag.ACUTE_TOXICITY)) {
            immediateActions.add("Identify specific toxin, ingestion time, and approximate ingested dose.")
            immediateActions.add("Induce emesis only if conscious, ingestion <2 hrs, and non-corrosive/non-hydrocarbon; consider activated charcoal.")
        }
        if (detectedRedFlags.contains(EmergencyRedFlag.HEAT_STROKE_HYPERTHERMIA)) {
            immediateActions.add("Initiate active evaporative cooling with room-temperature water and fans; stop cooling once core temp reaches 39.5°C (103°F).")
            immediateActions.add("Administer IV crystalloids, provide supplemental oxygen, and monitor for coagulopathy / DIC.")
        }
        if (detectedRedFlags.contains(EmergencyRedFlag.ANAPHYLAXIS)) {
            immediateActions.add("Administer Epinephrine (0.01 mg/kg IM/IV) for severe cardiovascular collapse / bronchospasm.")
            immediateActions.add("Administer rapid-acting antihistamine (Diphenhydramine 2 mg/kg IM) and fast-acting glucocorticoid (Dexamethasone SP 0.1-0.2 mg/kg IV).")
        }

        // Default stabilization reminder if specific actions not triggered
        if (immediateActions.isEmpty()) {
            immediateActions.add("Establish IV catheter access and attach multi-parameter monitor (ECG, SpO2, NIBP).")
            immediateActions.add("Assess perfusion parameters: Heart rate, pulse quality, mucous membrane color, and CRT.")
        }

        val escalationRequired = priority == EmergencyPriority.CRITICAL || detectedRedFlags.isNotEmpty()

        val summary = when (priority) {
            EmergencyPriority.CRITICAL -> "CRITICAL EMERGENCY (Triage Score: $score/100): Immediate life-threatening condition detected. Requires instantaneous stabilization and specialist consultation."
            EmergencyPriority.URGENT -> "URGENT CASE (Triage Score: $score/100): High risk of rapid clinical deterioration. Urgent assessment recommended within 15 minutes."
            EmergencyPriority.PRIORITY -> "PRIORITY CASE (Triage Score: $score/100): Patient currently stable but requires prompt diagnostic investigation and clinical direction within 1 hour."
            EmergencyPriority.STABLE -> "STABLE CASE (Triage Score: $score/100): Subacute presentation. Routine emergency consultation workflow."
        }

        return EmergencyTriageResult(
            priority = priority,
            score = score,
            redFlags = detectedRedFlags.toList(),
            immediateActions = immediateActions,
            escalationRequired = escalationRequired,
            triageSummary = summary,
            disclaimer = DISCLAIMER
        )
    }

    private fun extractNumeric(text: String): Double? {
        val match = Regex("""\d+(\.\d+)?""").find(text)
        return match?.value?.toDoubleOrNull()
    }
}
