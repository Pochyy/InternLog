package com.internlog.app.data

import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

private val PUBLIC_PATHS = listOf(
    "auth/login",
    "auth/register",
    "auth/forgot-password",
    "auth/verify-reset-token",
    "auth/reset-password",
    "auth/google",
    "auth/google/url"
)

private fun isPublicPath(encodedPath: String): Boolean =
    PUBLIC_PATHS.any { encodedPath.endsWith(it) }

/**
 * Attaches the stored JWT to authenticated requests only.
 */
class AuthInterceptor(private val tokenProvider: () -> String?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (isPublicPath(request.url.encodedPath)) {
            return chain.proceed(request)
        }

        val token = tokenProvider()
        if (token.isNullOrBlank()) {
            return chain.proceed(request)
        }

        return chain.proceed(
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        )
    }
}

/**
 * Clears the session once when an authenticated request is rejected.
 */
class UnauthorizedInterceptor(private val onUnauthorized: (String) -> Unit) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)

        if (
            response.code == 401 &&
            request.header("Authorization") != null &&
            !isPublicPath(request.url.encodedPath)
        ) {
            onUnauthorized(request.header("Authorization")!!.removePrefix("Bearer "))
        }

        return response
    }
}

/**
 * Debug-only logging: method, path, and status. Never headers, bodies, or query strings.
 */
class SafeLoggingInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        println("[api] ${request.method} ${request.url.encodedPath} -> ${response.code}")
        return response
    }
}

object ApiClient {
    fun create(
        baseUrl: String,
        tokenProvider: () -> String?,
        onUnauthorized: (String) -> Unit,
        logRequests: Boolean
    ): ApiService {
        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

        val clientBuilder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(tokenProvider))
            .addInterceptor(UnauthorizedInterceptor(onUnauthorized))

        if (logRequests) {
            clientBuilder.addInterceptor(SafeLoggingInterceptor())
        }

        return Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
            .client(clientBuilder.build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiService::class.java)
    }
}
