package com.sona.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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

/** One screen that shows every permission, what it is for, and how to allow it. */
class PermissionDashboard : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sona.init(this)
        setContent {
            SonaTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    DashboardScreen(onClose = { finish() })
                }
            }
        }
    }
}

@Composable
private fun DashboardScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh++ }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refresh++ }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Permissions", color = Cyan, fontSize = 15.sp, letterSpacing = 4.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close", color = Cyan.copy(alpha = 0.85f), fontSize = 13.sp) }
        }
        Text(
            "Sona asks for a permission only when it needs it. Refuse any row and other commands still work.",
            color = Color(0xFF8FB3B8),
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        val rows = Permissions.all
        rows.forEach { (permission, label) ->
            val granted = Permissions.granted(ctx, permission)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(label, color = if (granted) Mist else Color(0xFF8FB3B8), fontSize = 13.sp)
                    Text(
                        Permissions.purpose(permission),
                        color = Color(0xFF8FB3B8),
                        fontSize = 11.sp
                    )
                }
                if (granted) {
                    Text("On", color = Cyan, fontSize = 12.sp)
                } else {
                    TextButton(onClick = { runtimeLauncher.launch(permission) }) {
                        Text("Allow", fontSize = 12.sp)
                    }
                }
            }
        }

        Text(
            "Special access",
            color = Cyan,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
        )

        SpecialRow(
            label = "Display over other apps",
            why = "Lets Hey Sona open the screen and the dialer from the background.",
            on = Permissions.canOpenFromBackground(ctx),
            button = "Allow",
            onClick = {
                try {
                    settingsLauncher.launch(Permissions.overlayIntent(ctx))
                } catch (_: Exception) {
                    Permissions.openOverlaySettings(ctx)
                }
            }
        )
        SpecialRow(
            label = "Battery optimisation",
            why = "Lets Hey Sona keep listening while the phone sleeps.",
            on = Permissions.ignoresBatteryOptimisation(ctx),
            button = "Open",
            onClick = {
                try {
                    settingsLauncher.launch(Permissions.batteryIntent(ctx))
                } catch (_: Exception) {
                    Permissions.openBatterySettings(ctx)
                }
            }
        )
        SpecialRow(
            label = "Notification access",
            why = "Lets Sona read notifications and reply through the reply button. Nothing is kept.",
            on = Permissions.notificationListenerEnabled(ctx),
            button = "Open",
            onClick = { Permissions.openNotificationListenerSettings(ctx) }
        )
        SpecialRow(
            label = "Modify system settings",
            why = "Lets Sona change the screen brightness.",
            on = Permissions.canWriteSettings(ctx),
            button = "Open",
            onClick = {
                try {
                    settingsLauncher.launch(Permissions.writeSettingsIntent(ctx))
                } catch (_: Exception) {
                    Permissions.openWriteSettings(ctx)
                }
            }
        )
        if (BuildConfig.SCREEN_CONTROL) {
            SpecialRow(
                label = "Screen control and call hang up",
                why = "Turn it on in Settings, then allow Sona here. It taps the End call button when Android blocks a normal hang up. Shows a Stop notice while acting. Never acts on banking, payment, password or OTP screens.",
                on = Permissions.accessibilityServiceEnabled(ctx),
                button = "Open",
                onClick = { Permissions.openAccessibilitySettings(ctx) }
            )
        }
        Spacer(Modifier.padding(bottom = 20.dp))
    }
}

@Composable
private fun SpecialRow(label: String, why: String, on: Boolean, button: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = if (on) Mist else Color(0xFF8FB3B8), fontSize = 13.sp)
            Text(why, color = Color(0xFF8FB3B8), fontSize = 11.sp)
        }
        if (on) {
            Text("On", color = Cyan, fontSize = 12.sp)
        } else {
            TextButton(onClick = onClick) { Text(button, fontSize = 12.sp) }
        }
    }
}
