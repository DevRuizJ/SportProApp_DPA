package com.dpa.sportpro.data.repository

import android.content.Context
import com.dpa.sportpro.data.model.CommunityComment
import com.dpa.sportpro.data.model.CommunityPost
import com.dpa.sportpro.data.model.ReportTargetType
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class CommunityRepository private constructor(
    context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val moderation = ModerationRepository.getInstance(context.applicationContext)
    private val _posts = MutableStateFlow<List<CommunityPost>>(emptyList())
    private val _error = MutableStateFlow<String?>(null)

    val posts: StateFlow<List<CommunityPost>> = _posts.asStateFlow()
    val error: StateFlow<String?> = _error.asStateFlow()

    private val listener: ListenerRegistration

    init {
        preferences.edit().clear().apply()
        listener = firestore.collection(POSTS_COLLECTION)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _error.value = "No se pudo cargar la comunidad desde Firebase: ${error.message}"
                } else if (snapshot != null) {
                    _posts.value = snapshot.documents
                        .mapNotNull { it.toCommunityPost() }
                        .sortedByDescending(CommunityPost::createdAtMillis)
                    _error.value = null
                }
            }
    }

    suspend fun createPost(
        authorId: String,
        authorName: String,
        authorRole: String,
        isVerified: Boolean,
        text: String,
        photoUris: List<String>,
    ) {
        requireNotSuspended(authorId)
        require(isVerified) { "El perfil debe ser verificado por un administrador para publicar." }
        require(authorId.isNotBlank()) { "Inicia sesión para publicar." }
        require(text.isNotBlank() || photoUris.isNotEmpty()) {
            "Escribe un mensaje o selecciona al menos una fotografía."
        }
        require(photoUris.size <= MAX_PHOTOS) { "Cada publicación admite hasta 3 fotografías." }

        val post = CommunityPost(
            id = UUID.randomUUID().toString(),
            authorId = authorId,
            authorName = authorName,
            authorRole = authorRole,
            text = text.trim(),
            photoUris = photoUris.distinct(),
            createdAtMillis = System.currentTimeMillis(),
        )
        firestore.collection(POSTS_COLLECTION).document(post.id).set(post.toFirestoreData()).await()
    }

    suspend fun addComment(
        postId: String,
        authorId: String,
        authorName: String,
        authorRole: String,
        text: String,
    ) {
        requireNotSuspended(authorId)
        require(authorId.isNotBlank()) { "Inicia sesión para comentar." }
        require(text.isNotBlank()) { "Escribe un comentario antes de publicarlo." }

        val comment = CommunityComment(
            id = UUID.randomUUID().toString(),
            authorId = authorId,
            authorName = authorName,
            authorRole = authorRole,
            text = text.trim(),
            createdAtMillis = System.currentTimeMillis(),
        )
        val postRef = firestore.collection(POSTS_COLLECTION).document(postId)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(postRef)
            check(snapshot.exists()) { "No se encontró la publicación." }
            val comments = snapshot.get("comments").asMapList().toMutableList()
            comments.add(comment.toFirestoreData())
            transaction.update(postRef, "comments", comments)
        }.await()
    }

    suspend fun deletePost(postId: String, moderatorRole: String) {
        requireModerator(moderatorRole)
        firestore.collection(POSTS_COLLECTION).document(postId).delete().await()
        moderation.resolveTarget(ReportTargetType.POST, postId, moderatorRole)
    }

    suspend fun deleteComment(postId: String, commentId: String, moderatorRole: String) {
        requireModerator(moderatorRole)
        val postRef = firestore.collection(POSTS_COLLECTION).document(postId)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(postRef)
            check(snapshot.exists()) { "No se encontró la publicación." }
            val comments = snapshot.get("comments").asMapList()
            check(comments.any { it["id"] == commentId }) { "No se encontró el comentario." }
            transaction.update(
                postRef,
                "comments",
                comments.filterNot { it["id"] == commentId }
            )
        }.await()
        moderation.resolveTarget(ReportTargetType.COMMENT, commentId, moderatorRole)
    }

    suspend fun setReaction(postId: String, userId: String, reaction: String) {
        requireNotSuspended(userId)
        require(userId.isNotBlank()) { "Inicia sesión para reaccionar." }
        require(reaction in SUPPORTED_REACTIONS) { "La reacción seleccionada no está disponible." }

        val postRef = firestore.collection(POSTS_COLLECTION).document(postId)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(postRef)
            check(snapshot.exists()) { "No se encontró la publicación." }
            val reactions = snapshot.get("reactionsByUser").asStringMap().toMutableMap()
            if (reactions[userId] == reaction) {
                reactions.remove(userId)
            } else {
                reactions[userId] = reaction
            }
            transaction.update(postRef, "reactionsByUser", reactions)
        }.await()
    }

    private fun requireNotSuspended(userId: String) {
        require(!moderation.isUserSuspended(userId)) {
            "Esta cuenta está suspendida y no puede interactuar con la comunidad."
        }
    }

    private fun requireModerator(role: String) {
        require(role == ADMIN_ROLE) { "Solo un Administrador puede eliminar contenido." }
    }

    private fun CommunityPost.toFirestoreData(): Map<String, Any> = mapOf(
        "id" to id,
        "authorId" to authorId,
        "authorName" to authorName,
        "authorRole" to authorRole,
        "text" to text,
        "photoUris" to photoUris,
        "createdAtMillis" to createdAtMillis,
        "reactionsByUser" to reactionsByUser,
        "comments" to comments.map { it.toFirestoreData() }
    )

    private fun CommunityComment.toFirestoreData(): Map<String, Any> = mapOf(
        "id" to id,
        "authorId" to authorId,
        "authorName" to authorName,
        "authorRole" to authorRole,
        "text" to text,
        "createdAtMillis" to createdAtMillis
    )

    private fun DocumentSnapshot.toCommunityPost(): CommunityPost? {
        val data = data ?: return null
        val id = data["id"] as? String ?: return null
        val authorId = data["authorId"] as? String ?: return null
        val authorName = data["authorName"] as? String ?: return null
        val authorRole = data["authorRole"] as? String ?: return null
        val text = data["text"] as? String ?: ""
        val createdAt = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L

        return CommunityPost(
            id = id,
            authorId = authorId,
            authorName = authorName,
            authorRole = authorRole,
            text = text,
            photoUris = (data["photoUris"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
            createdAtMillis = createdAt,
            reactionsByUser = data["reactionsByUser"].asStringMap(),
            comments = data["comments"].asMapList().mapNotNull { it.toCommunityComment() }
        )
    }

    private fun Map<String, Any?>.toCommunityComment(): CommunityComment? {
        val id = this["id"] as? String ?: return null
        val authorId = this["authorId"] as? String ?: return null
        val authorName = this["authorName"] as? String ?: return null
        val authorRole = this["authorRole"] as? String ?: return null
        return CommunityComment(
            id = id,
            authorId = authorId,
            authorName = authorName,
            authorRole = authorRole,
            text = this["text"] as? String ?: "",
            createdAtMillis = (this["createdAtMillis"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun Any?.asStringMap(): Map<String, String> =
        (this as? Map<*, *>)
            ?.mapNotNull { (key, value) ->
                val stringKey = key as? String
                val stringValue = value as? String
                if (stringKey != null && stringValue != null) stringKey to stringValue else null
            }
            ?.toMap()
            .orEmpty()

    private fun Any?.asMapList(): List<Map<String, Any?>> =
        (this as? List<*>)
            ?.mapNotNull { entry ->
                (entry as? Map<*, *>)?.entries
                    ?.mapNotNull { (key, value) ->
                        (key as? String)?.let { it to value }
                    }
                    ?.toMap()
            }
            .orEmpty()

    companion object {
        private const val PREFERENCES_NAME = "sportpro_community"
        private const val POSTS_COLLECTION = "community_posts"
        private const val ADMIN_ROLE = "ADM"
        private val SUPPORTED_REACTIONS = setOf("LIKE", "CHEER")
        const val MAX_PHOTOS = 3

        @Volatile private var instance: CommunityRepository? = null

        fun getInstance(context: Context): CommunityRepository =
            instance ?: synchronized(this) {
                instance ?: CommunityRepository(context.applicationContext).also { instance = it }
            }
    }
}
