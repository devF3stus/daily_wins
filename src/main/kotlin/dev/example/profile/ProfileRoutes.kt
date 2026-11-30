package dev.example.profile

import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Updates.combine
import com.mongodb.client.model.Updates.set
import com.mongodb.kotlin.client.coroutine.MongoCollection
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.Serializable
import org.bson.Document
import org.bson.conversions.Bson
import org.bson.types.ObjectId
import java.time.DateTimeException
import java.time.ZoneId

@Serializable
data class ProfileResponse(
    val userId: String,
    val email: String,
    val displayName: String,
    val vision: String,
    val mission: String,
    val encouragementStyle: String,
    val timeZone: String,
)

@Serializable
private data class UpdateProfileRequest(
    val displayName: String? = null,
    val vision: String? = null,
    val mission: String? = null,
    val encouragementStyle: String? = null,
    val timeZone: String? = null,
)

@Serializable
private data class ProfileError(val error: String)

fun Route.profileRoutes(users: MongoCollection<Document>) {
    get("/profile") {
        val userId = call.currentUserIdOrNull()
        if (userId == null) {
            call.respond(HttpStatusCode.Unauthorized, ProfileError("Sign in to view your profile."))
            return@get
        }

        val user = users.find(eq("_id", userId)).firstOrNull()
        if (user == null) {
            call.respond(HttpStatusCode.NotFound, ProfileError("Profile was not found."))
        } else {
            call.respond(user.toProfileResponse())
        }
    }

    patch("/profile") {
        val userId = call.currentUserIdOrNull()
        if (userId == null) {
            call.respond(HttpStatusCode.Unauthorized, ProfileError("Sign in to edit your profile."))
            return@patch
        }

        val request = try {
            call.receive<UpdateProfileRequest>()
        } catch (_: Exception) {
            call.respond(HttpStatusCode.BadRequest, ProfileError("Send valid JSON profile fields."))
            return@patch
        }

        val updates = mutableListOf<Bson>()
        request.displayName?.let {
            val displayName = it.trim()
            if (displayName.isEmpty() || displayName.length > 80) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ProfileError("Display name must be between 1 and 80 characters."),
                )
                return@patch
            }
            updates.add(set("displayName", displayName))
        }

        for ((fieldName, value) in listOf("vision" to request.vision, "mission" to request.mission)) {
            value?.let {
                if (it.length > 1000) {
                    call.respond(HttpStatusCode.BadRequest, ProfileError("Vision and mission are limited to 1000 characters."))
                    return@patch
                }
                updates.add(set(fieldName, it.trim()))
            }
        }

        request.encouragementStyle?.let {
            val style = it.trim()
            if (style.isEmpty() || style.length > 80) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ProfileError("Encouragement style must be between 1 and 80 characters."),
                )
                return@patch
            }
            updates.add(set("encouragementStyle", style))
        }

        request.timeZone?.let {
            val timeZone = try {
                ZoneId.of(it).id
            } catch (_: DateTimeException) {
                call.respond(HttpStatusCode.BadRequest, ProfileError("timeZone must be a valid IANA time zone."))
                return@patch
            }
            updates.add(set("timeZone", timeZone))
        }

        if (updates.isEmpty()) {
            call.respond(HttpStatusCode.BadRequest, ProfileError("Provide at least one profile field to update."))
            return@patch
        }

        val result = users.updateOne(eq("_id", userId), combine(updates))
        if (result.matchedCount == 0L) {
            call.respond(HttpStatusCode.NotFound, ProfileError("Profile was not found."))
            return@patch
        }

        val updatedUser = users.find(eq("_id", userId)).firstOrNull()
        if (updatedUser == null) {
            call.respond(HttpStatusCode.NotFound, ProfileError("Profile was not found."))
        } else {
            call.respond(updatedUser.toProfileResponse())
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.currentUserIdOrNull(): ObjectId? {
    val subject = principal<JWTPrincipal>()?.payload?.subject ?: return null
    return if (ObjectId.isValid(subject)) ObjectId(subject) else null
}

private fun Document.toProfileResponse() = ProfileResponse(
    userId = getObjectId("_id").toHexString(),
    email = getString("email"),
    displayName = getString("displayName"),
    vision = getString("vision") ?: "",
    mission = getString("mission") ?: "",
    encouragementStyle = getString("encouragementStyle") ?: "CHEERFUL",
    timeZone = getString("timeZone") ?: "Africa/Nairobi",
)
