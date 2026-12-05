package com.dpa.sportpro.ui.livefeed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dpa.sportpro.data.model.EventType
import com.dpa.sportpro.data.model.MatchEventStatus
import com.dpa.sportpro.data.model.MatchStatus
import com.dpa.sportpro.data.model.currentElapsedSeconds
import com.dpa.sportpro.data.repository.MatchEventsRepository
import com.dpa.sportpro.data.repository.MatchEventsRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MatchLiveFeedViewModel(
    private val repository: MatchEventsRepository = MatchEventsRepositoryImpl.getInstance()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MatchLiveFeedUiState())
    val uiState: StateFlow<MatchLiveFeedUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.currentMatch.collect { match ->
                if (match == null) {
                    _uiState.update {
                        it.copy(
                            matchDateText = "",
                            homeTeamName = "",
                            awayTeamName = "",
                            homeScore = 0,
                            awayScore = 0,
                            matchPeriodText = "",
                            timerSeconds = 0,
                            isTimerRunning = false,
                            matchStatus = MatchStatus.FINISHED,
                            hasMatch = false,
                            events = emptyList(),
                        )
                    }
                    return@collect
                }
                val eventList = match.events
                val sortedEvents = eventList.sortedByDescending { it.minute }

                val homeScore =
                    eventList.count {
                        it.eventType == EventType.GOAL &&
                            it.teamName == match.homeTeamName &&
                            it.status != MatchEventStatus.ANNULLED
                    }
                val awayScore =
                    eventList.count {
                        it.eventType == EventType.GOAL &&
                            it.teamName == match.awayTeamName &&
                            it.status != MatchEventStatus.ANNULLED
                    }

                _uiState.update {
                    it.copy(
                        homeTeamName = match.homeTeamName,
                        awayTeamName = match.awayTeamName,
                        matchDateText = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT)
                            .format(Date(match.startedAtMillis)),
                        events = sortedEvents,
                        homeScore = homeScore,
                        awayScore = awayScore,
                        timerSeconds = match.currentElapsedSeconds(),
                        hasMatch = true,
                        matchPeriodText =
                            if (match.status == MatchStatus.FINISHED) "Finalizado"
                            else "En juego",
                        matchStatus = match.status,
                        isTimerRunning = match.status == MatchStatus.IN_PROGRESS &&
                            match.isTimerRunning,
                    )
                }
            }
        }

        viewModelScope.launch {
            while (true) {
                delay(1000)
                if (_uiState.value.isTimerRunning) {
                    _uiState.update { it.copy(timerSeconds = it.timerSeconds + 1) }
                }
            }
        }
    }
}
