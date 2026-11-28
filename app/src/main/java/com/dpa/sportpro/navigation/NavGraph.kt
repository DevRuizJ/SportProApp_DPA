package com.dpa.sportpro.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.ui.academy.AcademiesScreen
import com.dpa.sportpro.ui.match.LiveMatchScreen
import com.dpa.sportpro.ui.account.AccountSecurityScreen
import com.dpa.sportpro.ui.attendance.AttendanceScreen
import com.dpa.sportpro.ui.bulletins.TryoutsScreen
import com.dpa.sportpro.ui.components.SportProBottomBar
import com.dpa.sportpro.ui.convocation.ConvocationScreen
import com.dpa.sportpro.ui.convocation.SharedCallupInbox
import com.dpa.sportpro.ui.events.EventCatalogScreen
import com.dpa.sportpro.ui.fees.MonthlyFeesScreen
import com.dpa.sportpro.ui.home.HomeScreen
import com.dpa.sportpro.ui.lineup.TacticalLineupScreen
import com.dpa.sportpro.ui.login.LoginScreen
import com.dpa.sportpro.ui.player.PlayerTechnicalProfileScreen
import com.dpa.sportpro.ui.register.RegisterScreen
import com.dpa.sportpro.ui.stats.StatisticsScreen
import com.dpa.sportpro.ui.training.TrainingPlannerScreen

