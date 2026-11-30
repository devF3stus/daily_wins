package dev.example.tasks

import java.util.Date

enum class TaskPriority {
    LOW,
    NORMAL,
    HIGH,
}

enum class TaskStatus {
    PENDING,
    COMPLETED,
}

data class Task(
    val id: String? = null,
    val title: String,
    val notes: String? = null,
    val dueAt: Date? = null,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val status: TaskStatus = TaskStatus.PENDING,
    val createdAt: Date = Date(),
    val completedAt: Date? = null,
)
