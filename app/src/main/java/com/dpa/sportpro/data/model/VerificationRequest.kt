package com.dpa.sportpro.data.model

data class VerificationRequest(
    val userId: String,
    val email: String,
    val names: String,
    val lastNames: String,
    val role: String,
    val requestedAtMillis: Long,
)

enum class VerificationStatus {
    NOT_REQUESTED,
    PENDING,
    VERIFIED,
    REJECTED,
}
