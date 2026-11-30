package dev.example.dailywins

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class StreakSummary(
    val currentStreak: Int,
    val longestStreak: Int,
    val todayCompleted: Boolean,
    val lastCompletedDate: String?,
    val timeZone: String,
)

object StreakApi {
    private const val BASE_URL = "http://127.0.0.1:8080"

    suspend fun getStreak(token: String): StreakSummary = withContext(Dispatchers.IO) {
        val connection = (URL("$BASE_URL/streak").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
        }

        try {
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(body) }.getOrElse {
                throw IllegalStateException("The server returned an unreadable streak response.")
            }
            if (statusCode !in 200..299) {
                throw IllegalStateException(json.optString("error", "Could not load your streak."))
            }
            StreakSummary(
                currentStreak = json.optInt("currentStreak"),
                longestStreak = json.optInt("longestStreak"),
                todayCompleted = json.optBoolean("todayCompleted"),
                lastCompletedDate = json.optString("lastCompletedDate").takeIf(String::isNotBlank),
                timeZone = json.optString("timeZone", "Africa/Nairobi"),
            )
        } finally {
            connection.disconnect()
        }
    }
}
