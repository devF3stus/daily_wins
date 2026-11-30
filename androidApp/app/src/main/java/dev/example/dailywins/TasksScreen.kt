package dev.example.dailywins

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private data class TaskFilter(val label: String, val view: String)

private val taskFilters = listOf(
    TaskFilter("All", "all"),
    TaskFilter("Pending", "pending"),
    TaskFilter("Urgent", "urgent"),
    TaskFilter("Achievements", "achievements"),
)

@Composable
fun TasksScreen(accessToken: String) {
    var selectedFilter by remember { mutableStateOf(taskFilters.first()) }
    var tasks by remember { mutableStateOf<List<TaskItem>>(emptyList()) }
    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskNotes by remember { mutableStateOf("") }
    var newTaskPriority by remember { mutableStateOf("NORMAL") }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editNotes by remember { mutableStateOf("") }
    var editPriority by remember { mutableStateOf("NORMAL") }
    var taskToDelete by remember { mutableStateOf<TaskItem?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(accessToken, selectedFilter.view) {
        isLoading = true
        errorMessage = null
        try {
            tasks = TaskApi.listTasks(accessToken, selectedFilter.view)
        } catch (exception: Exception) {
            errorMessage = exception.message ?: "Could not load tasks. Check your connection."
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text("YOUR TO-DOS", color = Plum, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text("Small steps count.", color = Ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            taskFilters.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = newTaskTitle,
            onValueChange = { newTaskTitle = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("What would you like to do?") },
            singleLine = true,
        )
        OutlinedTextField(
            value = newTaskNotes,
            onValueChange = { newTaskNotes = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Notes (optional)") },
            singleLine = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("LOW", "NORMAL", "HIGH").forEach { priority ->
                FilterChip(
                    selected = newTaskPriority == priority,
                    onClick = { newTaskPriority = priority },
                    label = { Text(priority.lowercase().replaceFirstChar(Char::uppercase)) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                scope.launch {
                    isLoading = true
                    errorMessage = null
                    try {
                        TaskApi.createTask(
                            accessToken,
                            newTaskTitle.trim(),
                            newTaskNotes.trim(),
                            newTaskPriority,
                        )
                        newTaskTitle = ""
                        newTaskNotes = ""
                        newTaskPriority = "NORMAL"
                        selectedFilter = taskFilters.first()
                        tasks = TaskApi.listTasks(accessToken, "all")
                    } catch (exception: Exception) {
                        errorMessage = exception.message ?: "Could not create that task."
                    } finally {
                        isLoading = false
                    }
                }
            },
            enabled = newTaskTitle.isNotBlank() && !isLoading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Add a task")
        }

        Spacer(Modifier.height(12.dp))
        if (errorMessage != null) {
            Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
        }
        if (isLoading) {
            CircularProgressIndicator()
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!isLoading && tasks.isEmpty() && errorMessage == null) {
                item {
                    Text("Nothing here yet. Add a task above and celebrate the little wins.", color = MutedInk)
                }
            }
            items(tasks, key = { it.id }) { task ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                task.title,
                                modifier = Modifier.weight(1f),
                                color = Ink,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            IconButton(
                                onClick = {
                                    editingTask = task
                                    editTitle = task.title
                                    editNotes = task.notes.orEmpty()
                                    editPriority = task.priority
                                },
                                enabled = !isLoading,
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit ${task.title}", tint = Plum)
                            }
                            IconButton(
                                onClick = { taskToDelete = task },
                                enabled = !isLoading,
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${task.title}", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        task.notes?.let {
                            Text(it, color = MutedInk, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            text = if (task.status == "COMPLETED") "ACHIEVEMENT  ·  ${task.priority}"
                            else "${task.status}  ·  ${task.priority}",
                            color = Plum,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (task.status != "COMPLETED") {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoading = true
                                        errorMessage = null
                                        try {
                                            TaskApi.completeTask(accessToken, task.id)
                                            tasks = TaskApi.listTasks(accessToken, selectedFilter.view)
                                        } catch (exception: Exception) {
                                            errorMessage = exception.message ?: "Could not complete that task."
                                        } finally {
                                            isLoading = false
                                        }
                                    }
                                },
                                enabled = !isLoading,
                            ) {
                                Text("Mark complete")
                            }
                        }
                    }
                }
            }
        }

        editingTask?.let { task ->
            AlertDialog(
                onDismissRequest = { if (!isLoading) editingTask = null },
                title = { Text("Edit your task") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            label = { Text("Task") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = editNotes,
                            onValueChange = { editNotes = it },
                            label = { Text("Notes") },
                            minLines = 2,
                            maxLines = 4,
                        )
                        Text("Priority", color = Ink, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("LOW", "NORMAL", "HIGH").forEach { priority ->
                                FilterChip(
                                    selected = editPriority == priority,
                                    onClick = { editPriority = priority },
                                    label = { Text(priority.lowercase().replaceFirstChar(Char::uppercase)) },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                errorMessage = null
                                try {
                                    TaskApi.updateTask(
                                        accessToken,
                                        task.id,
                                        editTitle.trim(),
                                        editNotes.trim(),
                                        editPriority,
                                    )
                                    tasks = TaskApi.listTasks(accessToken, selectedFilter.view)
                                    editingTask = null
                                } catch (exception: Exception) {
                                    errorMessage = exception.message ?: "Could not update that task."
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading && editTitle.isNotBlank(),
                    ) {
                        Text(if (isLoading) "Saving…" else "Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingTask = null }, enabled = !isLoading) { Text("Cancel") }
                },
            )
        }

        taskToDelete?.let { task ->
            AlertDialog(
                onDismissRequest = { if (!isLoading) taskToDelete = null },
                title = { Text("Delete this task?") },
                text = { Text("“${task.title}” will be permanently removed from your tasks.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                errorMessage = null
                                try {
                                    TaskApi.deleteTask(accessToken, task.id)
                                    taskToDelete = null
                                    tasks = TaskApi.listTasks(accessToken, selectedFilter.view)
                                } catch (exception: Exception) {
                                    errorMessage = exception.message ?: "Could not delete that task."
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading,
                    ) {
                        Text(if (isLoading) "Deleting…" else "Delete", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { taskToDelete = null }, enabled = !isLoading) { Text("Cancel") }
                },
            )
        }
    }
}
