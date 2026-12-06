package com.dpa.sportpro.data.repository

import android.content.Context
import com.dpa.sportpro.data.model.ChronicleStatus
import com.dpa.sportpro.data.model.MatchChronicle
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MatchChronicleRepository private constructor(
    context: Context,
    includePending: Boolean,
) {

    private val firestore = FirebaseFirestore.getInstance()
    private val functions = FirebaseFunctions.getInstance(FUNCTIONS_REGION)
    private val _chronicles = MutableStateFlow<List<MatchChronicle>>(emptyList())
    private val _loadError = MutableStateFlow<String?>(null)
    private val publishedChronicles = mutableListOf<MatchChronicle>()
    private val pendingChronicles = mutableListOf<MatchChronicle>()
    private val listenerRegistrations = mutableListOf<ListenerRegistration>()

    init {
        listenForStatus(ChronicleStatus.APPROVED, publishedChronicles)
        if (includePending) {
            listenForStatus(ChronicleStatus.PENDING_APPROVAL, pendingChronicles)
        }
    }

    val chronicles: StateFlow<List<MatchChronicle>> = _chronicles.asStateFlow()
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    suspend fun generatePending(matchId: String) {
        require(matchId.isNotBlank()) { "No se identificó el partido." }
        callFunction("generate", matchId)
    }

    suspend fun saveDraft(
        matchId: String,
        narrative: String,
        technicalComment: String,
    ) {
        require(narrative.isNotBlank()) { "La narración no puede estar vacía." }
        callFunction(
            action = "saveDraft",
            matchId = matchId,
            narrative = narrative.trim(),
            technicalComment = technicalComment.trim(),
        )
    }

    suspend fun rejectAndRegenerate(matchId: String) {
        require(matchId.isNotBlank()) { "No se identificó el partido." }
        callFunction("regenerate", matchId)
    }

    suspend fun approveAndPublish(
        matchId: String,
        narrative: String,
        technicalComment: String,
    ) {
        require(narrative.isNotBlank()) { "La narración no puede estar vacía." }
        callFunction(
            action = "approve",
            matchId = matchId,
            narrative = narrative.trim(),
            technicalComment = technicalComment.trim(),
        )
    }

    fun forMatch(matchId: String): MatchChronicle? =
        _chronicles.value.firstOrNull { it.matchId == matchId }

    fun publishedChronicles(): List<MatchChronicle> =
        _chronicles.value.filter { it.status == ChronicleStatus.APPROVED }

    private suspend fun callFunction(
        action: String,
        matchId: String,
        narrative: String? = null,
        technicalComment: String? = null,
    ) {
        val payload = mutableMapOf<String, Any>(
            "action" to action,
            "matchId" to matchId,
        )
        narrative?.let { payload["narrative"] = it }
        technicalComment?.let { payload["technicalComment"] = it }
        functions
            .getHttpsCallable(MANAGE_CHRONICLE_FUNCTION)
            .call(payload)
            .await()
    }

    companion object {
        private const val CHRONICLES_COLLECTION = "match_chronicles"
        private const val MANAGE_CHRONICLE_FUNCTION = "manageMatchChronicle"
        private const val FUNCTIONS_REGION = "us-central1"

        private val instances = mutableMapOf<Boolean, MatchChronicleRepository>()

        fun getInstance(
            context: Context,
            includePending: Boolean = false,
        ): MatchChronicleRepository =
            synchronized(this) {
                instances.getOrPut(includePending) {
                    MatchChronicleRepository(context.applicationContext, includePending)
                }
            }
    }

    private fun listenForStatus(
        status: ChronicleStatus,
        destination: MutableList<MatchChronicle>,
    ) {
        val registration = firestore.collection(CHRONICLES_COLLECTION)
            .whereEqualTo("status", status.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _loadError.value = "No se pudieron cargar las crónicas: ${error.message}"
                } else if (snapshot != null) {
                    _loadError.value = null
                    destination.clear()
                    destination.addAll(snapshot.documents.mapNotNull { document ->
                        val data = document.data ?: return@mapNotNull null
                        MatchChronicle(
                            id = document.id,
                            matchId = data["matchId"] as? String ?: document.id,
                            homeTeamName = data["homeTeamName"] as? String ?: "",
                            awayTeamName = data["awayTeamName"] as? String ?: "",
                            homeScore = (data["homeScore"] as? Number)?.toInt() ?: 0,
                            awayScore = (data["awayScore"] as? Number)?.toInt() ?: 0,
                            matchDateMillis = (data["matchDateMillis"] as? Number)?.toLong() ?: 0L,
                            narrative = data["narrative"] as? String ?: "",
                            status = status,
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            technicalComment = data["technicalComment"] as? String ?: "",
                            publishedAtMillis = (data["publishedAtMillis"] as? Number)?.toLong(),
                        )
                    })
                    _chronicles.value = (publishedChronicles + pendingChronicles)
                        .sortedByDescending { it.createdAtMillis }
                }
            }
        listenerRegistrations += registration
    }
}
