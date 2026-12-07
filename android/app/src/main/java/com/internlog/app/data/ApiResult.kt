package com.internlog.app.data

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response

class ApiException(message: String, val statusCode: Int? = null) : Exception(message)

private val errorJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

internal fun errorMessageFrom(response: Response<*>): String? {
    val raw = try {
        response.errorBody()?.string()
    } catch (error: Exception) {
        null
    } ?: return null

    if (raw.isBlank()) return null

    return try {
        errorJson.decodeFromString<ApiEnvelope<JsonElement>>(raw).message
    } catch (error: Exception) {
        null
    }
}

fun <T> ApiEnvelope<T>.requireData(): T =
    data ?: throw ApiException(message ?: "The server returned no data.")

suspend fun <T> safeApiCall(
    block: suspend () -> Response<ApiEnvelope<T>>
): Result<ApiEnvelope<T>> {
    return try {
        val response = block()
        val envelope = response.body()

        when {
            response.isSuccessful && envelope != null && envelope.success ->
                Result.success(envelope)

            response.isSuccessful && envelope != null ->
                Result.failure(
                    ApiException(
                        envelope.message ?: "The request was not accepted.",
                        response.code()
                    )
                )

            else -> Result.failure(
                ApiException(
                    errorMessageFrom(response) ?: "Request failed (${response.code()}).",
                    response.code()
                )
            )
        }
    } catch (error: IOException) {
        Result.failure(
            ApiException("Unable to reach the InternLog server. Check your connection.")
        )
    } catch (error: SerializationException) {
        Result.failure(ApiException("The server returned an unexpected response."))
    } catch (error: Exception) {
        Result.failure(
            ApiException(error.message ?: "Unexpected error while contacting the server.")
        )
    }
}

suspend fun safeBinaryCall(
    block: suspend () -> Response<ResponseBody>
): Result<ByteArray> = withContext(Dispatchers.IO) {
    try {
        val response = block()
        val body = response.body()

        if (response.isSuccessful && body != null) {
            val bytes = body.bytes()
            if (bytes.isEmpty()) {
                Result.failure(ApiException("The server returned an empty file."))
            } else {
                Result.success(bytes)
            }
        } else {
            Result.failure(
                ApiException(
                    errorMessageFrom(response) ?: "Download failed (${response.code()}).",
                    response.code()
                )
            )
        }
    } catch (error: IOException) {
        Result.failure(
            ApiException("Unable to reach the InternLog server. Check your connection.")
        )
    } catch (error: Exception) {
        Result.failure(ApiException(error.message ?: "Unable to download the file."))
    }
}

/**
 * Result.mapCatching for suspend transforms: repository side effects stay inside the
 * Result so callers never see thrown exceptions.
 */
suspend fun <T, R> Result<T>.mapSuspend(transform: suspend (T) -> R): Result<R> {
    if (isFailure) {
        return Result.failure(exceptionOrNull()!!)
    }

    return try {
        Result.success(transform(getOrThrow()))
    } catch (error: Exception) {
        Result.failure(error)
    }
}
