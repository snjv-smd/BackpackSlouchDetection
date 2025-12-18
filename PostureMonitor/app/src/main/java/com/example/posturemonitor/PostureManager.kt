package com.example.posturemonitor

import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// DELETE data class SlouchLog FROM HERE! It is now in Models.kt

object PostureManager {
    // --- CONNECTION & STATUS ---
    private val _isConnected = MutableStateFlow(false)
    val isConnected = _isConnected.asStateFlow()

    private val _statusMessage = MutableStateFlow("Disconnected")
    val statusMessage = _statusMessage.asStateFlow()

    private val _isMonitoring = MutableStateFlow(false)
    val isMonitoring = _isMonitoring.asStateFlow()

    // --- DATA METRICS ---
    private val _currentWeight = MutableStateFlow(0.0)
    val currentWeight = _currentWeight.asStateFlow()

    private val _formattedTime = MutableStateFlow("00:00") // Session Duration
    val formattedTime = _formattedTime.asStateFlow()

    // --- SLOUCH TRACKING ---
    private val _isSlouching = MutableStateFlow(false)
    val isSlouching = _isSlouching.asStateFlow()

    private val _slouchCount = MutableStateFlow(0)
    val slouchCount = _slouchCount.asStateFlow()

    private val _totalSlouchSeconds = MutableStateFlow(0L)
    val totalSlouchSeconds = _totalSlouchSeconds.asStateFlow()

    private val _totalSessionSeconds = MutableStateFlow(0L)
    val totalSessionSeconds = _totalSessionSeconds.asStateFlow()

    // Log List (Observable)
    val todayLogs = mutableStateListOf<SlouchLog>()

    private var slouchStartTime: Long = 0

    // --- SETTINGS ---
    private val _isDarkMode = MutableStateFlow(false)
    val isDarkMode = _isDarkMode.asStateFlow()
    private val _vibrationEnabled = MutableStateFlow(true)
    val vibrationEnabled = _vibrationEnabled.asStateFlow()
    private val _notificationEnabled = MutableStateFlow(true)
    val notificationEnabled = _notificationEnabled.asStateFlow()

    // --- FUNCTIONS ---
    fun setConnected(c: Boolean) { _isConnected.value = c }
    fun setStatus(s: String) { _statusMessage.value = s }
    fun setMonitoring(m: Boolean) { _isMonitoring.value = m }
    fun updateWeight(w: Double) { _currentWeight.value = w }
    fun updateTimer(t: String) { _formattedTime.value = t }

    fun setDarkMode(e: Boolean) { _isDarkMode.value = e }
    fun setVibration(e: Boolean) { _vibrationEnabled.value = e }
    fun setNotification(e: Boolean) { _notificationEnabled.value = e }

    // --- RESTORE SESSION ---
    fun restoreSession(slouchSeconds: Long, sessionSeconds: Long, logs: List<SlouchLog>) {
        _totalSlouchSeconds.value = slouchSeconds
        _totalSessionSeconds.value = sessionSeconds

        todayLogs.clear()
        todayLogs.addAll(logs)

        _slouchCount.value = logs.size

        val minutes = sessionSeconds / 60
        val secs = sessionSeconds % 60
        _formattedTime.value = String.format("%02d:%02d", minutes, secs)
    }

    fun incrementSessionTime() {
        _totalSessionSeconds.value += 1
    }

    fun resetSession() {
        _slouchCount.value = 0
        _totalSlouchSeconds.value = 0
        _totalSessionSeconds.value = 0
        _formattedTime.value = "00:00"
        todayLogs.clear()
    }

    // --- CRITICAL LOGIC ---
    fun startSlouch() {
        if (!_isSlouching.value) {
            _isSlouching.value = true
            slouchStartTime = System.currentTimeMillis()
        }
    }

    fun endSlouch() {
        if (_isSlouching.value) {
            _isSlouching.value = false

            val endTime = System.currentTimeMillis()
            val duration = (endTime - slouchStartTime) / 1000

            if (duration > 1) {
                _totalSlouchSeconds.value += duration
                _slouchCount.value += 1
                val timeString = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(slouchStartTime))
                todayLogs.add(SlouchLog(timeString, duration, _currentWeight.value))
            }
        }
    }
}