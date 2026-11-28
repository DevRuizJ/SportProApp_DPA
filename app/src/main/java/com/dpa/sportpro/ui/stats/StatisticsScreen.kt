package com.dpa.sportpro.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dpa.sportpro.data.repository.LiveMatchRepository
import com.dpa.sportpro.domain.match.LiveEventTypes
import com.dpa.sportpro.ui.components.SportProScreenHeader
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout

private data class TeamStats(
    val team: String, val category: String, val wins: Int = 0, val draws: Int = 0,
    val losses: Int = 0, val scored: Int = 0, val conceded: Int = 0,
)

private data class RecordedScorer(val name: String, val team: String, val category: String)
private data class MatchStatistics(
    val teams: List<TeamStats> = emptyList(),
    val scorers: List<Pair<RecordedScorer, Int>> = emptyList(),
)

@Composable
fun StatisticsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { LiveMatchRepository(context.applicationContext) }
    var data by remember { mutableStateOf(MatchStatistics()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }
    var request by remember { mutableIntStateOf(0) }
    var showScorers by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(request) {
        busy = true
        error = null
        data = MatchStatistics()
        try {
            data = withTimeout(30_000) { loadStatistics(repository) }
        } catch (_: TimeoutCancellationException) {
            error = "El servidor tardó demasiado. Puedes volver a intentar."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "No se pudieron cargar los partidos. Revisa la conexión y tus accesos."
        } finally {
            busy = false
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SportProScreenHeader(
                "Estadísticas", subtitle = "Partidos finalizados a los que tienes acceso", onBack = onBack,
                action = { TextButton(onClick = { request++ }, enabled = !busy) { Text("Actualizar") } },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!showScorers, { showScorers = false }, label = { Text("Equipos") })
                FilterChip(showScorers, { showScorers = true }, label = { Text("Goleadores") })
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = ErrorRed) }
        }
        if (!busy && error == null && data.teams.isEmpty()) {
            item { Text("Aún no hay partidos finalizados.", color = TextMuted) }
        }
        if (showScorers) {
            if (data.teams.isNotEmpty() && data.scorers.isEmpty()) {
                item { Text("Todavía no hay goles con autor registrado.", color = TextMuted) }
            }
            items(data.scorers) { (scorer, goals) ->
                StatsCard(scorer.name, "${scorer.team} · ${scorer.category}", if (goals == 1) "1 gol" else "$goals goles")
            }
        } else {
            items(data.teams) { team ->
                val played = team.wins + team.draws + team.losses
                StatsCard(
                    team.team, team.category,
                    "$played PJ · ${team.wins} G · ${team.draws} E · ${team.losses} P · ${team.scored} GF · ${team.conceded} GC",
                )
            }
        }
    }
}

@Composable
private fun StatsCard(title: String, subtitle: String, details: String) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = TextWhite, fontWeight = FontWeight.Bold)
            Text(subtitle, color = TextMuted)
            Text(details, color = NeonGreen)
        }
    }
}

private suspend fun loadStatistics(repository: LiveMatchRepository): MatchStatistics {
    val teams = mutableMapOf<Pair<String, String>, TeamStats>()
    val goals = mutableMapOf<RecordedScorer, Int>()

    fun recordTeam(team: String, category: String, scored: Int, conceded: Int) {
        val key = team to category
        val prior = teams.getOrElse(key) { TeamStats(team, category) }
        teams[key] = prior.copy(
            wins = prior.wins + if (scored > conceded) 1 else 0,
            draws = prior.draws + if (scored == conceded) 1 else 0,
            losses = prior.losses + if (scored < conceded) 1 else 0,
            scored = prior.scored + scored,
            conceded = prior.conceded + conceded,
        )
    }

    for (batch in repository.completedMatches().chunked(6)) {
        val matches = coroutineScope {
            batch.map { match -> async { match to repository.confirmedEvents(match.id) } }.awaitAll()
        }
        for ((match, events) in matches) {
            val score = LiveEventTypes.score(events)
            recordTeam(match.home, match.category, score.home, score.away)
            recordTeam(match.away, match.category, score.away, score.home)
            for (event in events) {
                if (event.voided || event.typeId != "goal" || event.player.isBlank()) continue
                val team = when (event.side) {
                    "HOME" -> match.home
                    "AWAY" -> match.away
                    else -> continue
                }
                val scorer = RecordedScorer(event.player.trim(), team, match.category)
                goals[scorer] = (goals[scorer] ?: 0) + 1
            }
        }
    }
    return MatchStatistics(
        teams.values.sortedWith(compareBy({ it.team }, { it.category })),
        goals.toList().sortedWith(compareByDescending<Pair<RecordedScorer, Int>> { it.second }.thenBy { it.first.name }),
    )
}
