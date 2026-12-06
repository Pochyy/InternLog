package com.internlog.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.internlog.app.AppContainer
import com.internlog.app.ui.appViewModelFactory
import com.internlog.app.ui.auth.ForgotPasswordScreen
import com.internlog.app.ui.auth.LoginScreen
import com.internlog.app.ui.auth.RegisterScreen
import com.internlog.app.ui.auth.ResetPasswordScreen
import com.internlog.app.ui.dashboard.DashboardScreen

@Composable
fun InternLogNavHost(
    container: AppContainer,
    startDestination: String
) {
    val navController = rememberNavController()
    val factory = remember(container) { appViewModelFactory(container) }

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
                    navController.navigate(Routes.DASHBOARD) {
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
                    navController.navigate(Routes.DASHBOARD) {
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

        composable(Routes.DASHBOARD) {
            DashboardScreen(
                factory = factory,
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}
