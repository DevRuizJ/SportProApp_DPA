package com.dpa.sportpro.data.model

data class PlayerStatistics(
    val playerId: String,
    val jerseyNumber: Int,
    val playerName: String,
    val position: String,
    val matchesPlayed: Int,
    val minutesPlayed: Int,
    val goalsScored: Int,
    val assists: Int,
    val yellowCards: Int,
    val redCards: Int
)
