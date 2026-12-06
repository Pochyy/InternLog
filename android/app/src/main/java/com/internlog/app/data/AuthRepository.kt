package com.internlog.app.data

class AuthRepository(
    private val api: ApiService,
    private val sessionManager: SessionManager
) {
    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): Result<AuthData> = safeApiCall {
        api.register(
            RegisterRequest(
                fullName = fullName.trim(),
                email = email.trim().lowercase(),
                password = password,
                confirmPassword = confirmPassword
            )
        )
    }.mapSuspend { envelope ->
        val data = envelope.requireData()
        sessionManager.save(data.token)
        data
    }

    suspend fun login(email: String, password: String): Result<AuthData> = safeApiCall {
        api.login(LoginRequest(email = email.trim().lowercase(), password = password))
    }.mapSuspend { envelope ->
        val data = envelope.requireData()
        sessionManager.save(data.token)
        data
    }

    suspend fun signInWithGoogle(idToken: String): Result<AuthData> = safeApiCall {
        api.googleSignIn(GoogleSignInRequest(idToken = idToken))
    }.mapSuspend { envelope ->
        val data = envelope.requireData()
        sessionManager.save(data.token)
        data
    }

    suspend fun signInWithGoogleCode(code: String, state: String): Result<AuthData> = safeApiCall {
        api.googleSignIn(GoogleSignInRequest(code = code, state = state))
    }.mapSuspend { envelope ->
        val data = envelope.requireData()
        sessionManager.save(data.token)
        data
    }

    suspend fun googleUrl(): Result<GoogleUrlData> =
        safeApiCall { api.googleUrl() }.mapSuspend { it.requireData() }

    suspend fun me(): Result<MeData> =
        safeApiCall { api.me() }.mapSuspend { it.requireData() }

    suspend fun logout(): Result<String?> {
        val result = safeApiCall { api.logout() }
        sessionManager.clear()
        return result.map { it.message }
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Result<String?> = safeApiCall {
        api.changePassword(
            ChangePasswordRequest(
                currentPassword = currentPassword,
                newPassword = newPassword,
                confirmPassword = confirmPassword
            )
        )
    }.mapSuspend { envelope ->
        val rotated = envelope.requireData().token
        sessionManager.save(rotated)
        envelope.message
    }

    suspend fun forgotPassword(email: String): Result<ForgotPasswordData> = safeApiCall {
        api.forgotPassword(ForgotPasswordRequest(email = email.trim().lowercase()))
    }.mapSuspend { it.requireData() }

    suspend fun verifyResetToken(token: String): Result<ResetTokenData> = safeApiCall {
        api.verifyResetToken(token.trim())
    }.mapSuspend { it.requireData() }

    suspend fun resetPassword(
        token: String,
        newPassword: String,
        confirmPassword: String
    ): Result<String?> = safeApiCall {
        api.resetPassword(
            ResetPasswordRequest(
                token = token.trim(),
                newPassword = newPassword,
                confirmPassword = confirmPassword
            )
        )
    }.mapSuspend { it.message }
}
