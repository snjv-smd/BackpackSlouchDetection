package com.example.posturemonitor

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.IOException
import java.util.UUID
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PostureService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var socket: BluetoothSocket? = null
    private var timerJob: Job? = null
    private var sessionSeconds = 0L // Local counter for the service loop
    private val uuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val inputBuffer = StringBuilder()
    private var keepAlive = false
    private var wakeLock: PowerManager.WakeLock? = null

    // Warning Limit (Minutes)
    private val SLOUCH_WARNING_LIMIT_MINUTES = 30

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val address = intent?.getStringExtra("ADDRESS")

        when (action) {
            "START_CONNECTION" -> {
                if (!keepAlive) {
                    keepAlive = true
                    acquireWakeLock()
                    startForegroundService()
                    if (address != null) connectToDeviceForever(address)
                }
            }
            "STOP_SERVICE" -> {
                keepAlive = false
                releaseWakeLock()
                try { socket?.close() } catch (e: Exception) {}
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PostureMonitor::ServiceWakelock")
        wakeLock?.acquire(10 * 60 * 1000L)
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
    }

    private fun startForegroundService() {
        val channelId = "PostureMonitorChannel"
        createNotificationChannel(channelId, "Posture Monitor Service", NotificationManager.IMPORTANCE_LOW)
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Posture Monitor Active")
            .setContentText("Tracking posture...")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
        startForeground(1, notification)
    }

    private fun createNotificationChannel(id: String, name: String, importance: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(id, name, importance)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun triggerAlerts() {
        if (PostureManager.vibrationEnabled.value) vibratePhone(500)

        if (PostureManager.notificationEnabled.value) {
            sendNotification("Posture Alert", "Sit up straight!", 2)
        }
    }

    private fun triggerWarning() {
        PostureManager.setStatus("WARNING: HIGH STRAIN")
        vibratePhone(1500)
        sendNotification(
            "Health Warning",
            "You have slouched for over $SLOUCH_WARNING_LIMIT_MINUTES minutes today! High risk of back strain.",
            3
        )
    }

    private fun vibratePhone(duration: Long) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(duration)
        }
    }

    private fun sendNotification(title: String, content: String, id: Int) {
        val channelId = "PostureAlerts"
        createNotificationChannel(channelId, "Posture Alerts", NotificationManager.IMPORTANCE_HIGH)

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .build()

        getSystemService(NotificationManager::class.java).notify(id, notification)
    }

    @SuppressLint("MissingPermission")
    private fun connectToDeviceForever(address: String) {
        serviceScope.launch {
            while (keepAlive) {
                try {
                    if (socket?.isConnected == true) { delay(2000); continue }
                    PostureManager.setStatus("Connecting...")
                    val adapter = BluetoothAdapter.getDefaultAdapter()
                    val device = adapter.getRemoteDevice(address)
                    socket = device.createRfcommSocketToServiceRecord(uuid)
                    socket?.connect()

                    PostureManager.setConnected(true)
                    PostureManager.setStatus("Connected!")
                    inputBuffer.clear()
                    listenForData()
                } catch (e: Exception) {
                    PostureManager.setConnected(false)
                    PostureManager.setStatus("Retrying...")
                    try { socket?.close() } catch (x: Exception) {}
                    delay(3000)
                }
            }
        }
    }

    private fun listenForData() {
        val inputStream = socket?.inputStream ?: return
        val buffer = ByteArray(1024)
        var bytes: Int
        while (keepAlive) {
            try {
                bytes = inputStream.read(buffer)
                val incomingStr = String(buffer, 0, bytes)
                inputBuffer.append(incomingStr)
                processBuffer()
            } catch (e: IOException) { throw e }
        }
    }

    private fun processBuffer() {
        var newlineIndex = inputBuffer.indexOf("\n")
        while (newlineIndex != -1) {
            val line = inputBuffer.substring(0, newlineIndex).trim()
            inputBuffer.delete(0, newlineIndex + 1)
            if (line.isNotEmpty()) parseLine(line)
            newlineIndex = inputBuffer.indexOf("\n")
        }
    }

    private fun parseLine(clean: String) {
        if (clean == "BACKPACK_ON") {
            if (!PostureManager.isMonitoring.value) startTimer()
        }
        else if (clean == "BACKPACK_OFF") {
            stopTimer()
        }
        else if (clean.startsWith("WT:")) {
            clean.substringAfter("WT:").toDoubleOrNull()?.let { PostureManager.updateWeight(it / 1000.0) }
        }
        else if (clean == "SLOUCH_START") {
            if (PostureManager.isMonitoring.value) {
                PostureManager.startSlouch()
                triggerAlerts()
            }
        }
        else if (clean == "SLOUCH_END") {
            PostureManager.endSlouch()
            PostureManager.setStatus("Good Posture")

            // 1. Check Warning Limit
            val totalSeconds = PostureManager.totalSlouchSeconds.value
            if (totalSeconds > (SLOUCH_WARNING_LIMIT_MINUTES * 60)) {
                triggerWarning()
            }

            // 2. AUTO-SAVE IMMEDIATELY
            saveDataForDate(getCurrentDate())
        }
    }

    // --- MIDNIGHT RESET VARIABLES ---
    private var lastSavedDate = getCurrentDate()

    private fun startTimer() {
        if (PostureManager.isMonitoring.value) return
        PostureManager.setMonitoring(true)

        // Sync local session seconds with Global Manager in case of service restart
        sessionSeconds = PostureManager.totalSessionSeconds.value

        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (PostureManager.isMonitoring.value) {
                delay(1000)
                sessionSeconds++

                // UPDATED: Increment Manager so UI updates live
                PostureManager.incrementSessionTime()

                val minutes = sessionSeconds / 60
                val seconds = sessionSeconds % 60
                PostureManager.updateTimer(String.format("%02d:%02d", minutes, seconds))

                checkMidnight()
            }
        }
    }

    private fun checkMidnight() {
        val currentDate = getCurrentDate()
        if (currentDate != lastSavedDate) {
            saveDataForDate(lastSavedDate) // Auto-save yesterday
            PostureManager.resetSession() // Reset to 0 for new day
            sessionSeconds = 0
            lastSavedDate = currentDate
            triggerNotification("New Day Started", "Stats for yesterday have been saved.")
        }
    }

    private fun saveDataForDate(dateString: String) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return

        val db = Firebase.firestore
        val dailyData = hashMapOf(
            "date" to dateString,
            "totalDuration" to PostureManager.totalSlouchSeconds.value,
            "sessionDuration" to PostureManager.totalSessionSeconds.value, // UPDATED: Save Session Time
            "logs" to PostureManager.todayLogs,
            "weight" to PostureManager.currentWeight.value,
            "timestamp" to System.currentTimeMillis()
        )

        db.collection("users").document(uid).collection("daily_stats")
            .document(dateString)
            .set(dailyData)
            .addOnSuccessListener {
                println("Auto-saved stats for user $uid on $dateString")
            }
    }

    private fun getCurrentDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    private fun triggerNotification(title: String, content: String) {
        val channelId = "PostureMonitorChannel"
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_menu_save)
            .build()
        getSystemService(NotificationManager::class.java).notify(999, notification)
    }

    private fun stopTimer() {
        PostureManager.setMonitoring(false)
        timerJob?.cancel()
    }

    override fun onDestroy() {
        super.onDestroy()
        keepAlive = false
        releaseWakeLock()
        try { socket?.close() } catch (e: Exception) {}
        serviceScope.cancel()
    }
}