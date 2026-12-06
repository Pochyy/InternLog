package com.internlog.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

interface SessionStore {
    suspend fun readToken(): String?
    suspend fun writeToken(token: String?)
}

private val Context.sessionDataStore by preferencesDataStore(name = "internlog_session")

class DataStoreSessionStore(private val context: Context) : SessionStore {
    override suspend fun readToken(): String? =
        context.sessionDataStore.data.first()[TOKEN_KEY]

    override suspend fun writeToken(token: String?) {
        context.sessionDataStore.edit { preferences ->
            if (token.isNullOrBlank()) {
                preferences.remove(TOKEN_KEY)
            } else {
                preferences[TOKEN_KEY] = token
            }
        }
    }

    private companion object {
        val TOKEN_KEY = stringPreferencesKey("jwt")
    }
}
