package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.AttendanceStatus
import com.dpa.sportpro.data.model.PlayerAttendanceRecord
import com.dpa.sportpro.data.model.TrainingExercise
import com.dpa.sportpro.data.model.TrainingSession
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.LocalTime

data class TeamTraining(
    val session: TrainingSession,
    val attendanceVersion: Long,
    val attendance: List<PlayerAttendanceRecord>,
)

class TeamTrainingRepository {
    private val db get() = SportProFirestore.instance

    suspend fun sessions(team: SportsTeam): List<TeamTraining> =
        sessionsRef(team).orderBy("date", Query.Direction.DESCENDING).get(Source.SERVER)
            .await().documents.map { it.toTraining(team.category) }

    suspend fun create(team: SportsTeam, session: TrainingSession) {
        require(runCatching { LocalDate.parse(session.date) }.isSuccess) { "Fecha inválida." }
        require(runCatching { LocalTime.parse(session.startTime) }.isSuccess) { "Hora inválida." }
        require(session.venue.length in 1..120 && session.objective.length in 1..500) {
            "Revisa la cancha y el objetivo."
        }
        require(session.exercises.size in 1..30 && session.exercises.all {
            it.name.length in 1..100 && it.durationMinutes in 1..180 &&
                it.intensity.length in 1..30 && it.instructions.length <= 500
        }) { "Revisa los ejercicios. Puedes guardar hasta 30 por sesión." }

        val ref = sessionsRef(team).document(session.id)
        val data = mapOf(
            "date" to session.date,
            "startTime" to session.startTime,
            "venue" to session.venue,
            "objective" to session.objective,
            "exercises" to session.exercises.map {
                mapOf(
                    "name" to it.name,
                    "durationMinutes" to it.durationMinutes,
                    "intensity" to it.intensity,
                    "instructions" to it.instructions,
                )
            },
        )
        db.runTransaction { tx ->
            val previous = tx.get(ref)
            if (previous.exists()) {
                require(previous.toTraining(team.category).session == session) {
                    "Esta sesión ya se guardó con otros datos. Vuelve a abrir el formulario."
                }
            } else {
                tx.set(ref, data + mapOf(
                    "attendance" to emptyMap<String, Any>(),
                    "attendanceVersion" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ))
            }
        }.await()
    }

    suspend fun saveAttendance(
        team: SportsTeam,
        sessionId: String,
        expectedVersion: Long,
        entries: List<AttendanceRepository.AttendanceEntry>,
    ) {
        require(entries.isNotEmpty() && entries.all {
            it.status != AttendanceStatus.PENDING && it.observation.length <= 500
        }) { "Completa todos los estados y limita cada observación a 500 caracteres." }
        val ref = sessionsRef(team).document(sessionId)
        val roster = db.collection("sportsTeams").document(team.id).collection("roster")
        db.runTransaction { tx ->
            val snapshot = tx.get(ref)
            require(snapshot.exists()) { "La sesión ya no está disponible." }
            val currentVersion = snapshot.getLong("attendanceVersion")
            val requested = entries.associate { entry ->
                val player = tx.get(roster.document(entry.player.id))
                require(player.getBoolean("active") == true) {
                    "Cambió el plantel activo. Vuelve a abrir la sesión."
                }
                entry.player.id to mapOf(
                    "name" to player.getString("name").orEmpty(),
                    "status" to entry.status.name,
                    "observation" to entry.observation.trim(),
                )
            }
            @Suppress("UNCHECKED_CAST")
            val previous = snapshot.get("attendance") as? Map<String, Any> ?: emptyMap()
            if (requested.any { (id, row) -> previous[id] != row }) {
                require(currentVersion == expectedVersion) {
                    "Otro usuario actualizó esta asistencia. Recarga la sesión antes de guardar."
                }
                tx.update(ref, mapOf(
                    "attendance" to previous + requested,
                    "attendanceVersion" to expectedVersion + 1,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ))
            }
        }.await()
    }

    private fun sessionsRef(team: SportsTeam) =
        db.collection("sportsTeams").document(team.id).collection("trainingSessions")

    private fun DocumentSnapshot.toTraining(category: String): TeamTraining {
        val session = TrainingSession(
            id = id,
            date = getString("date").orEmpty(),
            startTime = getString("startTime").orEmpty(),
            venue = getString("venue").orEmpty(),
            category = category,
            objective = getString("objective").orEmpty(),
            exercises = (get("exercises") as? List<*>)?.mapNotNull { value ->
                val row = value as? Map<*, *> ?: return@mapNotNull null
                val name = row["name"] as? String ?: return@mapNotNull null
                val duration = (row["durationMinutes"] as? Number)?.toInt() ?: return@mapNotNull null
                TrainingExercise(name, duration, row["intensity"] as? String ?: "", row["instructions"] as? String ?: "")
            }.orEmpty(),
        )
        val updatedAt = getTimestamp("updatedAt")?.toDate()?.time ?: 0L
        val attendance = (get("attendance") as? Map<*, *>)?.mapNotNull { (id, value) ->
            val playerId = id as? String ?: return@mapNotNull null
            val row = value as? Map<*, *> ?: return@mapNotNull null
            val name = row["name"] as? String ?: return@mapNotNull null
            val status = AttendanceStatus.entries.firstOrNull { it.name == row["status"] }
                ?: return@mapNotNull null
            PlayerAttendanceRecord(session.id, playerId, name, category, session.date, status,
                row["observation"] as? String ?: "", updatedAt)
        }.orEmpty()
        return TeamTraining(session, getLong("attendanceVersion") ?: 0L, attendance)
    }
}
