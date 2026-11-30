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

object AuthApi {
    // USB port forwarding maps this phone-local address to the computer's port 8080.
    private const val BASE_URL = "http://127.0.0.1:8080"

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
            val response = if (responseText.isBlank()) JSONObject() else JSONObject(responseText)

            if (statusCode !in 200..299) {
                throw IllegalStateException(response.optString("error", "Could not sign in. Please try again."))
            }

            val token = response.optString("accessToken")
            if (token.isBlank()) throw IllegalStateException("The server response did not include a sign-in token.")
            AuthSession(token, response.optString("email", ""))
        } finally {
            connection.disconnect()
        }
    }
}
