package com.dpa.sportpro.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class MatchSummary(
    val status: String, val requestId: String, val text: String, val eventCount: Int,
)

class MatchSummaryRepository(private val matchId: String) {
    private fun document(key: String) = SportProFirestore.instance.collection("matches")
        .document(matchId).collection("summaries").document(key)

    fun observe(owner: Boolean) = callbackFlow {
        val registration = document(if (owner) "work" else "published")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) close(error)
                else if (snapshot != null && !snapshot.metadata.isFromCache) {
                    trySend(if (!snapshot.exists()) null else MatchSummary(
                        if (owner) snapshot.getString("status").orEmpty() else "PUBLISHED",
                        snapshot.getString("requestId").orEmpty(),
                        (if (!owner) snapshot.getString("text") else
                            snapshot.getString("reviewText") ?: snapshot.getString("draft")).orEmpty(),
                        snapshot.getLong("eventCount")?.toInt() ?: 0,
                    ))
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun request() {
        val actor = requireNotNull(AuthSession.profile.value?.uid)
        document("work").set(mapOf(
            "status" to "REQUESTED", "requestId" to UUID.randomUUID().toString(),
            "requestedBy" to actor, "updatedAt" to FieldValue.serverTimestamp(),
        )).await()
    }

    suspend fun review(text: String?) {
        val fields = mutableMapOf<String, Any>(
            "status" to if (text == null) "REJECTED" else "REVIEW_REQUESTED",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (text != null) {
            require(text.trim().length in 1..3000)
            fields["reviewText"] = text.trim()
        }
        document("work").update(fields).await()
    }
}
