package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.AcademyCategory
import com.dpa.sportpro.data.model.MatchEvent
import com.dpa.sportpro.data.model.MatchRecord
import com.dpa.sportpro.data.model.PlayerTechnicalProfile
import com.dpa.sportpro.data.model.RegisteredPlayer
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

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

    fun listenToAcademies(
        onChange: (List<Academy>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration =
        firestore.collection("academies")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar las academias desde Firebase: ${error.message}")
                } else if (snapshot != null) {
                    onChange(snapshot.documents.mapNotNull { document ->
                        val name = document.getString("name") ?: return@mapNotNull null
                        val categories = (document.get("categories") as? List<*>)
                            .orEmpty()
                            .mapNotNull { item ->
                                val data = item as? Map<*, *> ?: return@mapNotNull null
                                val categoryName = data["name"] as? String
                                    ?: return@mapNotNull null
                                AcademyCategory(
                                    id = data["id"] as? String ?: "",
                                    name = categoryName,
                                    coachId = (data["coachId"] as? String)
                                        ?.takeIf(String::isNotBlank),
                                    coachName = data["coachName"] as? String ?: ""
                                )
                            }
                        Academy(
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
                    })
                }
            }
}

class FirestorePlayerService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun listenToRegisteredPlayers(
        onChange: (List<RegisteredPlayer>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration =
        firestore.collection("users")
            .whereEqualTo("role", "JUG")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar los jugadores desde Firebase: ${error.message}")
                } else if (snapshot != null) {
                    onChange(snapshot.documents.map { document ->
                        val firstName = document.getString("names").orEmpty()
                        val lastName = document.getString("lastNames").orEmpty()
                        RegisteredPlayer(
                            id = document.id,
                            fullName = "$firstName $lastName".trim().ifBlank {
                                document.getString("fullName").orEmpty()
                            },
                            email = document.getString("email").orEmpty(),
                            academyId = document.getString("academyId").orEmpty(),
                            academyName = document.getString("academyName").orEmpty(),
                            birthDate = document.getString("birthDate").orEmpty()
                        )
                    })
                }
            }

    suspend fun savePlayerProfile(profile: PlayerTechnicalProfile) {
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
            "physicalHistory" to profile.physicalHistory.map {
                mapOf(
                    "heightMeters" to it.heightMeters,
                    "weightKilograms" to it.weightKilograms,
                    "recordedAt" to it.recordedAt
                )
            }
        )
        firestore.collection("player_profiles").document(profile.id).set(playerData).await()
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
