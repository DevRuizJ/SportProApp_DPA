package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.AcademyCategory
import com.dpa.sportpro.data.model.MatchEvent
import com.dpa.sportpro.data.model.MatchRecord
import com.dpa.sportpro.data.model.PlayerTechnicalProfile
import com.dpa.sportpro.data.model.RegisteredPlayer
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirestoreAcademyService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun saveAcademy(academy: Academy) {
        val academyData = mapOf(
            "id" to academy.id,
            "name" to academy.name,
            "shieldUrl" to academy.shieldUrl,
            "crestUri" to academy.shieldUrl,
            "mainVenue" to academy.mainVenue,
            "venue" to academy.mainVenue,
            "description" to academy.description,
            "createdAtMillis" to System.currentTimeMillis(),
            "categories" to academy.categories.map {
                mapOf(
                    "id" to it.id,
                    "name" to it.name,
                    "coachId" to (it.coachId ?: ""),
                    "coachName" to it.coachName
                )
            }
        )
        firestore.collection("academies").document(academy.id).set(academyData).await()
    }

    suspend fun updateAcademy(academy: Academy) {
        val academyData = mapOf(
            "id" to academy.id,
            "name" to academy.name,
            "shieldUrl" to academy.shieldUrl,
            "crestUri" to academy.shieldUrl,
            "mainVenue" to academy.mainVenue,
            "venue" to academy.mainVenue,
            "description" to academy.description,
            "categories" to academy.categories.map {
                mapOf(
                    "id" to it.id,
                    "name" to it.name,
                    "coachId" to (it.coachId ?: ""),
                    "coachName" to it.coachName
                )
            }
        )
        firestore.collection("academies")
            .document(academy.id)
            .set(academyData, SetOptions.merge())
            .await()
    }

    fun listenToAcademies(
        onChange: (List<Academy>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration =
        firestore.collection("academies")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar las academias desde Firebase: ${error.message}")
                } else if (snapshot != null) {
                    onChange(snapshot.documents.mapNotNull(::toAcademy))
                }
            }

    suspend fun fetchAcademiesFromServer(): List<Academy> =
        firestore.collection("academies")
            .get(Source.SERVER)
            .await()
            .documents
            .mapNotNull(::toAcademy)

    private fun toAcademy(
        document: com.google.firebase.firestore.DocumentSnapshot
    ): Academy? {
        val name = document.getString("name") ?: return null
        val categories = (document.get("categories") as? List<*>)
            .orEmpty()
            .mapNotNull { item ->
                val data = item as? Map<*, *> ?: return@mapNotNull null
                val categoryName = data["name"] as? String ?: return@mapNotNull null
                AcademyCategory(
                    id = data["id"] as? String ?: "",
                    name = categoryName,
                    coachId = (data["coachId"] as? String)?.takeIf(String::isNotBlank),
                    coachName = data["coachName"] as? String ?: ""
                )
            }
        return Academy(
            id = document.id,
            name = name,
            shieldUrl = document.getString("shieldUrl")
                ?: document.getString("crestUri").orEmpty(),
            crestUri = document.getString("crestUri")
                ?: document.getString("shieldUrl").orEmpty(),
            venue = document.getString("venue")
                ?: document.getString("mainVenue").orEmpty(),
            mainVenue = document.getString("mainVenue")
                ?: document.getString("venue").orEmpty(),
            description = document.getString("description").orEmpty(),
            categories = categories
        )
    }
}

