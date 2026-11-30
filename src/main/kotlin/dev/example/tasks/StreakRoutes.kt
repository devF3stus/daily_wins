package dev.example.tasks

import com.mongodb.client.model.Filters.and
import com.mongodb.client.model.Filters.eq
import com.mongodb.kotlin.client.coroutine.MongoCollection
import io.ktor.server.application.call
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.Serializable
import org.bson.Document
import org.bson.types.ObjectId
import java.time.LocalDate
import java.time.ZoneId

private val defaultStreakTimeZone = ZoneId.of("Africa/Nairobi")

@Serializable
private data class StreakResponse(
    val currentStreak: Int,
    val longestStreak: Int,
    val todayCompleted: Boolean,
    val lastCompletedDate: String?,
    val timeZone: String,
)

fun Route.streakRoute(
    collection: MongoCollection<Document>,
    users: MongoCollection<Document>,
) {
    get("/streak") {
        val userId = call.principal<JWTPrincipal>()!!.payload.subject
        val user = users.find(eq("_id", ObjectId(userId))).firstOrNull()
        val timeZone = user?.getString("timeZone")
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: defaultStreakTimeZone

        val completedDates = collection.find(
            and(
                eq("userId", userId),
                eq("status", TaskStatus.COMPLETED.name),
            ),
        )
            .projection(Document("completedAt", 1))
            .toList()
            .mapNotNull { task ->
                task.getDate("completedAt")
                    ?.toInstant()
                    ?.atZone(timeZone)
                    ?.toLocalDate()
            }
            .toSet()

        val today = LocalDate.now(timeZone)
        val todayCompleted = today in completedDates
        var currentDay = if (todayCompleted) today else today.minusDays(1)
        var currentStreak = 0

        while (currentDay in completedDates) {
            currentStreak += 1
            currentDay = currentDay.minusDays(1)
        }

        val sortedDates = completedDates.sorted()
        var longestStreak = 0
        var runningStreak = 0
        var previousDate: LocalDate? = null

        for (date in sortedDates) {
            runningStreak = if (previousDate?.plusDays(1) == date) {
                runningStreak + 1
            } else {
                1
            }
            longestStreak = maxOf(longestStreak, runningStreak)
            previousDate = date
        }

        call.respond(
            StreakResponse(
                currentStreak = currentStreak,
                longestStreak = longestStreak,
                todayCompleted = todayCompleted,
                lastCompletedDate = sortedDates.lastOrNull()?.toString(),
                timeZone = timeZone.id,
            ),
        )
    }
}
