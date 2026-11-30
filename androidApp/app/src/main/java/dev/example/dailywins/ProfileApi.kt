package dev.example.dailywins

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UserProfile(
    val email: String,
    val displayName: String,
    val vision: String,
    val mission: String,
    val encouragementStyle: String,
    val timeZone: String,
)

object ProfileApi {
    private const val BASE_URL = "http://127.0.0.1:8080"

    suspend fun getProfile(token: String): UserProfile = withContext(Dispatchers.IO) {
        request(token, "GET")
    }

    suspend fun updateProfile(
        token: String,
        displayName: String,
        vision: String,
        mission: String,
        encouragementStyle: String,
    ): UserProfile = withContext(Dispatchers.IO) {
        request(
            token,
            "PATCH",
            JSONObject()
                .put("displayName", displayName)
                .put("vision", vision)
                .put("mission", mission)
                .put("encouragementStyle", encouragementStyle),
        )
    }

    private fun request(token: String, method: String, body: JSONObject? = null): UserProfile {
        val connection = (URL("$BASE_URL/profile").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }

        return try {
            if (body != null) {
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
            }
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val bodyText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(bodyText) }.getOrElse {
                throw IllegalStateException("The server returned an unreadable profile response.")
            }
            if (statusCode !in 200..299) {
                throw IllegalStateException(json.optString("error", "Could not load your profile."))
            }
            UserProfile(
                email = json.optString("email"),
                displayName = json.optString("displayName"),
                vision = json.optString("vision"),
                mission = json.optString("mission"),
                encouragementStyle = json.optString("encouragementStyle", "CHEERFUL"),
                timeZone = json.optString("timeZone", "Africa/Nairobi"),
            )
        } finally {
            connection.disconnect()
        }
    }
}
