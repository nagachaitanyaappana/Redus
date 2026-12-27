package com.redus.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LogRow(entry: LogEntry) {
    val level = entry.level.uppercase()
    val tint = when (level) {
        "ERROR", "FATAL" -> Color(0xFFDC2626)
        "WARN", "WARNING" -> Color(0xFFD97706)
        "SUCCESS", "INFO" -> Accent
        else -> Muted
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier.padding(top = 4.dp).size(8.dp).background(tint, CircleShape)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(level, color = tint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(entry.timestamp, color = Muted, fontSize = 10.sp)
            }
            Text(entry.message, color = Ink, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
