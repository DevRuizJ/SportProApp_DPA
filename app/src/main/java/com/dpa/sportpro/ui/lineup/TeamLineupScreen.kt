package com.dpa.sportpro.ui.lineup

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dpa.sportpro.data.repository.*
import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.ui.components.SportProScreenHeader
import com.dpa.sportpro.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@Composable
fun TeamLineupScreen(
    team: SportsTeam, callup: TeamCallup, roster: List<RosterPlayer>,
    onBack: () -> Unit, onStartMatch: (MatchLineupSource) -> Unit,
) {
    val repository = remember { TeamLineupRepository() }
    val scope = rememberCoroutineScope()
    val byId = roster.associateBy { it.id }
    var lineup by remember(callup.id) { mutableStateOf<TeamLineup?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val assigned = AuthSession.profile.value?.authorizedRole in setOf(UserRole.ADMIN, UserRole.COACH)

    fun action(block: suspend () -> Unit) {
        busy = true
        error = null
        notice = null
        scope.launch {
            try { withTimeout(20_000) { block() } }
            catch (_: TimeoutCancellationException) { error = "El servidor tardó demasiado. Recarga para verificar el estado." }
            catch (exception: CancellationException) { throw exception }
            catch (exception: IllegalArgumentException) { error = exception.message ?: "Revisa la alineación." }
            catch (_: Exception) { error = "No se pudo guardar o consultar la alineación. Verifica tus permisos." }
            finally { busy = false }
        }
    }
    LaunchedEffect(callup.id) { action { lineup = repository.load(team, callup) } }
    val current = lineup
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SportProScreenHeader("Alineación Táctica", subtitle = "vs. ${callup.opponent}", onBack = onBack)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = ErrorRed) }
            notice?.let { Text(it, color = NeonGreen) }
            if (error != null) TextButton(onClick = { action { lineup = repository.load(team, callup) } }) { Text("Recargar") }
        }
        if (current != null) {
            item {
                Text("Sistema ${current.formation} · ${current.starters.size}/11 titulares", fontWeight = FontWeight.Bold)
                if (!current.published) {
                    val formations = listOf("4-3-3", "4-4-2", "3-5-2", "4-2-3-1")
                    formations.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { formation ->
                                FilterChip(current.formation == formation, { lineup = current.copy(formation = formation) },
                                    label = { Text(formation) }, enabled = !busy)
                            }
                        }
                    }
                }
            }
            items(callup.players, key = { it }) { id ->
                val starter = id in current.starters
                val substitute = id in current.substitutes
                val player = byId[id]
                if (player != null || starter || substitute) {
                    Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(player?.name ?: "Jugador del plantel", fontWeight = FontWeight.Bold)
                            if (current.published) {
                                Text(when {
                                    id == current.captain -> "Titular · Capitán"
                                    starter -> "Titular"
                                    substitute -> "Suplente"
                                    else -> "Sin puesto"
                                }, color = TextMuted)
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(starter, {
                                        lineup = current.copy(
                                            starters = if (starter) current.starters - id else current.starters + id,
                                            substitutes = current.substitutes - id,
                                            captain = current.captain.takeUnless { starter && it == id }.orEmpty(),
                                        )
                                    }, enabled = !busy && (starter || current.starters.size < 11), label = { Text("Titular") })
                                    FilterChip(substitute, {
                                        lineup = current.copy(
                                            starters = current.starters - id,
                                            substitutes = if (substitute) current.substitutes - id else current.substitutes + id,
                                            captain = current.captain.takeUnless { it == id }.orEmpty(),
                                        )
                                    }, enabled = !busy, label = { Text("Suplente") })
                                }
                                if (starter) FilterChip(current.captain == id, { lineup = current.copy(captain = id) },
                                    enabled = !busy, label = { Text("Capitán") })
                            }
                        }
                    }
                }
            }
            item {
                if (current.published) {
                    Button(enabled = assigned, onClick = { onStartMatch(MatchLineupSource(team, callup, current)) }) {
                        Text("Abrir partido en vivo")
                    }
                    if (!assigned) Text("El registro en vivo requiere una cuenta con permiso de operador.", color = TextMuted)
                } else {
                    fun save(publish: Boolean) = action {
                        val squad = (current.starters + current.substitutes).map { id ->
                            requireNotNull(byId[id]?.name) { "Actualiza el plantel antes de guardar." }
                        }
                        val value = current.copy(squad = squad, published = publish)
                        repository.save(team, callup, value)
                        lineup = value
                        notice = if (publish) "Alineación publicada." else "Borrador guardado."
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(enabled = !busy, onClick = { save(false) }) { Text("Guardar borrador") }
                        Button(enabled = !busy && current.starters.size == 11 && current.captain in current.starters,
                            onClick = { save(true) }) { Text("Publicar") }
                    }
                }
            }
        }
    }
}
