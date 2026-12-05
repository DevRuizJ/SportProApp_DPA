package com.dpa.sportpro.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dpa.sportpro.data.repository.FirebaseRegistrationRepository
import com.dpa.sportpro.data.repository.UserRegistrationRepository
import com.dpa.sportpro.model.UserRole
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RegisterViewModel(
    private val registrationRepository: UserRegistrationRepository = FirebaseRegistrationRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onRoleSelected(role: UserRole) {
        _uiState.update { currentState ->
            currentState.copy(
                selectedRole = role,
                selectedAcademyId = if (role == UserRole.PARENT) "" else currentState.selectedAcademyId,
                selectedAcademyName = if (role == UserRole.PARENT) "" else currentState.selectedAcademyName,
                selectedCategoryId = if (role == UserRole.PLAYER) {
                    currentState.selectedCategoryId
                } else {
                    ""
                },
                selectedCategoryName = if (role == UserRole.PLAYER) {
                    currentState.selectedCategoryName
                } else {
                    ""
                },
                categoryError = null,
                roleError = null,
                birthDateError = if (role == UserRole.PARENT && currentState.isMinor) {
                    "El apoderado debe ser mayor de edad."
                } else {
                    null
                },
                contactError = null,
            )
        }
    }

    fun onNamesChanged(names: String) {
        _uiState.update { it.copy(names = names, namesError = null) }
    }

    fun onLastNamesChanged(lastNames: String) {
        _uiState.update { it.copy(lastNames = lastNames, lastNamesError = null) }
    }

    fun onEmailChanged(email: String) {
        _uiState.update {
            it.copy(email = email.toSportProPrefix(), emailError = null)
        }
    }

    fun onAcademySelected(id: String, name: String) {
        _uiState.update {
            it.copy(
                selectedAcademyId = id,
                selectedAcademyName = name,
                selectedCategoryId = "",
                selectedCategoryName = "",
                academyError = null,
                categoryError = null
            )
        }
    }

    fun onCategorySelected(id: String, name: String) {
        _uiState.update {
            it.copy(selectedCategoryId = id, selectedCategoryName = name, categoryError = null)
        }
    }

    fun onBirthDateSelected(timeInMillis: Long) {
        val dateFormat = SimpleDateFormat("dd 'de' MMMM, yyyy", Locale("es", "ES"))
        val formattedDate = dateFormat.format(Date(timeInMillis))

        val birthCalendar = Calendar.getInstance().apply { setTimeInMillis(timeInMillis) }
        val today = Calendar.getInstance()

        var age = today.get(Calendar.YEAR) - birthCalendar.get(Calendar.YEAR)
        if (today.get(Calendar.DAY_OF_YEAR) < birthCalendar.get(Calendar.DAY_OF_YEAR)) {
            age--
        }

        val isMinor = age < 18

        _uiState.update {
            it.copy(
                birthDate = formattedDate,
                birthDateMillis = timeInMillis,
                isMinor = isMinor,
                birthDateError = if (it.selectedRole == UserRole.PARENT && isMinor) {
                    "El apoderado debe ser mayor de edad."
                } else {
                    null
                },
                contactError = null,
            )
        }
    }

    fun onGuardianNameChanged(value: String) = _uiState.update {
        it.copy(guardianName = value, contactError = null)
    }

    fun onGuardianEmailChanged(value: String) = _uiState.update {
        it.copy(guardianEmail = value.toSportProPrefix(), contactError = null)
    }

    fun onGuardianPhoneChanged(value: String) = _uiState.update {
        it.copy(guardianPhone = value, contactError = null)
    }

    fun onGuardianRelationshipChanged(value: String) = _uiState.update {
        it.copy(guardianRelationship = value, contactError = null)
    }

    fun onAdultContactNameChanged(value: String) = _uiState.update {
        it.copy(adultContactName = value, contactError = null)
    }

    fun onAdultContactEmailChanged(value: String) = _uiState.update {
        it.copy(adultContactEmail = value, contactError = null)
    }

    fun onAdultContactPhoneChanged(value: String) = _uiState.update {
        it.copy(adultContactPhone = value, contactError = null)
    }

    fun onAdultContactRelationshipChanged(value: String) = _uiState.update {
        it.copy(adultContactRelationship = value, contactError = null)
    }

    fun onPasswordChanged(password: String) {
        _uiState.update { it.copy(password = password, passwordError = null) }
    }

    fun onConfirmPasswordChanged(confirmPassword: String) {
        _uiState.update { it.copy(confirmPassword = confirmPassword, confirmPasswordError = null) }
    }

    fun register() {
        val state = _uiState.value
        if (state.isRegistering) return

        var isValid = true

        val roleError =
            if (state.selectedRole == null) {
                isValid = false
                "Debe seleccionar un rol."
            } else null

        val namesError =
            if (state.names.isBlank()) {
                isValid = false
                "Ingrese sus nombres."
            } else null

        val lastNamesError =
            if (state.lastNames.isBlank()) {
                isValid = false
                "Ingrese sus apellidos."
            } else null

        val emailError =
            if (state.email.isBlank()) {
                isValid = false
                "Ingrese un correo electrónico."
            } else if (!isValidSportProPrefix(state.email)) {
                isValid = false
                "Ingresa un usuario válido para tu correo SportPro."
            } else null

        val academyError =
            if ((state.selectedRole == UserRole.PLAYER || state.selectedRole == UserRole.COACH) &&
                state.selectedAcademyId.isBlank()
            ) {
                isValid = false
                if (state.selectedRole == UserRole.COACH) {
                    "Selecciona el club al que perteneces como entrenador."
                } else {
                    "Selecciona el club al que perteneces."
                }
            } else null

        val categoryError =
            if (state.selectedRole == UserRole.PLAYER && state.selectedCategoryId.isBlank()) {
                isValid = false
                "Selecciona la categoría a la que pertenece el jugador."
            } else null

        val birthDateError =
            if (state.selectedRole?.requiresBirthDate == true && state.birthDate.isBlank()) {
                isValid = false
                "Debe seleccionar su fecha de nacimiento."
            } else if (state.selectedRole == UserRole.PARENT && state.isMinor) {
                isValid = false
                "El apoderado debe ser mayor de edad."
            } else null

        val contactError = when {
            state.selectedRole == UserRole.PLAYER && state.isMinor &&
                (state.guardianName.isBlank() || state.guardianEmail.isBlank() ||
                    state.guardianPhone.isBlank() || state.guardianRelationship.isBlank()) -> {
                isValid = false
                "Completa nombre, correo, teléfono y parentesco del apoderado."
            }
            state.selectedRole == UserRole.PLAYER && state.isMinor &&
                !isValidSportProPrefix(state.guardianEmail) -> {
                isValid = false
                "Ingresa un usuario válido para el correo SportPro del apoderado."
            }
            state.selectedRole == UserRole.PLAYER && state.isMinor &&
                state.guardianEmail.trim().equals(state.email.trim(), ignoreCase = true) -> {
                isValid = false
                "El correo del apoderado debe ser distinto al del jugador."
            }
            state.selectedRole == UserRole.PLAYER && !state.isMinor &&
                (state.adultContactName.isBlank() || state.adultContactPhone.isBlank() ||
                    state.adultContactRelationship.isBlank()) -> {
                isValid = false
                "Completa nombre, teléfono y parentesco del contacto adulto."
            }
            state.selectedRole == UserRole.PLAYER && !state.isMinor &&
                state.adultContactEmail.isNotBlank() && !isValidEmail(state.adultContactEmail) -> {
                isValid = false
                "Ingresa un correo válido para el contacto adulto."
            }
            else -> null
        }

        val passwordError =
            if (state.password.isBlank()) {
                isValid = false
                "Ingrese una contraseña."
            } else if (!isValidPassword(state.password)) {
                isValid = false
                "Mínimo 8 caracteres, al menos una mayúscula y un número."
            } else null

        val confirmPasswordError =
            if (state.confirmPassword.isBlank()) {
                isValid = false
                "Confirme su contraseña."
            } else if (state.password != state.confirmPassword) {
                isValid = false
                "Las contraseñas no coinciden."
            } else null

        _uiState.update {
            it.copy(
                roleError = roleError,
                namesError = namesError,
                lastNamesError = lastNamesError,
                emailError = emailError,
                academyError = academyError,
                categoryError = categoryError,
                birthDateError = birthDateError,
                contactError = contactError,
                passwordError = passwordError,
                confirmPasswordError = confirmPasswordError,
            )
        }

        if (isValid) {
            val roleInfo = state.selectedRole?.displayName ?: ""
            val minorDetail =
                if (state.selectedRole?.requiresBirthDate == true && state.isMinor) {
                    " (Menor de edad - Se habilitará la vinculación con apoderado)"
                } else ""

            val successMsg =
                "¡Registro exitoso para $roleInfo! Bienvenido(a), ${state.names}.$minorDetail"

            val role = state.selectedRole ?: return
            _uiState.update { it.copy(isRegistering = true, registrationError = null) }
            viewModelScope.launch {
                try {
                    registrationRepository.register(
                        email = state.email.toSportProEmail(),
                        password = state.password,
                        names = state.names.trim(),
                        lastNames = state.lastNames.trim(),
                        role = role,
                        academyId = state.selectedAcademyId,
                        academyName = state.selectedAcademyName,
                        categoryId = state.selectedCategoryId,
                        categoryName = state.selectedCategoryName,
                        birthDate = state.birthDate,
                        birthDateMillis = state.birthDateMillis,
                        isMinor = role.requiresBirthDate && state.isMinor,
                        guardianName = state.guardianName,
                        guardianEmail = state.guardianEmail.toSportProEmail(),
                        guardianPhone = state.guardianPhone,
                        guardianRelationship = state.guardianRelationship,
                        adultContactName = state.adultContactName,
                        adultContactEmail = state.adultContactEmail,
                        adultContactPhone = state.adultContactPhone,
                        adultContactRelationship = state.adultContactRelationship
                    )
                    _uiState.update {
                        it.copy(
                            isRegistering = false,
                            registrationSuccess = true,
                            successMessage = successMsg
                        )
                    }
                } catch (error: FirebaseAuthUserCollisionException) {
                    _uiState.update {
                        it.copy(
                            isRegistering = false,
                            registrationError = "Ya existe una cuenta con ese correo."
                        )
                    }
                } catch (error: FirebaseAuthWeakPasswordException) {
                    _uiState.update {
                        it.copy(
                            isRegistering = false,
                            passwordError = error.reason ?: "La contraseña no cumple los requisitos."
                        )
                    }
                } catch (error: FirebaseException) {
                    _uiState.update {
                        it.copy(
                            isRegistering = false,
                            registrationError = "Firebase no pudo completar el registro: ${error.message}"
                        )
                    }
                } catch (error: IllegalArgumentException) {
                    _uiState.update {
                        it.copy(
                            isRegistering = false,
                            registrationError = error.message ?: "Revisa los datos de contacto."
                        )
                    }
                } catch (error: IllegalStateException) {
                    _uiState.update {
                        it.copy(
                            isRegistering = false,
                            registrationError = "Firebase no esta inicializado: ${error.message}"
                        )
                    }
                }
            }
        }
    }

    fun dismissSuccessDialog() {
        _uiState.update { it.copy(registrationSuccess = false, successMessage = null) }
    }

    fun dismissRegistrationError() {
        _uiState.update { it.copy(registrationError = null) }
    }

    private fun isValidSportProPrefix(prefix: String): Boolean =
        prefix.matches("^[A-Za-z0-9._%+-]+$".toRegex()) &&
            !prefix.startsWith(".") && !prefix.endsWith(".") && ".." !in prefix

    private fun String.toSportProPrefix(): String =
        substringBefore('@').trim()

    private fun String.toSportProEmail(): String =
        toSportProPrefix().lowercase(Locale.ROOT) + SPORTPRO_EMAIL_DOMAIN

    private fun isValidEmail(email: String): Boolean {
        val emailRegex = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}\$"
        return email.matches(emailRegex.toRegex())
    }

    private fun isValidPassword(password: String): Boolean {
        if (password.length < 8) return false
        if (!password.any { it.isUpperCase() }) return false
        if (!password.any { it.isDigit() }) return false
        return true
    }
}
