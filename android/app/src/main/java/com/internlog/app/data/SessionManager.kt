package com.internlog.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

class SessionManager(
    private val store: SessionStore,
    private val scope: CoroutineScope
) {
    @Volatile
    var currentToken: String? = null
        private set

    @Volatile var needsVerification: Boolean = true
    private val mutex = kotlinx.coroutines.sync.Mutex()

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired: SharedFlow<Unit> = _sessionExpired

    suspend fun load() {
        currentToken = store.readToken()
    }

    suspend fun save(token: String, verified: Boolean = true) = mutex.withLock {
        store.writeToken(token)
        currentToken = token
        needsVerification = !verified
    }

    suspend fun clear() = mutex.withLock {
        store.writeToken(null)
        currentToken = null
        needsVerification = true
    }
    fun onUnauthorized(rejectedToken: String? = currentToken) {
        if (rejectedToken == null) return
        scope.launch {
            mutex.withLock {
                if (currentToken != rejectedToken) return@withLock
                store.writeToken(null)
                currentToken = null
                needsVerification = true
                _sessionExpired.tryEmit(Unit)
            }
        }
    }
}
