package dev.example.dailywins

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DailyWinsTheme {
                DailyWinsApp()
            }
        }
    }
}

private enum class AppTab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Outlined.Home),
    TASKS("Tasks", Icons.Outlined.TaskAlt),
    WINS("Wins", Icons.Outlined.Star),
    STREAK("Streak", Icons.Outlined.LocalFireDepartment),
    PROFILE("Profile", Icons.Outlined.Person),
}

@Composable
private fun DailyWinsApp() {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("daily_wins_session", android.content.Context.MODE_PRIVATE)
    }
    var accessToken by remember { mutableStateOf(preferences.getString("accessToken", null)) }

    if (accessToken == null) {
        AuthScreen { session ->
            preferences.edit()
                .putString("accessToken", session.accessToken)
                .putString("email", session.email)
                .apply()
            accessToken = session.accessToken
        }
        return
    }
    val signedInToken = accessToken ?: return

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.TODAY) }

    Scaffold(
        containerColor = AppBackground,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Surface(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            color = AppBackground,
        ) {
            when (selectedTab) {
                AppTab.TODAY -> TodayScreen(accessToken = signedInToken)
                AppTab.TASKS -> TasksScreen(accessToken = signedInToken)
                AppTab.WINS -> WinsScreen(accessToken = signedInToken)
                AppTab.STREAK -> StreakScreen(accessToken = signedInToken)
                AppTab.PROFILE -> ProfileScreen(
                    accessToken = signedInToken,
                    onSignOut = {
                        preferences.edit().clear().apply()
                        accessToken = null
                    },
                )
            }
        }
    }
}

@Composable
private fun TodayScreen(accessToken: String) {
    var allTasks by remember { mutableStateOf<List<TaskItem>>(emptyList()) }
    var urgentTasks by remember { mutableStateOf<List<TaskItem>>(emptyList()) }
    var streak by remember { mutableStateOf<StreakSummary?>(null) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(accessToken) {
        isLoading = true
        errorMessage = null
        try {
            coroutineScope {
                val tasksRequest = async { TaskApi.listTasks(accessToken, "all") }
                val urgentRequest = async { TaskApi.listTasks(accessToken, "urgent") }
                val streakRequest = async { StreakApi.getStreak(accessToken) }
                val profileRequest = async { ProfileApi.getProfile(accessToken) }
                allTasks = tasksRequest.await()
                urgentTasks = urgentRequest.await()
                streak = streakRequest.await()
                profile = profileRequest.await()
            }
        } catch (exception: Exception) {
            errorMessage = exception.message ?: "Could not load today’s progress."
        } finally {
            isLoading = false
        }
    }

    val pendingCount = allTasks.count { it.status == "PENDING" }
    val completedCount = allTasks.count { it.status == "COMPLETED" }
    val encouragement = when (profile?.encouragementStyle) {
        "FAITH-FILLED" -> "I can do all things through Christ which strengtheneth me. — Philippians 4:13 (KJV)"
        "GENTLE" -> "You are allowed to take this one thoughtful step at a time."
        else -> "Go gal, your small steps are adding up."
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "DAILY WINS",
                    color = Plum,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
                Text(
                    text = profile?.displayName?.let { "Today is yours, $it." } ?: "Today is yours.",
                    color = Ink,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "One thoughtful step at a time.",
                    color = MutedInk,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }

        item {
            HighlightCard(
                eyebrow = "A LITTLE ENCOURAGEMENT",
                title = if (streak?.todayCompleted == true) "You showed up for yourself today." else "One thoughtful step is enough.",
                body = encouragement,
                tint = Blush,
                icon = Icons.Outlined.Star,
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "TO DO",
                    value = if (isLoading) "Loading…" else pendingCount.toString(),
                    icon = Icons.Outlined.TaskAlt,
                    tint = Lavender,
                )
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "WINS",
                    value = if (isLoading) "Loading…" else completedCount.toString(),
                    icon = Icons.Outlined.CheckCircle,
                    tint = Blush,
                )
            }
        }

        item {
            MetricCard(
                label = "DAY STREAK",
                value = streak?.let { "${it.currentStreak} days" } ?: if (isLoading) "Loading…" else "0 days",
                icon = Icons.Outlined.LocalFireDepartment,
                tint = SoftPeach,
            )
        }

        item {
            Text(
                text = "Needs your attention",
                color = Ink,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        if (isLoading) {
            item { CircularProgressIndicator() }
        } else if (errorMessage != null) {
            item { Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error) }
        } else if (urgentTasks.isEmpty()) {
            item {
                Text("No urgent tasks right now. You can choose your next step at your own pace.", color = MutedInk)
            }
        } else {
            items(urgentTasks.take(3), key = { "urgent-${it.id}" }) { task ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Blush),
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(task.title, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("${task.priority} priority", color = Plum, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item {
            Text(
                text = "Your progress, your pace.",
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                color = Plum,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun PlaceholderScreen(
    title: String,
    subtitle: String,
    icon: ImageVector,
    cardTitle: String,
    cardBody: String,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "DAILY WINS",
            color = Plum,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
        )
        Text(
            text = title,
            color = Ink,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(text = subtitle, color = MutedInk, style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(4.dp))
        HighlightCard(
            eyebrow = "COMING TO YOUR DASHBOARD",
            title = cardTitle,
            body = cardBody,
            tint = Lavender,
            icon = icon,
        )
    }
}

@Composable
private fun HighlightCard(
    eyebrow: String,
    title: String,
    body: String,
    tint: Color,
    icon: ImageVector,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = tint),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Plum,
                modifier = Modifier.size(25.dp),
            )
            Text(
                text = eyebrow,
                color = Plum,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Text(
                text = title,
                color = Ink,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(text = body, color = Ink, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(color = tint, shape = CircleShape, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Plum,
                    modifier = Modifier.padding(9.dp),
                )
            }
            Text(
                text = label,
                color = MutedInk,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Text(
                text = value,
                color = Ink,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun DailyWinsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Plum,
            onPrimary = Color.White,
            secondary = Rose,
            background = AppBackground,
            surface = Color.White,
            onSurface = Ink,
        ),
        content = content,
    )
}

val AppBackground = Color(0xFFFFF9FC)
val Blush = Color(0xFFF9E5EF)
val Lavender = Color(0xFFECE8FB)
val SoftPeach = Color(0xFFFFE9DD)
val Plum = Color(0xFF8E4F75)
val Rose = Color(0xFFC7799F)
val Ink = Color(0xFF322631)
val MutedInk = Color(0xFF756875)
