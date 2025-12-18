package com.example.posturemonitor.ui

import android.bluetooth.BluetoothAdapter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.posturemonitor.PostureViewModel
import com.example.posturemonitor.DailyStat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

@Composable
fun MonitorScreen(viewModel: PostureViewModel) {
    // Collect Data
    val isSlouching by viewModel.isSlouching.collectAsState()
    val slouchCount by viewModel.slouchCount.collectAsState()
    val sessionTime by viewModel.formattedTime.collectAsState()
    val currentWeight by viewModel.currentWeight.collectAsState()
    val bodyWeight by viewModel.userBodyWeight.collectAsState()
    val isMonitoring by viewModel.isMonitoring.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    // Comparison Data
    // --- NEW LIVE CALCULATION LOGIC ---
    val historyStats by viewModel.weeklyStats.collectAsState()
    val liveSlouch by viewModel.totalSlouchSeconds.collectAsState()
    val liveSession by viewModel.totalSessionSeconds.collectAsState()
    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    val comparisons = remember(historyStats, liveSlouch, liveSession) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val now = Date()
        val todayStr = sdf.format(now)

        // 1. Determine Month Prefixes (e.g., "2025-12" and "2025-11")
        val currentMonthPrefix = monthFormat.format(now)

        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -1)
        val lastMonthPrefix = monthFormat.format(cal.time)

        // 2. Merge History + Today
        val cleanHistory = historyStats.filter { it.date != todayStr }
        val currentLiveStat = DailyStat(todayStr, liveSlouch, liveSession, emptyList())
        val allStats = cleanHistory + currentLiveStat

        // 3. Helper: Days Ago
        fun getDaysAgo(dateStr: String): Long {
            val d = sdf.parse(dateStr) ?: return -999
            val todayDateObj = sdf.parse(todayStr)!!
            val diff = todayDateObj.time - d.time
            return diff / (1000 * 60 * 60 * 24)
        }

        // 4. Helper: Success Rate (Same Logic as Stats Tab)
        fun calculateSuccess(stats: List<DailyStat>): Int {
            val valid = stats.filter { it.sessionDuration > 0 || it.totalDuration > 0 }
            if (valid.isEmpty()) return -1
            val tSlouch = valid.sumOf { it.totalDuration }
            val tSession = valid.sumOf { it.sessionDuration }
            if (tSession == 0L && tSlouch > 0L) return 0
            if (tSession == 0L) return -1
            return ((tSession - tSlouch).toDouble() / tSession.toDouble() * 100).toInt().coerceIn(0, 100)
        }

        // 5. Filter Data

        // Daily: Today vs Yesterday
        val todayStats = allStats.filter { getDaysAgo(it.date) == 0L }
        val yesterdayStats = allStats.filter { getDaysAgo(it.date) == 1L }

        // Weekly: Last 7 Days vs Previous 7 Days
        val thisWeekStats = allStats.filter { val d = getDaysAgo(it.date); d in 0..6 }
        val lastWeekStats = allStats.filter { val d = getDaysAgo(it.date); d in 7..13 }

        // Monthly: CALENDAR MONTHS (Matches Stats Tab)
        // This Month = Everything starting with "2025-12"
        val thisMonthStats = allStats.filter { it.date.startsWith(currentMonthPrefix) }
        // Last Month = Everything starting with "2025-11"
        val lastMonthStats = allStats.filter { it.date.startsWith(lastMonthPrefix) }

        val daily = Pair(calculateSuccess(todayStats), calculateSuccess(yesterdayStats))
        val weekly = Pair(calculateSuccess(thisWeekStats), calculateSuccess(lastWeekStats))
        val monthly = Pair(calculateSuccess(thisMonthStats), calculateSuccess(lastMonthStats))

        Triple(daily, weekly, monthly)
    }

    val (dailyComp, weeklyComp, monthlyComp) = comparisons

    val context = LocalContext.current

    // THEME COLORS
    val cardColor = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface
    val subTextColor = if (MaterialTheme.colorScheme.background.red < 0.5) Color.LightGray else Color.Gray

    // AUTO-START
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1000)
        if (!isMonitoring) {
            viewModel.startService(context, "98:D3:51:F6:90:77")
        }
    }

    val statusColor = if (isSlouching) Color(0xFFF44336) else Color(0xFF00C853)
    val statusText = if (isSlouching) "Slouching!" else "Good Posture"
    val maxRecommended = bodyWeight * 0.15

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Posture Monitor", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
                Text("Build your perfect posture streak", fontSize = 14.sp, color = subTextColor)
            }
        }

        // Stick Figure
        item {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.height(180.dp)) {
                Icon(Icons.Default.AccessibilityNew, contentDescription = null, modifier = Modifier.size(120.dp), tint = statusColor)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .background(statusColor.copy(alpha = 0.1f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(statusText, color = statusColor, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Status Message
        item {
            Text(
                text = statusMessage,
                color = if (statusMessage.contains("Connected")) Color(0xFF00C853) else Color.Red,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // START/STOP Button
        item {
            Button(
                onClick = { if (isMonitoring) viewModel.stopService(context) else viewModel.startService(context, "98:D3:51:F6:90:77") },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (isMonitoring) Color(0xFFB71C1C) else Color(0xFF0F172A))
            ) {
                Icon(if (isMonitoring) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isMonitoring) "Stop Monitoring" else "Start Monitoring", color = Color.White)
            }
        }

        // Session Stats
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Card(colors = CardDefaults.cardColors(containerColor = cardColor), elevation = CardDefaults.cardElevation(2.dp), modifier = Modifier.weight(1f).height(100.dp)) {
                    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("Session Time", fontSize = 12.sp, color = subTextColor)
                        Text(sessionTime, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = cardColor), elevation = CardDefaults.cardElevation(2.dp), modifier = Modifier.weight(1f).height(100.dp)) {
                    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("Slouches", fontSize = 12.sp, color = subTextColor)
                        Text("$slouchCount", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if (slouchCount > 0) Color.Red else textColor)
                    }
                }
            }
        }

        // Weight
        item {
            Card(colors = CardDefaults.cardColors(containerColor = cardColor), elevation = CardDefaults.cardElevation(2.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Backpack Weight", fontWeight = FontWeight.Bold, color = textColor)
                        Text("${String.format("%.1f", currentWeight)} / ${String.format("%.1f", maxRecommended)} kg", fontSize = 12.sp, color = subTextColor)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = (currentWeight / (maxRecommended * 1.5)).toFloat().coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = if (currentWeight > maxRecommended) Color.Red else Color(0xFF00C853)
                    )
                }
            }
        }

        // --- NEW: STACKED PROGRESS CARD (NO BUTTONS) ---
        item {
            StackedProgressCard(dailyComp, weeklyComp, monthlyComp, textColor, subTextColor)
        }
    }
}

