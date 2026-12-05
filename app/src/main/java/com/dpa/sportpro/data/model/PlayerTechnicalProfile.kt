package com.dpa.sportpro.data.model

data class PhysicalMeasurement(
    val heightMeters: Double,
    val weightKilograms: Double,
    val recordedAt: Long,
)

data class RegisteredPlayer(
    val id: String,
    val fullName: String,
    val email: String,
    val academyId: String,
    val academyName: String,
    val birthDate: String,
    val categoryId: String = "",
    val category: String = "",
    val contactPhone: String = "",
    val emergencyContactName: String = "",
    val emergencyRelationship: String = "",
    val emergencyPhone: String = "",
    val dateOfBirthIso: String = "",
    val technicalProfile: PlayerTechnicalProfile? = null,
)

data class PlayerTechnicalProfile(
    val id: String = "",
    val fullName: String,
    val category: String,
    val dateOfBirth: String,
    val primaryPosition: String,
    val secondaryPosition: String,
    val dominantFoot: String,
    val heightMeters: Double,
    val weightKilograms: Double,
    val profilePhotoUri: String,
    val contactPhone: String,
    val emergencyContactName: String,
    val emergencyRelationship: String,
    val emergencyPhone: String,
    val physicalHistory: List<PhysicalMeasurement>,
    val email: String = "",
    val academyName: String = "",
    val academyId: String = "",
    val categoryId: String = "",
)
