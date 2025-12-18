package com.example.posturemonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ExitToApp // Added for Logout Icon
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.posturemonitor.PostureViewModel

@Composable
fun SettingsScreen(viewModel: PostureViewModel) {
    // 1. Live Data from ViewModel
    val bodyWeight by viewModel.userBodyWeight.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()

    // These control the actual Service!
    val isVibrationEnabled by viewModel.isVibrationEnabled.collectAsState()
    val isNotificationEnabled by viewModel.isNotificationEnabled.collectAsState()

    // 2. Theme Colors
    val bgColor = MaterialTheme.colorScheme.background
    val cardColor = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isDarkMode) Color.LightGray else Color.Gray

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = textColor)
        Text("Customize your posture monitoring experience", fontSize = 14.sp, color = subTextColor)

        Spacer(modifier = Modifier.height(24.dp))

        // --- APPEARANCE ---
        Text("Appearance", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = textColor)
        Spacer(modifier = Modifier.height(8.dp))

        SwitchCard(
            title = "Dark Mode",
            desc = "Switch between Light and Dark themes",
            icon = Icons.Outlined.DarkMode,
            checked = isDarkMode,
            cardColor = cardColor,
            textColor = textColor,
            subTextColor = subTextColor
        ) { viewModel.setDarkMode(it) }

        Spacer(modifier = Modifier.height(24.dp))

        // --- WEIGHT CONFIGURATION ---
        Text("Weight Configuration", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = textColor)
        Text("Sets the limit for maximum recommended load (15% of body weight).", fontSize = 12.sp, color = subTextColor)
        Spacer(modifier = Modifier.height(8.dp))

        WeightInputCard(
            title = "Body Weight (kg)",
            desc = "Enter your body weight in kilograms",
            value = bodyWeight.toString(),
            icon = Icons.Default.Person,
            cardColor = cardColor,
            textColor = textColor,
            subTextColor = subTextColor
        ) {
            viewModel.userBodyWeight.value = it.toDoubleOrNull() ?: 0.0
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- NOTIFICATIONS ---
        Text("Notifications", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = textColor)
        Spacer(modifier = Modifier.height(8.dp))

        SwitchCard(
            title = "Notifications",
            desc = "Get alerts for slouch detection",
            icon = Icons.Outlined.Notifications,
            checked = isNotificationEnabled,
            cardColor = cardColor,
            textColor = textColor,
            subTextColor = subTextColor
        ) { viewModel.setNotification(it) }

        Spacer(modifier = Modifier.height(8.dp))

        SwitchCard(
            title = "Vibration",
            desc = "Vibrate phone on slouch detection",
            icon = Icons.Outlined.Vibration,
            checked = isVibrationEnabled,
            cardColor = cardColor,
            textColor = textColor,
            subTextColor = subTextColor
        ) { viewModel.setVibration(it) }

        Spacer(modifier = Modifier.height(24.dp))

        // --- ACCOUNT / LOGOUT ---
        Text("Account", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = textColor)
        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = { viewModel.logout() },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE91E63)), // Red color for logout
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Icon(Icons.Outlined.ExitToApp, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Logout", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- ABOUT ---
        Text("About", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = textColor)
        Spacer(modifier = Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = cardColor), shape = RoundedCornerShape(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Version", color = subTextColor)
                Text("1.0.0", fontWeight = FontWeight.Bold, color = textColor)
            }
        }

        // Add extra space at the bottom so scrolling feels nice
        Spacer(modifier = Modifier.height(32.dp))
    }
}

// --- HELPER COMPOSABLES ---

@Composable
fun WeightInputCard(title: String, desc: String, value: String, icon: ImageVector, cardColor: Color, textColor: Color, subTextColor: Color, onValueChange: (String) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = cardColor), shape = RoundedCornerShape(12.dp)) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = subTextColor)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = textColor)
                Text(desc, fontSize = 12.sp, color = subTextColor)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.LightGray
                    )
                )
            }
        }
    }
}

@Composable
fun SwitchCard(title: String, desc: String, icon: ImageVector, checked: Boolean, cardColor: Color, textColor: Color, subTextColor: Color, onToggle: (Boolean) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = cardColor), shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = subTextColor)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = textColor)
                Text(desc, fontSize = 12.sp, color = subTextColor)
            }
            Switch(checked = checked, onCheckedChange = onToggle)
        }
    }
}