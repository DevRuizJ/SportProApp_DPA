package com.dpa.sportpro.ui.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dpa.sportpro.data.model.PlayerStatistics
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.DarkBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite

@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = viewModel(),
    onBackClick: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = DarkBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = TextWhite
                    )
                }
                Column(modifier = Modifier.padding(start = 8.dp)) {
                    Text(
                        text = "Estadísticas",
                        color = TextWhite,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Rendimiento del Plantel",
                        color = TextMuted,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(CardBackground, RoundedCornerShape(25.dp))
                    .border(1.dp, InputBorder, RoundedCornerShape(25.dp))
                    .padding(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(
                                color = if (uiState.selectedTab == StatisticsTab.TEAM) DarkBackground else CardBackground,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { viewModel.selectTab(StatisticsTab.TEAM) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "EQUIPO",
                            color = if (uiState.selectedTab == StatisticsTab.TEAM) NeonGreen else TextMuted,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(
                                color = if (uiState.selectedTab == StatisticsTab.PLAYERS) DarkBackground else CardBackground,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { viewModel.selectTab(StatisticsTab.PLAYERS) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "JUGADORES",
                            color = if (uiState.selectedTab == StatisticsTab.PLAYERS) NeonGreen else TextMuted,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (uiState.selectedTab == StatisticsTab.TEAM) {
                Text(
                    text = "RESUMEN DEL TORNEO",
                    color = TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatSummaryCard(
                        title = "Jugados",
                        value = "${uiState.teamStats.matchesPlayed}",
                        badgeText = "PJ",
                        modifier = Modifier.weight(1f)
                    )
                    StatSummaryCard(
                        title = "Ganados",
                        value = "${uiState.teamStats.matchesWon}",
                        badgeText = "G",
                        modifier = Modifier.weight(1f)
                    )
                    StatSummaryCard(
                        title = "Empatados",
                        value = "${uiState.teamStats.matchesDrawn}",
                        badgeText = "E",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatSummaryCard(
                        title = "Perdidos",
                        value = "${uiState.teamStats.matchesLost}",
                        badgeText = "P",
                        modifier = Modifier.weight(1f)
                    )
                    StatSummaryCard(
                        title = "Goles Favor",
                        value = "${uiState.teamStats.goalsFor}",
                        badgeText = "GF",
                        modifier = Modifier.weight(1f)
                    )
                    StatSummaryCard(
                        title = "Goles Contra",
                        value = "${uiState.teamStats.goalsAgainst}",
                        badgeText = "GC",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBackground)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Diferencia de Goles",
                                color = TextWhite,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Goles a favor vs. Goles en contra",
                                color = TextMuted,
                                fontSize = 13.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .background(DarkBackground, RoundedCornerShape(12.dp))
                                .border(1.dp, NeonGreen, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            val sign = if (uiState.teamStats.goalDifference >= 0) "+" else ""
                            Text(
                                text = "$sign${uiState.teamStats.goalDifference} DG",
                                color = NeonGreen,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "LÍDERES DE RENDIMIENTO",
                    color = TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                val topScorer = uiState.playerStatsList.maxByOrNull { it.goalsScored }
                topScorer?.let { player ->
                    PerformanceLeaderCard(
                        jerseyNumber = player.jerseyNumber,
                        playerName = player.playerName,
                        position = player.position,
                        highlightText = "${player.goalsScored} Goles"
                    )
                }

                val topAssister = uiState.playerStatsList.maxByOrNull { it.assists }
                topAssister?.let { player ->
                    PerformanceLeaderCard(
                        jerseyNumber = player.jerseyNumber,
                        playerName = player.playerName,
                        position = player.position,
                        highlightText = "${player.assists} Asist."
                    )
                }

                val topMinutes = uiState.playerStatsList.maxByOrNull { it.minutesPlayed }
                topMinutes?.let { player ->
                    PerformanceLeaderCard(
                        jerseyNumber = player.jerseyNumber,
                        playerName = player.playerName,
                        position = player.position,
                        highlightText = "${player.minutesPlayed} Min"
                    )
                }
            } else {
                Text(
                    text = "ESTADÍSTICAS INDIVIDUALES DE JUGADORES",
                    color = TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                uiState.playerStatsList.forEach { player ->
                    PlayerDetailedStatCard(player = player)
                }
            }
        }
    }
}

@Composable
fun StatSummaryCard(
    title: String,
    value: String,
    badgeText: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.height(108.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Text(
                text = value,
                color = TextWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Box(
                modifier = Modifier
                    .background(DarkBackground, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badgeText,
                    color = NeonGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PerformanceLeaderCard(
    jerseyNumber: Int,
    playerName: String,
    position: String,
    highlightText: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(DarkBackground, CircleShape)
                        .border(1.dp, InputBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$jerseyNumber",
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(modifier = Modifier.padding(start = 14.dp)) {
                    Text(
                        text = playerName,
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = position,
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .background(DarkBackground, RoundedCornerShape(10.dp))
                    .border(1.dp, InputBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = highlightText,
                    color = NeonGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PlayerDetailedStatCard(
    player: PlayerStatistics
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(DarkBackground, CircleShape)
                            .border(1.dp, NeonGreen, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${player.jerseyNumber}",
                            color = NeonGreen,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = player.playerName,
                            color = TextWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = player.position,
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PlayerStatMetric("PJ", "${player.matchesPlayed}")
                PlayerStatMetric("Min", "${player.minutesPlayed}")
                PlayerStatMetric("Goles", "${player.goalsScored}")
                PlayerStatMetric("Asist.", "${player.assists}")
                PlayerStatMetric("TA", "${player.yellowCards}", textColor = NeonGreen)
                PlayerStatMetric("TR", "${player.redCards}", textColor = ErrorRed)
            }
        }
    }
}

@Composable
fun PlayerStatMetric(
    label: String,
    value: String,
    textColor: Color = TextWhite
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = TextMuted,
            fontSize = 11.sp
        )
        Text(
            text = value,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}
