package com.sona.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Lists reminders and lets the user edit or delete them. Opens from Settings. */
class RemindersActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SonaTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    RemindersScreen(onClose = { finish() })
                }
            }
        }
    }
}

private fun formatWhen(millis: Long): String {
    val at = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val time = at.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
    val now = LocalDateTime.now()
    val day = when (at.toLocalDate()) {
        now.toLocalDate() -> "Today"
        now.toLocalDate().plusDays(1) -> "Tomorrow"
        else -> at.format(DateTimeFormatter.ofPattern("d MMMM", Locale.US))
    }
    return "$day, $time"
}

private fun parseWhen(text: String): Long? {
    val trimmed = text.trim()
    val m = Regex("""^(\d{1,2}):(\d{2})$""").find(trimmed) ?: return null
    val h = m.groupValues[1].toIntOrNull() ?: return null
    val min = m.groupValues[2].toIntOrNull() ?: return null
    if (h !in 0..23 || min !in 0..59) return null
    val now = LocalDateTime.now()
    var at = now.toLocalDate().atTime(h, min)
    if (!at.isAfter(now)) at = at.plusDays(1)
    return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

@Composable
private fun RemindersScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    val list = remember(refresh) { Reminders.all(ctx) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Reminders", color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Say: remind me at 7 pm to call home.",
            color = Color(0xFF8FB3B8),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(14.dp))

        if (list.isEmpty()) {
            Text("No reminders yet.", color = Mist, fontSize = 14.sp)
        } else {
            list.forEach { r ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = InkSoft,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(r.message, color = Mist, fontSize = 15.sp)
                        Text(formatWhen(r.atMillis), color = Cyan, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { editing = r }) {
                                Text("Edit", fontSize = 13.sp)
                            }
                            TextButton(onClick = {
                                Reminders.delete(ctx, r.id)
                                refresh++
                            }) {
                                Text("Delete", color = Color(0xFFFF8F7A), fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.weight(1f))
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Text("Close")
        }
    }

    editing?.let { item ->
        EditReminderDialog(
            item = item,
            onDismiss = { editing = null },
            onSave = { message, timeText ->
                val millis = parseWhen(timeText) ?: return@EditReminderDialog false
                Reminders.update(ctx, item.id, millis, message)
                editing = null
                refresh++
                true
            }
        )
    }
}

@Composable
private fun EditReminderDialog(item: Reminder, onDismiss: () -> Unit, onSave: (String, String) -> Boolean) {
    var message by remember { mutableStateOf(item.message) }
    val startTime = remember {
        Instant.ofEpochMilli(item.atMillis).atZone(ZoneId.systemDefault()).toLocalTime()
            .format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
    }
    var timeText by remember { mutableStateOf(startTime) }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = InkSoft) {
            Column(Modifier.padding(20.dp)) {
                Text("Edit reminder", color = Cyan, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Reminder text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it; error = "" },
                    label = { Text("Time (24-hour, HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error.isNotBlank()) {
                    Text(error, color = Color(0xFFFF8F7A), fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (message.isBlank()) error = "Write the reminder text."
                            else if (!onSave(message.trim(), timeText)) error = "Use HH:MM, for example 19:30."
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
