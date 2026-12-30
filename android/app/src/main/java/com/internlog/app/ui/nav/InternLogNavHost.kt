package com.internlog.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.internlog.app.AppContainer
import com.internlog.app.ui.appViewModelFactory
import com.internlog.app.ui.auth.ForgotPasswordScreen
import com.internlog.app.ui.auth.AccountSecurityScreen
import com.internlog.app.ui.auth.LoginScreen
import com.internlog.app.ui.auth.RegisterScreen
import com.internlog.app.ui.auth.ResetPasswordScreen
import com.internlog.app.ui.components.AuthenticatedScaffold
import com.internlog.app.ui.dashboard.DashboardScreen
import com.internlog.app.ui.journals.JournalEditorScreen
import com.internlog.app.ui.journals.JournalsScreen
import com.internlog.app.ui.profile.ProfileScreen
import com.internlog.app.ui.reports.ReportDetailScreen
import com.internlog.app.ui.reports.ReportsScreen
import com.internlog.app.ui.setup.OjtSetupScreen
import com.internlog.app.ui.timelogs.TimeLogsScreen
import kotlinx.coroutines.launch

@Composable
fun InternLogNavHost(
    container: AppContainer,
    startDestination: String
) {
    val navController = rememberNavController()
    val factory = remember(container) { appViewModelFactory(container) }
    val scope = rememberCoroutineScope()

    val onLogout: () -> Unit = {
        scope.launch {
            container.authRepository.logout()
            navController.navigate(Routes.LOGIN) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val openTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(container.sessionManager) {
        container.sessionManager.sessionExpired.collect {
            navController.navigate(Routes.LOGIN) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.LOGIN) {
            LoginScreen(
                factory = factory,
                onLoggedIn = {
                    navController.navigate(if (container.sessionManager.needsVerification) Routes.ACCOUNT_SECURITY else Routes.DASHBOARD) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onRegister = { navController.navigate(Routes.REGISTER) },
                onForgotPassword = { navController.navigate(Routes.FORGOT_PASSWORD) }
            )
        }

        composable(Routes.REGISTER) {
            RegisterScreen(
                factory = factory,
                onRegistered = {
                    navController.navigate(if (container.sessionManager.needsVerification) Routes.ACCOUNT_SECURITY else Routes.DASHBOARD) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBackToLogin = { navController.popBackStack() }
            )
        }

        composable(Routes.FORGOT_PASSWORD) {
            ForgotPasswordScreen(
                factory = factory,
                onResetNow = { token -> navController.navigate(Routes.resetPassword(token)) },
                onBackToLogin = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.RESET_PASSWORD,
            arguments = listOf(
                navArgument("token") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { entry ->
            ResetPasswordScreen(
                factory = factory,
                initialToken = entry.arguments?.getString("token").orEmpty(),
                onResetComplete = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBackToLogin = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ACCOUNT_SECURITY) {
            AccountSecurityScreen(container.authRepository,
                onVerified = { navController.navigate(Routes.DASHBOARD) { popUpTo(0) { inclusive = true } } },
                onLogout = onLogout)
        }

        composable(Routes.DASHBOARD) {
            AuthenticatedScaffold(
                title = "Dashboard",
                currentRoute = Routes.DASHBOARD,
                onNavigate = openTab,
                onLogout = onLogout
            ) { padding ->
                DashboardScreen(
                    factory = factory,
                    contentPadding = padding,
                    onOpenOjtSetup = { navController.navigate(Routes.OJT_SETUP) }
                )
            }
        }

        composable(Routes.TIME_LOGS) {
            AuthenticatedScaffold(
                title = "Time Logs",
                currentRoute = Routes.TIME_LOGS,
                onNavigate = openTab,
                onLogout = onLogout
            ) { padding ->
                TimeLogsScreen(
                    factory = factory,
                    contentPadding = padding,
                    onOpenOjtSetup = { navController.navigate(Routes.OJT_SETUP) }
                )
            }
        }

        composable(Routes.OJT_SETUP) {
            OjtSetupScreen(
                factory = factory,
                onSaved = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.JOURNALS) {
            AuthenticatedScaffold(
                title = "Journals",
                currentRoute = Routes.JOURNALS,
                onNavigate = openTab,
                onLogout = onLogout
            ) { padding ->
                JournalsScreen(
                    factory = factory,
                    contentPadding = padding,
                    onNewEntry = { navController.navigate(Routes.journalEditor()) },
                    onEditEntry = { journalId ->
                        navController.navigate(Routes.journalEditor(journalId))
                    }
                )
            }
        }

        composable(Routes.REPORTS) {
            AuthenticatedScaffold(
                title = "Reports",
                currentRoute = Routes.REPORTS,
                onNavigate = openTab,
                onLogout = onLogout
            ) { padding ->
                ReportsScreen(
                    factory = factory,
                    contentPadding = padding,
                    onOpenWeek = { weekStart ->
                        navController.navigate(Routes.reportDetail(weekStart))
                    }
                )
            }
        }

        composable(
            route = Routes.REPORT_DETAIL,
            arguments = listOf(navArgument("weekStart") { type = NavType.StringType })
        ) { entry ->
            ReportDetailScreen(
                factory = factory,
                weekStart = entry.arguments?.getString("weekStart").orEmpty(),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.PROFILE) {
            AuthenticatedScaffold(
                title = "Profile",
                currentRoute = Routes.PROFILE,
                onNavigate = openTab,
                onLogout = onLogout
            ) { padding ->
                ProfileScreen(
                    factory = factory,
                    contentPadding = padding,
                    onAccountSecurity = { navController.navigate(Routes.ACCOUNT_SECURITY) },
                    onLoggedOut = {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
        }

        composable(
            route = Routes.JOURNAL_EDITOR,
            arguments = listOf(
                navArgument("journalId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { entry ->
            JournalEditorScreen(
                factory = factory,
                journalId = entry.arguments?.getString("journalId")?.ifBlank { null },
                onSaved = { navController.popBackStack() },
                onDeleted = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
