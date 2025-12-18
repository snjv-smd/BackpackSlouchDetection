package com.example.posturemonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.posturemonitor.DailyStat
import com.example.posturemonitor.PostureManager
import com.example.posturemonitor.PostureViewModel
import com.example.posturemonitor.SlouchLog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun StatScreen(viewModel: PostureViewModel) {
    val stats by viewModel.weeklyStats.collectAsState()
    val selectedStat by viewModel.selectedDateStats.collectAsState()
    val liveSlouchSeconds by viewModel.totalSlouchSeconds.collectAsState()
    val liveSessionSeconds by viewModel.totalSessionSeconds.collectAsState()
    val streaks by viewModel.streaks.collectAsState()

    val todayDateString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    // --- NEW: CALENDAR NAVIGATION STATE ---
    // Tracks which month/year the user is currently viewing
    var displayedMonthCalendar by remember { mutableStateOf(Calendar.getInstance()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        val liveStat = DailyStat(todayDateString, viewModel.totalSlouchSeconds.value, viewModel.totalSessionSeconds.value, PostureManager.todayLogs)
        viewModel.selectDate(liveStat)
    }

    val effectiveStats = remember(stats, liveSlouchSeconds, liveSessionSeconds) {
        val cleanHistory = stats.filter { it.date != todayDateString }
        val currentLiveStat = DailyStat(todayDateString, liveSlouchSeconds, liveSessionSeconds, PostureManager.todayLogs)
        cleanHistory + currentLiveStat
    }

    var selectedTab by remember { mutableStateOf("Daily") }
    LaunchedEffect(Unit) { viewModel.refreshData() }

    var displaySlouch = 0L
    var displaySession = 0L
    var dataLabel = "Data for Selected Day"

    // 1. Determine the "Reference Date" (The day you clicked, or Today)
    val referenceDateString = selectedStat?.date ?: todayDateString
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    when (selectedTab) {
        "Daily" -> {
            // Existing Logic: Show specific day
            if (referenceDateString == todayDateString) {
                displaySlouch = liveSlouchSeconds
                displaySession = liveSessionSeconds
                dataLabel = "Today's Live Stats"
            } else {
                displaySlouch = selectedStat?.totalDuration ?: 0
                displaySession = selectedStat?.sessionDuration ?: 0
                dataLabel = "Stats for $referenceDateString"
            }
        }
        "Weekly" -> {
            // FIX: Calculate 7 days ending on the REFERENCE DATE
            val refDate = sdf.parse(referenceDateString) ?: Date()
            val cal = Calendar.getInstance()
            cal.time = refDate

            // Range End: Selected Date
            val endTime = cal.timeInMillis
            // Range Start: 6 Days ago
            cal.add(Calendar.DAY_OF_YEAR, -6)
            val startTime = cal.timeInMillis

            val weeklyData = effectiveStats.filter {
                val d = sdf.parse(it.date)
                val t = d?.time ?: 0L
                // Include if date is within range AND has data
                t in startTime..endTime && (it.sessionDuration > 0 || it.totalDuration > 0)
            }

            displaySlouch = weeklyData.sumOf { it.totalDuration }
            displaySession = weeklyData.sumOf { it.sessionDuration }
            dataLabel = "Week Ending $referenceDateString"
        }
        "Monthly" -> {
            // FIX: Filter for the Month of the REFERENCE DATE
            // e.g., if Ref is "2025-12-16", we look for "2025-12"
            val monthPrefix = referenceDateString.take(7)

            val monthlyData = effectiveStats.filter {
                it.date.startsWith(monthPrefix) && (it.sessionDuration > 0 || it.totalDuration > 0)
            }

            displaySlouch = monthlyData.sumOf { it.totalDuration }
            displaySession = monthlyData.sumOf { it.sessionDuration }

            // Make the label pretty (e.g., "December Summary")
            val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(sdf.parse(referenceDateString))
            dataLabel = "$monthName Summary"
        }
    }

    val successRate = if (displaySession > 0) {
        ((displaySession - displaySlouch).toDouble() / displaySession.toDouble() * 100).toInt().coerceIn(0, 100)
    } else if (displaySlouch > 0) 0 else -1

    val successColor = if (successRate >= 80) Color(0xFF00C853) else if (successRate >= 50) Color(0xFFFF9800) else Color.Red

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // 1. HEADER
        item {
            Text("Posture Calendar", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            // --- NEW: MONTH NAVIGATION ROW ---
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Previous Month Button
                IconButton(onClick = {
                    val newCal = displayedMonthCalendar.clone() as Calendar
                    newCal.add(Calendar.MONTH, -1)
                    displayedMonthCalendar = newCal
                }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Previous Month", tint = Color.Gray)
                }

                // Month Label
                Text(
                    text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(displayedMonthCalendar.time),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )

                // Next Month Button
                IconButton(onClick = {
                    val newCal = displayedMonthCalendar.clone() as Calendar
                    newCal.add(Calendar.MONTH, 1)
                    displayedMonthCalendar = newCal
                }) {
                    Icon(Icons.Default.ArrowForward, contentDescription = "Next Month", tint = Color.Gray)
                }
            }
        }

        // 2. CALENDAR
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp), modifier = Modifier.fillMaxWidth().height(280.dp)) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
                            Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = Color.Gray)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    // Pass the DISPLAYED calendar, not just "now"
                    val currentMonthDays = remember(displayedMonthCalendar) { getDaysInMonth(displayedMonthCalendar) }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(7),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(240.dp)
                    ) {
                        items(currentMonthDays) { dayDate ->
                            if (dayDate.isEmpty()) {
                                Box(modifier = Modifier.aspectRatio(1f))
                            } else {
                                val stat = effectiveStats.find { it.date == dayDate }
                                val dayNumber = dayDate.takeLast(2)
                                val isSelected = (selectedStat?.date == dayDate) || (selectedStat == null && dayDate == todayDateString)
                                val hasData = stat != null && (stat.totalDuration > 0 || stat.sessionDuration > 0)

                                val dayColor = if (isSelected) MaterialTheme.colorScheme.primary else if (hasData) Color(0xFF03A9F4) else Color.Transparent
                                val textColor = if (isSelected) Color.White else Color.Black
                                val borderMod = if (!isSelected && hasData) Modifier.border(1.dp, dayColor, CircleShape) else Modifier

                                Box(contentAlignment = Alignment.Center, modifier = Modifier.aspectRatio(1f).clip(CircleShape).background(if (isSelected) dayColor else Color.Transparent).then(borderMod).clickable {
                                    selectedTab = "Daily"
                                    val clickStat = if (dayDate == todayDateString) DailyStat(todayDateString, liveSlouchSeconds, liveSessionSeconds, PostureManager.todayLogs) else stat ?: DailyStat(dayDate, 0, 0, emptyList())
                                    viewModel.selectDate(clickStat)
                                }) {
                                    Text(text = dayNumber, color = textColor, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 3. STREAK CARD
        item {
            StreakInfoCard(currentStreak = streaks.first, liveSlouchSeconds = liveSlouchSeconds)
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 4. TABS
        item {
            Row(modifier = Modifier.fillMaxWidth().background(Color(0xFFEEEEEE), RoundedCornerShape(12.dp)).padding(4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("Daily", "Weekly", "Monthly").forEach { tab ->
                    val isSelected = selectedTab == tab
                    Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (isSelected) Color.White else Color.Transparent).clickable { selectedTab = tab }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(text = tab, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, color = if (isSelected) Color.Black else Color.Gray, fontSize = 14.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // 5. SUCCESS RATE
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dataLabel.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (successRate == -1 && displaySlouch == 0L) {
                        Text("No Data Yet", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        Text("Start monitoring to see stats!", fontSize = 12.sp, color = Color.LightGray)
                    } else if (displaySession == 0L && displaySlouch > 0) {
                        Text("-- %", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        Text("Session time not recorded", fontSize = 12.sp, color = Color(0xFFFF9800))
                    } else {
                        Text("$successRate%", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = successColor)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatColumn("Slouch Time", formatTime(displaySlouch), Color.Red)
                        Divider(modifier = Modifier.height(40.dp).width(1.dp))
                        StatColumn("Total Monitored", formatTime(displaySession), Color.Black)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 6. LOGS HEADER
        item {
            Text(text = "Events Log", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
            Spacer(modifier = Modifier.height(8.dp))
        }

        // 7. LOGS LIST
        if (selectedTab == "Daily") {
            val logs = if (selectedStat?.date == todayDateString) PostureManager.todayLogs else (selectedStat?.logs ?: emptyList())
            if (logs.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.Center) { Text("No slouching recorded.", color = Color.Gray) }
                }
            } else {
                itemsIndexed(logs.reversed()) { index, log ->
                    LogItem(log, logs.size - index)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        } else {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.Center) { Text("Select 'Daily' to view detailed logs.", color = Color.Gray) }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
fun StreakInfoCard(currentStreak: Int, liveSlouchSeconds: Long) {
    val isBroken = liveSlouchSeconds > 600
    val cardColor = if (isBroken) Color(0xFFFFEBEE) else Color(0xFFFFF3E0)
    val iconColor = if (isBroken) Color.Red else Color(0xFFFF9800)
    val textMessage = if (isBroken) "Streak Broken! >10m Slouch" else "Keep it up! Slouch < 10m"

    Card(colors = CardDefaults.cardColors(containerColor = cardColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(60.dp)) {
        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = iconColor)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Current Streak", fontSize = 12.sp, color = Color.Gray)
                    Text("$currentStreak Days", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = iconColor)
                }
            }
            Text(textMessage, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = iconColor)
        }
    }
}

@Composable
fun LogItem(log: SlouchLog, number: Int) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Slouch($number) - ${log.timeStamp}",
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            // FIX: Use 'formatTime' here instead of just "${seconds}s"
            Text(
                text = formatTime(log.durationSeconds),
                fontSize = 14.sp,
                color = Color.Gray
            )
        }
    }
}

@Composable fun StatColumn(label: String, value: String, color: Color) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = color); Text(label, fontSize = 12.sp, color = Color.Gray) } }
fun formatTime(seconds: Long): String {
    if (seconds < 60) return "${seconds}s"

    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60

    // Logic:
    // 3665s -> "1h 1m" (Simplified for space) or "1h 1m 5s"
    // 300s  -> "5m"
    // 305s  -> "5m 5s"

    if (h > 0) {
        return if (m > 0) "${h}h ${m}m" else "${h}h"
    }

    if (s > 0) return "${m}m ${s}s"

    return "${m}m"
}

// --- UPDATED HELPER: Accepts any Calendar Object ---
fun getDaysInMonth(targetCalendar: Calendar): List<String> {
    val days = mutableListOf<String>()

    // Create a COPY so we don't mess up the state
    val cal = targetCalendar.clone() as Calendar
    cal.set(Calendar.DAY_OF_MONTH, 1)

    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val emptySlots = dayOfWeek - 1

    for (i in 0 until emptySlots) {
        days.add("")
    }

    val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    for (i in 1..maxDays) {
        days.add(dateFormat.format(cal.time))
        cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    return days
}