package dev.example.dailywins

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AuthSession(
    val accessToken: String,
    val email: String,
)

class AuthApiException(message: String) : Exception(message)

object AuthApi {
    private const val BASE_URL = BuildConfig.BASE_URL

    suspend fun signIn(email: String, password: String): AuthSession =
        send("login", JSONObject().put("email", email).put("password", password))

    suspend fun register(displayName: String, email: String, password: String): AuthSession =
        send(
            "register",
            JSONObject()
                .put("displayName", displayName)
                .put("email", email)
                .put("password", password),
        )

    private suspend fun send(path: String, body: JSONObject): AuthSession = withContext(Dispatchers.IO) {
        val connection = (URL("$BASE_URL/auth/$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }

        try {
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
            }

            val statusCode = connection.responseCode
            val responseText = (if (statusCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            if (statusCode !in 200..299) {
                val errorMessage = runCatching {
                    JSONObject(responseText).optString("error").takeIf(String::isNotBlank)
                }.getOrNull()
                throw AuthApiException(
                    errorMessage ?: if (path == "login" && statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                        "Invalid email or password"
                    } else {
                        "The server returned an invalid error response (HTTP $statusCode)."
                    },
                )
            }

            val response = try {
                if (responseText.isBlank()) JSONObject() else JSONObject(responseText)
            } catch (_: Exception) {
                throw AuthApiException("The server returned an invalid response.")
            }

            val token = response.optString("accessToken")
            if (token.isBlank()) throw AuthApiException("The server response did not include a sign-in token.")
            AuthSession(token, response.optString("email", ""))
        } finally {
            connection.disconnect()
        }
    }
}
