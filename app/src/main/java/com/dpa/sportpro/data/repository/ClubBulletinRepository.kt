package com.dpa.sportpro.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.util.Date

data class ClubAnnouncement(val id: String, val title: String, val body: String, val urgent: Boolean)

data class OpenTryout(
    val id: String,
    val clubName: String,
    val category: String,
    val position: String,
    val location: String,
    val requirements: String,
    val phone: String,
    val startsAt: Instant,
)

class ClubBulletinRepository {
    private val db get() = SportProFirestore.instance
    private val uid get() = requireNotNull(FirebaseAuth.getInstance().currentUser?.uid)

    suspend fun clubName(clubId: String): String =
        requireNotNull(db.collection("clubs").document(clubId).get(Source.SERVER).await().getString("name"))

    suspend fun announcements(clubId: String): List<ClubAnnouncement> =
        announcementRef(clubId).orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .get(Source.SERVER).await().documents.map {
                ClubAnnouncement(it.id, it.getString("title").orEmpty(), it.getString("body").orEmpty(),
                    it.getBoolean("urgent") == true)
            }

    suspend fun publishAnnouncement(clubId: String, id: String, title: String, body: String, urgent: Boolean) {
        require(title.trim().length in 1..100 && body.trim().length in 1..1500) {
            "Ingresa un título de hasta 100 caracteres y un mensaje de hasta 1500."
        }
        createOnce(announcementRef(clubId).document(id), mapOf(
            "title" to title.trim(), "body" to body.trim(), "urgent" to urgent,
        ))
    }

    suspend fun openTryouts(): List<OpenTryout> =
        db.collection("openTryouts").whereGreaterThan("startsAt", Timestamp.now())
            .orderBy("startsAt").limit(100).get(Source.SERVER).await().documents.mapNotNull { it.toTryout() }

    suspend fun publishTryout(
        clubId: String,
        id: String,
        category: String,
        position: String,
        location: String,
        requirements: String,
        phone: String,
        startsAt: Instant,
    ) {
        require(category.trim().length in 1..80 && position.trim().length in 1..80 &&
            location.trim().length in 1..120 && requirements.trim().length <= 800) {
            "Completa categoría, posición y lugar. Los requisitos admiten hasta 800 caracteres."
        }
        val number = phone.filterNot { it.isWhitespace() || it in "-()" }
        require(number.matches(Regex("[+]?[0-9]{7,15}"))) { "Ingresa un teléfono válido de la academia." }
        require(startsAt.isAfter(Instant.now())) { "Selecciona una fecha y hora futuras." }
        val clubName = clubName(clubId)
        createOnce(db.collection("openTryouts").document(id), mapOf(
            "clubId" to clubId, "clubName" to clubName, "category" to category.trim(),
            "position" to position.trim(), "location" to location.trim(),
            "requirements" to requirements.trim(), "phone" to number,
            "startsAt" to Timestamp(Date.from(startsAt)),
        ))
    }

    private fun announcementRef(clubId: String) =
        db.collection("clubs").document(clubId).collection("announcements")

    private suspend fun createOnce(
        reference: com.google.firebase.firestore.DocumentReference,
        fields: Map<String, Any>,
    ) {
        val actor = uid
        db.runTransaction { tx ->
            val existing = tx.get(reference)
            if (existing.exists()) {
                require(existing.getString("authorUid") == actor && fields.all { (key, value) -> existing.get(key) == value }) {
                    "La publicación anterior ya existe. Cierra el formulario y recarga la lista."
                }
            } else {
                tx.set(reference, fields + mapOf("authorUid" to actor, "createdAt" to FieldValue.serverTimestamp()))
            }
        }.await()
    }

    private fun DocumentSnapshot.toTryout(): OpenTryout? {
        val instant = getTimestamp("startsAt")?.toDate()?.toInstant() ?: return null
        return OpenTryout(
            id, getString("clubName").orEmpty(), getString("category").orEmpty(),
            getString("position").orEmpty(), getString("location").orEmpty(),
            getString("requirements").orEmpty(), getString("phone").orEmpty(), instant,
        )
    }
}
