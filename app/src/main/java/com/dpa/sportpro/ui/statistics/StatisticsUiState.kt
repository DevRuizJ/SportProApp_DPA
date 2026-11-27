package com.dpa.sportpro.ui.statistics

import com.dpa.sportpro.data.model.PlayerStatistics
import com.dpa.sportpro.data.model.TeamStatistics

data class StatisticsUiState(
    val selectedTab: StatisticsTab = StatisticsTab.TEAM,
    val teamStats: TeamStatistics = TeamStatistics(),
    val playerStatsList: List<PlayerStatistics> = emptyList()
)
