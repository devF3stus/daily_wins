package dev.example.dailywins

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class TaskItem(
    val id: String,
    val title: String,
    val notes: String?,
    val priority: String,
    val status: String,
    val dueAt: String?,
)

object TaskApi {
    private const val BASE_URL = "http://127.0.0.1:8080"

    suspend fun listTasks(token: String, view: String): List<TaskItem> = withContext(Dispatchers.IO) {
        val connection = open("/tasks?view=$view", token, "GET")
        try {
            val response = readResponse(connection)
            if (connection.responseCode !in 200..299) throw apiError(response)
            val json = JSONArray(response)
            (0 until json.length()).map { index ->
                val task = json.getJSONObject(index)
                TaskItem(
                    id = task.getString("id"),
                    title = task.getString("title"),
                    notes = task.optString("notes").takeIf(String::isNotBlank),
                    priority = task.optString("priority", "NORMAL"),
                    status = task.optString("status", "PENDING"),
                    dueAt = task.optString("dueAt").takeIf(String::isNotBlank),
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun createTask(token: String, title: String, notes: String, priority: String): Unit = withContext(Dispatchers.IO) {
        val connection = open("/tasks", token, "POST").apply { doOutput = true }
        try {
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(
                    JSONObject()
                        .put("title", title)
                        .put("notes", notes)
                        .put("priority", priority)
                        .toString(),
                )
            }
            val response = readResponse(connection)
            if (connection.responseCode !in 200..299) throw apiError(response)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun completeTask(token: String, id: String): Unit = withContext(Dispatchers.IO) {
        val connection = open("/tasks/$id/complete", token, "PATCH")
        try {
            val response = readResponse(connection)
            if (connection.responseCode !in 200..299) throw apiError(response)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun updateTask(token: String, id: String, title: String, notes: String, priority: String): Unit =
        withContext(Dispatchers.IO) {
            val connection = open("/tasks/$id", token, "PATCH").apply { doOutput = true }
            try {
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(
                        JSONObject()
                            .put("title", title)
                            .put("notes", notes)
                            .put("priority", priority)
                            .toString(),
                    )
                }
                val response = readResponse(connection)
                if (connection.responseCode !in 200..299) throw apiError(response)
            } finally {
                connection.disconnect()
            }
        }

    suspend fun deleteTask(token: String, id: String): Unit = withContext(Dispatchers.IO) {
        val connection = open("/tasks/$id", token, "DELETE")
        try {
            val response = readResponse(connection)
            if (connection.responseCode !in 200..299) throw apiError(response)
        } finally {
            connection.disconnect()
        }
    }

    private fun open(path: String, token: String, method: String) =
        (URL("$BASE_URL$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
        }

    private fun readResponse(connection: HttpURLConnection): String {
        val statusCode = connection.responseCode
        val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    private fun apiError(response: String): IllegalStateException {
        val message = runCatching { JSONObject(response).optString("error") }.getOrNull()
        return IllegalStateException(message?.takeIf(String::isNotBlank) ?: "The task request failed.")
    }
}
