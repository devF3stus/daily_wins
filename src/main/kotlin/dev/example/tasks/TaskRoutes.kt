package dev.example.tasks

import com.mongodb.client.model.Filters.and
import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Filters.exists
import com.mongodb.client.model.Filters.lte
import com.mongodb.client.model.Filters.or
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.Updates.combine
import com.mongodb.client.model.Updates.set
import com.mongodb.client.model.Updates.unset
import com.mongodb.kotlin.client.coroutine.MongoCollection
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.Serializable
import org.bson.Document
import org.bson.conversions.Bson
import org.bson.types.ObjectId
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date

@Serializable
private data class CreateTaskRequest(
    val title: String,
    val notes: String? = null,
    val dueAt: String? = null,
    val priority: String = "NORMAL",
)

@Serializable
private data class UpdateTaskRequest(
    val title: String? = null,
    val notes: String? = null,
    val dueAt: String? = null,
    val priority: String? = null,
)

@Serializable
private data class TaskResponse(
    val id: String,
    val title: String,
    val notes: String? = null,
    val dueAt: String? = null,
    val priority: String,
    val status: String,
    val createdAt: String,
    val completedAt: String? = null,
)

@Serializable
private data class ApiError(val error: String)

fun Route.taskRoutes(collection: MongoCollection<Document>) {
    route("/tasks") {
        post {
            val userId = call.principal<JWTPrincipal>()!!.payload.subject
            val request = try {
                call.receive<CreateTaskRequest>()
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiError("Send a valid JSON task."))
                return@post
            }

            val title = request.title.trim()
            if (title.isEmpty()) {
                call.respond(HttpStatusCode.BadRequest, ApiError("Task title cannot be empty."))
                return@post
            }

            val priority = try {
                TaskPriority.valueOf(request.priority.uppercase())
            } catch (_: IllegalArgumentException) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiError("Priority must be LOW, NORMAL, or HIGH."),
                )
                return@post
            }

            val dueAt = try {
                request.dueAt?.let { Date.from(Instant.parse(it)) }
            } catch (_: Exception) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiError("dueAt must be an ISO-8601 date-time, such as 2026-11-30T15:00:00Z."),
                )
                return@post
            }

            val createdAt = Date()
            val document = Document("_id", ObjectId())
                .append("userId", userId)
                .append("title", title)
                .append("priority", priority.name)
                .append("status", TaskStatus.PENDING.name)
                .append("createdAt", createdAt)

            request.notes?.trim()?.takeIf(String::isNotEmpty)?.let { document.append("notes", it) }
            dueAt?.let { document.append("dueAt", it) }

            collection.insertOne(document)
            call.respond(HttpStatusCode.Created, document.toTaskResponse())
        }

        get {
            val userId = call.principal<JWTPrincipal>()!!.payload.subject
            val owner = eq("userId", userId)
            val view = call.request.queryParameters["view"]?.lowercase() ?: "all"
            val filter = when (view) {
                "all" -> owner
                "pending" -> and(owner, eq("status", TaskStatus.PENDING.name))
                "achievements" -> and(owner, eq("status", TaskStatus.COMPLETED.name))
                "urgent" -> {
                    val dueWithin24Hours = and(
                        exists("dueAt"),
                        lte("dueAt", Date.from(Instant.now().plus(24, ChronoUnit.HOURS))),
                    )
                    and(
                        owner,
                        eq("status", TaskStatus.PENDING.name),
                        or(eq("priority", TaskPriority.HIGH.name), dueWithin24Hours),
                    )
                }
                else -> {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ApiError("view must be all, pending, achievements, or urgent."),
                    )
                    return@get
                }
            }

            val tasks = collection.find(filter)
                .sort(Sorts.descending("createdAt"))
                .toList()
                .map(Document::toTaskResponse)

            call.respond(tasks)
        }

        patch("/{id}") {
            val userId = call.principal<JWTPrincipal>()!!.payload.subject
            val id = call.parameters["id"]
            if (id == null || !ObjectId.isValid(id)) {
                call.respond(HttpStatusCode.BadRequest, ApiError("Task id is invalid."))
                return@patch
            }

            val request = try {
                call.receive<UpdateTaskRequest>()
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ApiError("Send valid JSON task fields."))
                return@patch
            }

            val updates = mutableListOf<Bson>()

            request.title?.let {
                val title = it.trim()
                if (title.isEmpty()) {
                    call.respond(HttpStatusCode.BadRequest, ApiError("Task title cannot be empty."))
                    return@patch
                }
                updates.add(set("title", title))
            }

            request.notes?.let {
                val notes = it.trim()
                updates.add(if (notes.isEmpty()) unset("notes") else set("notes", notes))
            }

            request.dueAt?.let {
                if (it.isBlank()) {
                    updates.add(unset("dueAt"))
                } else {
                    val dueAt = try {
                        Date.from(Instant.parse(it))
                    } catch (_: Exception) {
                        call.respond(
                            HttpStatusCode.BadRequest,
                            ApiError("dueAt must be an ISO-8601 date-time, or an empty string to clear it."),
                        )
                        return@patch
                    }
                    updates.add(set("dueAt", dueAt))
                }
            }

            request.priority?.let {
                val priority = try {
                    TaskPriority.valueOf(it.uppercase())
                } catch (_: IllegalArgumentException) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ApiError("Priority must be LOW, NORMAL, or HIGH."),
                    )
                    return@patch
                }
                updates.add(set("priority", priority.name))
            }

            if (updates.isEmpty()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiError("Provide at least one field to update."),
                )
                return@patch
            }

            val objectId = ObjectId(id)
            val ownerFilter = and(eq("_id", objectId), eq("userId", userId))
            val result = collection.updateOne(ownerFilter, combine(updates))
            if (result.matchedCount == 0L) {
                call.respond(HttpStatusCode.NotFound, ApiError("Task was not found."))
                return@patch
            }

            val updatedTask = collection.find(ownerFilter).firstOrNull()
            if (updatedTask == null) {
                call.respond(HttpStatusCode.NotFound, ApiError("Task was not found."))
            } else {
                call.respond(updatedTask.toTaskResponse())
            }
        }

        patch("/{id}/complete") {
            val userId = call.principal<JWTPrincipal>()!!.payload.subject
            val id = call.parameters["id"]
            if (id == null || !ObjectId.isValid(id)) {
                call.respond(HttpStatusCode.BadRequest, ApiError("Task id is invalid."))
                return@patch
            }

            val objectId = ObjectId(id)
            val ownerFilter = and(eq("_id", objectId), eq("userId", userId))
            val result = collection.updateOne(
                ownerFilter,
                combine(
                    set("status", TaskStatus.COMPLETED.name),
                    set("completedAt", Date()),
                ),
            )

            if (result.matchedCount == 0L) {
                call.respond(HttpStatusCode.NotFound, ApiError("Task was not found."))
                return@patch
            }

            val completedTask = collection.find(ownerFilter).firstOrNull()
            if (completedTask == null) {
                call.respond(HttpStatusCode.NotFound, ApiError("Task was not found."))
            } else {
                call.respond(completedTask.toTaskResponse())
            }
        }

        delete("/{id}") {
            val userId = call.principal<JWTPrincipal>()!!.payload.subject
            val id = call.parameters["id"]
            if (id == null || !ObjectId.isValid(id)) {
                call.respond(HttpStatusCode.BadRequest, ApiError("Task id is invalid."))
                return@delete
            }

            val ownerFilter = and(eq("_id", ObjectId(id)), eq("userId", userId))
            val result = collection.deleteOne(ownerFilter)
            if (result.deletedCount == 0L) {
                call.respond(HttpStatusCode.NotFound, ApiError("Task was not found."))
            } else {
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

private fun Document.toTaskResponse() = TaskResponse(
    id = getObjectId("_id").toHexString(),
    title = getString("title"),
    notes = getString("notes"),
    dueAt = getDate("dueAt")?.toInstant()?.toString(),
    priority = getString("priority"),
    status = getString("status"),
    createdAt = getDate("createdAt").toInstant().toString(),
    completedAt = getDate("completedAt")?.toInstant()?.toString(),
)
