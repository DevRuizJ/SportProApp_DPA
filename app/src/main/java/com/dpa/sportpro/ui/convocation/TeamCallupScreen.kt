package com.dpa.sportpro.ui.convocation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dpa.sportpro.data.model.ConvocationResponse
import com.dpa.sportpro.data.repository.*
import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.ui.components.SportProScreenHeader
import com.dpa.sportpro.ui.theme.*
import com.dpa.sportpro.ui.lineup.TeamLineupScreen
import com.dpa.sportpro.ui.match.LiveMatchScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.time.LocalDate
import java.util.UUID

@Composable
fun TeamCallupScreen(team: SportsTeam, roster: List<RosterPlayer>, onBack: () -> Unit) {
    val repo = remember { TeamCallupRepository() }
    val scope = rememberCoroutineScope()
    var callups by remember(team.id) { mutableStateOf<List<TeamCallup>>(emptyList()) }
    var selectedId by rememberSaveable(team.id) { mutableStateOf<String?>(null) }
    var responses by remember(team.id) { mutableStateOf<Map<String, CallupRecipient>>(emptyMap()) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var composing by rememberSaveable(team.id) { mutableStateOf(false) }
    var opponent by rememberSaveable(team.id) { mutableStateOf("") }
    var date by rememberSaveable(team.id) { mutableStateOf(LocalDate.now().toString()) }
    var time by rememberSaveable(team.id) { mutableStateOf("16:00") }
    var venue by rememberSaveable(team.id) { mutableStateOf("") }
    var chosen by rememberSaveable(team.id) { mutableStateOf(arrayListOf<String>()) }
    var draftId by rememberSaveable(team.id) { mutableStateOf(UUID.randomUUID().toString()) }
    var showLineup by rememberSaveable(team.id) { mutableStateOf(false) }
    var matchSource by remember(team.id) { mutableStateOf<MatchLineupSource?>(null) }
    val selected = callups.firstOrNull { it.id == selectedId }
    val active = roster.filter { it.active }

    fun action(block: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try { withTimeout(45_000) { block() } }
            catch (exception: Exception) { error = callupError(exception) }
            finally { busy = false }
        }
    }

    suspend fun refresh() {
        callups = repo.staffList(team)
        val current = callups.firstOrNull { it.id == selectedId && it.published }
        responses = current?.let { item ->
            item.players.associateWith { repo.recipient(it, item.id) }
        }.orEmpty()
    }

    LaunchedEffect(team.id) { action { refresh() } }

    val live = matchSource
    if (live != null) {
        val close = { matchSource = null }
        BackHandler(onBack = close)
        LiveMatchScreen(onBack = close, lineupSource = live)
        return
    }
    if (showLineup && selected?.published == true) {
        val close = { showLineup = false }
        BackHandler(onBack = close)
        TeamLineupScreen(team, selected, roster, onBack = close, onStartMatch = { matchSource = it })
        return
    }

    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SportProScreenHeader(
                "Convocatorias", subtitle = team.name,
                onBack = { if (selectedId != null) selectedId = null else if (composing) composing = false else onBack() },
            )
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = ErrorRed) }
            TextButton(enabled = !busy, onClick = {
                action { refresh() }
            }) { Text("Actualizar") }
        }
        if (selected != null) {
            item {
                CallupCard {
                    CallupDetails(selected)
                    Text(if (selected.published) "Convocatoria publicada" else "Borrador pendiente de publicar", color = NeonGreen)
                    if (selected.published) {
                        Button(enabled = !busy, onClick = { showLineup = true }) { Text("Alineación táctica") }
                    } else {
                        Button(enabled = !busy, onClick = { action { repo.publish(team, selected); refresh() } }) {
                            Text("Reanudar publicación")
                        }
                    }
                }
            }
            if (selected.published) {
                item {
                    val confirmed = responses.values.count { it.response == ConvocationResponse.CONFIRMED }
                    val unavailable = responses.values.count { it.response == ConvocationResponse.UNAVAILABLE }
                    if (responses.isNotEmpty()) Text("$confirmed confirmados · $unavailable no disponibles", color = NeonGreen)
                }
                items(selected.players, key = { it }) { id ->
                    CallupCard {
                        Text(roster.firstOrNull { it.id == id }?.name ?: "Jugador del plantel", fontWeight = FontWeight.Bold)
                        val response = responses[id]
                        Text(response?.response?.label ?: "Por consultar", color = TextMuted)
                        response?.reason?.takeIf { it.isNotBlank() }?.let { Text(it, color = TextMuted) }
                    }
                }
            }
        } else if (composing) {
            item {
                CallupCard {
                    CallupField("Rival", opponent, { opponent = it }, !busy)
                    CallupField("Fecha (AAAA-MM-DD)", date, { date = it }, !busy)
                    CallupField("Hora (HH:mm)", time, { time = it }, !busy)
                    CallupField("Lugar", venue, { venue = it }, !busy)
                    Text("Plantel convocado", color = TextWhite, fontWeight = FontWeight.Bold)
                }
            }
            items(active, key = { it.id }) { player ->
                Row {
                    Checkbox(player.id in chosen, onCheckedChange = { checked ->
                        chosen = ArrayList(if (checked) chosen + player.id else chosen - player.id)
                    }, enabled = !busy)
                    Text(player.name, modifier = Modifier.padding(top = 12.dp))
                }
            }
            item {
                Button(
                    enabled = !busy && opponent.isNotBlank() && venue.isNotBlank() && chosen.isNotEmpty(),
                    onClick = { action {
                        val callup = TeamCallup(draftId, opponent.trim(), date.trim(), time.trim(), venue.trim(), chosen.toList())
                        repo.publish(team, callup)
                        draftId = UUID.randomUUID().toString()
                        opponent = ""
                        venue = ""
                        chosen = arrayListOf()
                        composing = false
                        callups = repo.staffList(team)
                    } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Publicar convocatoria") }
            }
        } else {
            item {
                if (active.isNotEmpty()) Button(onClick = { composing = true }, enabled = !busy) { Text("Crear convocatoria") }
                else Text("Agrega jugadores activos al plantel para convocarlos.", color = TextMuted)
                if (!busy && callups.isEmpty() && error == null) Text("Aún no hay convocatorias.", color = TextMuted)
            }
            items(callups, key = { it.id }) { callup ->
                CallupCard {
                    CallupDetails(callup)
                    Text(if (callup.published) "Publicada" else "Borrador · publicación pendiente", color = NeonGreen)
                    TextButton(enabled = !busy, onClick = {
                        selectedId = callup.id
                        responses = emptyMap()
                        if (callup.published) action { refresh() }
                    }) { Text(if (callup.published) "Ver respuestas" else "Abrir borrador") }
                }
            }
        }
    }
}

