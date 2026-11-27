package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.PlayerStatistics
import com.dpa.sportpro.data.model.TeamStatistics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface StatisticsRepository {
    val teamStats: StateFlow<TeamStatistics>
    val playerStats: StateFlow<List<PlayerStatistics>>
}

class StatisticsRepositoryImpl : StatisticsRepository {

    private val _teamStats = MutableStateFlow(
        TeamStatistics(
            matchesPlayed = 12,
            matchesWon = 8,
            matchesDrawn = 2,
            matchesLost = 2,
            goalsFor = 24,
            goalsAgainst = 10,
            goalDifference = 14
        )
    )
    override val teamStats: StateFlow<TeamStatistics> = _teamStats.asStateFlow()

    private val _playerStats = MutableStateFlow(
        listOf(
            PlayerStatistics(
                playerId = "player_1",
                jerseyNumber = 9,
                playerName = "Mateo Silva",
                position = "Delantero",
                matchesPlayed = 12,
                minutesPlayed = 1020,
                goalsScored = 12,
                assists = 4,
                yellowCards = 1,
                redCards = 0
            ),
            PlayerStatistics(
                playerId = "player_2",
                jerseyNumber = 10,
                playerName = "Thiago Rossi",
                position = "Mediocampista",
                matchesPlayed = 11,
                minutesPlayed = 980,
                goalsScored = 5,
                assists = 8,
                yellowCards = 2,
                redCards = 0
            ),
            PlayerStatistics(
                playerId = "player_3",
                jerseyNumber = 2,
                playerName = "Lucas Castro",
                position = "Defensa",
                matchesPlayed = 10,
                minutesPlayed = 450,
                goalsScored = 1,
                assists = 2,
                yellowCards = 4,
                redCards = 0
            ),
            PlayerStatistics(
                playerId = "player_4",
                jerseyNumber = 1,
                playerName = "Gabriel Fernández",
                position = "Arquero",
                matchesPlayed = 12,
                minutesPlayed = 1080,
                goalsScored = 0,
                assists = 0,
                yellowCards = 0,
                redCards = 0
            ),
            PlayerStatistics(
                playerId = "player_5",
                jerseyNumber = 7,
                playerName = "Diego Morales",
                position = "Extremo",
                matchesPlayed = 9,
                minutesPlayed = 620,
                goalsScored = 6,
                assists = 3,
                yellowCards = 1,
                redCards = 0
            )
        )
    )
    override val playerStats: StateFlow<List<PlayerStatistics>> = _playerStats.asStateFlow()
}
