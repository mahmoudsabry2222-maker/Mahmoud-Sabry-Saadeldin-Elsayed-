package com.example.core.verification

import android.graphics.Bitmap
import android.util.Log
import com.example.data.backend.BackendJson
import com.example.models.AiVerificationAnalysis
import com.example.models.AppRole
import com.example.models.BadgeSanitizer
import com.example.models.DocumentVerificationStatus
import com.example.models.ImageQualityAssessment
import com.example.models.ProfessionalBadgeType
import com.example.models.SupportedDocumentType
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Abstraction over Firebase AI Logic multimodal document verification so unit tests
 * can validate prompt parsing, guards, and error propagation without network flakiness.
 */
interface GeminiDocumentVerifier {
    suspend fun analyzeDocument(
        bitmap: Bitmap,
        ocrText: String,
        expectedDocumentType: SupportedDocumentType?,
        qualityAssessment: ImageQualityAssessment
    ): Result<AiVerificationAnalysis>
}

/**
 * Production Firebase AI Logic implementation using `gemini-3.8-flash` and structured JSON schema.
 *
 * Strictly enforces:
 * - Lazy initialization via `by lazy`
 * - `Schema.obj(...)` structured JSON output (never raw text guessing)
 * - 60-second coroutine timeout (`withTimeout(60_000L)`)
 * - Proper `CancellationException` propagation
 * - Transparent surfacing of App Check / API errors (no fake positive verification)
 * - Never outputs APPROVED — only PENDING (for authorized human reviewer/committee) or NEEDS_RESUBMISSION
 */
class FirebaseAiDocumentVerifier : GeminiDocumentVerifier {

    private val tag = "VETO_VerifAI"

    private val verificationSchema = Schema.obj(
        properties = mapOf(
            "documentType" to Schema.enumeration(
                values = SupportedDocumentType.values().map { it.name },
                description = "Detected official veterinary, faculty, specialty, or distinction document category"
            ),
            "recommendedBadgeType" to Schema.enumeration(
                values = ProfessionalBadgeType.values().map { it.name } + "NONE",
                description = "Recommended badge category for human review"
            ),
            "extractedName" to Schema.string(description = "Full practitioner, academic, or candidate name printed on document"),
            "institution" to Schema.string(description = "University, syndicate branch, specialty board, or issuing authority"),
            "faculty" to Schema.string(description = "University faculty name when applicable, else empty string"),
            "department" to Schema.string(description = "Academic department name when applicable, else empty string"),
            "academicPosition" to Schema.string(description = "Academic title/position (e.g., Professor, Assistant Professor, Lecturer) when applicable"),
            "verifiedSpecialty" to Schema.string(description = "Exact explicitly documented veterinary specialty only (never overbroad)"),
            "achievementSummary" to Schema.string(description = "Brief summary of documented achievements for distinguished portfolio"),
            "membershipOrStudentNumber" to Schema.string(description = "Syndicate license/membership ID, staff ID, certificate ID, or student ID"),
            "suggestedRole" to Schema.enumeration(
                values = listOf("VETERINARIAN", "VETERINARY_STUDENT", "NONE"),
                description = "Suggested professional role only (never ADMIN/OWNER)"
            ),
            "confidenceScore" to Schema.double(description = "Model confidence between 0.0 and 1.0"),
            "imageQuality" to Schema.enumeration(
                values = listOf("GOOD", "ACCEPTABLE", "POOR"),
                description = "Readability and visual quality"
            ),
            "isSuspectedFabricated" to Schema.boolean(description = "True if image appears AI-generated, synthetic, edited/tampered, or a blank template"),
            "tamperOrFabricationWarnings" to Schema.array(
                items = Schema.string(),
                description = "Specific manipulation, synthetic watermark, or forgery concerns"
            ),
            "detectedIssues" to Schema.array(
                items = Schema.string(),
                description = "List of readability, mismatch, or completeness concerns"
            ),
            "verificationStatus" to Schema.enumeration(
                values = listOf(
                    DocumentVerificationStatus.PENDING.name,
                    DocumentVerificationStatus.NEEDS_RESUBMISSION.name
                ),
                description = "AI pre-check outcome: strictly PENDING or NEEDS_RESUBMISSION, NEVER APPROVED"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = verificationSchema
            }
        )
    }

