package com.dpa.sportpro.ui.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dpa.sportpro.data.model.TrainingSession
import com.dpa.sportpro.data.repository.AttendanceRepository
import com.dpa.sportpro.data.repository.SportsTeam
import com.dpa.sportpro.data.repository.TeamTraining
import com.dpa.sportpro.data.repository.TeamTrainingRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class TeamTrainingState(
    val trainings: List<TeamTraining> = emptyList(),
    val busy: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null,
)

class TeamTrainingViewModel : ViewModel() {
    private val repository = TeamTrainingRepository()
    private val mutable = MutableStateFlow(TeamTrainingState())
    val state = mutable.asStateFlow()

    fun load(team: SportsTeam) = runAction { reload(team) }

    fun create(team: SportsTeam, session: TrainingSession, onSaved: () -> Unit) = runAction {
        withTimeout(20_000) { repository.create(team, session) }
        onSaved()
        reload(team)
    }

    fun saveAttendance(
        team: SportsTeam,
        training: TeamTraining,
        entries: List<AttendanceRepository.AttendanceEntry>,
        onSaved: () -> Unit,
    ) = runAction {
        withTimeout(20_000) {
            repository.saveAttendance(team, training.session.id, training.attendanceVersion, entries)
        }
        onSaved()
        reload(team)
    }

    private suspend fun reload(team: SportsTeam) {
        val sessions = withTimeout(20_000) { repository.sessions(team) }
        mutable.update { it.copy(trainings = sessions, loaded = true) }
    }

    private fun runAction(block: suspend () -> Unit) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (_: TimeoutCancellationException) {
                mutable.update { it.copy(error = "El servidor tardó demasiado. Verifica la conexión y reintenta.") }
            } catch (error: IllegalArgumentException) {
                mutable.update { it.copy(error = error.message ?: "Revisa los datos ingresados.") }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseFirestoreException) {
                val denied = error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                val message = if (denied) "No tienes acceso a las sesiones de este equipo."
                    else "No se pudo completar la operación. Verifica la conexión y reintenta."
                mutable.update {
                    if (denied) TeamTrainingState(error = message)
                    else it.copy(error = message)
                }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }
}