private data class CallupProfile(val id: String, val name: String)

@Composable
fun SharedCallupInbox(role: UserRole, onBack: () -> Unit, onOpenLocal: () -> Unit) {
    val repo = remember { TeamCallupRepository() }
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf<List<CallupProfile>>(emptyList()) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var records by remember { mutableStateOf<List<CallupRecipient>>(emptyList()) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reply by remember { mutableStateOf<Pair<CallupRecipient, ConvocationResponse>?>(null) }
    var reason by remember { mutableStateOf("") }

    fun load() {
        busy = true
        error = null
        records = emptyList()
        scope.launch {
            try {
                withTimeout(25_000) {
                    profiles = if (role == UserRole.PLAYER) PlayerIdentityRepository().mine()
                        .filter { it.status == "LINKED" }.map { CallupProfile(it.playerId, it.playerName) }
                    else ClubAccessRepository().myChildren().first().filter { it.status == "APPROVED" }
                        .map { CallupProfile(it.playerId, it.playerName) }
                    val target = profiles.firstOrNull { it.id == selectedId } ?: profiles.firstOrNull()
                    selectedId = target?.id
                    records = target?.let { repo.inbox(it.id) }.orEmpty()
                }
            } catch (exception: Exception) { error = callupError(exception) }
            finally { busy = false }
        }
    }

    LaunchedEffect(role) { load() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SportProScreenHeader("Mis Convocatorias", onBack = onBack,
                action = { TextButton(enabled = !busy, onClick = ::load) { Text("Actualizar") } })
            TextButton(onClick = onOpenLocal) { Text("Ver convocatorias guardadas en este dispositivo") }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = ErrorRed) }
        }
        items(profiles, key = { it.id }) { profile ->
            FilterChip(selected = profile.id == selectedId, onClick = { selectedId = profile.id; load() },
                enabled = !busy, label = { Text(profile.name) })
        }
        if (!busy && error == null && records.isEmpty()) {
            item { Text(if (profiles.isEmpty()) "Vincula tu ficha desde Mis clubes para consultar convocatorias."
                else "Aún no hay convocatorias publicadas para esta ficha.", color = TextMuted) }
        }
        items(records, key = { it.callup.id }) { recipient ->
            CallupCard {
                CallupDetails(recipient.callup)
                Text(recipient.response.label, color = NeonGreen)
                if (recipient.reason.isNotBlank()) Text(recipient.reason, color = TextMuted)
                Row {
                    TextButton(enabled = !busy, onClick = { reason = ""; reply = recipient to ConvocationResponse.CONFIRMED }) { Text("Confirmo") }
                    TextButton(enabled = !busy, onClick = { reason = recipient.reason; reply = recipient to ConvocationResponse.UNAVAILABLE }) { Text("No disponible") }
                }
            }
        }
    }
    reply?.let { (recipient, answer) ->
        AlertDialog(
            onDismissRequest = { if (!busy) reply = null },
            title = { Text(answer.label) },
            text = {
                if (answer == ConvocationResponse.UNAVAILABLE) CallupField("Motivo (opcional)", reason, { reason = it }, !busy)
                else Text("Confirma tu disponibilidad para este partido.")
            },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        withTimeout(20_000) { repo.reply(recipient, answer, reason) }
                        reply = null
                        load()
                    } catch (exception: Exception) {
                        reply = null
                        error = callupError(exception)
                        busy = false
                    }
                }
            }) { Text("Guardar respuesta") } },
            dismissButton = { TextButton(enabled = !busy, onClick = { reply = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun CallupField(label: String, value: String, onChange: (String) -> Unit, enabled: Boolean) {
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        enabled = enabled, singleLine = true)
}

@Composable
private fun CallupDetails(callup: TeamCallup) {
    Text("vs. ${callup.opponent}", color = TextWhite, fontWeight = FontWeight.Bold)
    Text("${callup.date} · ${callup.time}", color = TextMuted)
    Text(callup.venue, color = TextMuted)
}

@Composable
private fun CallupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

private fun callupError(exception: Exception): String = when (exception) {
    is TimeoutCancellationException -> "Se agotó el tiempo de espera. Actualiza para revisar lo que alcanzó a guardar el servidor."
    is CancellationException -> throw exception
    is IllegalArgumentException -> exception.message ?: "Revisa los datos ingresados."
    else -> "No se pudo completar la operación. Verifica la conexión y los permisos de tu equipo."
}
