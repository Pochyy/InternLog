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
import com.internlog.app.ui.journals.JournalEditorViewModel
import com.internlog.app.ui.journals.JournalsViewModel
import com.internlog.app.ui.profile.ProfileViewModel
import com.internlog.app.ui.reports.ReportDetailViewModel
import com.internlog.app.ui.reports.ReportsViewModel
import com.internlog.app.ui.setup.OjtSetupViewModel
import com.internlog.app.ui.timelogs.TimeLogsViewModel

/**
 * One factory for every ViewModel so screens never construct repositories themselves.
 */
fun appViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { LoginViewModel(container.authRepository) }
    initializer { RegisterViewModel(container.authRepository) }
    initializer { ForgotPasswordViewModel(container.authRepository) }
    initializer { ResetPasswordViewModel(container.authRepository) }
    initializer { DashboardViewModel(container.authRepository, container.logRepository) }
    initializer { OjtSetupViewModel(container.profileRepository) }
    initializer { TimeLogsViewModel(container.logRepository) }
    initializer { JournalsViewModel(container.journalRepository) }
    initializer { JournalEditorViewModel(container.journalRepository) }
    initializer { ProfileViewModel(container.authRepository, container.profileRepository) }
    initializer { ReportsViewModel(container.reportRepository) }
    initializer { ReportDetailViewModel(container.reportRepository, container.reportPdfStore) }
}
