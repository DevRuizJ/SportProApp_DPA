package com.dpa.sportpro.ui.register

import com.dpa.sportpro.model.UserRole

const val SPORTPRO_EMAIL_DOMAIN = "@sportpro.com"

data class RegisterUiState(
    val selectedRole: UserRole? = UserRole.PLAYER,
    val names: String = "",
    val lastNames: String = "",
    val email: String = "",
    val selectedAcademyId: String = "",
    val selectedAcademyName: String = "",
    val selectedCategoryId: String = "",
    val selectedCategoryName: String = "",
    val birthDate: String = "",
    val birthDateMillis: Long? = null,
    val isMinor: Boolean = false,
    val guardianName: String = "",
    val guardianEmail: String = "",
    val guardianPhone: String = "",
    val guardianRelationship: String = "",
    val adultContactName: String = "",
    val adultContactEmail: String = "",
    val adultContactPhone: String = "",
    val adultContactRelationship: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val roleError: String? = null,
    val namesError: String? = null,
    val lastNamesError: String? = null,
    val emailError: String? = null,
    val academyError: String? = null,
    val categoryError: String? = null,
    val birthDateError: String? = null,
    val contactError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val registrationError: String? = null,
    val isRegistering: Boolean = false,
    val registrationSuccess: Boolean = false,
    val successMessage: String? = null,
)
