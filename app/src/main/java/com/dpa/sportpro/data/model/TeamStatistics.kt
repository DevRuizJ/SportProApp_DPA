package com.dpa.sportpro.data.model

data class TeamStatistics(
    val teamName: String = "SportPro FC",
    val matchesPlayed: Int = 12,
    val matchesWon: Int = 8,
    val matchesDrawn: Int = 2,
    val matchesLost: Int = 2,
    val goalsFor: Int = 24,
    val goalsAgainst: Int = 10,
    val goalDifference: Int = 14,
)