@Composable
fun StackedProgressCard(
    daily: Pair<Int, Int>,
    weekly: Pair<Int, Int>,
    monthly: Pair<Int, Int>,
    textColor: Color,
    subTextColor: Color
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(4.dp), // Slightly higher elevation
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Progress Overview", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = textColor)
            Spacer(modifier = Modifier.height(16.dp))

            // 1. DAILY ROW
            ProgressRow(
                title = "Daily",
                data = daily,
                labels = "Yesterday" to "Today",
                textColor = textColor,
                subTextColor = subTextColor
            )

            Divider(modifier = Modifier.padding(vertical = 12.dp))

            // 2. WEEKLY ROW
            ProgressRow(
                title = "Weekly",
                data = weekly,
                labels = "Last Week" to "This Week",
                textColor = textColor,
                subTextColor = subTextColor
            )

            Divider(modifier = Modifier.padding(vertical = 12.dp))

            // 3. MONTHLY ROW
            ProgressRow(
                title = "Monthly",
                data = monthly,
                labels = "Last Month" to "This Month",
                textColor = textColor,
                subTextColor = subTextColor
            )
        }
    }
}

@Composable
fun ProgressRow(
    title: String,
    data: Pair<Int, Int>,
    labels: Pair<String, String>,
    textColor: Color,
    subTextColor: Color
) {
    val (currentRate, prevRate) = data

    // Logic to choose color/message
    val (color, icon, statusText) = when {
        currentRate == -1 -> Triple(Color.Gray, Icons.Default.Timer, "Waiting for data...")
        prevRate == -1 -> Triple(Color(0xFF2196F3), Icons.Default.TrendingFlat, "Setting baseline")
        currentRate > prevRate -> Triple(Color(0xFF00C853), Icons.Default.TrendingUp, "Improving!")
        currentRate < prevRate -> Triple(Color(0xFFFF9800), Icons.Default.TrendingDown, "Needs focus")
        else -> Triple(Color(0xFF9E9E9E), Icons.Default.TrendingFlat, "Consistent")
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        // Icon Box
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(color.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = color)
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Text Info
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = textColor)
                Spacer(modifier = Modifier.width(8.dp))
                // Status Badge
                Text(
                    text = statusText,
                    fontSize = 11.sp,
                    color = color,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(color.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))

            val prevText = if (prevRate == -1) "N/A" else "$prevRate%"
            val curText = if (currentRate == -1) "--" else "$currentRate%"

            Text(
                "${labels.first}: $prevText  vs  ${labels.second}: $curText",
                fontSize = 13.sp,
                color = subTextColor
            )
        }
    }
}