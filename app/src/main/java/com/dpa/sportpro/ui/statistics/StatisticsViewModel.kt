package com.dpa.sportpro.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dpa.sportpro.data.repository.StatisticsRepository
import com.dpa.sportpro.data.repository.StatisticsRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StatisticsViewModel(
    private val repository: StatisticsRepository = StatisticsRepositoryImpl()
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.teamStats.collect { stats ->
                _uiState.update { it.copy(teamStats = stats) }
            }
        }
        viewModelScope.launch {
            repository.playerStats.collect { list ->
                _uiState.update { it.copy(playerStatsList = list) }
            }
        }
    }

    fun selectTab(tab: StatisticsTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
