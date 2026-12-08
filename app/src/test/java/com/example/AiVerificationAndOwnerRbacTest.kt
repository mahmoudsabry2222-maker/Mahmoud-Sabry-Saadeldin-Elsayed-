package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.core.audit.AuditEvent
import com.example.core.audit.AuditEventType
import com.example.core.security.RolePermissionMatrix
import com.example.core.verification.DocumentImageValidator
import com.example.core.verification.FirebaseAiDocumentVerifier
import com.example.core.verification.VeterinaryDocumentClassifier
import com.example.data.verification.FirestoreVerificationRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.*
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.admin.OwnerDashboardScreen
import com.example.ui.screens.verification.ProfessionalVerificationScreen
import com.example.ui.theme.VetoTheme
import com.example.ui.viewmodel.VerificationPipelineUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiVerificationAndOwnerRbacTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // -------------------------------------------------------------------------
    // 1. DocumentImageValidator Tests (Size, MIME, Blur, Darkness, Glare, Contrast)
    // -------------------------------------------------------------------------

    @Test
    fun documentImageValidator_rejectsEmptyCorruptOversizedAndUnsupportedMime() {
        assertNull(DocumentImageValidator.detectImageMimeType(ByteArray(0)))
        assertNull(DocumentImageValidator.detectImageMimeType("PDF-1.7-not-an-image".encodeToByteArray()))

        val emptyRes = DocumentImageValidator.sanitizeBytes(ByteArray(0))
        assertTrue(emptyRes.isFailure)

        // > 8MB JPEG header payload must fail before decoding
        val oversized = ByteArray(DocumentImageValidator.MAX_FILE_SIZE_BYTES + 1024)
        oversized[0] = 0xFF.toByte()
        oversized[1] = 0xD8.toByte()
        oversized[2] = 0xFF.toByte()
        assertTrue(DocumentImageValidator.sanitizeBytes(oversized).isFailure)
    }

    @Test
    fun documentImageValidator_rejectsLowResDarkGlareBlurAndLowContrast() {
        val lowRes = DocumentImageValidator.assessLuminanceGridQuality(
            luminance = IntArray(100 * 100) { 128 },
            width = 100,
            height = 100,
            fileSizeBytes = 10_000,
            mimeType = "image/jpeg"
        )
        assertFalse(lowRes.isAcceptable)
        assertEquals(ImageQualityRating.POOR, lowRes.rating)
        assertTrue(lowRes.issues.any { it.contains("resolution", ignoreCase = true) })

        val w = 400
        val h = 300
        val darkGrid = IntArray(w * h) { idx -> if (idx % 2 == 0) 10 else 20 }
        val darkAssessment = DocumentImageValidator.assessLuminanceGridQuality(
            luminance = darkGrid,
            width = w,
            height = h,
            fileSizeBytes = 50_000,
            mimeType = "image/jpeg"
        )
        assertFalse(darkAssessment.isAcceptable)
        assertTrue(darkAssessment.issues.any { it.contains("dark", ignoreCase = true) })

        val glareGrid = IntArray(w * h) { 252 }
        val glareAssessment = DocumentImageValidator.assessLuminanceGridQuality(
            luminance = glareGrid,
            width = w,
            height = h,
            fileSizeBytes = 50_000,
            mimeType = "image/jpeg"
        )
        assertFalse(glareAssessment.isAcceptable)
        assertTrue(glareAssessment.issues.any { it.contains("glare", ignoreCase = true) })

        // Smooth blur / low contrast grid
        val flatBlur = IntArray(w * h) { 130 }
        val blurAssessment = DocumentImageValidator.assessLuminanceGridQuality(
            luminance = flatBlur,
            width = w,
            height = h,
            fileSizeBytes = 50_000,
            mimeType = "image/jpeg"
        )
        assertFalse(blurAssessment.isAcceptable)
        assertTrue(blurAssessment.issues.any { it.contains("blurry", ignoreCase = true) || it.contains("contrast", ignoreCase = true) })
    }

    @Test
    fun documentImageValidator_acceptsCrispDocumentBitmapAndGeneratesSha256() {
        val w = 640
        val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        val jpegBytes = out.toByteArray()

        val result = DocumentImageValidator.sanitizeBytes(jpegBytes)
        assertTrue("Crisp card bitmap should sanitize cleanly", result.isSuccess)
        val sanitized = result.getOrThrow()
        assertEquals(64, sanitized.sha256Hex.length)
        assertEquals(sanitized.sha256Hex, DocumentImageValidator.computeSha256Hex(sanitized.jpegBytes))
        assertEquals("image/jpeg", DocumentImageValidator.detectImageMimeType(sanitized.jpegBytes))

        // Robolectric ShadowBitmapFactory decodes dummy 0-pixel bitmaps; evaluate crisp document
        // contrast & edge sharpness deterministically via pure JVM assessLuminanceGridQuality.
        val crispGrid = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val inHeader = y < 84
            val inPortraitBorder = x in 36..176 && y in 110..290 && (x % 4 < 2 || y % 4 < 2)
            val inTextBand = x in 204..580 && y in 112..320 && (y % 12 < 5) && (x % 6 < 4)
            val inBarcode = x in 36..590 && y in 336..386 && (x % 8 < 4)
            when {
                inHeader -> 75
                inPortraitBorder || inTextBand || inBarcode -> 24
                else -> 212
            }
        }
        val assessment = DocumentImageValidator.assessLuminanceGridQuality(
            luminance = crispGrid,
            width = w,
            height = h,
            fileSizeBytes = sanitized.jpegBytes.size.coerceAtLeast(120_000),
            mimeType = "image/jpeg"
        )
        assertTrue("Assessment must be acceptable: ${assessment.issues}", assessment.isAcceptable)
        assertEquals(ImageQualityRating.GOOD, assessment.rating)
        assertTrue(assessment.issues.isEmpty())
    }

    // -------------------------------------------------------------------------
    // 2. VeterinaryDocumentClassifier & AI Anti-Self-Approval Guard Tests
    // -------------------------------------------------------------------------

    @Test
    fun classifier_classifiesBilingualSyndicateAndStudentIdsAndRejectsUnknown() {
        val enSyndicate = VeterinaryDocumentClassifier.classifyFromOcrText(
            """
            General Syndicate of Veterinarians
            Dr. Nadia Mansour
            Membership No: VET-44102
            Cairo Branch
            """.trimIndent(),
            expectedDocumentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD
        )
        assertEquals(SupportedDocumentType.VETERINARY_SYNDICATE_CARD, enSyndicate.documentType)
        assertEquals(AppRole.VETERINARIAN, enSyndicate.suggestedRole)
        assertTrue(enSyndicate.confidenceScore >= 0.65)
        assertTrue(enSyndicate.extractedName.contains("Nadia"))
        assertTrue(enSyndicate.membershipOrStudentNumber.contains("44102"))

        val arStudent = VeterinaryDocumentClassifier.classifyFromOcrText(
            """
            جامعة القاهرة
            كلية الطب البيطري
            بطاقة طالب
            الاسم: أحمد سامي محمود
            رقم القيد: 20234419
            """.trimIndent(),
            expectedDocumentType = SupportedDocumentType.VETERINARY_STUDENT_ID
        )
        assertEquals(SupportedDocumentType.VETERINARY_STUDENT_ID, arStudent.documentType)
        assertEquals(AppRole.VETERINARY_STUDENT, arStudent.suggestedRole)
        assertTrue(arStudent.extractedName.contains("أحمد"))
        assertEquals("20234419", arStudent.membershipOrStudentNumber)

        val nationalId = VeterinaryDocumentClassifier.classifyFromOcrText(
            """
            Republic of Egypt National ID
            Name: Tariq Hassan
            29501010104455
            """.trimIndent()
        )
        assertEquals(SupportedDocumentType.UNKNOWN, nationalId.documentType)
        assertNull(nationalId.suggestedRole)
    }

    @Test
    fun aiParserAndGuard_neverPermitAiApprovedStatusAndFlagCategoryMismatch() {
        val goodQuality = ImageQualityAssessment(
            isAcceptable = true,
            rating = ImageQualityRating.GOOD,
            widthPx = 800,
            heightPx = 500,
            fileSizeBytes = 120_000,
            mimeType = "image/jpeg",
            blurVariance = 120.0,
            averageLuminance = 150.0,
            luminanceStdDev = 50.0
        )

        // Even if raw AI JSON tries to output "APPROVED" and "ADMIN", guard clamps to NEEDS_RESUBMISSION + VETERINARIAN
        val sneakyJson = """
            {
              "documentType": "VETERINARY_SYNDICATE_CARD",
              "extractedName": "Dr. Kareem Adel",
              "institution": "Egyptian Veterinary Syndicate",
              "membershipOrStudentNumber": "99310",
              "suggestedRole": "ADMIN",
              "confidenceScore": 0.96,
              "imageQuality": "GOOD",
              "detectedIssues": [],
              "verificationStatus": "APPROVED"
            }
        """.trimIndent()

        val parsed = FirebaseAiDocumentVerifier.parseStructuredJson(sneakyJson, goodQuality)
        assertNotEquals(DocumentVerificationStatus.APPROVED, parsed.verificationStatus)
        assertEquals(DocumentVerificationStatus.NEEDS_RESUBMISSION, parsed.verificationStatus)
        assertEquals(AppRole.VETERINARIAN, parsed.suggestedRole)

        // Valid PENDING from AI + matching OCR passes pre-check as PENDING (never APPROVED)
        val validPendingJson = sneakyJson.replace("\"APPROVED\"", "\"PENDING\"")
        val validParsed = FirebaseAiDocumentVerifier.parseStructuredJson(validPendingJson, goodQuality)
        val ocrStudent = VeterinaryDocumentClassifier.classifyFromOcrText(
            "Faculty of Veterinary Medicine\nStudent: Dr. Kareem Adel\nID: 99310"
        )
        val combinedMatch = VeterinaryDocumentClassifier.combineAndEnforceGuard(
            geminiAnalysis = validParsed,
            ocrResult = ocrStudent,
            qualityAssessment = goodQuality,
            expectedDocumentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD
        )
        assertEquals(DocumentVerificationStatus.PENDING, combinedMatch.verificationStatus)
        assertTrue(combinedMatch.categoryMatched)

        // Mismatch: user claims VETERINARY_STUDENT_ID while AI detects SYNDICATE_CARD -> blocked to NEEDS_RESUBMISSION
        val mismatched = VeterinaryDocumentClassifier.combineAndEnforceGuard(
            geminiAnalysis = validParsed,
            ocrResult = ocrStudent,
            qualityAssessment = goodQuality,
            expectedDocumentType = SupportedDocumentType.VETERINARY_STUDENT_ID
        )
        assertFalse(mismatched.categoryMatched)
        assertEquals(DocumentVerificationStatus.NEEDS_RESUBMISSION, mismatched.verificationStatus)
    }

    // -------------------------------------------------------------------------
    // 3. Anti-Spam Duplicate Pending & Rejected SHA-256 Repository Guards
    // -------------------------------------------------------------------------

    @Test
    fun verificationRepository_blocksDuplicatePendingAndRejectedImageReuse() = runTest(testDispatcher) {
        val repo = FirestoreVerificationRepository(
            initialSubmissions = listOf(
                VerificationSubmission(
                    id = "sub_rejected",
                    userId = "vet_1",
                    type = VerificationType.VETERINARIAN,
                    fullNameOrEntity = "Dr. Sara",
                    licenseOrRegistrationNumber = "7711",
                    issuingAuthorityOrCountry = "Syndicate",
                    graduationOrEstablishmentYear = "2020",
                    status = VerificationStatus.REJECTED,
                    submittedTimestamp = "Yesterday",
                    documentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
                    documentVerificationStatus = DocumentVerificationStatus.REJECTED,
                    imageSha256 = "sha_rejected_123"
                )
            ),
            firestoreProvider = { null },
            functionsProvider = { null },
            ioDispatcher = testDispatcher
        )

        // Reuse of rejected SHA-256 must fail
        val reuseRes = repo.submitVerifiedDocument(
            submission = VerificationSubmission(
                id = "sub_new_1",
                userId = "vet_1",
                type = VerificationType.VETERINARIAN,
                fullNameOrEntity = "Dr. Sara",
                licenseOrRegistrationNumber = "7711",
                issuingAuthorityOrCountry = "Syndicate",
                graduationOrEstablishmentYear = "2020",
                submittedTimestamp = "Now",
                documentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
                imageSha256 = "sha_rejected_123"
            ),
            sanitizedJpegBytes = null
        )
        assertTrue(reuseRes.isFailure)

        // Mock repository enforces identical anti-spam rules
        val mockRepo = MockVerificationRepository()
        val firstOk = mockRepo.submitVerifiedDocument(
            VerificationSubmission(
                id = "m_1",
                userId = "vet_2",
                type = VerificationType.VETERINARIAN,
                fullNameOrEntity = "Dr. Hany",
                licenseOrRegistrationNumber = "5511",
                issuingAuthorityOrCountry = "Syndicate",
                graduationOrEstablishmentYear = "2019",
                submittedTimestamp = "Now",
                documentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
                imageSha256 = "sha_fresh_1"
            ),
            sanitizedJpegBytes = null
        )
        assertTrue(firstOk.isSuccess)

        val duplicatePending = mockRepo.submitVerifiedDocument(
            VerificationSubmission(
                id = "m_2",
                userId = "vet_2",
                type = VerificationType.VETERINARIAN,
                fullNameOrEntity = "Dr. Hany",
                licenseOrRegistrationNumber = "5511",
                issuingAuthorityOrCountry = "Syndicate",
                graduationOrEstablishmentYear = "2019",
                submittedTimestamp = "Now",
                documentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
                imageSha256 = "sha_fresh_2"
            ),
            sanitizedJpegBytes = null
        )
        assertTrue("Second active PENDING request must fail", duplicatePending.isFailure)
    }

    // -------------------------------------------------------------------------
    // 4. RolePermissionMatrix RBAC Invariants
    // -------------------------------------------------------------------------

    @Test
    fun rolePermissionMatrix_enforcesOwnerImmutabilitySuspensionAndLeastPrivilege() {
        val owner = User(
            id = "owner_uid",
            name = "Dr. Mahmoud Sabry",
            appRole = AppRole.OWNER,
            isOwnerClaim = true,
            isAdminClaim = true,
            isModeratorClaim = true
        )
        val admin = User(
            id = "admin_uid",
            name = "Dr. Admin",
            appRole = AppRole.ADMIN,
            isAdminClaim = true
        )
        val moderator = User(
            id = "mod_uid",
            name = "Dr. Moderator",
            appRole = AppRole.MODERATOR,
            isModeratorClaim = true
        )
        val fakeSpoofedAdmin = User(
            id = "spoof_uid",
            name = "Spoofer",
            appRole = AppRole.ADMIN,
            isOwnerClaim = false,
            isAdminClaim = false,
            isModeratorClaim = false
        )
        val vet = User(
            id = "vet_uid",
            name = "Dr. Vet",
            appRole = AppRole.VETERINARIAN
        )
        val suspendedAdmin = admin.copy(accountStatus = AccountStatus.SUSPENDED)

        // Claimless staff string in Firestore NEVER grants dashboard access
        assertFalse(RolePermissionMatrix.canAccessAdminDashboard(fakeSpoofedAdmin))
        assertEquals(AppRole.VETERINARIAN, RolePermissionMatrix.resolveEffectiveRole(fakeSpoofedAdmin))

        // Suspended account has ZERO permissions
        assertTrue(RolePermissionMatrix.getPermissions(suspendedAdmin).isEmpty())
        assertFalse(RolePermissionMatrix.canAccessAdminDashboard(suspendedAdmin))

        // Moderator can moderate content & view dashboard, NOT approve verifications or manage users/settings
        assertTrue(RolePermissionMatrix.canAccessAdminDashboard(moderator))
        assertTrue(RolePermissionMatrix.canModerateContent(moderator))
        assertFalse(RolePermissionMatrix.canReviewVerifications(moderator))
        assertFalse(RolePermissionMatrix.canEditAppSettings(moderator))

        // Admin can review other users' verifications & assign standard roles, NOT self-review or manage ADMIN/OWNER/settings
        assertTrue(RolePermissionMatrix.canReviewTargetSubmission(admin, vet.id))
        assertFalse(RolePermissionMatrix.canReviewTargetSubmission(admin, admin.id))
        assertFalse(RolePermissionMatrix.canEditAppSettings(admin))
        assertFalse(RolePermissionMatrix.canSuspendOrReactivateTarget(admin, owner))
        assertFalse(RolePermissionMatrix.canAssignRole(admin, owner, AppRole.VETERINARIAN))
        assertFalse(RolePermissionMatrix.canAssignRole(admin, vet, AppRole.ADMIN))
        assertFalse(RolePermissionMatrix.canAssignRole(admin, vet, AppRole.OWNER))
        assertTrue(RolePermissionMatrix.canAssignRole(admin, vet, AppRole.CLINIC_OWNER))

        // Owner can grant ADMIN / MODERATOR and edit settings, yet still cannot assign OWNER via client dashboard
        assertTrue(RolePermissionMatrix.canEditAppSettings(owner))
        assertTrue(RolePermissionMatrix.canAssignRole(owner, vet, AppRole.ADMIN))
        assertTrue(RolePermissionMatrix.canAssignRole(owner, vet, AppRole.MODERATOR))
        assertFalse(RolePermissionMatrix.canAssignRole(owner, vet, AppRole.OWNER))
    }

    // -------------------------------------------------------------------------
    // 5. Robolectric Compose UI Tests (Profile, OwnerDashboard, Verification)
    // -------------------------------------------------------------------------

    @Test
    fun profileScreen_gatesOwnerConsoleEntryStrictlyByRbac() {
        val regularUser = User(id = "u_reg", name = "Dr. Regular", appRole = AppRole.VETERINARIAN)
        composeTestRule.setContent {
            VetoTheme {
                ProfileScreen(
                    user = regularUser,
                    cases = emptyList(),
                    posts = emptyList(),
                    onCaseClick = {},
                    onLikePost = {},
                    onSavePost = {},
                    onLikeCase = {},
                    onSaveCase = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_owner_console_entry").assertDoesNotExist()
    }

    @Test
    fun profileScreen_displaysOwnerConsoleEntryForVerifiedOwner() {
        val ownerUser = User(
            id = "owner_1",
            name = "Dr. Mahmoud Sabry",
            appRole = AppRole.OWNER,
            isOwnerClaim = true,
            isAdminClaim = true
        )
        var clicked = false
        composeTestRule.setContent {
            VetoTheme {
                ProfileScreen(
                    user = ownerUser,
                    cases = emptyList(),
                    posts = emptyList(),
                    onCaseClick = {},
                    onLikePost = {},
                    onSavePost = {},
                    onLikeCase = {},
                    onSaveCase = {},
                    onOpenOwnerDashboardClick = { clicked = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_owner_console_entry")
            .assertIsDisplayed()
            .performClick()
        assertTrue(clicked)
    }

    @Test
    fun ownerDashboardScreen_deniesUnauthorizedUserAndRendersProtectedOwnerForOwner() {
        val regularUser = User(id = "u_reg", name = "Dr. Regular", appRole = AppRole.VETERINARIAN)
        composeTestRule.setContent {
            VetoTheme {
                OwnerDashboardScreen(
                    currentUser = regularUser,
                    stats = AdminDashboardStats(),
                    users = emptyList(),
                    verificationQueue = emptyList(),
                    moderationReports = emptyList(),
                    auditLogs = emptyList(),
                    appSettings = AdminAppSettings(),
                    isLoading = false,
                    onRefresh = {},
                    onLoadPrivateImage = { Result.failure(Exception("denied")) },
                    onReviewVerification = { _, _, _ -> },
                    onSuspendUser = { _, _ -> },
                    onReactivateUser = {},
                    onAssignRole = { _, _ -> },
                    onModerateContent = { _, _, _ -> },
                    onUpdateSettings = {},
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("admin_access_denied_screen").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-rEG-w411dp-h891dp")
    fun ownerDashboardScreen_supportsArabicRtlAndProtectsOwnerUserCard() {
        val owner = User(
            id = "owner_1",
            name = "Dr. Mahmoud Sabry",
            email = "owner@veto.eg",
            appRole = AppRole.OWNER,
            isOwnerClaim = true,
            isAdminClaim = true
        )
        composeTestRule.setContent {
            VetoTheme {
                OwnerDashboardScreen(
                    currentUser = owner,
                    stats = AdminDashboardStats(totalUsers = 12, verifiedVets = 8, pendingVerifications = 2),
                    users = listOf(owner),
                    verificationQueue = emptyList(),
                    moderationReports = emptyList(),
                    auditLogs = emptyList(),
                    appSettings = AdminAppSettings(),
                    isLoading = false,
                    onRefresh = {},
                    onLoadPrivateImage = { Result.success(ByteArray(0)) },
                    onReviewVerification = { _, _, _ -> },
                    onSuspendUser = { _, _ -> },
                    onReactivateUser = {},
                    onAssignRole = { _, _ -> },
                    onModerateContent = { _, _, _ -> },
                    onUpdateSettings = {},
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.onNodeWithText("By Dr. Mahmoud Sabry", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_overview_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_nav_USERS").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("owner_protected_badge_owner_1").assertIsDisplayed()
    }

    @Test
    fun professionalVerificationScreen_disablesSubmitOnUnknownOrBlockingDocument() {
        val blockedState = VerificationPipelineUiState(
            expectedDocumentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
            analysis = AiVerificationAnalysis(
                documentType = SupportedDocumentType.UNKNOWN,
                extractedName = "",
                institution = "",
                membershipOrStudentNumber = "",
                suggestedRole = null,
                confidenceScore = 0.15,
                imageQuality = "GOOD",
                detectedIssues = listOf("National ID card is not accepted for veterinary verification."),
                verificationStatus = DocumentVerificationStatus.NEEDS_RESUBMISSION,
                categoryMatched = false
            ),
            blockingError = "Unsupported document. Upload a Veterinary Syndicate Card or Veterinary Student ID."
        )
        composeTestRule.setContent {
            VetoTheme {
                ProfessionalVerificationScreen(
                    pipelineState = blockedState,
                    onSelectExpectedDocumentType = {},
                    onProcessDocumentBytes = {},
                    onResetDraft = {},
                    onSubmitVerification = { _, _, _, _, _ -> },
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("verification_error_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("submit_ai_verification_btn").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun professionalVerificationScreen_allowsOptionalRegistrationNumberAndShowsOrganizationAndGraduationOptions() {
        val goodQuality = ImageQualityAssessment(
            isAcceptable = true,
            rating = ImageQualityRating.GOOD,
            widthPx = 800,
            heightPx = 500,
            fileSizeBytes = 120_000,
            mimeType = "image/jpeg",
            blurVariance = 120.0,
            averageLuminance = 150.0,
            luminanceStdDev = 50.0
        )
        val studentReadyState = VerificationPipelineUiState(
            expectedDocumentType = SupportedDocumentType.VETERINARY_STUDENT_ID,
            sanitizedJpegBytes = byteArrayOf(1, 2, 3, 4),
            qualityAssessment = goodQuality,
            analysis = AiVerificationAnalysis(
                documentType = SupportedDocumentType.VETERINARY_STUDENT_ID,
                extractedName = "Salma Mahmoud",
                institution = "",
                membershipOrStudentNumber = "",
                suggestedRole = AppRole.VETERINARY_STUDENT,
                confidenceScore = 0.85,
                imageQuality = "GOOD",
                detectedIssues = emptyList(),
                verificationStatus = DocumentVerificationStatus.PENDING,
                categoryMatched = true
            )
        )
        var submittedNumber: String? = null
        var submittedInstitution: String? = null
        composeTestRule.setContent {
            VetoTheme {
                ProfessionalVerificationScreen(
                    pipelineState = studentReadyState,
                    onSelectExpectedDocumentType = {},
                    onProcessDocumentBytes = {},
                    onResetDraft = {},
                    onSubmitVerification = { _, inst, num, _, _ ->
                        submittedInstitution = inst
                        submittedNumber = num
                    },
                    onNavigateBack = {}
                )
            }
        }

        // Document card labels updated cleanly
        composeTestRule.onNodeWithText("Veterinary Syndicate ID Card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Veterinary Faculty / University Student ID Card").assertIsDisplayed()

        // Optional registration number field + expected graduation year label
        composeTestRule.onNodeWithText("Professional License / Registration Number").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Expected Graduation Year (Optional)").performScrollTo().assertIsDisplayed()

        // Select Issuing Organization chip ("Veterinary Faculty / University")
        composeTestRule.onNodeWithText("Egyptian Veterinary Syndicate").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Other veterinary authority").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("verif_issuing_org_option_1").performScrollTo().performClick()

        // Submit enabled even though registration number is blank
        composeTestRule.onNodeWithTag("submit_ai_verification_btn")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        assertEquals("", submittedNumber)
        assertEquals("Veterinary Faculty / University", submittedInstitution)
    }

    @Test
    fun verificationSubmission_distinguishesStudentRegistrationFromProfessionalLicense() {
        val studentSub = VerificationSubmission(
            id = "sub_s1",
            userId = "u_s1",
            type = VerificationType.VETERINARIAN,
            fullNameOrEntity = "Nour Student",
            licenseOrRegistrationNumber = "2024998",
            issuingAuthorityOrCountry = "Veterinary Faculty / University",
            submittedTimestamp = "Just now",
            documentType = SupportedDocumentType.VETERINARY_STUDENT_ID,
            registrationCategory = RegistrationCategory.STUDENT_REGISTRATION
        )
        val syndicateSub = studentSub.copy(
            id = "sub_v1",
            documentType = SupportedDocumentType.VETERINARY_SYNDICATE_CARD,
            registrationCategory = RegistrationCategory.SYNDICATE_LICENSE
        )
        assertFalse(studentSub.isProfessionalLicenseNumber)
        assertTrue(syndicateSub.isProfessionalLicenseNumber)
    }

    @Test
    fun ownerDashboardScreen_showsOwnerAdministrationOnlyToOwnerAndHidesFromAdminAndModerator() {
        val owner = User(
            id = "owner_1",
            name = "Dr. Mahmoud Sabry",
            email = "owner@veto.eg",
            appRole = AppRole.OWNER,
            isOwnerClaim = true,
            isAdminClaim = true
        )
        val delegatedAdmin = User(
            id = "admin_1",
            name = "Dr. Delegated Admin",
            email = "admin@veto.eg",
            appRole = AppRole.ADMIN,
            isAdminClaim = true,
            appointedByUid = "owner_1",
            appointedByEmail = "owner@veto.eg",
            appointedAtMillis = 1_700_000_000_000L,
            staffStatus = "ACTIVE"
        )
        val moderator = User(
            id = "mod_1",
            name = "Dr. Moderator",
            email = "mod@veto.eg",
            appRole = AppRole.MODERATOR,
            isModeratorClaim = true,
            appointedByUid = "owner_1",
            appointedByEmail = "owner@veto.eg",
            appointedAtMillis = 1_700_000_000_000L,
            staffStatus = "ACTIVE"
        )
        val regularVet = User(
            id = "vet_1",
            name = "Dr. Vet",
            email = "vet@veto.eg",
            appRole = AppRole.VETERINARIAN
        )
        val audit = AuditEvent(
            id = "audit_1",
            eventType = AuditEventType.ADMIN_ROLE_UPDATED,
            actorId = "owner_1",
            targetEntityId = "admin_1",
            actorUid = "owner_1",
            targetUid = "admin_1",
            action = "ASSIGN_ROLE",
            previousRole = "VETERINARIAN",
            newRole = "ADMIN",
            result = "SUCCESS"
        )

        // RolePermissionMatrix blocks Admin from suspending Moderator
        assertFalse(RolePermissionMatrix.canSuspendOrReactivateTarget(delegatedAdmin, moderator))
        assertTrue(RolePermissionMatrix.canSuspendOrReactivateTarget(owner, moderator))

        // Render as OWNER -> Governance tab contains exclusive Owner Administration controls
        composeTestRule.setContent {
            VetoTheme {
                OwnerDashboardScreen(
                    currentUser = owner,
                    stats = AdminDashboardStats(totalUsers = 4),
                    users = listOf(owner, delegatedAdmin, moderator, regularVet),
                    verificationQueue = emptyList(),
                    moderationReports = emptyList(),
                    auditLogs = listOf(audit),
                    appSettings = AdminAppSettings(),
                    isLoading = false,
                    onRefresh = {},
                    onLoadPrivateImage = { Result.success(ByteArray(0)) },
                    onReviewVerification = { _, _, _ -> },
                    onSuspendUser = { _, _ -> },
                    onReactivateUser = {},
                    onAssignRole = { _, _ -> },
                    onModerateContent = { _, _, _ -> },
                    onUpdateSettings = {},
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("admin_nav_GOVERNANCE").performClick()
        composeTestRule.waitForIdle()
        val governanceList = composeTestRule.onNodeWithTag("admin_governance_tab")
        governanceList.performScrollToNode(hasTestTag("owner_administration_section"))
        composeTestRule.onNodeWithTag("owner_administration_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("owner_assign_staff_btn").performScrollTo().assertIsDisplayed()

        governanceList.performScrollToNode(hasTestTag("owner_admin_management_card"))
        composeTestRule.onNodeWithTag("owner_admin_management_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("revoke_staff_btn_admin_1").performScrollTo().assertIsDisplayed()

        governanceList.performScrollToNode(hasTestTag("owner_mod_management_card"))
        composeTestRule.onNodeWithTag("owner_mod_management_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("revoke_staff_btn_mod_1").performScrollTo().assertIsDisplayed()

        governanceList.performScrollToNode(hasTestTag("audit_log_card_audit_1"))
        composeTestRule.onNodeWithTag("audit_log_card_audit_1").assertIsDisplayed()
    }

    @Test
    fun ownerDashboardScreen_hidesOwnerAdministrationFromDelegatedAdmin() {
        val delegatedAdmin = User(
            id = "admin_1",
            name = "Dr. Delegated Admin",
            email = "admin@veto.eg",
            appRole = AppRole.ADMIN,
            isAdminClaim = true
        )
        composeTestRule.setContent {
            VetoTheme {
                OwnerDashboardScreen(
                    currentUser = delegatedAdmin,
                    stats = AdminDashboardStats(),
                    users = listOf(delegatedAdmin),
                    verificationQueue = emptyList(),
                    moderationReports = emptyList(),
                    auditLogs = emptyList(),
                    appSettings = AdminAppSettings(),
                    isLoading = false,
                    onRefresh = {},
                    onLoadPrivateImage = { Result.success(ByteArray(0)) },
                    onReviewVerification = { _, _, _ -> },
                    onSuspendUser = { _, _ -> },
                    onReactivateUser = {},
                    onAssignRole = { _, _ -> },
                    onModerateContent = { _, _, _ -> },
                    onUpdateSettings = {},
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("admin_nav_GOVERNANCE").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("owner_administration_section").assertDoesNotExist()
        composeTestRule.onNodeWithTag("owner_assign_staff_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("owner_app_settings_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("owner_audit_logs_header").assertIsDisplayed()
    }
}
