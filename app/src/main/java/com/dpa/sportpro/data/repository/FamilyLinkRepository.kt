package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.GuardianLinkRequest
import com.dpa.sportpro.data.model.GuardianContact
import com.dpa.sportpro.data.model.LinkedPlayer
import com.dpa.sportpro.data.model.PlayerFamilyInfo
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.tasks.await

class FamilyLinkRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    fun listenToPlayerInfo(
        playerId: String,
        onChange: (PlayerFamilyInfo) -> Unit,
        onError: (String) -> Unit,
    ): ListenerRegistration =
        firestore.collection(USERS).document(playerId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError("No se pudo cargar el contacto familiar: ${error.message}")
            } else if (snapshot != null && snapshot.exists()) {
                onChange(
                    PlayerFamilyInfo(
                        isMinor = snapshot.getBoolean("isMinor") == true,
                        linkStatus = snapshot.getString("guardianLinkStatus") ?: NOT_REQUIRED,
                        guardianId = snapshot.getString("guardianId").orEmpty(),
                        guardianName = snapshot.getString("guardianName").orEmpty(),
                        guardianEmail = snapshot.getString("guardianEmail").orEmpty(),
                        guardianPhone = snapshot.getString("guardianPhone").orEmpty(),
                        guardianRelationship = snapshot.getString("guardianRelationship").orEmpty(),
                        guardians = readGuardians(snapshot.data.orEmpty()),
                        pendingGuardianEmails =
                            (snapshot.get("pendingGuardianEmails") as? List<*>)
                                ?.filterIsInstance<String>()
                                ?.takeIf(List<String>::isNotEmpty)
                                ?: if (snapshot.getString("guardianLinkStatus") == PENDING) {
                                    listOf(snapshot.getString("guardianEmail").orEmpty())
                                        .filter(String::isNotBlank)
                                } else {
                                    emptyList()
                                },
                        adultContactName = snapshot.getString("adultContactName").orEmpty(),
                        adultContactEmail = snapshot.getString("adultContactEmail").orEmpty(),
                        adultContactPhone = snapshot.getString("adultContactPhone").orEmpty(),
                        adultContactRelationship = snapshot.getString("adultContactRelationship").orEmpty()
                    )
                )
            }
        }

    fun listenToGuardianRequests(
        guardianEmail: String,
        onChange: (List<GuardianLinkRequest>) -> Unit,
        onError: (String) -> Unit,
    ): ListenerRegistration =
        firestore.collection(GUARDIAN_REQUESTS)
            .whereEqualTo("guardianEmail", guardianEmail.trim().lowercase(Locale.ROOT))
            .whereEqualTo("status", PENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar las solicitudes de vínculo: ${error.message}")
                } else if (snapshot != null) {
                    onChange(snapshot.documents.mapNotNull { document ->
                        val playerId = document.getString("playerId") ?: document.id
                        val playerName = document.getString("playerName") ?: return@mapNotNull null
                        val playerEmail = document.getString("playerEmail") ?: return@mapNotNull null
                        GuardianLinkRequest(
                            requestId = document.id,
                            playerId = playerId,
                            playerName = playerName,
                            playerEmail = playerEmail,
                            guardianEmail = document.getString("guardianEmail").orEmpty(),
                            guardianName = document.getString("guardianName").orEmpty(),
                            guardianPhone = document.getString("guardianPhone").orEmpty(),
                            guardianRelationship = relationshipForGuardian(
                                document.getString("guardianRelationship").orEmpty()
                            )
                        )
                    })
                }
            }

    fun listenToLinkedPlayers(
        guardianId: String,
        onChange: (List<LinkedPlayer>) -> Unit,
        onError: (String) -> Unit,
    ): ListenerRegistration {
        val playersBySource = mutableMapOf<String, List<LinkedPlayer>>()
        fun update(source: String, players: List<LinkedPlayer>) {
            playersBySource[source] = players
            onChange(playersBySource.values.flatten().distinctBy(LinkedPlayer::id))
        }
        fun playerListener(source: String) =
            com.google.firebase.firestore.EventListener<com.google.firebase.firestore.QuerySnapshot> {
                    snapshot, error ->
                if (error != null) {
                    onError("No se pudo cargar la lista de jugadores vinculados: ${error.message}")
                } else if (snapshot != null) {
                    update(source, snapshot.documents.mapNotNull { document ->
                        val names = document.getString("names").orEmpty()
                        val lastNames = document.getString("lastNames").orEmpty()
                        val guardians = readGuardians(document.data.orEmpty())
                        val guardian = guardians.firstOrNull { it.guardianId == guardianId }
                        LinkedPlayer(
                            id = document.id,
                            name = "$names $lastNames".trim().ifBlank {
                                document.getString("fullName").orEmpty()
                            },
                            email = document.getString("email").orEmpty(),
                            contactPhone = guardian?.phone
                                ?: document.getString("guardianPhone").orEmpty(),
                            relationship = relationshipForGuardian(
                                guardian?.relationship
                                    ?: document.getString("guardianRelationship").orEmpty()
                            )
                        )
                    })
                }
            }

        val legacyListener = firestore.collection(USERS)
            .whereEqualTo("guardianId", guardianId)
            .addSnapshotListener(playerListener("legacy"))
        val multiGuardianListener = firestore.collection(USERS)
            .whereArrayContains("guardianIds", guardianId)
            .addSnapshotListener(playerListener("multiple"))
        return object : ListenerRegistration {
            override fun remove() {
                legacyListener.remove()
                multiGuardianListener.remove()
            }
        }
    }

    suspend fun requestGuardianLink(
        playerId: String,
        guardianName: String,
        guardianEmail: String,
        guardianPhone: String,
        guardianRelationship: String,
    ) {
        requireCurrentUser(playerId)
        require(
            guardianName.isNotBlank() && guardianEmail.isNotBlank() &&
                guardianPhone.isNotBlank() && guardianRelationship.isNotBlank()
        ) { "Completa todos los datos del apoderado." }
        val normalizedGuardianEmail = guardianEmail.trim().lowercase(Locale.ROOT)
        val userRef = firestore.collection(USERS).document(playerId)
        val requestId = UUID.nameUUIDFromBytes(
            "$playerId|$normalizedGuardianEmail".toByteArray()
        ).toString()
        val requestRef = firestore.collection(GUARDIAN_REQUESTS).document(requestId)
        val legacyRequestRef = firestore.collection(GUARDIAN_REQUESTS).document(playerId)
        firestore.runTransaction { transaction ->
            val user = transaction.get(userRef)
            val existingRequest = transaction.get(requestRef)
            val legacyRequest = if (requestId == playerId) existingRequest
                else transaction.get(legacyRequestRef)
            check(user.exists() && user.getBoolean("isMinor") == true) {
                "Solo un jugador menor puede solicitar un vínculo de apoderado."
            }
            val playerEmail = user.getString("email").orEmpty().lowercase(Locale.ROOT)
            check(playerEmail != normalizedGuardianEmail) {
                "El correo del apoderado debe ser distinto al del jugador."
            }
            val linkedGuardianEmails = readGuardians(user.data.orEmpty()).map {
                it.email.lowercase(Locale.ROOT)
            }
            check(normalizedGuardianEmail !in linkedGuardianEmails) {
                "Este apoderado ya está vinculado al jugador."
            }
            val legacyRequestMatchesEmail =
                legacyRequest.getString("guardianEmail")
                    ?.equals(normalizedGuardianEmail, ignoreCase = true) == true
            check(existingRequest.getString("status") != PENDING &&
                !(legacyRequestMatchesEmail && legacyRequest.getString("status") == PENDING)
            ) { "Ya existe una solicitud pendiente para este correo." }
            val request = mapOf(
                "playerId" to playerId,
                "playerName" to listOf(
                    user.getString("names").orEmpty(),
                    user.getString("lastNames").orEmpty()
                ).filter(String::isNotBlank).joinToString(" "),
                "playerEmail" to playerEmail,
                "guardianEmail" to normalizedGuardianEmail,
                "guardianName" to guardianName.trim(),
                "guardianPhone" to guardianPhone.trim(),
                "guardianRelationship" to guardianRelationship.trim(),
                "status" to PENDING,
                "createdAtMillis" to System.currentTimeMillis()
            )
            transaction.set(requestRef, request)
            val userUpdates = mutableMapOf<String, Any>(
                "pendingGuardianEmails" to FieldValue.arrayUnion(normalizedGuardianEmail)
            )
            if (user.getString("guardianLinkStatus") != LINKED) {
                userUpdates.putAll(mapOf(
                    "guardianName" to guardianName.trim(),
                    "guardianEmail" to normalizedGuardianEmail,
                    "guardianPhone" to guardianPhone.trim(),
                    "guardianRelationship" to guardianRelationship.trim(),
                    "adultContactName" to guardianName.trim(),
                    "adultContactEmail" to normalizedGuardianEmail,
                    "adultContactPhone" to guardianPhone.trim(),
                    "adultContactRelationship" to guardianRelationship.trim(),
                    "guardianLinkStatus" to PENDING
                ))
            }
            transaction.update(userRef, userUpdates)
        }.await()
    }

    suspend fun saveAdultContact(
        playerId: String,
        name: String,
        email: String,
        phone: String,
        relationship: String,
    ) {
        requireCurrentUser(playerId)
        require(name.isNotBlank() && phone.isNotBlank() && relationship.isNotBlank()) {
            "Completa nombre, teléfono y relación del contacto adulto."
        }
        val userRef = firestore.collection(USERS).document(playerId)
        firestore.runTransaction { transaction ->
            val user = transaction.get(userRef)
            check(user.exists() && user.getBoolean("isMinor") != true) {
                "Esta ficha no corresponde a un jugador adulto."
            }
            transaction.update(userRef, mapOf(
                "adultContactName" to name.trim(),
                "adultContactEmail" to email.trim().lowercase(Locale.ROOT),
                "adultContactPhone" to phone.trim(),
                "adultContactRelationship" to relationship.trim()
            ))
        }.await()
    }

    suspend fun acceptRequest(guardianId: String, playerId: String, requestId: String) {
        requireCurrentUser(guardianId)
        val parentRef = firestore.collection(USERS).document(guardianId)
        val playerRef = firestore.collection(USERS).document(playerId)
        val requestRef = firestore.collection(GUARDIAN_REQUESTS).document(requestId)
        firestore.runTransaction { transaction ->
            val request = transaction.get(requestRef)
            check(request.exists() && request.getString("status") == PENDING) {
                "La solicitud ya fue atendida o no existe."
            }
            val parent = transaction.get(parentRef)
            val player = transaction.get(playerRef)
            val signedInEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT)
            val requestEmail = request.getString("guardianEmail")?.lowercase(Locale.ROOT)
            check(parent.getString("role") == PARENT_ROLE) {
                "Solo una cuenta registrada como apoderado puede aceptar el vínculo."
            }
            check(signedInEmail != null && signedInEmail == requestEmail &&
                parent.getString("email")?.lowercase(Locale.ROOT) == signedInEmail
            ) { "Inicia sesión con el correo indicado como apoderado." }
            check(parent.getBoolean("isMinor") != true && isAdult(parent.getLong("birthDateMillis"))) {
                "El apoderado debe ser mayor de edad."
            }
            check(player.exists() && player.getBoolean("isMinor") == true) {
                "El vínculo solo se permite para jugadores menores."
            }
            val linkedGuardianIds = player.get("guardianIds") as? List<*> ?: emptyList<Any>()
            check(guardianId !in linkedGuardianIds) {
                "Tu cuenta ya está vinculada a este jugador."
            }

            val guardianName = listOf(
                parent.getString("names").orEmpty(),
                parent.getString("lastNames").orEmpty()
            ).filter(String::isNotBlank).joinToString(" ")
            val guardianPhone = request.getString("guardianPhone").orEmpty()
            val relationship = request.getString("guardianRelationship").orEmpty()
            val playerUpdates = mutableMapOf<String, Any>(
                "guardianIds" to FieldValue.arrayUnion(guardianId),
                "guardianContacts" to FieldValue.arrayUnion(mapOf(
                    "guardianId" to guardianId,
                    "name" to guardianName,
                    "email" to signedInEmail,
                    "phone" to guardianPhone,
                    "relationship" to relationship
                )),
                "guardianLinkStatus" to LINKED,
                "adultContactName" to guardianName,
                "adultContactEmail" to signedInEmail,
                "adultContactPhone" to guardianPhone,
                "adultContactRelationship" to relationship,
                "pendingGuardianEmails" to FieldValue.arrayRemove(signedInEmail)
            )
            if (player.getString("guardianId").isNullOrBlank()) {
                playerUpdates["guardianId"] = guardianId
                playerUpdates["guardianName"] = guardianName
                playerUpdates["guardianEmail"] = signedInEmail
                playerUpdates["guardianPhone"] = guardianPhone
                playerUpdates["guardianRelationship"] = relationship
            }
            transaction.update(playerRef, playerUpdates)
            transaction.update(parentRef, "linkedPlayerIds", FieldValue.arrayUnion(playerId))
            transaction.update(requestRef, mapOf(
                "status" to LINKED,
                "acceptedBy" to guardianId,
                "acceptedAtMillis" to System.currentTimeMillis()
            ))
        }.await()
    }

    suspend fun rejectRequest(guardianId: String, playerId: String, requestId: String) {
        requireCurrentUser(guardianId)
        val parentRef = firestore.collection(USERS).document(guardianId)
        val requestRef = firestore.collection(GUARDIAN_REQUESTS).document(requestId)
        val playerRef = firestore.collection(USERS).document(playerId)
        firestore.runTransaction { transaction ->
            val request = transaction.get(requestRef)
            check(request.exists() && request.getString("status") == PENDING) {
                "La solicitud ya fue atendida o no existe."
            }
            val parent = transaction.get(parentRef)
            val player = transaction.get(playerRef)
            val signedInEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT)
            check(parent.getString("role") == PARENT_ROLE &&
                request.getString("guardianEmail")?.lowercase(Locale.ROOT) == signedInEmail
            ) { "No tienes permiso para rechazar esta solicitud." }
            transaction.update(requestRef, mapOf(
                "status" to REJECTED,
                "reviewedBy" to guardianId,
                "reviewedAtMillis" to System.currentTimeMillis()
            ))
            val playerUpdates = mutableMapOf<String, Any>(
                "pendingGuardianEmails" to FieldValue.arrayRemove(
                    request.getString("guardianEmail").orEmpty().lowercase(Locale.ROOT)
                )
            )
            if (player.getString("guardianLinkStatus") != LINKED) {
                playerUpdates["guardianLinkStatus"] = REJECTED
            }
            transaction.update(playerRef, playerUpdates)
        }.await()
    }

    private fun readGuardians(data: Map<String, Any>): List<GuardianContact> {
        val stored = (data["guardianContacts"] as? List<*>)
            .orEmpty()
            .mapNotNull { it as? Map<*, *> }
            .mapNotNull { guardian ->
                val id = guardian["guardianId"] as? String ?: return@mapNotNull null
                GuardianContact(
                    guardianId = id,
                    name = guardian["name"] as? String ?: "",
                    email = guardian["email"] as? String ?: "",
                    phone = guardian["phone"] as? String ?: "",
                    relationship = guardian["relationship"] as? String ?: ""
                )
            }
        if (stored.isNotEmpty()) return stored
        val legacyId = data["guardianId"] as? String ?: return emptyList()
        return if (data["guardianLinkStatus"] == LINKED) {
            listOf(
                GuardianContact(
                    guardianId = legacyId,
                    name = data["guardianName"] as? String ?: "",
                    email = data["guardianEmail"] as? String ?: "",
                    phone = data["guardianPhone"] as? String ?: "",
                    relationship = data["guardianRelationship"] as? String ?: ""
                )
            )
        } else emptyList()
    }

    private fun relationshipForGuardian(playerToGuardianRelationship: String): String =
        when (playerToGuardianRelationship.trim().lowercase(Locale.ROOT)) {
            "padre", "madre" -> "Hijo(a)"
            "tío(a)", "tio(a)", "tío", "tio", "tía", "tia" -> "Sobrino(a)"
            "abuelo(a)", "abuelo", "abuela" -> "Nieto(a)"
            "padrino/madrina", "padrino", "madrina" -> "Ahijado(a)"
            "otro", "otros" -> "Otro"
            else -> playerToGuardianRelationship
        }

    private fun requireCurrentUser(userId: String) {
        require(auth.currentUser?.uid == userId) { "La sesión no coincide con el usuario actual." }
    }

    private fun isAdult(birthDateMillis: Long?): Boolean {
        if (birthDateMillis == null) return false
        val birth = Calendar.getInstance().apply { timeInMillis = birthDateMillis }
        val today = Calendar.getInstance()
        var age = today.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
        if (today.get(Calendar.DAY_OF_YEAR) < birth.get(Calendar.DAY_OF_YEAR)) age--
        return age >= 18
    }

    companion object {
        private const val USERS = "users"
        private const val GUARDIAN_REQUESTS = "guardian_link_requests"
        private const val PARENT_ROLE = "PAD"
        private const val PENDING = "PENDING"
        private const val LINKED = "LINKED"
        private const val REJECTED = "REJECTED"
        private const val NOT_REQUIRED = "NOT_REQUIRED"
    }
}
