package com.example

import com.example.core.validation.*
import com.example.data.MockData
import com.example.data.VetoRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.user.MockUserRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.*
import com.example.ui.viewmodel.AuthScreenMode
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase2AAuthProfileVerificationTest {

    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var verificationRepository: MockVerificationRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel

    @Before
    fun setup() {
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        verificationRepository = MockVerificationRepository()
        vetoRepository = VetoRepository(
            authRepository = authRepository,
            userRepository = userRepository,
            verificationRepository = verificationRepository
        )
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    @Test
    fun testEmailValidator() {
        assertTrue(EmailValidator.validate("doctor@veto.app").isValid)
        assertTrue(EmailValidator.validate("sarah.jenkins@hospital.edu").isValid)
        assertFalse(EmailValidator.validate("").isValid)
        assertFalse(EmailValidator.validate("notanemail").isValid)
        assertFalse(EmailValidator.validate("doctor@").isValid)
    }

    @Test
    fun testPasswordValidator() {
        assertTrue(PasswordValidator.validate("veto12345").isValid)
        assertTrue(PasswordValidator.validate("securePass1").isValid)
        assertFalse(PasswordValidator.validate("12345").isValid)
        assertFalse(PasswordValidator.validate("").isValid)
    }

    @Test
    fun testRequiredValidator() {
        assertTrue(RequiredValidator.validate("Sarah", "Name").isValid)
        assertFalse(RequiredValidator.validate("", "Name").isValid)
        assertFalse(RequiredValidator.validate("   ", "Name").isValid)
    }

    @Test
    fun testPhoneAndNumericValidators() {
        assertTrue(PhoneValidator.validate("+201012345678").isValid)
        assertFalse(PhoneValidator.validate("abc123").isValid)

        assertTrue(PriceValidator.validate("150.50").isValid)
        assertFalse(PriceValidator.validate("-50").isValid)
        assertFalse(PriceValidator.validate("abc").isValid)

        assertTrue(WeightValidator.validate("12.5").isValid)
        assertFalse(WeightValidator.validate("0").isValid)
        assertFalse(WeightValidator.validate("-4").isValid)
    }

    @Test
    fun testAuthRepositorySignInSuccess() = runTest {
        val result = authRepository.signIn("dr.sarah@veto.app", "veto123")
        assertTrue(result.isSuccess)
        val user = result.getOrNull()
        assertNotNull(user)
        assertEquals(MockData.currentUser.name, user?.name)
        assertTrue(authRepository.authState.value is AuthState.Authenticated)
    }

    @Test
    fun testAuthRepositorySignInFailure() = runTest {
        val result = authRepository.signIn("dr.sarah@veto.app", "wrongpassword")
        assertTrue(result.isFailure)
    }

    @Test
    fun testAuthRepositorySignUp() = runTest {
        val params = RegisterParams(
            fullName = "Dr. Kareem Taha",
            email = "kareem.taha@veto.app",
            password = "password123",
            confirmPassword = "password123",
            professionalType = UserType.VETERINARIAN,
            specialty = "Avian Medicine",
            country = "Egypt",
            city = "Alexandria"
        )
        val result = authRepository.signUp(params)
        assertTrue(result.isSuccess)
        val user = result.getOrNull()
        assertNotNull(user)
        assertEquals("Dr. Kareem Taha", user?.name)
        assertEquals("Avian Medicine", user?.specialty)
        assertEquals(VerificationStatus.UNVERIFIED, user?.verificationStatus)
    }

    @Test
    fun testAuthRepositorySignOut() = runTest {
        authRepository.signIn("dr.sarah@veto.app", "veto123")
        assertTrue(authRepository.authState.value is AuthState.Authenticated)

        authRepository.signOut()
        assertTrue(authRepository.authState.value is AuthState.Unauthenticated)
    }

    @Test
    fun testUserRepositoryUpdateProfile() = runTest {
        val initialUser = userRepository.currentUser.value
        val updated = initialUser.copy(
            name = "Dr. Sarah Jenkins PhD",
            title = "Chief Veterinary Surgeon",
            location = "London, UK"
        )
        userRepository.setCurrentUser(updated)
        vetoRepository.updateUserProfile(updated)

        assertEquals("Dr. Sarah Jenkins PhD", vetoRepository.currentUser.value.name)
        assertEquals("Chief Veterinary Surgeon", vetoRepository.currentUser.value.title)
    }

    @Test
    fun testVerificationSubmission() = runTest {
        val submission = VerificationSubmission(
            id = "verif_1",
            userId = "doc_1",
            type = VerificationType.VETERINARIAN,
            fullNameOrEntity = "Dr. Sarah Jenkins",
            licenseOrRegistrationNumber = "VET-EGY-2023-4412",
            issuingAuthorityOrCountry = "Egyptian Veterinary Medical Syndicate",
            graduationOrEstablishmentYear = "2016",
            notes = "Board certified in orthopedics",
            status = VerificationStatus.PENDING,
            submittedTimestamp = "Today"
        )
        val result = verificationRepository.submitVerification(submission)
        assertTrue(result.isSuccess)
        assertEquals("Dr. Sarah Jenkins", submission.fullNameOrEntity)
        assertEquals(VerificationStatus.PENDING, submission.status)
        assertEquals(1, verificationRepository.submissions.value.size)
    }

    @Test
    fun testViewModelAuthFlow() = runTest {
        viewModel.setAuthScreenMode(AuthScreenMode.REGISTER)
        assertEquals(AuthScreenMode.REGISTER, viewModel.uiState.value.authScreenMode)

        viewModel.setAuthScreenMode(AuthScreenMode.FORGOT_PASSWORD)
        assertEquals(AuthScreenMode.FORGOT_PASSWORD, viewModel.uiState.value.authScreenMode)

        viewModel.setAuthScreenMode(AuthScreenMode.LOGIN)
        assertEquals(AuthScreenMode.LOGIN, viewModel.uiState.value.authScreenMode)
    }
}
