package com.dpa.sportpro.ui.livefeed

import com.dpa.sportpro.data.model.MatchEvent
import com.dpa.sportpro.data.model.MatchStatus

data class MatchLiveFeedUiState(
    val matchDateText: String = "",
    val homeTeamName: String = "",
    val awayTeamName: String = "",
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val matchPeriodText: String = "",
    val timerSeconds: Int = 0,
    val isTimerRunning: Boolean = false,
    val matchStatus: MatchStatus = MatchStatus.FINISHED,
    val hasMatch: Boolean = false,
    val events: List<MatchEvent> = emptyList(),
)
