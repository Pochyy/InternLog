package com.internlog.app.data

class InMemorySessionStore(initial: String? = null) : SessionStore {
    var token: String? = initial

    override suspend fun readToken(): String? = token

    override suspend fun writeToken(token: String?) {
        this.token = token
    }
}
