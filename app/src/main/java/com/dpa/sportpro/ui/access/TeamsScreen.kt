package com.dpa.sportpro.ui.access

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dpa.sportpro.data.model.AttendancePlayer
import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.ui.attendance.AttendanceScreen
import com.dpa.sportpro.ui.convocation.TeamCallupScreen
import com.dpa.sportpro.ui.training.TeamTrainingViewModel
import com.dpa.sportpro.ui.training.TrainingPlannerScreen
import com.dpa.sportpro.data.repository.*
import com.dpa.sportpro.ui.components.SportProScreenHeader
import com.dpa.sportpro.ui.theme.*

@Composable
fun TeamsScreen(club: ClubRecord, admin: Boolean, onBack: () -> Unit,
    vm: TeamsViewModel = viewModel(key = "teams-${club.id}")) {
    val s by vm.state.collectAsStateWithLifecycle()
    var create by rememberSaveable { mutableStateOf(false) }
    var coachPicker by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<RosterPlayer?>(null) }
    var trainingDestination by rememberSaveable { mutableStateOf<String?>(null) }
    var historyPlayerId by rememberSaveable { mutableStateOf<String?>(null) }
    val team = s.selected
    val accountUid = AuthSession.profile.value?.uid
    val assignedCoach = !admin && accountUid != null && team?.coachUid == accountUid
    val historyPlayer = s.roster.firstOrNull { it.id == historyPlayerId }
    LaunchedEffect(club.id, admin) { vm.load(club.id, admin) }
    BackHandler { if(s.selected != null) vm.back() else onBack() }
    if (team != null && assignedCoach && trainingDestination == "callups") {
        val close = { trainingDestination = null }
        BackHandler(onBack = close)
        TeamCallupScreen(team, s.roster, onBack = close)
        return
    }
    if (team != null && accountUid != null &&
        (trainingDestination != null && assignedCoach || historyPlayer != null)
    ) {
        val training: TeamTrainingViewModel = viewModel(key = "training-$accountUid-${team.id}")
        val state by training.state.collectAsStateWithLifecycle()
        val close = { trainingDestination = null; historyPlayerId = null }
        LaunchedEffect(team.id) { training.load(team) }
        BackHandler(onBack = close)
        when (trainingDestination) {
            "planning" -> TrainingPlannerScreen(
                viewerRole = UserRole.COACH,
                viewerName = team.coachName,
                onBackClick = close,
                team = team,
                remoteState = state,
                saveTeamSession = { session, saved -> training.create(team, session, saved) },
            )
            "attendance" -> AttendanceScreen(
                viewerRole = UserRole.COACH,
                viewerName = team.coachName,
                onBackClick = close,
                remoteState = state,
                teamPlayers = s.roster.map { AttendancePlayer(it.id, it.name, team.category, it.active) },
                saveTeamAttendance = { session, entries, saved ->
                    training.saveAttendance(team, session, entries, saved)
                },
                reloadTeamSessions = { training.load(team) },
            )
            else -> if (historyPlayer != null) {
                Surface(color = DarkBackground, modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            SportProScreenHeader(
                                title = "Historial de asistencia", subtitle = historyPlayer.name, onBack = close,
                            )
                            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            state.error?.let { Text(it, color = ErrorRed) }
                            if (state.error != null) {
                                TextButton(onClick = { training.load(team) }) { Text("Recargar") }
                            }
                        }
                        val records = state.trainings.flatMap { it.attendance }.filter { it.playerId == historyPlayer.id }
                        if (state.loaded && records.isEmpty()) item { Text("Aún no hay asistencias registradas.", color = TextMuted) }
                        items(records, key = { it.sessionId }) { record ->
                            Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text("${record.sessionDate} · ${record.category}", color = TextWhite)
                                    Text(record.status.label, color = NeonGreen)
                                    if (record.observation.isNotBlank()) Text(record.observation, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }
    Surface(color = DarkBackground, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SportProScreenHeader(
                    title = s.selected?.name ?: if (admin) "Equipos de ${club.name}" else "Mis equipos",
                    onBack = { if (s.selected != null) vm.back() else onBack() },
                )
                if(s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                s.error?.let { Text(it, color = ErrorRed) }
            }
            if(team == null) {
                if(admin) item { OutlinedButton(enabled = !s.busy, onClick = { create = true }) { Text("Crear equipo y categoría", color = NeonGreen) } }
                if(s.teams.isEmpty() && !s.busy) item { Text("No hay equipos asignados.", color = TextMuted) }
                items(s.teams, key = { it.id }) { entry ->
                    Card(
                        onClick = { vm.select(entry) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBackground),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier.size(40.dp).background(NeonGreen.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Shield, contentDescription = null, tint = NeonGreen)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(entry.name, color = TextWhite, fontWeight = FontWeight.Bold)
                                Text(entry.category, color = NeonGreen, fontSize = 13.sp)
                                Text("DT: ${entry.coachName}", color = TextMuted, fontSize = 13.sp)
                            }
                        }
                    }
                }
                if(s.teams.size == 100) item { Text("Mostrando los primeros 100 equipos del club.", color = TextMuted) }
            } else {
                item {
                    Text("${team.category} · DT: ${team.coachName}", color = TextMuted)
                    if(admin) OutlinedButton(enabled = !s.busy, onClick = { coachPicker = true }) { Text("Asignar entrenador", color = NeonGreen) }
                    if (assignedCoach) {
                        Button(onClick = { trainingDestination = "planning" }, modifier = Modifier.fillMaxWidth()) {
                            Text("Planificar sesión")
                        }
                        OutlinedButton(onClick = { trainingDestination = "attendance" }, modifier = Modifier.fillMaxWidth()) {
                            Text("Control de asistencia")
                        }
                        OutlinedButton(onClick = { trainingDestination = "callups" }, modifier = Modifier.fillMaxWidth()) {
                            Text("Convocatorias del equipo")
                        }
                    }
                    Text("Plantel", color = TextWhite, fontSize = 20.sp)
                }
                if(s.roster.none { it.active }) item { Text("No hay jugadores activos en este equipo.", color = TextMuted) }
                items(s.roster, key = { it.id }) { player ->
                    Column {
                        Text(player.name + if(player.active) "" else " · Retirado", color = TextWhite)
                        TextButton(onClick = { historyPlayerId = player.id }) { Text("Ver asistencia") }
                        if(admin) TextButton(enabled = !s.busy, onClick = {
                            if(player.active) removing = player else vm.player(player.id, true)
                        }) { Text(if(player.active) "Retirar del plantel" else "Reincorporar", color = NeonGreen) }
                    }
                }
                if(admin) {
                    item { Text("Agregar ficha existente del club", color = TextWhite) }
                    items(s.players.filter { p -> s.roster.none { it.id == p.id } }, key = { "add-" + it.id }) { player ->
                        TextButton(enabled = !s.busy, onClick = { vm.player(player.id, true) }) {
                            Text("${player.name} · ${player.category}", color = NeonGreen)
                        }
                    }
                    item { Text("Las fichas se crean en la administración del club. Incorporar una ficha no crea ni duplica cuentas.", color = TextMuted) }
                }
            }
        }
    }
    if(create || coachPicker) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var chosen by remember { mutableStateOf<TeamCoach?>(null) }
        AlertDialog(onDismissRequest = { create = false; coachPicker = false }, containerColor = CardBackground,
            title = { Text(if(create) "Nuevo equipo" else "Asignar entrenador", color = TextWhite) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if(create) item {
                        OutlinedTextField(name, { if(it.length <= 80) name = it }, label = { Text("Nombre del equipo") })
                        OutlinedTextField(category, { if(it.length <= 80) category = it }, label = { Text("Categoría (Sub-12, Sub-15…)") })
                    }
                    item { Text("Entrenadores aprobados de este club", color = TextWhite) }
                    if(s.coaches.isEmpty()) item { Text("Aprueba primero una solicitud DT en este club.", color = TextMuted) }
                    items(s.coaches, key = { it.uid }) { coach ->
                        Row {
                            RadioButton(chosen?.uid == coach.uid, onClick = { chosen = coach })
                            Text(coach.name, color = TextWhite, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(enabled = !s.busy && chosen != null && (!create || name.isNotBlank() && category.isNotBlank()), onClick = {
                chosen?.let { if(create) vm.create(name, category, it) else vm.assign(it) }
                create = false; coachPicker = false
            }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { create = false; coachPicker = false }) { Text("Cancelar") } })
    }
    removing?.let { player ->
        AlertDialog(onDismissRequest = { removing = null }, containerColor = CardBackground,
            title = { Text("Retirar del plantel", color = TextWhite) },
            text = { Text("Se retirará a ${player.name} de este equipo. Su ficha e historial se conservarán.", color = TextWhite) },
            confirmButton = { TextButton(enabled = !s.busy, onClick = { vm.player(player.id, false); removing = null }) { Text("Retirar") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancelar") } })
    }
}
