package com.example.posturemonitor

// Data class for a single slouch log event
data class SlouchLog(
    val timeStamp: String = "",
    val durationSeconds: Long = 0,
    val weight: Double = 0.0
)

// Data class for a single day's statistics
data class DailyStat(
    val date: String,
    val totalDuration: Long,
    val sessionDuration: Long,
    val logs: List<SlouchLog>
)