class FirestorePlayerService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun listenToRegisteredPlayer(
        playerId: String,
        onChange: (RegisteredPlayer) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        var registeredPlayer: RegisteredPlayer? = null
        var technicalProfile: PlayerTechnicalProfile? = null

        fun publish() {
            registeredPlayer?.let { player ->
                onChange(player.copy(technicalProfile = technicalProfile))
            }
        }

        val userRegistration = firestore.collection("users")
            .document(playerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudo cargar tu perfil desde Firebase: ${error.message}")
                } else if (snapshot != null && snapshot.exists()) {
                    registeredPlayer = toRegisteredPlayer(snapshot)
                    publish()
                } else if (snapshot != null) {
                    onError("No se encontró el perfil de jugador en Firebase.")
                }
            }
        val profileRegistration = firestore.collection("player_profiles")
            .document(playerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudo cargar tu ficha técnica: ${error.message}")
                } else if (snapshot != null) {
                    technicalProfile = if (snapshot.exists()) toTechnicalProfile(snapshot) else null
                    publish()
                }
            }
        return object : ListenerRegistration {
            override fun remove() {
                userRegistration.remove()
                profileRegistration.remove()
            }
        }
    }

    fun listenToRegisteredPlayers(
        onChange: (List<RegisteredPlayer>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        var registeredPlayers = emptyList<RegisteredPlayer>()
        var technicalProfiles = emptyMap<String, PlayerTechnicalProfile>()

        fun publishPlayers() {
            onChange(registeredPlayers.map { player ->
                player.copy(technicalProfile = technicalProfiles[player.id])
            })
        }

        val usersRegistration = firestore.collection("users")
            .whereEqualTo("role", "JUG")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar los jugadores desde Firebase: ${error.message}")
                } else if (snapshot != null) {
                    registeredPlayers = snapshot.documents.map(::toRegisteredPlayer)
                    publishPlayers()
                }
            }
        val profilesRegistration = firestore.collection("player_profiles")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar las fichas técnicas: ${error.message}")
                } else if (snapshot != null) {
                    technicalProfiles = snapshot.documents.mapNotNull { document ->
                        toTechnicalProfile(document)?.let { document.id to it }
                    }.toMap()
                    publishPlayers()
                }
            }
        return object : ListenerRegistration {
            override fun remove() {
                usersRegistration.remove()
                profilesRegistration.remove()
            }
        }
    }

    private fun toRegisteredPlayer(document: DocumentSnapshot): RegisteredPlayer {
        val firstName = document.getString("names").orEmpty()
        val lastName = document.getString("lastNames").orEmpty()
        return RegisteredPlayer(
            id = document.id,
            fullName = "$firstName $lastName".trim().ifBlank {
                document.getString("fullName").orEmpty()
            },
            email = document.getString("email").orEmpty(),
            academyId = document.getString("academyId").orEmpty(),
            academyName = document.getString("academyName").orEmpty(),
            birthDate = document.getString("birthDate").orEmpty(),
            categoryId = document.getString("categoryId").orEmpty(),
            category = document.getString("category").orEmpty(),
            contactPhone = document.getString("guardianPhone")
                ?: document.getString("adultContactPhone").orEmpty(),
            emergencyContactName = document.getString("guardianName")
                ?: document.getString("adultContactName").orEmpty(),
            emergencyRelationship = document.getString("guardianRelationship")
                ?: document.getString("adultContactRelationship").orEmpty(),
            emergencyPhone = document.getString("guardianPhone")
                ?: document.getString("adultContactPhone").orEmpty(),
            dateOfBirthIso = document.getLong("birthDateMillis")?.let { millis ->
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
            }.orEmpty()
        )
    }

    private fun toTechnicalProfile(document: DocumentSnapshot): PlayerTechnicalProfile? {
        val name = document.getString("fullName") ?: return null
        val physicalHistory = (document.get("physicalHistory") as? List<*>)
            .orEmpty()
            .mapNotNull { item ->
                val data = item as? Map<*, *> ?: return@mapNotNull null
                val height = (data["heightMeters"] as? Number)?.toDouble()
                    ?: return@mapNotNull null
                val weight = (data["weightKilograms"] as? Number)?.toDouble()
                    ?: return@mapNotNull null
                val recordedAt = (data["recordedAt"] as? Number)?.toLong()
                    ?: return@mapNotNull null
                com.dpa.sportpro.data.model.PhysicalMeasurement(height, weight, recordedAt)
            }
        return PlayerTechnicalProfile(
            id = document.id,
            fullName = name,
            category = document.getString("category").orEmpty(),
            dateOfBirth = document.getString("dateOfBirth").orEmpty(),
            primaryPosition = document.getString("primaryPosition").orEmpty(),
            secondaryPosition = document.getString("secondaryPosition").orEmpty(),
            dominantFoot = document.getString("dominantFoot").orEmpty(),
            heightMeters = document.getDouble("heightMeters") ?: 0.0,
            weightKilograms = document.getDouble("weightKilograms") ?: 0.0,
            profilePhotoUri = document.getString("profilePhotoUri").orEmpty(),
            contactPhone = document.getString("contactPhone").orEmpty(),
            emergencyContactName = document.getString("emergencyContactName").orEmpty(),
            emergencyRelationship = document.getString("emergencyRelationship").orEmpty(),
            emergencyPhone = document.getString("emergencyPhone").orEmpty(),
            physicalHistory = physicalHistory,
            email = document.getString("email").orEmpty(),
            academyName = document.getString("academyName").orEmpty(),
            academyId = document.getString("academyId").orEmpty(),
            categoryId = document.getString("categoryId").orEmpty()
        )
    }

    suspend fun savePlayerProfile(
        profile: PlayerTechnicalProfile,
        syncAccount: Boolean = false
    ) {
        val playerData = mapOf(
            "id" to profile.id,
            "fullName" to profile.fullName,
            "category" to profile.category,
            "dateOfBirth" to profile.dateOfBirth,
            "primaryPosition" to profile.primaryPosition,
            "secondaryPosition" to profile.secondaryPosition,
            "dominantFoot" to profile.dominantFoot,
            "heightMeters" to profile.heightMeters,
            "weightKilograms" to profile.weightKilograms,
            "profilePhotoUri" to profile.profilePhotoUri,
            "contactPhone" to profile.contactPhone,
            "emergencyContactName" to profile.emergencyContactName,
            "emergencyRelationship" to profile.emergencyRelationship,
            "emergencyPhone" to profile.emergencyPhone,
            "email" to profile.email,
            "academyName" to profile.academyName,
            "academyId" to profile.academyId,
            "categoryId" to profile.categoryId,
            "physicalHistory" to profile.physicalHistory.map {
                mapOf(
                    "heightMeters" to it.heightMeters,
                    "weightKilograms" to it.weightKilograms,
                    "recordedAt" to it.recordedAt
                )
            }
        )
        val batch = firestore.batch()
        batch.set(firestore.collection("player_profiles").document(profile.id), playerData)
        val accountUpdates = mutableMapOf<String, Any>()
        if (syncAccount) {
            val nameParts = profile.fullName.trim().split(Regex("\\s+"), limit = 2)
            accountUpdates["names"] = nameParts.firstOrNull().orEmpty()
            accountUpdates["lastNames"] = nameParts.getOrElse(1) { "" }
            accountUpdates["birthDateTechnical"] = profile.dateOfBirth
        }
        if (profile.academyId.isNotBlank()) accountUpdates["academyId"] = profile.academyId
        if (profile.academyName.isNotBlank()) accountUpdates["academyName"] = profile.academyName
        if (profile.categoryId.isNotBlank()) accountUpdates["categoryId"] = profile.categoryId
        if (profile.category.isNotBlank()) accountUpdates["category"] = profile.category
        if (accountUpdates.isNotEmpty()) {
            batch.update(firestore.collection("users").document(profile.id), accountUpdates)
        }
        batch.commit().await()
    }
}

