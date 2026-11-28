package com.dpa.sportpro.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.ui.graphics.vector.ImageVector
import com.dpa.sportpro.data.model.UserProfile
import com.dpa.sportpro.model.UserRole

internal data class SportProTab(
    val route: String,
    val destination: String,
    val label: String,
    val icon: ImageVector,
)

internal val sportProTabRoutes = setOf(
    Screen.Home.route,
    Screen.Academies.route,
    Screen.ClubAccess.route,
    Screen.PlayerProfile.route,
    Screen.MonthlyFees.route,
    Screen.TrainingPlanner.route,
    Screen.Attendance.route,
    Screen.Convocations.route,
    Screen.LiveMatches.route,
    Screen.TacticalLineup.route,
    Screen.EventCatalog.route,
)

internal fun sportProTabs(user: UserProfile): List<SportProTab> {
    val role = user.role.code
    val name = user.names
    val home = SportProTab(Screen.Home.route, Screen.Home.createRoute(role, name), "Inicio", Icons.Outlined.Home)
    val clubsLabel = when (user.role) {
        UserRole.COACH -> "Equipos"
        UserRole.PARENT -> "Mis hijos"
        else -> "Clubes"
    }
    val clubs = SportProTab(Screen.ClubAccess.route, Screen.ClubAccess.route, clubsLabel, Icons.Outlined.Group)
    val live = SportProTab(Screen.LiveMatches.route, Screen.LiveMatches.route, "En vivo", Icons.Outlined.SportsSoccer)
    val fees = SportProTab(Screen.MonthlyFees.route, Screen.MonthlyFees.createRoute(role, name), "Cuotas", Icons.Outlined.Payments)
    val convocations = SportProTab(Screen.Convocations.route, Screen.Convocations.createRoute(role, name), "Citaciones", Icons.Outlined.CalendarMonth)

    return when {
        user.role == UserRole.ADMIN && user.authorizedRole == UserRole.ADMIN -> listOf(
            home,
            SportProTab(Screen.Academies.route, Screen.Academies.route, "Equipos", Icons.Outlined.Shield),
            SportProTab(Screen.PlayerProfile.route, Screen.PlayerProfile.createRoute(role, name), "Perfil", Icons.Outlined.Person),
            fees,
            live,
        )
        user.role == UserRole.COACH && user.authorizedRole == UserRole.COACH -> listOf(
            home,
            clubs,
            SportProTab(Screen.TrainingPlanner.route, Screen.TrainingPlanner.createRoute(role, name), "Planificar", Icons.Outlined.CalendarMonth),
            SportProTab(Screen.Attendance.route, Screen.Attendance.createRoute(role, name), "Asistencia", Icons.Outlined.Checklist),
            live,
        )
        user.role == UserRole.PLAYER || user.role == UserRole.PARENT -> listOf(home, clubs, fees, convocations, live)
        else -> listOf(home, clubs, live)
    }
}
