package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.VerificationRequest
import com.dpa.sportpro.data.model.VerificationStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

class FirebaseVerificationRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    fun listenToUserVerification(
        userId: String,
        onChange: (Boolean, VerificationStatus) -> Unit,
        onError: (String) -> Unit,
    ): ListenerRegistration =
        firestore.collection(USERS_COLLECTION).document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudo consultar la verificación: ${error.message}")
                } else if (snapshot != null && snapshot.exists()) {
                    val isVerified = snapshot.getBoolean("isVerified") == true
                    val status = snapshot.getString("verificationStatus")
                        ?.let { runCatching { VerificationStatus.valueOf(it) }.getOrNull() }
                        ?: if (isVerified) VerificationStatus.VERIFIED else VerificationStatus.NOT_REQUESTED
                    onChange(isVerified, status)
                }
            }

    fun listenToPendingRequests(
        onChange: (List<VerificationRequest>) -> Unit,
        onError: (String) -> Unit,
    ): ListenerRegistration =
        firestore.collection(REQUESTS_COLLECTION)
            .whereEqualTo("status", VerificationStatus.PENDING.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar las solicitudes: ${error.message}")
                } else if (snapshot != null) {
                    onChange(snapshot.documents.mapNotNull { document ->
                        val userId = document.getString("userId") ?: document.id
                        val email = document.getString("email") ?: return@mapNotNull null
                        VerificationRequest(
                            userId = userId,
                            email = email,
                            names = document.getString("names").orEmpty(),
                            lastNames = document.getString("lastNames").orEmpty(),
                            role = document.getString("role").orEmpty(),
                            requestedAtMillis = document.getLong("requestedAtMillis") ?: 0L,
                        )
                    }.sortedBy(VerificationRequest::requestedAtMillis))
                }
            }

    suspend fun requestVerification(
        userId: String,
        email: String,
        names: String,
        lastNames: String,
        role: String,
    ) {
        require(userId.isNotBlank()) { "Inicia sesión para solicitar la verificación." }
        require(auth.currentUser?.uid == userId) { "La sesión no coincide con el perfil que solicita verificación." }
        require(email.isNotBlank()) { "El perfil no tiene un correo válido." }
        val now = System.currentTimeMillis()
        val userRef = firestore.collection(USERS_COLLECTION).document(userId)
        val requestRef = firestore.collection(REQUESTS_COLLECTION).document(userId)
        firestore.runTransaction { transaction ->
            val user = transaction.get(userRef)
            check(user.exists()) { "No se encontró el perfil de usuario en Firebase." }
            check(user.getBoolean("isVerified") != true) { "El perfil ya está verificado." }
            val status = user.getString("verificationStatus")
            check(status != VerificationStatus.PENDING.name) {
                "Tu solicitud ya está pendiente de revisión."
            }
            transaction.set(
                requestRef,
                mapOf(
                    "userId" to userId,
                    "email" to email,
                    "names" to names,
                    "lastNames" to lastNames,
                    "role" to role,
                    "status" to VerificationStatus.PENDING.name,
                    "requestedAtMillis" to now,
                )
            )
            transaction.update(userRef, "verificationStatus", VerificationStatus.PENDING.name)
        }.await()
    }

    suspend fun approveRequest(userId: String, adminId: String, adminRole: String) {
        requireAdmin(adminRole)
        require(adminId.isNotBlank()) { "No se pudo identificar al administrador." }
        updateRequestStatus(userId, VerificationStatus.VERIFIED, adminId)
    }

    suspend fun rejectRequest(userId: String, adminId: String, adminRole: String) {
        requireAdmin(adminRole)
        require(adminId.isNotBlank()) { "No se pudo identificar al administrador." }
        updateRequestStatus(userId, VerificationStatus.REJECTED, adminId)
    }

    private suspend fun updateRequestStatus(
        userId: String,
        status: VerificationStatus,
        adminId: String,
    ) {
        val userRef = firestore.collection(USERS_COLLECTION).document(userId)
        val requestRef = firestore.collection(REQUESTS_COLLECTION).document(userId)
        val adminRef = firestore.collection(USERS_COLLECTION).document(adminId)
        firestore.runTransaction { transaction ->
            val request = transaction.get(requestRef)
            check(request.exists() && request.getString("status") == VerificationStatus.PENDING.name) {
                "La solicitud ya fue atendida o no existe."
            }
            val user = transaction.get(userRef)
            check(user.exists()) { "No se encontró el perfil del usuario." }
            val admin = transaction.get(adminRef)
            check(admin.getString("role") == ADMIN_ROLE) {
                "La cuenta autenticada no tiene permisos de administrador en Firebase."
            }
            transaction.update(userRef, "isVerified", status == VerificationStatus.VERIFIED)
            transaction.update(userRef, "verificationStatus", status.name)
            transaction.update(userRef, "verificationReviewedBy", adminId)
            transaction.update(userRef, "verificationReviewedAtMillis", System.currentTimeMillis())
            transaction.update(requestRef, "status", status.name)
            transaction.update(requestRef, "reviewedBy", adminId)
            transaction.update(requestRef, "reviewedAtMillis", System.currentTimeMillis())
        }.await()
    }

    private fun requireAdmin(role: String) {
        require(role == ADMIN_ROLE) { "Solo un Administrador puede revisar solicitudes." }
    }

    companion object {
        private const val USERS_COLLECTION = "users"
        private const val REQUESTS_COLLECTION = "verification_requests"
        private const val ADMIN_ROLE = "ADM"
    }
}
