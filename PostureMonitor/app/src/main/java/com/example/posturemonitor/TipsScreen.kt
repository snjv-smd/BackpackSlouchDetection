package com.example.posturemonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.posturemonitor.PostureViewModel

@Composable
fun TipsScreen(viewModel: PostureViewModel) {
    val cardColor = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface
    val subTextColor = if (MaterialTheme.colorScheme.background.red < 0.5) Color.LightGray else Color.Gray

    // Collect Dynamic Tips
    val dailyTip by viewModel.dailyTip.collectAsState()
    val weeklyTip by viewModel.weeklyTip.collectAsState()
    val monthlyTip by viewModel.monthlyTip.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Text("Posture Insights", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }

        // --- 1. DAILY CARD ---
        item {
            InsightCard(
                title = "Today's Focus",
                content = dailyTip,
                icon = Icons.Default.Lightbulb,
                bgColor = Color(0xFFE3F2FD), // Light Blue
                iconColor = Color(0xFF1976D2),
                textColor = Color(0xFF0D47A1)
            )
        }

        // --- 2. WEEKLY CARD (NEW) ---
        item {
            InsightCard(
                title = "Weekly Analysis",
                content = weeklyTip,
                icon = Icons.Default.DateRange,
                bgColor = Color(0xFFE8F5E9), // Light Green
                iconColor = Color(0xFF388E3C),
                textColor = Color(0xFF1B5E20)
            )
        }

        // --- 3. MONTHLY CARD (NEW) ---
        item {
            InsightCard(
                title = "Monthly Trend",
                content = monthlyTip,
                icon = Icons.Default.TrendingUp,
                bgColor = Color(0xFFFFF3E0), // Light Orange
                iconColor = Color(0xFFF57C00),
                textColor = Color(0xFFE65100)
            )
        }

        item {
            Divider(modifier = Modifier.padding(vertical = 8.dp))
            Text("General Posture Tips", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
        }

        // Static Tips
        item { TipListCard("Adjust Your Backpack Straps", "Tighten straps so the backpack sits high on your back.", Icons.Default.Backpack, Color(0xFFE91E63), cardColor, textColor, subTextColor) }
        item { TipListCard("Distribute Weight Evenly", "Use both shoulder straps and ensure heaviest items are closest to your back.", Icons.Default.Scale, Color(0xFFFF9800), cardColor, textColor, subTextColor) }
        item { TipListCard("Keep Shoulders Back", "Pull your shoulders back and down, avoiding rounding.", Icons.Default.AccessibilityNew, Color(0xFFFFC107), cardColor, textColor, subTextColor) }
        item { TipListCard("Engage Your Core", "Tighten abdominal muscles to support your spine.", Icons.Default.SelfImprovement, Color(0xFF4CAF50), cardColor, textColor, subTextColor) }

        item {
            Text("Strengthening Exercises", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor, modifier = Modifier.padding(top = 16.dp))
        }

        item { ExerciseListCard(1, "Shoulder Blade Squeeze", "Squeeze shoulder blades together for 5 seconds, repeat 10 times.", cardColor, textColor, subTextColor) }
        item { ExerciseListCard(2, "Wall Angels", "Stand against a wall and move arms up and down like making snow angels.", cardColor, textColor, subTextColor) }
        item { ExerciseListCard(3, "Chin Tucks", "Pull chin straight back, hold for 5 seconds, repeat 10 times.", cardColor, textColor, subTextColor) }
    }
}

// --- NEW HELPER FOR INSIGHT CARDS ---
@Composable
fun InsightCard(title: String, content: String, icon: ImageVector, bgColor: Color, iconColor: Color, textColor: Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = bgColor),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = iconColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = textColor)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = content,
                fontSize = 14.sp,
                color = textColor,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
fun TipListCard(title: String, desc: String, icon: ImageVector, color: Color, bg: Color, txt: Color, sub: Color) {
    Card(colors = CardDefaults.cardColors(containerColor = bg), elevation = CardDefaults.cardElevation(2.dp), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(modifier = Modifier.size(40.dp).background(color.copy(alpha = 0.1f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = txt)
                Spacer(modifier = Modifier.height(4.dp))
                Text(desc, fontSize = 13.sp, color = sub, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
fun ExerciseListCard(number: Int, title: String, desc: String, bg: Color, txt: Color, sub: Color) {
    Card(colors = CardDefaults.cardColors(containerColor = bg), elevation = CardDefaults.cardElevation(2.dp), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(modifier = Modifier.size(28.dp).background(Color(0xFFE0F2F1), CircleShape), contentAlignment = Alignment.Center) {
                Text("$number", color = Color(0xFF009688), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = txt)
                Spacer(modifier = Modifier.height(4.dp))
                Text(desc, fontSize = 13.sp, color = sub, lineHeight = 18.sp)
            }
        }
    }
}