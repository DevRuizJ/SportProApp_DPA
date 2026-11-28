package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.FeeStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

data class ClubFee(val month: Int, val amountCents: Long, val status: FeeStatus)

class ClubFeesRepository {
    private fun fees(playerId: String) =
        SportProFirestore.instance.collection("clubPlayers").document(playerId).collection("fees")

    suspend fun year(playerId: String, year: Int): List<ClubFee> =
        fees(playerId).whereEqualTo("year", year.toString()).get(Source.SERVER).await().documents.mapNotNull {
            val month = it.getString("month")?.toIntOrNull() ?: return@mapNotNull null
            val amount = it.getLong("amountCents") ?: return@mapNotNull null
            val status = FeeStatus.entries.firstOrNull { status -> status.name == it.getString("status") }
                ?: return@mapNotNull null
            ClubFee(month, amount, status)
        }

    suspend fun save(playerId: String, year: Int, fee: ClubFee) {
        require(year in 2000..2099 && fee.month in 1..12 && fee.amountCents in 0..100_000_000)
        val month = fee.month.toString().padStart(2, '0')
        fees(playerId).document("${year}_$month").set(mapOf(
            "year" to year.toString(), "month" to month, "amountCents" to fee.amountCents,
            "status" to fee.status.name, "updatedAt" to FieldValue.serverTimestamp(),
            "updatedBy" to requireNotNull(AuthSession.profile.value?.uid),
        )).await()
    }
}
