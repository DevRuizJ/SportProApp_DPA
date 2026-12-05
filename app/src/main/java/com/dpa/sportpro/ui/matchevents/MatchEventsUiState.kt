package com.dpa.sportpro.ui.matchevents

import com.dpa.sportpro.data.model.EventType
import com.dpa.sportpro.data.model.MatchEvent
import com.dpa.sportpro.data.model.MatchStatus

data class MatchEventsUiState(
    val homeTeamName: String = "",
    val awayTeamName: String = "",
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val timerSeconds: Int = 0,
    val isTimerRunning: Boolean = false,
    val isExtraTime: Boolean = false,
    val events: List<MatchEvent> = emptyList(),
    val matchStatus: MatchStatus = MatchStatus.FINISHED,
    val hasMatch: Boolean = false,
    val showAddEventDialog: Boolean = false,
    val selectedEventType: EventType = EventType.GOAL,
    val eventMinuteText: String = "67",
    val selectedTeamName: String = "SportPro FC",
    val playerName: String = "",
    val isUnidentifiedPlayer: Boolean = false,
    val assistantPlayerName: String = "",
    val eventNotes: String = "",
    val eventError: String? = null,
    val showCorrectionDialog: Boolean = false,
    val selectedEventForCorrection: MatchEvent? = null,
    val isAnnulAction: Boolean = false,
    val correctionReason: String = "",
    val showNewMatchDialog: Boolean = false,
    val newHomeTeamName: String = "",
    val newAwayTeamName: String = "",
    val newStartingPlayersText: String = "",
    val newMatchError: String? = null,
    val cloudSyncError: String? = null,
    val successMessage: String? = null,
)
