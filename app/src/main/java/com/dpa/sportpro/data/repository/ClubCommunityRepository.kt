package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.storage.CommunityImageEncoder
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

data class CommunityPost(
    val id: String, val authorUid: String, val author: String, val text: String,
    val reportCount: Int, val reviewState: String, val hasPhoto: Boolean = false,
)

data class CommunityComment(val id: String, val authorUid: String, val author: String, val text: String)
data class CommunityThread(
    val comments: List<CommunityComment>, val likes: Long, val loves: Long, val ownReaction: String?,
)

class ClubCommunityRepository(private val clubId: String) {
    private val db get() = SportProFirestore.instance
    private val club get() = db.collection("clubs").document(clubId)
    private val user get() = requireNotNull(AuthSession.profile.value)
    private val posts get() = club.collection("posts")

    suspend fun feed(): List<CommunityPost> =
        posts.whereEqualTo("visible", true).limit(150).get(Source.SERVER).await().documents
            .sortedByDescending { it.getTimestamp("createdAt") }.map { it.toPost() }

    suspend fun moderation(): List<CommunityPost> =
        posts.whereGreaterThan("reportCount", 0).limit(150).get(Source.SERVER).await().documents
            .sortedByDescending { it.getTimestamp("createdAt") }.map { it.toPost() }

    suspend fun publish(id: String, text: String, image: ByteArray? = null) {
        val body = text.trim()
        require(body.length <= 1500 && (body.isNotEmpty() || image != null)) {
            "Agrega una imagen o un mensaje de hasta 1500 caracteres."
        }
        require(image == null || image.size in 1..CommunityImageEncoder.MAX_BYTES)
        val actor = user
        val ref = posts.document(id)
        db.runTransaction { tx ->
            val existing = tx.get(ref)
            val photo = ref.collection("media").document("photo")
            if (existing.exists()) {
                val hasPhoto = existing.getBoolean("hasPhoto") == true
                require(existing.getString("authorUid") == actor.uid && existing.getString("text") == body &&
                    hasPhoto == (image != null) && (image == null || tx.get(photo).getBlob("bytes")?.toBytes()?.contentEquals(image) == true)) {
                    "La publicación anterior ya existe. Recarga el muro."
                }
            } else {
                tx.set(ref, mapOf(
                    "authorUid" to actor.uid, "authorName" to listOf(actor.names, actor.lastNames)
                        .filter { it.isNotBlank() }.joinToString(" "),
                    "text" to body, "createdAt" to FieldValue.serverTimestamp(), "visible" to true,
                    "reportCount" to 0, "lastReportBy" to "", "reviewState" to "PENDING", "hasPhoto" to (image != null),
                ))
                if (image != null) tx.set(photo, mapOf("bytes" to Blob.fromBytes(image)))
            }
        }.await()
    }

    suspend fun photo(postId: String): ByteArray? =
        posts.document(postId).collection("media").document("photo").get(Source.SERVER).await()
            .getBlob("bytes")?.toBytes()

    suspend fun thread(postId: String): CommunityThread {
        val post = posts.document(postId)
        val comments = post.collection("comments").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .get(Source.SERVER).await().documents.map {
                CommunityComment(it.id, it.getString("authorUid").orEmpty(),
                    it.getString("authorName").orEmpty(), it.getString("text").orEmpty())
            }.reversed()
        val reactions = post.collection("reactions")
        val likes = reactions.whereEqualTo("kind", "LIKE").count()
            .get(com.google.firebase.firestore.AggregateSource.SERVER).await().count
        val loves = reactions.whereEqualTo("kind", "LOVE").count()
            .get(com.google.firebase.firestore.AggregateSource.SERVER).await().count
        val own = reactions.document(user.uid).get(Source.SERVER).await().getString("kind")
        return CommunityThread(comments, likes, loves, own)
    }

    suspend fun comment(postId: String, id: String, text: String) {
        val body = text.trim()
        require(body.length in 1..500) { "Escribe un comentario de hasta 500 caracteres." }
        val actor = user
        val ref = posts.document(postId).collection("comments").document(id)
        db.runTransaction { tx ->
            val existing = tx.get(ref)
            if (existing.exists()) {
                require(existing.getString("authorUid") == actor.uid && existing.getString("text") == body) {
                    "El comentario anterior ya existe. Recarga la conversación."
                }
            } else {
                tx.set(ref, mapOf(
                    "authorUid" to actor.uid, "authorName" to listOf(actor.names, actor.lastNames)
                        .filter { it.isNotBlank() }.joinToString(" "),
                    "text" to body, "createdAt" to FieldValue.serverTimestamp(),
                ))
            }
        }.await()
    }

    suspend fun react(postId: String, kind: String, enabled: Boolean) {
        val ref = posts.document(postId).collection("reactions").document(user.uid)
        if (enabled) ref.set(mapOf("kind" to kind, "updatedAt" to FieldValue.serverTimestamp())).await()
        else ref.delete().await()
    }

    suspend fun report(postId: String, reason: String) {
        val detail = reason.trim()
        require(detail.length in 1..500) { "Describe el motivo del reporte en hasta 500 caracteres." }
        val actor = user.uid
        val post = posts.document(postId)
        val report = post.collection("reports").document(actor)
        db.runTransaction { tx ->
            if (tx.get(report).exists()) return@runTransaction
            val existing = tx.get(post)
            require(existing.getBoolean("visible") == true && existing.getString("authorUid") != actor) {
                "La publicación ya no se puede reportar."
            }
            val count = (existing.getLong("reportCount") ?: 0L) + 1
            tx.update(post, mapOf(
                "reportCount" to count, "lastReportBy" to actor, "visible" to (count < 3),
                "reviewState" to "PENDING",
            ))
            tx.set(report, mapOf("authorUid" to actor, "reason" to detail, "createdAt" to FieldValue.serverTimestamp()))
        }.await()
    }

    suspend fun reportReasons(postId: String): List<String> =
        posts.document(postId).collection("reports").get(Source.SERVER).await().documents
            .mapNotNull { it.getString("reason") }

    suspend fun decide(postId: String, remove: Boolean) {
        posts.document(postId).update(mapOf(
            "reviewState" to if (remove) "REMOVED" else "DISMISSED", "visible" to !remove,
            "reviewedBy" to user.uid, "reviewedAt" to FieldValue.serverTimestamp(),
        )).await()
    }

    suspend fun suspendAuthor(post: CommunityPost) {
        val ref = club.collection("communitySuspensions").document(post.authorUid)
        val moderator = user.uid
        db.runTransaction { tx ->
            if (!tx.get(ref).exists()) {
                tx.set(ref, mapOf("moderatorUid" to moderator, "postId" to post.id,
                    "createdAt" to FieldValue.serverTimestamp()))
            }
        }.await()
    }

    suspend fun blocklist(): Set<String> =
        blockedTargets().get(Source.SERVER).await().documents.map { it.id }.toSet()

    suspend fun block(target: String) {
        val ref = blockedTargets().document(target)
        db.runTransaction { tx ->
            if (!tx.get(ref).exists()) tx.set(ref, mapOf("createdAt" to FieldValue.serverTimestamp()))
        }.await()
    }

    private fun blockedTargets() = club.collection("memberBlocks").document(user.uid).collection("targets")

    private fun DocumentSnapshot.toPost() = CommunityPost(
        id, getString("authorUid").orEmpty(), getString("authorName").orEmpty(),
        getString("text").orEmpty(), getLong("reportCount")?.toInt() ?: 0,
        getString("reviewState").orEmpty(), getBoolean("hasPhoto") == true,
    )
}
