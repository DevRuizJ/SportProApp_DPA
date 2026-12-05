package com.dpa.sportpro.data.repository

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dpa.sportpro.data.model.ANNUAL_ENROLLMENT_MONTH
import com.dpa.sportpro.data.model.FeePlayer
import com.dpa.sportpro.data.model.FeeStatus
import com.dpa.sportpro.data.model.MonthlyFee
import com.dpa.sportpro.model.UserRole
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

class MonthlyFeeRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    var players by mutableStateOf<List<FeePlayer>>(emptyList())
        private set

    var fees by mutableStateOf<List<MonthlyFee>>(emptyList())
        private set

    var isLoading by mutableStateOf(true)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun listen(onError: (String) -> Unit): ListenerRegistration {
        var users = emptyList<FeePlayer>()
        var playerCategories = emptyMap<String, String>()

        fun publishPlayers() {
            players = users.map { player ->
                player.copy(category = playerCategories[player.id].orEmpty().ifBlank { player.category })
            }
            isLoading = false
        }

        val usersRegistration = firestore.collection("users")
            .whereEqualTo("role", "JUG")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    errorMessage = "No se pudieron cargar los jugadores desde Firebase: ${error.message}"
                    isLoading = false
                    onError(errorMessage.orEmpty())
                } else if (snapshot != null) {
                    users = snapshot.documents.map { document ->
                        val guardianIds = (document.get("guardianIds") as? List<*>)
                            .orEmpty()
                            .filterIsInstance<String>()
                            .toMutableSet()
                        document.getString("guardianId")
                            ?.takeIf(String::isNotBlank)
                            ?.let(guardianIds::add)
                        val guardianContacts = (document.get("guardianContacts") as? List<*>)
                            .orEmpty()
                            .mapNotNull { item ->
                                (item as? Map<*, *>)?.get("guardianId") as? String
                            }
                        guardianIds.addAll(guardianContacts)
                        val name = listOf(
                            document.getString("names").orEmpty(),
                            document.getString("lastNames").orEmpty()
                        ).filter(String::isNotBlank).joinToString(" ")
                            .ifBlank { document.getString("fullName").orEmpty() }
                        FeePlayer(
                            id = document.id,
                            name = name.ifBlank { "Jugador" },
                            category = document.getString("category").orEmpty(),
                            academyId = document.getString("academyId").orEmpty(),
                            academyName = document.getString("academyName").orEmpty(),
                            linkedGuardianIds = guardianIds.toList()
                        )
                    }
                    errorMessage = null
                    publishPlayers()
                }
            }

        val profilesRegistration = firestore.collection("player_profiles")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    errorMessage = "No se pudieron cargar las categorías de los jugadores: ${error.message}"
                    isLoading = false
                    onError(errorMessage.orEmpty())
                } else if (snapshot != null) {
                    playerCategories = snapshot.documents.associate { document ->
                        document.id to document.getString("category").orEmpty()
                    }
                    publishPlayers()
                }
            }

        val feesRegistration = firestore.collection(FEES_COLLECTION)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    errorMessage = "No se pudieron cargar los cobros: ${error.message}"
                    onError(errorMessage.orEmpty())
                } else if (snapshot != null) {
                    fees = snapshot.documents.mapNotNull { document ->
                        val playerId = document.getString("playerId") ?: return@mapNotNull null
                        val year = document.getLong("year")?.toInt() ?: return@mapNotNull null
                        val month = document.getLong("month")?.toInt() ?: return@mapNotNull null
                        val amount = document.getDouble("amount") ?: return@mapNotNull null
                        MonthlyFee(
                            playerId = playerId,
                            year = year,
                            month = month,
                            amount = amount,
                            status = FeeStatus.fromLabel(document.getString("status").orEmpty())
                        )
                    }
                    errorMessage = null
                }
            }

        return object : ListenerRegistration {
            override fun remove() {
                usersRegistration.remove()
                profilesRegistration.remove()
                feesRegistration.remove()
            }
        }
    }

    fun visiblePlayers(viewerRole: UserRole, viewerId: String): List<FeePlayer> =
        when (viewerRole) {
            UserRole.ADMIN -> players
            UserRole.PLAYER -> players.filter { it.id == viewerId }
            UserRole.PARENT -> players.filter { viewerId in it.linkedGuardianIds }
            else -> emptyList()
        }

    fun feeFor(playerId: String, year: Int, month: Int): MonthlyFee? =
        fees.firstOrNull { it.playerId == playerId && it.year == year && it.month == month }

    suspend fun updateFee(player: FeePlayer, year: Int, month: Int, amount: Double, status: FeeStatus) {
        require(players.any { it.id == player.id }) { "Jugador no encontrado en Firebase." }
        require(year in MIN_YEAR..MAX_YEAR) { "Año no válido." }
        require(month == ANNUAL_ENROLLMENT_MONTH || month in 0..11) { "Periodo no válido." }
        require(amount > 0.0) { "El monto debe ser mayor que cero." }

        val documentId = "${player.id}_${year}_$month"
        firestore.collection(FEES_COLLECTION)
            .document(documentId)
            .set(
                mapOf(
                    "playerId" to player.id,
                    "playerName" to player.name,
                    "academyId" to player.academyId,
                    "academyName" to player.academyName,
                    "category" to player.category,
                    "year" to year,
                    "month" to month,
                    "type" to if (month == ANNUAL_ENROLLMENT_MONTH) "ENROLLMENT" else "MONTHLY",
                    "amount" to amount,
                    "status" to status.label,
                    "updatedAtMillis" to System.currentTimeMillis()
                )
            )
            .await()
    }

    suspend fun registerSimulatedPayment(
        player: FeePlayer,
        selectedFees: List<MonthlyFee>,
        paymentMethod: String = "SIMULATED_CARD",
    ): String {
        require(selectedFees.isNotEmpty()) { "Selecciona al menos una cuota." }
        val guardianId = requireNotNull(FirebaseAuth.getInstance().currentUser?.uid) {
            "Debes iniciar sesión para registrar el pago."
        }
        require(guardianId in player.linkedGuardianIds) {
            "Esta cuenta no está vinculada al jugador seleccionado."
        }
        require(selectedFees.map { it.month }.distinct().size == selectedFees.size) {
            "Hay cuotas duplicadas en la selección."
        }
        require(selectedFees.all {
            it.playerId == player.id &&
                it.year == selectedFees.first().year &&
                it.year in MIN_YEAR..MAX_YEAR &&
                (it.month == ANNUAL_ENROLLMENT_MONTH || it.month in 0..11) &&
                it.status == FeeStatus.PENDING &&
                it.amount > 0.0
        }) { "Las cuotas seleccionadas no son válidas o ya fueron pagadas." }

        val year = selectedFees.first().year
        val paymentReference = firestore.collection(PAYMENTS_COLLECTION).document()
        val feeReferences = selectedFees.map { fee ->
            fee to firestore.collection(FEES_COLLECTION)
                .document("${fee.playerId}_${fee.year}_${fee.month}")
        }
        val total = selectedFees.sumOf { it.amount }
        val paidAtMillis = System.currentTimeMillis()

        return firestore.runTransaction { transaction ->
            feeReferences.forEach { (fee, reference) ->
                val snapshot = transaction.get(reference)
                val currentAmount = snapshot.getDouble("amount")
                val currentStatus = FeeStatus.fromLabel(snapshot.getString("status").orEmpty())
                require(snapshot.exists() &&
                    currentStatus == FeeStatus.PENDING &&
                    currentAmount == fee.amount
                ) { "Una o más cuotas cambiaron. Actualiza la pantalla e inténtalo nuevamente." }
            }

            feeReferences.forEach { (_, reference) ->
                transaction.update(
                    reference,
                    mapOf(
                        "status" to FeeStatus.PAID.label,
                        "paymentId" to paymentReference.id,
                        "paidAtMillis" to paidAtMillis,
                        "updatedAtMillis" to paidAtMillis
                    )
                )
            }
            transaction.set(
                paymentReference,
                mapOf(
                    "paymentId" to paymentReference.id,
                    "playerId" to player.id,
                    "playerName" to player.name,
                    "guardianId" to guardianId,
                    "academyId" to player.academyId,
                    "academyName" to player.academyName,
                    "year" to year,
                    "feeMonths" to selectedFees.map { it.month },
                    "feeAmounts" to selectedFees.associate { it.month.toString() to it.amount },
                    "totalAmount" to total,
                    "paymentMethod" to paymentMethod,
                    "status" to "SIMULATED_SUCCESS",
                    "createdAtMillis" to paidAtMillis
                )
            )
            paymentReference.id
        }.await()
    }

    private companion object {
        const val FEES_COLLECTION = "player_fees"
        const val PAYMENTS_COLLECTION = "fee_payments"
        const val MIN_YEAR = 2020
        const val MAX_YEAR = 2100
    }
}
