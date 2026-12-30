package com.internlog.app.ui.nav

import android.net.Uri

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT_PASSWORD = "forgot_password"
    const val RESET_PASSWORD = "reset_password?token={token}"
    const val ACCOUNT_SECURITY = "account_security"
    const val DASHBOARD = "dashboard"
    const val OJT_SETUP = "ojt_setup"
    const val TIME_LOGS = "time_logs"
    const val JOURNALS = "journals"
    const val JOURNAL_EDITOR = "journal_editor?journalId={journalId}"
    const val PROFILE = "profile"
    const val REPORTS = "reports"
    const val REPORT_DETAIL = "report_detail/{weekStart}"

    fun resetPassword(token: String): String = "reset_password?token=${Uri.encode(token)}"

    fun journalEditor(journalId: String? = null): String =
        if (journalId.isNullOrBlank()) "journal_editor" else "journal_editor?journalId=$journalId"

    fun reportDetail(weekStart: String): String = "report_detail/$weekStart"
}
