package com.dpa.sportpro.data.repository

import com.dpa.sportpro.model.UserRole
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

interface UserRegistrationRepository {
    suspend fun register(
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
    )
}

class FirebaseRegistrationRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : UserRegistrationRepository {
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
    ) {
        require(role != UserRole.ADMIN) {
            "Las cuentas de administrador deben ser habilitadas por el propietario del proyecto."
        }
        val normalizedEmail = email.trim().lowercase()
        if (role == UserRole.PARENT) {
            require(!isMinor) { "El apoderado debe ser mayor de edad." }
        }
        if (role == UserRole.PLAYER) {
            require(academyId.isNotBlank() && academyName.isNotBlank()) {
                "Selecciona el club al que pertenece el jugador."
            }
            require(categoryId.isNotBlank() && categoryName.isNotBlank()) {
                "Selecciona la categoría a la que pertenece el jugador."
            }
        }
        if (role == UserRole.COACH) {
            require(academyId.isNotBlank() && academyName.isNotBlank()) {
                "Selecciona el club al que perteneces como entrenador."
            }
        }
        if (role == UserRole.PLAYER && isMinor) {
            require(
                guardianName.isNotBlank() && guardianEmail.isNotBlank() &&
                    guardianPhone.isNotBlank() && guardianRelationship.isNotBlank()
            ) { "Completa los datos del apoderado del jugador menor." }
            require(guardianEmail.trim().lowercase() != normalizedEmail) {
                "El correo del apoderado debe ser distinto al del jugador."
            }
        }
        if (role == UserRole.PLAYER && !isMinor) {
            require(
                adultContactName.isNotBlank() && adultContactPhone.isNotBlank() &&
                    adultContactRelationship.isNotBlank()
            ) { "Completa el contacto adulto de emergencia." }
        }
        val user = auth.createUserWithEmailAndPassword(email, password).await().user
            ?: error("Firebase Auth no devolvio el usuario creado.")
        val userData = mapOf(
            "uid" to user.uid,
            "email" to normalizedEmail,
            "names" to names,
            "lastNames" to lastNames,
            "role" to role.code,
            "roleName" to role.displayName,
            "academyId" to academyId.takeIf {
                role == UserRole.PLAYER || role == UserRole.COACH
            }.orEmpty(),
            "academyName" to academyName.trim().takeIf {
                role == UserRole.PLAYER || role == UserRole.COACH
            }.orEmpty(),
            "categoryId" to categoryId.takeIf { role == UserRole.PLAYER }.orEmpty(),
            "category" to categoryName.trim().takeIf { role == UserRole.PLAYER }.orEmpty(),
            "birthDate" to birthDate,
            "birthDateMillis" to birthDateMillis,
            "isMinor" to isMinor,
            "guardianName" to guardianName.trim(),
            "guardianEmail" to guardianEmail.trim().lowercase(),
            "guardianPhone" to guardianPhone.trim(),
            "guardianRelationship" to guardianRelationship.trim(),
            "guardianLinkStatus" to if (role == UserRole.PLAYER && isMinor) "PENDING" else "NOT_REQUIRED",
            "pendingGuardianEmails" to if (role == UserRole.PLAYER && isMinor) {
                listOf(guardianEmail.trim().lowercase())
            } else {
                emptyList<String>()
            },
            "adultContactName" to if (isMinor) guardianName.trim() else adultContactName.trim(),
            "adultContactEmail" to if (isMinor) guardianEmail.trim().lowercase() else adultContactEmail.trim().lowercase(),
            "adultContactPhone" to if (isMinor) guardianPhone.trim() else adultContactPhone.trim(),
            "adultContactRelationship" to if (isMinor) guardianRelationship.trim() else adultContactRelationship.trim(),
            "isActive" to true,
            "isVerified" to false,
            "verificationStatus" to "NOT_REQUESTED",
            "createdAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("users").document(user.uid).set(userData).await()
        if (role == UserRole.PLAYER && isMinor) {
            firestore.collection("guardian_link_requests").document(user.uid).set(
                mapOf(
                    "playerId" to user.uid,
                    "playerName" to "$names $lastNames".trim(),
                    "playerEmail" to normalizedEmail,
                    "guardianEmail" to guardianEmail.trim().lowercase(),
                    "guardianName" to guardianName.trim(),
                    "guardianPhone" to guardianPhone.trim(),
                    "guardianRelationship" to guardianRelationship.trim(),
                    "status" to "PENDING",
                    "createdAtMillis" to System.currentTimeMillis()
                )
            ).await()
        }
    }
}
