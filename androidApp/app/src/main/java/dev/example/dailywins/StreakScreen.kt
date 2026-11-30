package dev.example.dailywins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun StreakScreen(accessToken: String) {
    var streak by remember { mutableStateOf<StreakSummary?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(accessToken) {
        isLoading = true
        errorMessage = null
        try {
            streak = StreakApi.getStreak(accessToken)
        } catch (exception: Exception) {
            errorMessage = exception.message ?: "Could not load your streak."
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("YOUR STREAK", color = Plum, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text("Look at you, showing up.", color = Ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Consistency is built one day at a time.", color = MutedInk, style = MaterialTheme.typography.bodyLarge)

        if (isLoading) {
            CircularProgressIndicator()
        } else if (errorMessage != null) {
            Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
        } else {
            val loadedStreak = streak
            if (loadedStreak != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = SoftPeach),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(color = Color.White.copy(alpha = 0.75f), shape = CircleShape) {
                            Icon(
                                imageVector = Icons.Outlined.LocalFireDepartment,
                                contentDescription = null,
                                tint = Plum,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        Text(
                            "${loadedStreak.currentStreak}",
                            color = Ink,
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (loadedStreak.currentStreak == 1) "day in a row" else "days in a row",
                            color = Ink,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            if (loadedStreak.todayCompleted) "You’ve made a win today. Keep that glow."
                            else "Your next win today can keep the momentum going.",
                            color = MutedInk,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StreakMetric(
                        modifier = Modifier.weight(1f),
                        label = "PERSONAL BEST",
                        value = "${loadedStreak.longestStreak} days",
                    )
                    StreakMetric(
                        modifier = Modifier.weight(1f),
                        label = "TODAY",
                        value = if (loadedStreak.todayCompleted) "Win recorded" else "One step to go",
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text("Your day resets in ${loadedStreak.timeZone}.", color = MutedInk, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StreakMetric(modifier: Modifier = Modifier, label: String, value: String) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(label, color = MutedInk, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(value, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
