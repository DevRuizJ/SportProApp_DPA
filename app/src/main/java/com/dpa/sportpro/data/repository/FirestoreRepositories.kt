package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.MatchEvent
import com.dpa.sportpro.data.model.MatchRecord
import com.dpa.sportpro.data.model.PlayerTechnicalProfile
import com.google.firebase.firestore.FirebaseFirestore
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
}

class FirestorePlayerService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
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
