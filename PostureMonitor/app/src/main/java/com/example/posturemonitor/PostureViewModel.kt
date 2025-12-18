package com.example.posturemonitor

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PostureViewModel : ViewModel() {

    // 1. Live Data from Singleton Manager
    val isConnected = PostureManager.isConnected
    val isSlouching = PostureManager.isSlouching
    val slouchCount = PostureManager.slouchCount
    val totalSlouchSeconds = PostureManager.totalSlouchSeconds
    val totalSessionSeconds = PostureManager.totalSessionSeconds
    val formattedTime = PostureManager.formattedTime
    val isMonitoring = PostureManager.isMonitoring
    val currentWeight = PostureManager.currentWeight
    val statusMessage = PostureManager.statusMessage

    // Settings
    val isDarkMode = PostureManager.isDarkMode
    val isVibrationEnabled = PostureManager.vibrationEnabled
    val isNotificationEnabled = PostureManager.notificationEnabled
    var userBodyWeight = MutableStateFlow(70.0)

    // --- FIREBASE & AUTH ---
    private val db = Firebase.firestore
    private val auth = FirebaseAuth.getInstance()

    // --- TIPS STATE ---
    private val _dailyTip = MutableStateFlow("Loading your personalized tip...")
    val dailyTip = _dailyTip.asStateFlow()

    private val _weeklyTip = MutableStateFlow("Track for a few days to get weekly insights.")
    val weeklyTip = _weeklyTip.asStateFlow()

    private val _monthlyTip = MutableStateFlow("Track consistently to see monthly analysis.")
    val monthlyTip = _monthlyTip.asStateFlow()

    private val _weeklyStats = MutableStateFlow<List<DailyStat>>(emptyList())
    val weeklyStats = _weeklyStats.asStateFlow()

    private val _selectedDateStats = MutableStateFlow<DailyStat?>(null)
    val selectedDateStats = _selectedDateStats.asStateFlow()

    private val _streaks = MutableStateFlow(Pair(0, 0)) // (Current, Best)
    val streaks = _streaks.asStateFlow()

    private val _dailyComparison = MutableStateFlow(Pair(-1, -1))
    val dailyComparison = _dailyComparison.asStateFlow()

    private val _weeklyComparison = MutableStateFlow(Pair(-1, -1))
    val weeklyComparison = _weeklyComparison.asStateFlow()

    private val _monthlyComparison = MutableStateFlow(Pair(-1, -1))
    val monthlyComparison = _monthlyComparison.asStateFlow()

    private val _yesterdayRate = MutableStateFlow(-1)
    val yesterdayRate = _yesterdayRate.asStateFlow()

    private var lastActiveDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    private fun getUserId(): String? {
        return auth.currentUser?.uid
    }

    init {
        refreshData()
    }

    // --- SERVICE COMMANDS ---
    fun startService(context: Context, address: String) {
        val intent = Intent(context, PostureService::class.java).apply {
            action = "START_CONNECTION"
            putExtra("ADDRESS", address)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stopService(context: Context) {
        saveDailyProgress()
        val intent = Intent(context, PostureService::class.java).apply {
            action = "STOP_SERVICE"
        }
        context.startService(intent)
    }

    fun logout() {
        PostureManager.setMonitoring(false)
        PostureManager.resetSession()
        auth.signOut()
        _weeklyStats.value = emptyList()
        _selectedDateStats.value = null
    }

    // --- DATA FUNCTIONS ---
    fun refreshData() {
        checkForDateChange()
        loadWeeklyStats()
        fetchPreviousDayStats()
        updateTipBasedOnTime(PostureManager.totalSlouchSeconds.value)
    }

    private fun checkForDateChange() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        if (lastActiveDate != today) {
            Log.d("PostureViewModel", "Date changed from $lastActiveDate to $today. Resetting session.")
            if (PostureManager.totalSessionSeconds.value > 0) {
                // Optional: Save here if needed
            }
            PostureManager.resetSession()
            lastActiveDate = today
        }
    }

    fun saveDailyProgress() {
        val uid = getUserId() ?: return
        val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        val dailyData = hashMapOf(
            "date" to todayDate,
            "totalDuration" to PostureManager.totalSlouchSeconds.value,
            "sessionDuration" to PostureManager.totalSessionSeconds.value,
            "logs" to PostureManager.todayLogs,
            "timestamp" to System.currentTimeMillis()
        )

        db.collection("users").document(uid).collection("daily_stats")
            .document(todayDate)
            .set(dailyData)
            .addOnSuccessListener { Log.d("Firebase", "Stats saved!") }
    }

    private fun fetchPreviousDayStats() {
        val uid = getUserId() ?: return
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(calendar.time)

        db.collection("users").document(uid).collection("daily_stats")
            .document(yesterdayDate).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val seconds = document.getLong("totalDuration") ?: 0
                    if (PostureManager.totalSlouchSeconds.value == 0L) {
                        updateTipBasedOnTime(seconds)
                    }
                }
            }
    }

    fun loadWeeklyStats() = viewModelScope.launch {
        val uid = getUserId() ?: return@launch

        db.collection("users").document(uid).collection("daily_stats")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(62)
            .get()
            .addOnSuccessListener { documents ->
                val statsList = documents.map { doc ->
                    val logsRaw = doc.get("logs") as? List<Map<String, Any>> ?: emptyList()
                    val logs = logsRaw.map {
                        SlouchLog(
                            timeStamp = (it["timeStamp"] as? String) ?: "00:00",
                            durationSeconds = (it["durationSeconds"] as? Long) ?: 0L,
                            weight = (it["weight"] as? Double) ?: 0.0
                        )
                    }

                    DailyStat(
                        date = doc.id,
                        totalDuration = doc.getLong("totalDuration") ?: 0,
                        sessionDuration = doc.getLong("sessionDuration") ?: 0,
                        logs = logs
                    )
                }.reversed()

                _weeklyStats.value = statsList

                updateLongTermTips(statsList)
                calculateStreaks(statsList) // This now handles merge internally
                calculateComparisons(statsList)

                val todayDateString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val todayStat = statsList.find { it.date == todayDateString }

                if (todayStat != null && PostureManager.totalSessionSeconds.value == 0L) {
                    PostureManager.restoreSession(
                        todayStat.totalDuration,
                        todayStat.sessionDuration,
                        todayStat.logs
                    )
                }

                _selectedDateStats.value = todayStat
                    ?: DailyStat(todayDateString, PostureManager.totalSlouchSeconds.value, PostureManager.totalSessionSeconds.value, PostureManager.todayLogs)
            }
    }

    // --- STREAK LOGIC UPDATE ---
    private fun calculateStreaks(history: List<DailyStat>) {
        // 1. Sort history by Date (Newest first)
        val sorted = history.sortedByDescending { it.date }
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        // 2. Prepare Calendar to check "Yesterday", "Day Before", etc.
        val cal = Calendar.getInstance()
        var streakCount = 0

        // Start checking from TODAY
        // If today has data, we check it. If not, we look at yesterday.
        // Actually, usually a streak is "Consecutive days ending Today".

        // Loop to check consecutive days backwards
        while (true) {
            val targetDateStr = sdf.format(cal.time)

            // Is there data for this specific date?
            val stat = sorted.find { it.date == targetDateStr }

            if (stat != null) {
                // We have data! Is it a "Good Day"? (Slouch < 10 mins)
                if (stat.totalDuration <= 600) {
                    streakCount++
                } else {
                    // Bad Posture Day -> Streak Broken!
                    break
                }
            } else {
                // NO DATA for this day.
                // Exception: If we are checking TODAY and it's empty, just skip to Yesterday.
                // (Because maybe you just woke up and haven't started yet).
                // But if we are checking YESTERDAY and it's empty -> Streak Broken!
                val todayStr = sdf.format(Date())
                if (targetDateStr != todayStr) {
                    break
                }
            }

            // Move back 1 day
            cal.add(Calendar.DAY_OF_YEAR, -1)

            // Safety break (e.g. stop after 365 days)
            if (streakCount > 365) break
        }

        // Update the LiveData/State flow
        // Assuming your variable is named _streaks or similar
        // We keep 'bestStreak' as is (logic for best streak usually calculates max regardless of current gap)
        _streaks.value = Pair(streakCount, _streaks.value.second)
    }

    private fun calculateComparisons(history: List<DailyStat>) {
        val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val liveStat = DailyStat(todayDate, PostureManager.totalSlouchSeconds.value, PostureManager.totalSessionSeconds.value, emptyList())
        val effectiveStats = history.filter { it.date != todayDate } + liveStat

        val today = effectiveStats.lastOrNull()
        val yesterday = effectiveStats.dropLast(1).lastOrNull()

        val todayRate = if (today != null && today.sessionDuration > 0) calculateRate(today.totalDuration, today.sessionDuration) else -1
        val yesterdayRateVal = if (yesterday != null && yesterday.sessionDuration > 0) calculateRate(yesterday.totalDuration, yesterday.sessionDuration) else -1

        _dailyComparison.value = Pair(todayRate, yesterdayRateVal)
        _yesterdayRate.value = yesterdayRateVal

        val currentWeek = effectiveStats.takeLast(7)
        val prevWeek = effectiveStats.dropLast(7).takeLast(7)
        _weeklyComparison.value = Pair(calculateAggregateRate(currentWeek), calculateAggregateRate(prevWeek))

        val currentMonth = effectiveStats.takeLast(30)
        val prevMonth = effectiveStats.dropLast(30).takeLast(30)
        _monthlyComparison.value = Pair(calculateAggregateRate(currentMonth), calculateAggregateRate(prevMonth))
    }

    private fun calculateAggregateRate(stats: List<DailyStat>): Int {
        val validStats = stats.filter { it.sessionDuration > 0 }
        if (validStats.isEmpty()) return -1
        val totalSlouch = validStats.sumOf { it.totalDuration }
        val totalSession = validStats.sumOf { it.sessionDuration }
        return calculateRate(totalSlouch, totalSession)
    }

    private fun updateLongTermTips(history: List<DailyStat>) {
        val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val liveStat = DailyStat(todayDate, PostureManager.totalSlouchSeconds.value, PostureManager.totalSessionSeconds.value, emptyList())
        val effectiveStats = history.filter { it.date != todayDate } + liveStat

        val last7 = effectiveStats.takeLast(7).filter { it.sessionDuration > 0 }
        if (last7.isEmpty()) {
            _weeklyTip.value = "Not enough data yet. Start monitoring to get weekly insights!"
        } else {
            val wRate = calculateAggregateRate(last7)
            _weeklyTip.value = generateSuccessTip(wRate, "Weekly")
        }

        val validMonthly = effectiveStats.filter { it.sessionDuration > 0 }
        if (validMonthly.size < 3) {
            _monthlyTip.value = "Keep using the app for a few more days to see Monthly trends."
        } else {
            val mRate = calculateAggregateRate(validMonthly)
            _monthlyTip.value = generateSuccessTip(mRate, "Monthly")
        }
    }

    private fun calculateRate(slouch: Long, session: Long): Int {
        if (session == 0L) return 0
        return ((session - slouch).toDouble() / session.toDouble() * 100).toInt().coerceIn(0, 100)
    }

    private fun generateSuccessTip(rate: Int, period: String): String {
        return when (rate) {
            in 90..100 -> "🌟 Elite $period Performance!\nKeep it up!"
            in 80..89 -> "✅ Great $period Habits.\nTry to be mindful during long sitting."
            in 60..79 -> "⚠️ Moderate $period Consistency.\nSet reminders to check your posture."
            else -> "🚨 $period Attention Needed.\nConsider taking breaks every 15 mins."
        }
    }

    private fun updateTipBasedOnTime(seconds: Long) {
        val minutes = seconds / 60
        _dailyTip.value = when {
            minutes > 60 -> "⚠️ HIGH RISK: Nerve Issues\nTip: Take a 5-minute walk."
            minutes > 30 -> "🔸 SEVERE STRAIN: Back Pain\nTip: Reset your posture now."
            minutes > 15 -> "🔸 WARNING: Digestive Issues\nTip: Sit up straight."
            minutes > 5 -> "🔹 POSTURE CHECK: Tension\nTip: Align your head over your spine."
            minutes >= 1 -> "✅ MICRO-ADJUSTMENT: Mild Strain\nTip: A quick stretch can prevent aches."
            else -> "🌟 GREAT FORM: You're doing amazing!"
        }
    }

    fun selectDate(stat: DailyStat) { _selectedDateStats.value = stat }

    // Removed the old calculateStreaks from here since we updated it above
    fun setDarkMode(enabled: Boolean) = PostureManager.setDarkMode(enabled)
    fun setNotification(enabled: Boolean) = PostureManager.setNotification(enabled)
    fun setVibration(enabled: Boolean) = PostureManager.setVibration(enabled)
}