class FirestoreMatchEventService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun saveMatchEvent(event: MatchEvent, matchId: String) {
        val eventData = event.toFirestoreData() + ("matchId" to matchId)
        firestore.collection("match_events").document(event.id).set(eventData).await()
    }

    suspend fun saveMatch(match: MatchRecord) {
        val matchData = mapOf(
            "id" to match.id,
            "homeTeamName" to match.homeTeamName,
            "awayTeamName" to match.awayTeamName,
            "status" to match.status.name,
            "durationMinutes" to match.durationMinutes,
            "startingPlayers" to match.startingPlayers,
            "startedAtMillis" to match.startedAtMillis,
            "finishedAtMillis" to match.finishedAtMillis,
            "events" to match.events.map { it.toFirestoreData() }
        )
        firestore.collection("matches").document(match.id).set(matchData).await()
    }

    private fun MatchEvent.toFirestoreData(): Map<String, Any> = mapOf(
        "id" to id,
        "minute" to minute,
        "eventType" to eventType.name,
        "teamName" to teamName,
        "playerName" to playerName,
        "assistantPlayerName" to (assistantPlayerName ?: ""),
        "notes" to notes,
        "status" to status.name,
        "modifiedByUserId" to (modifiedByUserId ?: ""),
        "modifiedAtMillis" to (modifiedAtMillis ?: 0L),
        "correctionReason" to (correctionReason ?: "")
    )
}
