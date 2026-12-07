package com.internlog.app.ui.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.internlog.app.BuildConfig

/**
 * Requests a Google ID token through Credential Manager.
 *
 * The Android OAuth client (package + SHA-1) authorizes this app, while the ID
 * token audience must be the public web client ID. The token is returned to the
 * caller and exchanged with the backend; it is never logged or persisted here.
 */
object GoogleSignInClient {
    suspend fun requestIdToken(activityContext: Context): Result<String> {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
            return Result.failure(
                IllegalStateException("Google sign-in is not configured for this build.")
            )
        }

        return try {
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()

            val response = CredentialManager.create(activityContext)
                .getCredential(activityContext, request)
            val credential = response.credential

            if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                return Result.failure(
                    IllegalStateException("Google returned an unexpected credential type.")
                )
            }

            Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        } catch (error: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Google sign-in was cancelled."))
        } catch (error: NoCredentialException) {
            Result.failure(
                IllegalStateException(
                    "No Google account is available on this device. Add one in Settings or use email and password."
                )
            )
        } catch (error: GetCredentialException) {
            Result.failure(
                IllegalStateException(error.errorMessage?.toString() ?: "Google sign-in could not start.")
            )
        } catch (error: GoogleIdTokenParsingException) {
            Result.failure(IllegalStateException("Google returned an unreadable credential."))
        } catch (error: Exception) {
            Result.failure(IllegalStateException(error.message ?: "Google sign-in failed."))
        }
    }
}
