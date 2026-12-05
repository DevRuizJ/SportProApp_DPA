package com.dpa.sportpro

import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.data.repository.UserRegistrationRepository
import com.dpa.sportpro.ui.register.RegisterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: RegisterViewModel

    @Before
    fun setup() {
        viewModel = RegisterViewModel(FakeUserRegistrationRepository())
    }

    private class FakeUserRegistrationRepository : UserRegistrationRepository {
        override suspend fun register(
            email: String,
            password: String,
            names: String,
            lastNames: String,
            role: UserRole,
            academyId: String,
            academyName: String,
            categoryId: String,
            categoryName: String,
            birthDate: String,
            birthDateMillis: Long?,
            isMinor: Boolean,
            guardianName: String,
            guardianEmail: String,
            guardianPhone: String,
            guardianRelationship: String,
            adultContactName: String,
            adultContactEmail: String,
            adultContactPhone: String,
            adultContactRelationship: String
        ) = Unit
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    class MainDispatcherRule : TestWatcher() {
        private val dispatcher = UnconfinedTestDispatcher()

        override fun starting(description: Description) {
            Dispatchers.setMain(dispatcher)
        }

        override fun finished(description: Description) {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun initialRoleIsPlayerByDefault() {
        val state = viewModel.uiState.value
        assertEquals(UserRole.PLAYER, state.selectedRole)
        assertTrue(state.selectedRole!!.requiresBirthDate)
    }

    @Test
    fun roleSelectionUpdatesSelectedRole() {
        viewModel.onRoleSelected(UserRole.COACH)
        assertEquals(UserRole.COACH, viewModel.uiState.value.selectedRole)
        assertFalse(viewModel.uiState.value.selectedRole!!.requiresBirthDate)
    }

    @Test
    fun registrationFailsWhenMandatoryFieldsAreEmpty() {
        viewModel.register()
        val state = viewModel.uiState.value

        assertFalse(state.registrationSuccess)
        assertNotNull(state.namesError)
        assertNotNull(state.lastNamesError)
        assertNotNull(state.emailError)
        assertNotNull(state.birthDateError)
        assertNotNull(state.passwordError)
        assertNotNull(state.confirmPasswordError)
    }

    @Test
    fun passwordValidationEnforcesLengthUppercaseAndNumber() {
        viewModel.onNamesChanged("Mateo")
        viewModel.onLastNamesChanged("Silva")
        viewModel.onEmailChanged("mateo@test.com")
        viewModel.onRoleSelected(UserRole.COACH)

        viewModel.onPasswordChanged("Pass1")
        viewModel.onConfirmPasswordChanged("Pass1")
        viewModel.register()
        assertNotNull(viewModel.uiState.value.passwordError)

        viewModel.onPasswordChanged("password123")
        viewModel.onConfirmPasswordChanged("password123")
        viewModel.register()
        assertNotNull(viewModel.uiState.value.passwordError)

        viewModel.onPasswordChanged("PasswordTest")
        viewModel.onConfirmPasswordChanged("PasswordTest")
        viewModel.register()
        assertNotNull(viewModel.uiState.value.passwordError)

        viewModel.onPasswordChanged("Password123")
        viewModel.onConfirmPasswordChanged("Password123")
        viewModel.register()
        assertNull(viewModel.uiState.value.passwordError)
        assertTrue(viewModel.uiState.value.registrationSuccess)
    }

    @Test
    fun minorCalculationSetsIsMinorCorrectly() {
        val minorCalendar = Calendar.getInstance().apply { add(Calendar.YEAR, -14) }
        viewModel.onBirthDateSelected(minorCalendar.timeInMillis)
        viewModel.onGuardianNameChanged("Ana Pérez")
        viewModel.onGuardianEmailChanged("ana.perez@example.com")
        viewModel.onGuardianPhoneChanged("+51 999 111 222")
        viewModel.onGuardianRelationshipChanged("Madre")
        assertTrue(viewModel.uiState.value.isMinor)

        val adultCalendar = Calendar.getInstance().apply { add(Calendar.YEAR, -20) }
        viewModel.onBirthDateSelected(adultCalendar.timeInMillis)
        assertFalse(viewModel.uiState.value.isMinor)
    }

    @Test
    fun successfulRegistrationSetsSuccessMessageAndFlag() {
        val minorCalendar = Calendar.getInstance().apply { add(Calendar.YEAR, -15) }

        viewModel.onRoleSelected(UserRole.PLAYER)
        viewModel.onNamesChanged("Mateo")
        viewModel.onLastNamesChanged("Silva")
        viewModel.onEmailChanged("mateo.silva@sportpro.com")
        viewModel.onAcademySelected("academy-1", "SportPro FC")
        viewModel.onCategorySelected("sub-15", "Sub-15")
        viewModel.onBirthDateSelected(minorCalendar.timeInMillis)
        viewModel.onGuardianNameChanged("Ana Pérez")
        viewModel.onGuardianEmailChanged("ana.perez@example.com")
        viewModel.onGuardianPhoneChanged("+51 999 111 222")
        viewModel.onGuardianRelationshipChanged("Madre")
        viewModel.onPasswordChanged("SportPro2026")
        viewModel.onConfirmPasswordChanged("SportPro2026")

        viewModel.register()

        val state = viewModel.uiState.value
        assertTrue(state.registrationSuccess)
        assertNotNull(state.successMessage)
        assertTrue(state.successMessage!!.contains("Jugador"))
        assertTrue(state.successMessage!!.contains("Menor de edad"))
    }

    @Test
    fun guardianCanRegisterWithoutSelectingAnAcademy() {
        val adultCalendar = Calendar.getInstance().apply { add(Calendar.YEAR, -30) }

        viewModel.onNamesChanged("Ana")
        viewModel.onLastNamesChanged("Pérez")
        viewModel.onEmailChanged("ana.perez@example.com")
        viewModel.onAcademySelected("academy-1", "Club anterior")
        viewModel.onCategorySelected("sub-15", "Sub-15")
        viewModel.onRoleSelected(UserRole.PARENT)
        viewModel.onBirthDateSelected(adultCalendar.timeInMillis)
        viewModel.onPasswordChanged("SportPro2026")
        viewModel.onConfirmPasswordChanged("SportPro2026")

        viewModel.register()

        val state = viewModel.uiState.value
        assertTrue(state.registrationSuccess)
        assertNull(state.academyError)
        assertEquals("", state.selectedAcademyId)
        assertEquals("", state.selectedCategoryId)
    }
}
