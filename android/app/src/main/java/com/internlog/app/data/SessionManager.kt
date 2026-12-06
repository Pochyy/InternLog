package com.internlog.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

class SessionManager(
    private val store: SessionStore,
    private val scope: CoroutineScope
) {
    @Volatile
    var currentToken: String? = null
        private set

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired: SharedFlow<Unit> = _sessionExpired

    suspend fun load() {
        currentToken = store.readToken()
    }

    suspend fun save(token: String) {
        currentToken = token
        store.writeToken(token)
    }

    suspend fun clear() {
        currentToken = null
        store.writeToken(null)
    }

    fun onUnauthorized() {
        scope.launch {
            clear()
            _sessionExpired.tryEmit(Unit)
        }
    }
}
