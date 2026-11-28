package com.dpa.sportpro.ui.home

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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dpa.sportpro.data.model.UserProfile
import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.push.PushNotificationsControl
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.DarkBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite

@Composable
fun HomeScreen(
    userProfile: UserProfile,
    onAcademiesClick: () -> Unit = {},
    onPlayerProfileClick: () -> Unit = {},
    onTrainingPlannerClick: () -> Unit = {},
    onMonthlyFeesClick: () -> Unit = {},
    onAttendanceClick: () -> Unit = {},
    onConvocationsClick: () -> Unit = {},
    onTacticalLineupClick: () -> Unit = {},
    onEventCatalogClick: () -> Unit = {},
    onTryoutsClick: () -> Unit = {},
    onStatisticsClick: () -> Unit = {},
    onLiveMatchesClick: () -> Unit = {},
    onClubAccessClick: () -> Unit = {},
    onAccountClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
) {
    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier =
                            Modifier.size(52.dp)
                                .background(CardBackground, CircleShape)
                                .border(1.5.dp, NeonGreen, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Avatar",
                            tint = NeonGreen,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = "Hola, ${userProfile.names}",
                            color = TextWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Box(
                            modifier =
                                Modifier.padding(top = 4.dp)
                                    .background(
                                        NeonGreen.copy(alpha = 0.15f),
                                        RoundedCornerShape(12.dp),
                                    )
                                    .border(
                                        1.dp,
                                        NeonGreen.copy(alpha = 0.5f),
                                        RoundedCornerShape(12.dp),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text =
                                    "Rol: ${userProfile.role.displayName} (${userProfile.role.code})",
                                color = NeonGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                IconButton(onClick = onLogoutClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Cerrar sesión",
                        tint = ErrorRed,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Tu panel",
                color = TextWhite,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
            )

            Spacer(modifier = Modifier.height(12.dp))

            FeatureCard(
                if (userProfile.role == UserRole.PARENT) "Mis hijos y clubes" else "Mis clubes y solicitudes",
                "Vinculaciones, permisos y administración del club",
                Icons.Default.Group,
                onClick = onClubAccessClick,
            )
            FeatureCard(
                "Partidos en vivo",
                "Registrar eventos y seguir el marcador",
                Icons.Default.SportsSoccer,
                onClick = onLiveMatchesClick,
            )
            FeatureCard(
                "Estadísticas",
                "Resultados y goleadores de partidos finalizados",
                Icons.Default.SportsSoccer,
                onClick = onStatisticsClick,
            )
            FeatureCard(
                "Tryouts Abiertos",
                "Encuentra pruebas por categoría, posición o lugar",
                Icons.Default.Group,
                onClick = onTryoutsClick,
            )
            if (userProfile.role in setOf(UserRole.ADMIN, UserRole.COACH) && userProfile.authorizedRole == null) {
                Text("Gestiona tu solicitud y consulta tus permisos en Mis clubes y solicitudes. Los permisos se conceden por club.", color = TextMuted)
            } else when (userProfile.role) {
                UserRole.COACH -> {
                    FeatureCard(
                        "Gestión de Plantilla",
                        "Control de asistencias y ficha técnica",
                        Icons.Default.Group,
                        onClick = onPlayerProfileClick,
                    )
                    FeatureCard(
                        "Planificar Sesión",
                        "Objetivos, ejercicios y preparación táctica",
                        Icons.Default.SportsSoccer,
                        onClick = onTrainingPlannerClick,
                    )
                    FeatureCard(
                        "Control de Asistencia",
                        "Registra participación y puntualidad del equipo",
                        Icons.Default.Badge,
                        onClick = onAttendanceClick,
                    )
                    FeatureCard(
                        "Convocatorias",
                        "Publica partidos y revisa disponibilidad del equipo",
                        Icons.Default.CalendarMonth,
                        onClick = onConvocationsClick,
                    )
                    FeatureCard(
                        "Alineación Táctica",
                        "Arma el once titular y los suplentes",
                        Icons.Default.SportsSoccer,
                        onClick = onTacticalLineupClick,
                    )
                    FeatureCard(
                        "Catálogo de Eventos",
                        "Configura acciones del partido por categoría",
                        Icons.Default.Badge,
                        onClick = onEventCatalogClick,
                    )
                }
                UserRole.PLAYER -> {
                    FeatureCard(
                        "Convocatorias",
                        "Confirma tu disponibilidad para los partidos",
                        Icons.Default.CalendarMonth,
                        onClick = onConvocationsClick,
                    )
                    FeatureCard(
                        "Mis Mensualidades",
                        "Consulta el estado de tus cuotas",
                        Icons.Default.CalendarMonth,
                        onClick = onMonthlyFeesClick,
                    )
                }
                UserRole.PARENT -> {
                    FeatureCard(
                        "Mis Hijos Vinculados",
                        "Consulta de jugadores vinculados",
                        Icons.Default.Group,
                        onClick = onClubAccessClick,
                    )
                    FeatureCard(
                        "Autorizaciones y Cuotas",
                        "Consulta el estado de las mensualidades vinculadas",
                        Icons.Default.Badge,
                        onClick = onMonthlyFeesClick,
                    )
                    FeatureCard(
                        "Convocatorias",
                        "Responde por los jugadores vinculados",
                        Icons.Default.CalendarMonth,
                        onClick = onConvocationsClick,
                    )
                }
                UserRole.ADMIN -> {
                    FeatureCard(
                        "Administración del club",
                        "Solicitudes y vínculos de tus clubes autorizados",
                        Icons.Default.Group,
                        onClick = onClubAccessClick,
                    )
                    FeatureCard(
                        "Configuración de Equipos",
                        "Registro de academias, categorías y directores técnicos",
                        Icons.Default.Settings,
                        onClick = onAcademiesClick,
                    )
                    FeatureCard(
                        "Ficha Técnica de Jugadores",
                        "Datos deportivos y evolución física",
                        Icons.Default.Person,
                        onClick = onPlayerProfileClick,
                    )
                    FeatureCard(
                        "Mensualidades",
                        "Control interno de cuotas por jugador y periodo",
                        Icons.Default.CalendarMonth,
                        onClick = onMonthlyFeesClick,
                    )
                    FeatureCard(
                        "Catálogo de Eventos",
                        "Configura acciones del partido por categoría",
                        Icons.Default.Badge,
                        onClick = onEventCatalogClick,
                    )
                }
            }

            FeatureCard(
                "Mi cuenta",
                "Cambiar correo o contraseña",
                Icons.Default.Settings,
                onClick = onAccountClick,
            )

            Spacer(modifier = Modifier.height(32.dp))

            PushNotificationsControl(userProfile.uid)

            Button(
                onClick = onLogoutClick,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = CardBackground,
                        contentColor = ErrorRed,
                    ),
            ) {
                Text(text = "Cerrar Sesión", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun FeatureCard(title: String, subtitle: String, icon: ImageVector, onClick: (() -> Unit)? = null) {
    Card(
        modifier =
            Modifier.fillMaxWidth()
                .padding(bottom = 12.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(44.dp)
                        .background(DarkBackground, RoundedCornerShape(10.dp))
                        .border(1.dp, InputBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NeonGreen,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.padding(start = 14.dp)) {
                Text(
                    text = title,
                    color = TextWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(text = subtitle, color = TextMuted, fontSize = 13.sp)
            }
        }
    }
}
