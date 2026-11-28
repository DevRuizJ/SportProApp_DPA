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
        birthDate: String,
        birthDateMillis: Long?,
        isMinor: Boolean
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
        birthDate: String,
        birthDateMillis: Long?,
        isMinor: Boolean
    ) {
        require(role != UserRole.ADMIN) {
            "Las cuentas de administrador deben ser habilitadas por el propietario del proyecto."
        }
        val user = auth.createUserWithEmailAndPassword(email, password).await().user
            ?: error("Firebase Auth no devolvio el usuario creado.")
        val userData = mapOf(
            "uid" to user.uid,
            "email" to email,
            "names" to names,
            "lastNames" to lastNames,
            "role" to role.code,
            "roleName" to role.displayName,
            "birthDate" to birthDate,
            "birthDateMillis" to birthDateMillis,
            "isMinor" to isMinor,
            "isActive" to true,
            "isVerified" to false,
            "verificationStatus" to "NOT_REQUESTED",
            "createdAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("users").document(user.uid).set(userData).await()
    }
}
