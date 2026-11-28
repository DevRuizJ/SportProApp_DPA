package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.ConvocationResponse
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.LocalTime

data class TeamCallup(
    val id: String, val opponent: String, val date: String, val time: String, val venue: String,
    val players: List<String> = emptyList(), val published: Boolean = false,
)
data class CallupRecipient(val playerId: String, val callup: TeamCallup, val response: ConvocationResponse, val reason: String)

class TeamCallupRepository {
    private val db get() = SportProFirestore.instance
    private fun master(teamId: String) = db.collection("sportsTeams").document(teamId).collection("convocations")
    private fun refs(playerId: String) = db.collection("clubPlayers").document(playerId).collection("callupRefs")
    private fun release(id: String) = db.collection("callupReleases").document(id)

    suspend fun staffList(team: SportsTeam) =
        master(team.id).get(Source.SERVER).await().documents.map { it.toCallup(it.id) }
            .sortedByDescending { it.date + it.time }

    suspend fun publish(team: SportsTeam, callup: TeamCallup) {
        require(callup.opponent.trim().length in 1..80 && callup.venue.trim().length in 1..120) {
            "Completa rival y lugar respetando los límites del formulario."
        }
        require(runCatching { LocalDate.parse(callup.date) }.isSuccess &&
            callup.time.matches(Regex("[0-9]{2}:[0-9]{2}")) && runCatching { LocalTime.parse(callup.time) }.isSuccess) {
            "Usa una fecha y hora válidas."
        }
        require(callup.players.distinct().size == callup.players.size && callup.players.size in 1..100) {
            "Selecciona de 1 a 100 jugadores del plantel."
        }
        val header = master(team.id).document(callup.id)
        val existing = header.get(Source.SERVER).await()
        if (existing.exists()) {
            val stored = existing.toCallup(callup.id)
            require(stored.copy(published = false) == callup.copy(published = false)) {
                "Hay un borrador con otros datos. Reanúdalo desde la lista."
            }
            if (stored.published) return
        } else {
            header.set(callup.fields() + mapOf(
                "players" to callup.players, "status" to "DRAFT", "createdAt" to FieldValue.serverTimestamp(),
            )).await()
        }

        for (chunk in callup.players.chunked(5)) {
            coroutineScope {
                chunk.map { player -> async { stageRecipient(team.id, player, callup) } }.awaitAll()
            }
        }
        db.runTransaction { tx ->
            if (tx.get(header).getString("status") != "PUBLISHED") {
                tx.update(header, "status", "PUBLISHED")
                tx.set(release(callup.id), mapOf("teamId" to team.id, "publishedAt" to FieldValue.serverTimestamp()))
            }
        }.await()
    }

    private suspend fun stageRecipient(teamId: String, player: String, callup: TeamCallup) {
        val pointer = refs(player).document(callup.id)
        val record = pointer.collection("details").document("current")
        try {
            db.batch().set(pointer, mapOf("teamId" to teamId))
                .set(record, callup.fields() + ("response" to "PENDING")).commit().await()
        } catch (exception: FirebaseFirestoreException) {
            if (exception.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw exception
            val previous = record.get(Source.SERVER).await()
            if (!previous.exists() || previous.toCallup(callup.id).fields() != callup.fields()) throw exception
        }
    }

    suspend fun inbox(playerId: String): List<CallupRecipient> {
        val docs = refs(playerId).get(Source.SERVER).await().documents
        return docs.chunked(6).flatMap { group ->
            coroutineScope {
                group.map { pointer -> async {
                    if (!release(pointer.id).get(Source.SERVER).await().exists()) null
                    else recipient(playerId, pointer.id)
                } }.awaitAll().filterNotNull()
            }
        }.sortedByDescending { it.callup.date + it.callup.time }
    }

    suspend fun recipient(playerId: String, id: String): CallupRecipient {
        val doc = refs(playerId).document(id).collection("details").document("current").get(Source.SERVER).await()
        require(doc.exists()) { "La convocatoria de este jugador no está disponible." }
        return CallupRecipient(playerId, doc.toCallup(id),
            ConvocationResponse.entries.firstOrNull { it.name == doc.getString("response") } ?: ConvocationResponse.PENDING,
            doc.getString("reason").orEmpty())
    }

    suspend fun reply(recipient: CallupRecipient, answer: ConvocationResponse, reason: String) {
        require(answer != ConvocationResponse.PENDING && reason.length <= 500)
        refs(recipient.playerId).document(recipient.callup.id).collection("details").document("current")
            .update(mapOf("response" to answer.name, "reason" to reason.trim(),
                "respondedBy" to requireNotNull(AuthSession.profile.value?.uid),
                "respondedAt" to FieldValue.serverTimestamp())).await()
    }

    private fun TeamCallup.fields() = mapOf("opponent" to opponent, "date" to date, "time" to time, "venue" to venue)

    private fun DocumentSnapshot.toCallup(id: String) = TeamCallup(
        id, getString("opponent").orEmpty(), getString("date").orEmpty(), getString("time").orEmpty(),
        getString("venue").orEmpty(), (get("players") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        getString("status") == "PUBLISHED",
    )
}