    override suspend fun analyzeDocument(
        bitmap: Bitmap,
        ocrText: String,
        expectedDocumentType: SupportedDocumentType?,
        qualityAssessment: ImageQualityAssessment
    ): Result<AiVerificationAnalysis> {
        return try {
            val expectedHint = expectedDocumentType?.takeIf { it != SupportedDocumentType.UNKNOWN }?.name ?: "UNSPECIFIED"
            val prompt = buildString {
                appendLine("You are the VETO Veterinary Credential & Professional Badge Pre-Screening Engine.")
                appendLine("Analyze the attached document image and OCR text.")
                appendLine("Supported documents:")
                appendLine("1) VETERINARY_SYNDICATE_CARD -> VERIFIED_VETERINARIAN (VETERINARIAN)")
                appendLine("2) VETERINARY_STUDENT_ID -> NONE (VETERINARY_STUDENT)")
                appendLine("3) UNIVERSITY_STAFF_ID / UNIVERSITY_EMPLOYMENT_LETTER / INSTITUTIONAL_APPOINTMENT_DOCUMENT -> UNIVERSITY_FACULTY (extract institution, faculty, department, academicPosition)")
                appendLine("4) SPECIALTY_BOARD_CERTIFICATE -> VERIFIED_SPECIALIST (extract exact verifiedSpecialty ONLY; NEVER broaden to general or multiple unrelated specialties)")
                appendLine("5) DISTINCTION_ACHIEVEMENT_PORTFOLIO -> DISTINGUISHED_PROFESSIONAL (extract achievementSummary)")
                appendLine("6) UNKNOWN (National ID, passport, selfie, blank photo, unrelated card, unreadable/cropped document)")
                appendLine("Declared document category by applicant: $expectedHint")
                appendLine("Local quality metrics: rating=${qualityAssessment.rating.name}, blurVariance=${qualityAssessment.blurVariance.toInt()}, issues=${qualityAssessment.issues}")
                appendLine("Anti-fraud rule: Flag isSuspectedFabricated=true if text/visual artifacts suggest AI generation, photoshopped overlays, specimen/template text, or tampering.")
                appendLine("Security rule: You MUST NEVER grant final approval or assign badges. Return verificationStatus as PENDING if legible and authentic-looking for human review, or NEEDS_RESUBMISSION otherwise.")
                if (ocrText.isNotBlank()) {
                    appendLine("OCR extracted text reference:")
                    appendLine(ocrText.take(1800))
                }
            }

            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        image(bitmap)
                        text(prompt)
                    }
                )
            }

            val rawJson = response.text
            if (rawJson.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Verification AI returned an empty response."))
            }

            val parsed = parseStructuredJson(rawJson, qualityAssessment)
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(tag, "Firebase AI document analysis timed out", e)
            Result.failure(Exception("AI document analysis timed out after 60 seconds. Please retry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e(tag, "Firebase AI document analysis failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    companion object {
        /**
         * Pure-JVM JSON parser exposed for unit testing schema decoding and strict AI security guards.
         */
        fun parseStructuredJson(
            jsonString: String,
            qualityAssessment: ImageQualityAssessment
        ): AiVerificationAnalysis {
            val map = BackendJson.parseObjectOrEmpty(jsonString)

            val docTypeStr = BackendJson.str(map, "documentType", SupportedDocumentType.UNKNOWN.name)
            val docType = try {
                SupportedDocumentType.valueOf(docTypeStr.trim().uppercase())
            } catch (_: Exception) {
                SupportedDocumentType.UNKNOWN
            }

            val extractedName = BackendJson.str(map, "extractedName", "").trim()
            val institution = BackendJson.str(map, "institution", "").trim()
            val faculty = BackendJson.str(map, "faculty", "").trim()
            val department = BackendJson.str(map, "department", "").trim()
            val academicPosition = BackendJson.str(map, "academicPosition", "").trim()
            val verifiedSpecialty = BackendJson.str(map, "verifiedSpecialty", "").trim()
            val achievementSummary = BackendJson.str(map, "achievementSummary", "").trim()
            val number = BackendJson.str(map, "membershipOrStudentNumber", "").trim()

            val recommendedBadgeType = ProfessionalBadgeType.fromRaw(BackendJson.str(map, "recommendedBadgeType", ""))
                ?: docType.toRecommendedBadgeType()

            val roleStr = BackendJson.str(map, "suggestedRole", "NONE")
            val suggestedRole = when (docType) {
                SupportedDocumentType.VETERINARY_STUDENT_ID -> AppRole.VETERINARY_STUDENT
                SupportedDocumentType.UNKNOWN -> when (roleStr) {
                    AppRole.VETERINARIAN.name -> AppRole.VETERINARIAN
                    AppRole.VETERINARY_STUDENT.name -> AppRole.VETERINARY_STUDENT
                    else -> null
                }
                else -> AppRole.VETERINARIAN
            }

            val confidence = BackendJson.dbl(map, "confidenceScore", 0.0).coerceIn(0.0, 1.0)
            val imageQuality = BackendJson.str(map, "imageQuality", qualityAssessment.rating.name)
            val tamperWarnings = BackendJson.listOfStrings(map, "tamperOrFabricationWarnings")
            val isSuspectedFabricated = BackendJson.bool(map, "isSuspectedFabricated", false) || tamperWarnings.isNotEmpty()
            val detectedIssues = BackendJson.listOfStrings(map, "detectedIssues").toMutableList()

            if (docType == SupportedDocumentType.SPECIALTY_BOARD_CERTIFICATE &&
                verifiedSpecialty.isNotBlank() &&
                BadgeSanitizer.isOverbroadSpecialtyClaim(verifiedSpecialty)
            ) {
                detectedIssues += "Specialty scope is overbroad ('$verifiedSpecialty') and requires manual correction."
            }

            // Even if model somehow tried to emit APPROVED/VERIFIED, strictly clamp to PENDING/NEEDS_RESUBMISSION
            val rawStatus = BackendJson.str(map, "verificationStatus", DocumentVerificationStatus.NEEDS_RESUBMISSION.name)
            val candidateStatus = if (rawStatus == DocumentVerificationStatus.PENDING.name &&
                docType != SupportedDocumentType.UNKNOWN &&
                qualityAssessment.isAcceptable &&
                !isSuspectedFabricated
            ) {
                DocumentVerificationStatus.PENDING
            } else {
                DocumentVerificationStatus.NEEDS_RESUBMISSION
            }

            return AiVerificationAnalysis(
                documentType = docType,
                extractedName = extractedName,
                institution = institution,
                membershipOrStudentNumber = number,
                suggestedRole = if (docType == SupportedDocumentType.UNKNOWN) null else suggestedRole,
                confidenceScore = confidence,
                imageQuality = imageQuality,
                detectedIssues = detectedIssues,
                verificationStatus = candidateStatus,
                analysisSource = "FirebaseAI+MLKit",
                recommendedBadgeType = recommendedBadgeType,
                faculty = faculty,
                department = department,
                academicPosition = academicPosition,
                verifiedSpecialty = verifiedSpecialty,
                achievementSummary = achievementSummary,
                tamperOrFabricationWarnings = tamperWarnings,
                isSuspectedFabricated = isSuspectedFabricated
            )
        }
    }
}

/**
 * Coordinates the full multi-stage Verification Pipeline:
 * 1) Quality, blur, glare, resolution & EXIF/SHA-256 sanitization
 * 2) On-device ML Kit OCR extraction + bilingual heuristic & anti-tamper parsing
 * 3) Firebase AI Logic (`gemini-3.8-flash`) multimodal structured extraction
 * 4) Authoritative security guard (never allows AI self-approval or badge assignment)
 */
class VerificationPipelineCoordinator(
    private val ocrExtractor: OcrTextExtractor = MlKitOcrTextExtractor(),
    private val geminiVerifier: GeminiDocumentVerifier = FirebaseAiDocumentVerifier()
) {
    sealed class PipelineOutcome {
        data class ReadyForReviewConfirmation(
            val analysis: AiVerificationAnalysis,
            val ocrTextLength: Int,
            val aiErrorNotice: String? = null
        ) : PipelineOutcome()

        data class RejectedBeforeSubmission(
            val analysis: AiVerificationAnalysis,
            val blockingReason: String
        ) : PipelineOutcome()

        data class ServiceFailure(
            val errorMessage: String,
            val ocrAssistedAnalysis: AiVerificationAnalysis? = null
        ) : PipelineOutcome()
    }

    suspend fun evaluateDocument(
        bitmap: Bitmap,
        qualityAssessment: ImageQualityAssessment,
        expectedDocumentType: SupportedDocumentType? = null
    ): PipelineOutcome {
        if (!qualityAssessment.isAcceptable) {
            val poorAnalysis = AiVerificationAnalysis(
                documentType = SupportedDocumentType.UNKNOWN,
                extractedName = "",
                institution = "",
                membershipOrStudentNumber = "",
                suggestedRole = null,
                confidenceScore = 0.0,
                imageQuality = qualityAssessment.rating.name,
                detectedIssues = qualityAssessment.issues,
                verificationStatus = DocumentVerificationStatus.NEEDS_RESUBMISSION,
                categoryMatched = false,
                analysisSource = "ImageQualityValidator"
            )
            return PipelineOutcome.RejectedBeforeSubmission(
                analysis = poorAnalysis,
                blockingReason = qualityAssessment.issues.firstOrNull()
                    ?: "Image quality is insufficient for verification."
            )
        }

        val ocrText = ocrExtractor.extractText(bitmap).getOrElse { "" }
        val ocrClassification = VeterinaryDocumentClassifier.classifyFromOcrText(
            rawText = ocrText,
            expectedDocumentType = expectedDocumentType
        )

        val aiResult = geminiVerifier.analyzeDocument(
            bitmap = bitmap,
            ocrText = ocrText,
            expectedDocumentType = expectedDocumentType,
            qualityAssessment = qualityAssessment
        )

        if (aiResult.isFailure) {
            val err = aiResult.exceptionOrNull()
            if (err is CancellationException) throw err
            val ocrOnlyCombined = VeterinaryDocumentClassifier.combineAndEnforceGuard(
                geminiAnalysis = null,
                ocrResult = ocrClassification,
                qualityAssessment = qualityAssessment,
                expectedDocumentType = expectedDocumentType
            )
            val errMsg = err?.localizedMessage ?: "Firebase AI verification service is unavailable."
            return PipelineOutcome.ServiceFailure(
                errorMessage = errMsg,
                ocrAssistedAnalysis = ocrOnlyCombined
            )
        }

        val combined = VeterinaryDocumentClassifier.combineAndEnforceGuard(
            geminiAnalysis = aiResult.getOrNull(),
            ocrResult = ocrClassification,
            qualityAssessment = qualityAssessment,
            expectedDocumentType = expectedDocumentType
        )

        return if (combined.verificationStatus == DocumentVerificationStatus.PENDING) {
            PipelineOutcome.ReadyForReviewConfirmation(
                analysis = combined,
                ocrTextLength = ocrText.length
            )
        } else {
            PipelineOutcome.RejectedBeforeSubmission(
                analysis = combined,
                blockingReason = combined.tamperOrFabricationWarnings.firstOrNull()
                    ?: combined.detectedIssues.firstOrNull()
                    ?: "Document could not be verified as a supported veterinary credential."
            )
        }
    }
}