@Composable
fun SportProNavGraph(
    navController: NavHostController,
    startDestination: String = Screen.Login.route,
) {
    val sessionViewModel: SessionViewModel = viewModel()
    val session by sessionViewModel.profile.collectAsStateWithLifecycle()
    val restoring by sessionViewModel.restoring.collectAsStateWithLifecycle()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    fun mayOpen(target: String?): Boolean {
        val user = session ?: return false
        val editors = setOf(UserRole.ADMIN, UserRole.COACH)
        val businessRoutes = setOf(Screen.Academies.route, Screen.PlayerProfile.route,
            Screen.TrainingPlanner.route, Screen.MonthlyFees.route, Screen.Attendance.route,
            Screen.Convocations.route, Screen.TacticalLineup.route, Screen.EventCatalog.route)
        if (target in businessRoutes && user.role in editors && user.authorizedRole !in editors) return false
        return when (target) {
            Screen.Academies.route -> user.authorizedRole == UserRole.ADMIN
            Screen.TrainingPlanner.route, Screen.Attendance.route, Screen.TacticalLineup.route,
            Screen.EventCatalog.route -> user.authorizedRole in editors
            else -> true
        }
    }
    LaunchedEffect(restoring, session, route) {
        if (!restoring && route != null) {
            if (session == null && route !in setOf(Screen.Login.route, Screen.Register.route, Screen.PasswordRecovery.route)) {
                navController.navigate(Screen.Login.route) { popUpTo(0) { inclusive = true } }
            } else if (session != null && (route == Screen.Login.route || !mayOpen(route))) {
                val user = requireNotNull(session)
                navController.navigate(Screen.Home.createRoute(user.role.code, listOf(user.names, user.lastNames).filter { it.isNotBlank() }.joinToString(" "))) {
                    popUpTo(Screen.Login.route) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }
    val user = session
    val tabs = user?.let(::sportProTabs).orEmpty()
    val showTabs = !restoring && route in sportProTabRoutes &&
        mayOpen(route) && WindowInsets.ime.getBottom(LocalDensity.current) == 0

    Column(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.weight(1f),
        ) {
            composable(route = Screen.Login.route) {
                LoginScreen(
                    onNavigateToRegister = { navController.navigate(Screen.Register.route) },
                    onForgotPasswordClick = { navController.navigate(Screen.PasswordRecovery.route) },
                    onNavigateToHome = { userProfile ->
                        val fullName =
                            listOf(userProfile.names, userProfile.lastNames)
                                .filter { it.isNotBlank() }
                                .joinToString(" ")
                        val route = Screen.Home.createRoute(userProfile.role.code, fullName)
                        navController.navigate(route) {
                            launchSingleTop = true
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                )
            }

            composable(route = Screen.PasswordRecovery.route) {
                AccountSecurityScreen(
                    recovery = true,
                    onBack = { navController.popBackStack() },
                    onSignInAgain = { navController.popBackStack() },
                )
            }

            composable(route = Screen.AccountSecurity.route) {
                val user = session ?: return@composable
                AccountSecurityScreen(
                    recovery = false,
                    currentEmail = user.email,
                    onBack = { navController.popBackStack() },
                    onSignInAgain = {
                        sessionViewModel.signOut()
                        navController.navigate(Screen.Login.route) { popUpTo(0) { inclusive = true } }
                    },
                )
            }

            composable(route = Screen.Register.route) {
                RegisterScreen(onNavigateToLogin = { navController.popBackStack() })
            }

            composable(route = Screen.ClubAccess.route) {
                if (session == null) return@composable
                com.dpa.sportpro.ui.access.ClubAccessScreen(onBack = { navController.popBackStack() })
            }

            composable(route = Screen.Tryouts.route) {
                if (session == null) return@composable
                TryoutsScreen(onBack = { navController.popBackStack() })
            }

            composable(route = Screen.Statistics.route) {
                if (session == null) return@composable
                StatisticsScreen(onBack = { navController.popBackStack() })
            }

            composable(route = Screen.LiveMatches.route) {
                if (session == null) return@composable
                LiveMatchScreen(onBack = { navController.popBackStack() })
            }

            composable(route = Screen.Academies.route) {
                if (!mayOpen(Screen.Academies.route)) return@composable
                AcademiesScreen(onBackClick = { navController.popBackStack() })
            }

            composable(
                route = Screen.PlayerProfile.route,
                arguments =
                    listOf(
                        navArgument("viewerRole") { type = NavType.StringType },
                        navArgument("viewerName") { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val viewerRole = session?.role ?: return@composable
                if (!mayOpen(Screen.PlayerProfile.route)) return@composable
                PlayerTechnicalProfileScreen(
                    viewerRole = viewerRole,
                    viewerName = listOfNotNull(session?.names, session?.lastNames).filter { it.isNotBlank() }.joinToString(" "),
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable(
                route = Screen.TrainingPlanner.route,
                arguments =
                    listOf(
                        navArgument("viewerRole") { type = NavType.StringType },
                        navArgument("viewerName") { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val viewerRole = session?.role ?: return@composable
                if (!mayOpen(Screen.TrainingPlanner.route)) return@composable
                TrainingPlannerScreen(
                    viewerRole = viewerRole,
                    viewerName = listOfNotNull(session?.names, session?.lastNames).filter { it.isNotBlank() }.joinToString(" "),
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable(
                route = Screen.MonthlyFees.route,
                arguments =
                    listOf(
                        navArgument("viewerRole") { type = NavType.StringType },
                        navArgument("viewerName") { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val viewerRole = session?.role ?: return@composable
                if (!mayOpen(Screen.MonthlyFees.route)) return@composable
                MonthlyFeesScreen(
                    viewerRole = viewerRole,
                    viewerName = listOfNotNull(session?.names, session?.lastNames).filter { it.isNotBlank() }.joinToString(" "),
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable(
                route = Screen.Attendance.route,
                arguments =
                    listOf(
                        navArgument("viewerRole") { type = NavType.StringType },
                        navArgument("viewerName") { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val viewerRole = session?.role ?: return@composable
                if (!mayOpen(Screen.Attendance.route)) return@composable
                AttendanceScreen(
                    viewerRole = viewerRole,
                    viewerName = listOfNotNull(session?.names, session?.lastNames).filter { it.isNotBlank() }.joinToString(" "),
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable(
                route = Screen.Convocations.route,
                arguments =
                    listOf(
                        navArgument("viewerRole") { type = NavType.StringType },
                        navArgument("viewerName") { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val viewerRole = session?.role ?: return@composable
                if (!mayOpen(Screen.Convocations.route)) return@composable
                var showLocal by rememberSaveable { mutableStateOf(false) }
                if ((viewerRole == UserRole.PLAYER || viewerRole == UserRole.PARENT) && !showLocal) {
                    SharedCallupInbox(
                        viewerRole, onBack = { navController.popBackStack() },
                        onOpenLocal = { showLocal = true },
                    )
                    return@composable
                }
                ConvocationScreen(
                    viewerRole = viewerRole,
                    viewerName = listOfNotNull(session?.names, session?.lastNames).filter { it.isNotBlank() }.joinToString(" "),
                    onBackClick = { if (showLocal) showLocal = false else navController.popBackStack() },
                    onLineupClick = { convocationId ->
                        navController.navigate(
                            Screen.TacticalLineup.createRoute(viewerRole.code, convocationId)
                        )
                    },
                )
            }

            composable(
                route = Screen.TacticalLineup.route,
                arguments =
                    listOf(
                        navArgument("viewerRole") { type = NavType.StringType },
                        navArgument("convocationId") { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val viewerRole = session?.role ?: return@composable
                if (!mayOpen(Screen.TacticalLineup.route)) return@composable
                TacticalLineupScreen(
                    viewerRole = viewerRole,
                    convocationId = backStackEntry.arguments?.getString("convocationId"),
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable(
                route = Screen.EventCatalog.route,
                arguments = listOf(navArgument("viewerRole") { type = NavType.StringType }),
            ) { backStackEntry ->
                val viewerRole = session?.role ?: return@composable
                if (!mayOpen(Screen.EventCatalog.route)) return@composable
                EventCatalogScreen(
                    viewerRole = viewerRole,
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable(
                route = Screen.Home.route,
                arguments =
                    listOf(
                        navArgument("roleCode") { type = NavType.StringType },
                        navArgument("userName") { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val userProfile = session ?: return@composable
                val userRole = userProfile.role

                HomeScreen(
                    userProfile = userProfile,
                    onAcademiesClick = { navController.navigate(Screen.Academies.route) },
                    onPlayerProfileClick = {
                        navController.navigate(
                            Screen.PlayerProfile.createRoute(userRole.code, userProfile.names)
                        )
                    },
                    onTrainingPlannerClick = {
                        navController.navigate(
                            Screen.TrainingPlanner.createRoute(userRole.code, userProfile.names)
                        )
                    },
                    onMonthlyFeesClick = {
                        navController.navigate(
                            Screen.MonthlyFees.createRoute(userRole.code, userProfile.names)
                        )
                    },
                    onAttendanceClick = {
                        navController.navigate(
                            Screen.Attendance.createRoute(userRole.code, userProfile.names)
                        )
                    },
                    onConvocationsClick = {
                        navController.navigate(
                            Screen.Convocations.createRoute(userRole.code, userProfile.names)
                        )
                    },
                    onTacticalLineupClick = {
                        navController.navigate(Screen.TacticalLineup.createRoute(userRole.code, "none"))
                    },
                    onEventCatalogClick = {
                        navController.navigate(Screen.EventCatalog.createRoute(userRole.code))
                    },
                    onTryoutsClick = { navController.navigate(Screen.Tryouts.route) },
                    onStatisticsClick = { navController.navigate(Screen.Statistics.route) },
                    onLiveMatchesClick = { navController.navigate(Screen.LiveMatches.route) },
                    onClubAccessClick = { navController.navigate(Screen.ClubAccess.route) },
                    onAccountClick = { navController.navigate(Screen.AccountSecurity.route) },
                    onLogoutClick = {
                        sessionViewModel.signOut()
                        navController.navigate(Screen.Login.route) { popUpTo(0) { inclusive = true } }
                    },
                )
            }
        }

        if (showTabs) {
            SportProBottomBar(tabs, route) { tab ->
                if (tab.route != route && mayOpen(tab.route)) {
                    if (tab.route == Screen.Home.route) {
                        navController.popBackStack(Screen.Home.route, inclusive = false)
                    } else {
                        navController.navigate(tab.destination) {
                            popUpTo(Screen.Home.route)
                            launchSingleTop = true
                        }
                    }
                }
            }
        }
    }
}
