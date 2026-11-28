package com.dpa.sportpro.data.model

data class GuardianLinkRequest(
    val requestId: String,
    val playerId: String,
    val playerName: String,
    val playerEmail: String,
    val guardianEmail: String,
    val guardianName: String,
    val guardianPhone: String,
    val guardianRelationship: String,
)

data class GuardianContact(
    val guardianId: String,
    val name: String,
    val email: String,
    val phone: String,
    val relationship: String,
)

data class LinkedPlayer(
    val id: String,
    val name: String,
    val email: String,
    val contactPhone: String,
    val relationship: String,
)

data class PlayerFamilyInfo(
    val isMinor: Boolean,
    val linkStatus: String,
    val guardianId: String,
    val guardianName: String,
    val guardianEmail: String,
    val guardianPhone: String,
    val guardianRelationship: String,
    val guardians: List<GuardianContact>,
    val pendingGuardianEmails: List<String>,
    val adultContactName: String,
    val adultContactEmail: String,
    val adultContactPhone: String,
    val adultContactRelationship: String,
)
