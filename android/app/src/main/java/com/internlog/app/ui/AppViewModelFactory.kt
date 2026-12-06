package com.internlog.app.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.internlog.app.AppContainer
import com.internlog.app.ui.auth.ForgotPasswordViewModel
import com.internlog.app.ui.auth.LoginViewModel
import com.internlog.app.ui.auth.RegisterViewModel
import com.internlog.app.ui.auth.ResetPasswordViewModel
import com.internlog.app.ui.dashboard.DashboardViewModel

/**
 * One factory for every ViewModel so screens never construct repositories themselves.
 */
fun appViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { LoginViewModel(container.authRepository) }
    initializer { RegisterViewModel(container.authRepository) }
    initializer { ForgotPasswordViewModel(container.authRepository) }
    initializer { ResetPasswordViewModel(container.authRepository) }
    initializer { DashboardViewModel(container.authRepository, container.logRepository) }
}
