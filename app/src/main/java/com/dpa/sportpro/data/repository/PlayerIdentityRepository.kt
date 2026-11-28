package com.dpa.sportpro.data.repository

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

data class PlayerIdentity(
    val playerId: String, val playerName: String, val category: String, val clubId: String,
    val accountUid: String, val status: String,
)
data class PlayerAccount(val uid: String, val name: String, val email: String)

class PlayerIdentityRepository {
    private val db get() = SportProFirestore.instance
    private val identities get() = db.collection("playerIdentities")
    private val uid get() = requireNotNull(AuthSession.profile.value?.uid)

    suspend fun eligibleAccounts(clubId: String): List<PlayerAccount> =
        db.collection("clubAccess").whereEqualTo("clubId", clubId).whereEqualTo("role", "JUG")
            .whereEqualTo("status", "APPROVED").get(Source.SERVER).await().documents.mapNotNull {
                val account = it.getString("uid") ?: return@mapNotNull null
                PlayerAccount(account, it.getString("name").orEmpty(), it.getString("email").orEmpty())
            }.sortedBy { it.name }

    suspend fun mine(): List<PlayerIdentity> =
        identities.whereEqualTo("accountUid", uid).get(Source.SERVER).await().documents.map { it.identity() }

    suspend fun current(playerId: String): PlayerIdentity? =
        identities.document(playerId).get(Source.SERVER).await().takeIf { it.exists() }?.identity()

    suspend fun offer(player: ClubPlayer, account: PlayerAccount) {
        identities.document(player.id).set(mapOf(
            "clubId" to player.clubId, "playerName" to player.name, "category" to player.category,
            "accountUid" to account.uid, "status" to "OFFERED", "updatedAt" to FieldValue.serverTimestamp(),
            "updatedBy" to uid,
        )).await()
    }

    suspend fun change(identity: PlayerIdentity, status: String) {
        val actor = uid
        val ref = identities.document(identity.playerId)
        db.runTransaction { tx ->
            val current = tx.get(ref)
            require(current.getString("accountUid") == identity.accountUid &&
                current.getString("status") == identity.status) { "El vínculo cambió. Recarga la lista." }
            tx.update(ref, mapOf("status" to status, "updatedBy" to actor,
                "updatedAt" to FieldValue.serverTimestamp()))
        }.await()
    }

    private fun DocumentSnapshot.identity() = PlayerIdentity(
        id, getString("playerName").orEmpty(), getString("category").orEmpty(),
        getString("clubId").orEmpty(), getString("accountUid").orEmpty(), getString("status").orEmpty(),
    )
}
