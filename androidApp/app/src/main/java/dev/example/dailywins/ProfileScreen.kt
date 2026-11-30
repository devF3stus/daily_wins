package dev.example.dailywins

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val encouragementStyles = listOf("CHEERFUL", "GENTLE", "FAITH-FILLED")

@Composable
fun ProfileScreen(accessToken: String, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val notificationPreferences = remember {
        context.getSharedPreferences(EncouragementNotifications.PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    var reminderEnabled by remember {
        mutableStateOf(notificationPreferences.getBoolean(EncouragementNotifications.ENABLED_KEY, false))
    }
    var reminderMessage by remember { mutableStateOf<String?>(null) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var displayName by remember { mutableStateOf("") }
    var vision by remember { mutableStateOf("") }
    var mission by remember { mutableStateOf("") }
    var encouragementStyle by remember { mutableStateOf(encouragementStyles.first()) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            notificationPreferences.edit().putBoolean(EncouragementNotifications.ENABLED_KEY, true).apply()
            EncouragementNotifications.schedule(context)
            reminderEnabled = true
            reminderMessage = "Your daily encouragement is set for 8:00 AM Nairobi time."
        } else {
            reminderEnabled = false
            reminderMessage = "Allow notifications in Android settings to turn on your daily encouragement."
        }
    }

    fun enableReminder() {
        notificationPreferences.edit().putBoolean(EncouragementNotifications.ENABLED_KEY, true).apply()
        EncouragementNotifications.schedule(context)
        reminderEnabled = true
        reminderMessage = "Your daily encouragement is set for 8:00 AM Nairobi time."
    }

    fun disableReminder() {
        notificationPreferences.edit().putBoolean(EncouragementNotifications.ENABLED_KEY, false).apply()
        EncouragementNotifications.cancel(context)
        reminderEnabled = false
        reminderMessage = "Daily encouragement is off."
    }

    LaunchedEffect(accessToken) {
        isLoading = true
        errorMessage = null
        try {
            val loaded = ProfileApi.getProfile(accessToken)
            profile = loaded
            displayName = loaded.displayName
            vision = loaded.vision
            mission = loaded.mission
            encouragementStyle = loaded.encouragementStyle
        } catch (exception: Exception) {
            errorMessage = exception.message ?: "Could not load your profile."
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("YOUR WHY", color = Plum, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text("Make it personal.", color = Ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Keep your vision and mission close as you work toward your daily wins.", color = MutedInk)

        if (isLoading) {
            Spacer(Modifier.height(8.dp))
            CircularProgressIndicator()
        } else {
            profile?.let { loaded ->
                Text(loaded.email, color = MutedInk, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80); savedMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Your name") },
                    singleLine = true,
                    enabled = !isSaving,
                )
                OutlinedTextField(
                    value = vision,
                    onValueChange = { vision = it.take(1000); savedMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("My vision") },
                    placeholder = { Text("The future I’m working toward…") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isSaving,
                )
                OutlinedTextField(
                    value = mission,
                    onValueChange = { mission = it.take(1000); savedMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("My mission") },
                    placeholder = { Text("The way I choose to move toward it…") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isSaving,
                )

                Text("How would you like encouragement?", color = Ink, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    encouragementStyles.forEach { style ->
                        FilterChip(
                            selected = encouragementStyle == style,
                            onClick = { encouragementStyle = style; savedMessage = null },
                            label = { Text(style.lowercase().replace('-', ' ').replaceFirstChar(Char::uppercase)) },
                            enabled = !isSaving,
                        )
                    }
                }

                Surface(color = Lavender, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Daily encouragement", color = Ink, fontWeight = FontWeight.SemiBold)
                            Text("A little nudge every day around 8:00 AM.", color = MutedInk, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enable ->
                                reminderMessage = null
                                if (!enable) {
                                    disableReminder()
                                } else if (
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    enableReminder()
                                }
                            },
                            enabled = !isSaving,
                        )
                    }
                }
                reminderMessage?.let { Text(it, color = Plum, style = MaterialTheme.typography.bodySmall) }

                Text("Time zone: ${loaded.timeZone}", color = MutedInk, style = MaterialTheme.typography.bodySmall)

                if (errorMessage != null) Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                if (savedMessage != null) Text(savedMessage.orEmpty(), color = Plum, fontWeight = FontWeight.SemiBold)

                Button(
                    onClick = {
                        isSaving = true
                        errorMessage = null
                        savedMessage = null
                        scope.launch {
                            try {
                                profile = ProfileApi.updateProfile(
                                    token = accessToken,
                                    displayName = displayName.trim(),
                                    vision = vision.trim(),
                                    mission = mission.trim(),
                                    encouragementStyle = encouragementStyle,
                                )
                                savedMessage = "Your profile is saved. Keep becoming her."
                            } catch (exception: Exception) {
                                errorMessage = exception.message ?: "Could not save your profile."
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    enabled = !isSaving && displayName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isSaving) CircularProgressIndicator()
                    else Text("Save my profile")
                }
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth(), enabled = !isSaving) {
                    Text("Sign out")
                }
            }
        }

        if (!isLoading && profile == null && errorMessage != null) {
            Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Text("Sign out")
            }
        }
    }
}
