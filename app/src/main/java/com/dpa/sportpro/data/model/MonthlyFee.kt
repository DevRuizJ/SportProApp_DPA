package com.dpa.sportpro.data.model

data class FeePlayer(
    val id: String,
    val name: String,
    val category: String,
    val academyId: String = "",
    val academyName: String = "",
    val linkedGuardianIds: List<String> = emptyList(),
)

const val ANNUAL_ENROLLMENT_MONTH = -1

enum class FeeStatus(val label: String) {
    PENDING("Pendiente"),
    PAID("Pagado"),
    EXEMPT("Exonerado");

    companion object {
        fun fromLabel(label: String): FeeStatus =
            entries.firstOrNull { it.label == label } ?: PENDING
    }
}

data class MonthlyFee(
    val playerId: String,
    val year: Int,
    val month: Int,
    val amount: Double,
    val status: FeeStatus,
)
