package com.sona.assistant

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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

@Composable
fun SettingsDialog(onClose: () -> Unit, onLargeTextChange: ((Boolean) -> Unit)? = null) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(Prefs.userName(ctx)) }
    var voice by remember { mutableStateOf(Prefs.voiceOn(ctx)) }
    var whisper by remember { mutableStateOf(Prefs.whisperMode(ctx)) }
    var callerAnnounce by remember { mutableStateOf(Prefs.callerAnnounce(ctx)) }
    var simpleMode by remember { mutableStateOf(Prefs.simpleMode(ctx)) }
    var speechRate by remember { mutableStateOf(Prefs.speechRate(ctx)) }
    var geminiKey by remember { mutableStateOf(Prefs.userApiKeyFor(ctx, "gemini")) }
    var byteplusKey by remember { mutableStateOf(Prefs.userApiKeyFor(ctx, "byteplus")) }
    var rejectUnknown by remember { mutableStateOf(Prefs.rejectUnknown(ctx)) }
    var wake by remember { mutableStateOf(Prefs.wakeEnabled(ctx)) }
    var localOnly by remember { mutableStateOf(Prefs.localOnly(ctx)) }
    var reduceMotion by remember { mutableStateOf(Prefs.reduceMotion(ctx)) }
    var largeText by remember { mutableStateOf(Prefs.largeText(ctx)) }
    var screenConsent by remember { mutableStateOf(Prefs.screenAgentConsent(ctx)) }
    var language by remember { mutableStateOf(Prefs.language(ctx)) }
    var langOpen by remember { mutableStateOf(false) }
    var provider by remember { mutableStateOf(Prefs.aiProvider(ctx)) }
    var providerOpen by remember { mutableStateOf(false) }
    var model by remember { mutableStateOf(Prefs.aiModel(ctx)) }
    var server by remember { mutableStateOf(Prefs.serverUrl(ctx)) }
    var refresh by remember { mutableStateOf(0) }
    var search by remember { mutableStateOf("") }
    var offlineSpeech by remember { mutableStateOf(Prefs.preferOfflineSpeech(ctx)) }
    var backupMsg by remember { mutableStateOf("") }
    var backupPassword by remember { mutableStateOf("") }

    /** Reloads every field from saved settings, used after a backup restore. */
    fun loadFromPrefs() {
        name = Prefs.userName(ctx)
        voice = Prefs.voiceOn(ctx)
        whisper = Prefs.whisperMode(ctx)
        callerAnnounce = Prefs.callerAnnounce(ctx)
        simpleMode = Prefs.simpleMode(ctx)
        speechRate = Prefs.speechRate(ctx)
        rejectUnknown = Prefs.rejectUnknown(ctx)
        wake = Prefs.wakeEnabled(ctx)
        localOnly = Prefs.localOnly(ctx)
        reduceMotion = Prefs.reduceMotion(ctx)
        largeText = Prefs.largeText(ctx)
        screenConsent = Prefs.screenAgentConsent(ctx)
        language = Prefs.language(ctx)
        provider = Prefs.aiProvider(ctx)
        geminiKey = Prefs.userApiKeyFor(ctx, "gemini")
        byteplusKey = Prefs.userApiKeyFor(ctx, "byteplus")
        model = Prefs.aiModel(ctx)
        server = Prefs.serverUrl(ctx)
        offlineSpeech = Prefs.preferOfflineSpeech(ctx)
        langOpen = false
        providerOpen = false
    }

    fun matches(vararg words: String): Boolean =
        search.isBlank() || words.any { it.contains(search, true) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refresh++
        if (Prefs.wakeEnabled(ctx) && Permissions.granted(ctx, Manifest.permission.RECORD_AUDIO)) {
            WakeService.start(ctx)
        }
    }
    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refresh++ }
    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refresh++ }

    val assistantLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refresh++ }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            backupMsg = try {
                ctx.contentResolver.openOutputStream(uri)?.use {
                    it.write(Backup.export(ctx, backupPassword).toByteArray(Charsets.UTF_8))
                }
                if (backupPassword.isBlank())
                    "Backup saved as plain text. Keep the file private or set a password next time."
                else "Backup saved with a password. Keep the password safe; it cannot be recovered."
            } catch (e: Exception) {
                "Could not save the backup."
            }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            backupMsg = try {
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = Backup.restoreResult(ctx, text, backupPassword)
                if (result.ok) {
                    loadFromPrefs()
                    onLargeTextChange?.invoke(largeText)
                }
                refresh++
                result.message
            } catch (e: Exception) {
                "Could not read the backup file."
            }
        }
    }

    fun save() {
        Prefs.setUserName(ctx, name.trim())
        Prefs.setVoiceOn(ctx, voice)
        Prefs.setWhisperMode(ctx, whisper)
        Prefs.setCallerAnnounce(ctx, callerAnnounce)
        Prefs.setSimpleMode(ctx, simpleMode)
        Prefs.setSpeechRate(ctx, speechRate)
        Prefs.setPreferOfflineSpeech(ctx, offlineSpeech)
        Prefs.setAiProvider(ctx, provider)
        Prefs.setApiKeyFor(ctx, "gemini", geminiKey.trim())
        Prefs.setApiKeyFor(ctx, "byteplus", byteplusKey.trim())
        Prefs.setRejectUnknown(ctx, rejectUnknown)
        Prefs.setWakeEnabled(ctx, wake)
        Prefs.setLocalOnly(ctx, localOnly)
        Prefs.setReduceMotion(ctx, reduceMotion)
        Prefs.setAiModel(ctx, model.trim())
        Prefs.setServerUrl(ctx, server.trim())
        Prefs.setLanguage(ctx, language)
        SpeechOut.setLanguage(language)
        if (wake && Permissions.granted(ctx, Manifest.permission.RECORD_AUDIO)) WakeService.start(ctx)
        else WakeService.stop(ctx)
    }

    fun finish() {
        save()
        onClose()
    }

    Dialog(onDismissRequest = { finish() }) {
        Surface(shape = RoundedCornerShape(20.dp), color = InkSoft) {
            Column(
                Modifier
                    .padding(20.dp)
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Settings", color = Cyan, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search settings") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                if (matches("You", "name", "profile")) {
                    Text("Profile", color = Cyan, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                Box {
                    OutlinedButton(
                        onClick = { langOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Language: " + Languages.labelFor(language), color = Mist, fontSize = 13.sp)
                    }
                    DropdownMenu(expanded = langOpen, onDismissRequest = { langOpen = false }) {
                        Languages.all.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(Languages.labelFor(item.code), fontSize = 13.sp) },
                                onClick = { language = item.code; langOpen = false }
                            )
                        }
                    }
                }
                Text(
                    "Uses your phone's voice service. If the phone has no voice for a language, Sona speaks English.",
                    color = Color(0xFF8FB3B8),
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(10.dp))

                Box {
                    OutlinedButton(
                        onClick = { providerOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            "AI service: " + AiProviders.byId(provider).label,
                            color = Mist,
                            fontSize = 13.sp
                        )
                    }
                    DropdownMenu(expanded = providerOpen, onDismissRequest = { providerOpen = false }) {
                        AiProviders.all.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.label, fontSize = 13.sp) },
                                onClick = {
                                    if (item.id != provider) {
                                        provider = item.id
                                        model = ""
                                    }
                                    providerOpen = false
                                }
                            )
                        }
                    }
                }
                Text(AiProviders.byId(provider).note, color = Color(0xFF8FB3B8), fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = geminiKey,
                    onValueChange = { geminiKey = it },
                    label = { Text("Google Gemini key") },
                    placeholder = {
                        Text(if (geminiKey.isNotBlank()) "Key is set" else "Not set. Paste your Gemini key here")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = byteplusKey,
                    onValueChange = { byteplusKey = it },
                    label = { Text("BytePlus key") },
                    placeholder = {
                        Text(if (byteplusKey.isNotBlank()) "Key is set" else "Not set. Paste your BytePlus key here")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Keys are stored encrypted with the Android Keystore. They are never saved to the backup file or inside the APK.",
                    color = Color(0xFF8FB3B8), fontSize = 11.sp
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model name") },
                    placeholder = { Text(AiProviders.byId(provider).defaultModel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    label = { Text("Licence server") },
                    placeholder = { Text("Empty = use the key above") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Speak answers", color = Mist, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    Switch(checked = voice, onCheckedChange = { voice = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Whisper mode", color = Mist, fontSize = 14.sp)
                        Text("Quiet, slower voice and lower volume for night use.", color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    Switch(checked = whisper, onCheckedChange = { whisper = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Voice speed", color = Mist, fontSize = 14.sp)
                        Text(VoiceOptions.label(speechRate), color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    TextButton(onClick = { speechRate = VoiceOptions.nextRate(speechRate) }) {
                        Text("Change", fontSize = 12.sp)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Prefer offline speech", color = Mist, fontSize = 14.sp)
                        Text("Uses the phone's own speech model when it is installed. Works without internet. If it is not installed, Sona falls back on a network error on Android 13 and newer.", color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    Switch(checked = offlineSpeech, onCheckedChange = { offlineSpeech = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Announce caller", color = Mist, fontSize = 14.sp)
                        Text("Speaks the caller name when the phone rings.", color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    Switch(checked = callerAnnounce, onCheckedChange = { callerAnnounce = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Simple mode", color = Mist, fontSize = 14.sp)
                        Text("Big buttons for Call, Weather, Time and Help on the home screen.", color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    Switch(checked = simpleMode, onCheckedChange = { simpleMode = it })
                }


                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Blocked numbers", color = Mist, fontSize = 14.sp)
                        Text(
                            if (CallRules.list(ctx).isEmpty()) "None. Say: block 9876"
                            else CallRules.list(ctx).joinToString(", "),
                            color = Color(0xFF8FB3B8),
                            fontSize = 11.sp
                        )
                    }
                    if (CallRules.list(ctx).isNotEmpty()) {
                        TextButton(onClick = { CallRules.clear(ctx); refresh++ }) {
                            Text("Clear", fontSize = 12.sp)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Reject unknown callers", color = Mist, fontSize = 14.sp)
                        Text("Needs the call screening role.", color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    Switch(checked = rejectUnknown, onCheckedChange = { rejectUnknown = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Local-only mode", color = Mist, fontSize = 14.sp)
                        Text("No AI or network calls. Commands, maths, converter, jokes, reminders and notes still work.", color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    Switch(checked = localOnly, onCheckedChange = { localOnly = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Reduce motion", color = Mist, fontSize = 14.sp)
                        Text("The orb shows static colour instead of moving.", color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    Switch(checked = reduceMotion, onCheckedChange = { reduceMotion = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Large text", color = Mist, fontSize = 14.sp)
                        Text("Makes chat and buttons bigger on screen.", color = Color(0xFF8FB3B8), fontSize = 11.sp)
                    }
                    Switch(
                        checked = largeText,
                        onCheckedChange = {
                            largeText = it
                            Prefs.setLargeText(ctx, it)
                            onLargeTextChange?.invoke(it)
                        }
                    )
                }

                if (BuildConfig.SCREEN_CONTROL) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Screen control and call hang up", color = Mist, fontSize = 14.sp)
                            Text(
                                "Optional accessibility agent. Off by default. It taps the End call button when Android blocks a normal hang up. " +
                                    "It asks yes or cancel before each other action, shows a Stop notice while acting, keeps a local action log, and never acts on " +
                                    "banking, payment, password or OTP screens.",
                                color = Color(0xFF8FB3B8),
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = screenConsent,
                            onCheckedChange = {
                                screenConsent = it
                                Prefs.setScreenAgentConsent(ctx, it)
                                refresh++
                            }
                        )
                    }
                    if (screenConsent) {
                        OutlinedButton(
                            onClick = { Permissions.openAccessibilitySettings(ctx) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Open Accessibility settings", fontSize = 12.sp)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hey Sona wake word", color = Mist, fontSize = 14.sp)
                        Text(
                            when {
                                !wake -> "Off. Sona listens only when you tap Talk."
                                !Permissions.granted(ctx, Manifest.permission.RECORD_AUDIO) ->
                                    "Allow Microphone below first."
                                else -> "Sona listens for \"Hey Sona\" while the phone is on. Uses battery. Turn off to stop the microphone."
                            },
                            color = Color(0xFF8FB3B8),
                            fontSize = 11.sp
                        )
                    }
                    Switch(checked = wake, onCheckedChange = { wake = it })
                }

                if (wake) {
                    val overlayOk = Permissions.canOpenFromBackground(ctx)
                    val batteryOk = Permissions.ignoresBatteryOptimisation(ctx)
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Open from background", color = Mist, fontSize = 13.sp)
                            Text(
                                if (overlayOk)
                                    "On. Sona can open the screen and the dialer from the background."
                                else
                                    "Off. Android blocks Sona from opening the screen or the dialer from the background. Turn on Display over other apps for Sona.",
                                color = if (overlayOk) Color(0xFF8FB3B8) else Color(0xFFFFB86B),
                                fontSize = 11.sp
                            )
                        }
                        if (!overlayOk) {
                            TextButton(onClick = {
                                try { overlayLauncher.launch(Permissions.overlayIntent(ctx)) }
                                catch (_: Exception) { Permissions.openOverlaySettings(ctx) }
                            }) {
                                Text("Allow", fontSize = 12.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Battery optimisation", color = Mist, fontSize = 13.sp)
                            Text(
                                if (batteryOk)
                                    "Off. Sona can keep listening for \"Hey Sona\"."
                                else
                                    "On. Android may stop \"Hey Sona\". Set Sona to Unrestricted.",
                                color = if (batteryOk) Color(0xFF8FB3B8) else Color(0xFFFFB86B),
                                fontSize = 11.sp
                            )
                        }
                        if (!batteryOk) {
                            TextButton(onClick = {
                                try { batteryLauncher.launch(Permissions.batteryIntent(ctx)) }
                                catch (_: Exception) { Permissions.openBatterySettings(ctx) }
                            }) {
                                Text("Open", fontSize = 12.sp)
                            }
                        }
                    }
                }

                val falseWakes = Prefs.falseWakes(ctx)
                if (falseWakes > 0) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Wrong wakes reported: $falseWakes", color = Mist, fontSize = 13.sp)
                            Text(
                                if (Prefs.wakeStrict(ctx)) "Stricter wake matching is on. Say 'wrong wake' to Sona if it happens again."
                                else "Say 'wrong wake' to Sona. After two reports the wake matching becomes stricter.",
                                color = Color(0xFF8FB3B8), fontSize = 11.sp
                            )
                        }
                        TextButton(onClick = {
                            Prefs.resetFalseWakes(ctx)
                            WakeService.reload(ctx)
                            refresh++
                        }) {
                            Text("Reset", fontSize = 12.sp)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Backup", color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Saves notes, expenses, reminders, names and settings to a file. The API key is never saved. Add a password to lock the file. A plain file is not locked, so keep it private.",
                    color = Color(0xFF8FB3B8), fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = backupPassword,
                    onValueChange = { backupPassword = it },
                    label = { Text("Backup password (optional)") },
                    placeholder = { Text("Empty = plain file") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            save()
                            try { exportBackupLauncher.launch("sona-backup.txt") } catch (_: Exception) { backupMsg = "Could not open the file picker." }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Save backup", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            try { importBackupLauncher.launch(arrayOf("text/plain", "*/*")) } catch (_: Exception) { backupMsg = "Could not open the file picker." }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Restore backup", fontSize = 12.sp)
                    }
                }
                if (backupMsg.isNotBlank()) {
                    Text(backupMsg, color = Color(0xFF8FB3B8), fontSize = 11.sp)
                }

                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = {
                        save()
                        ctx.startActivity(Intent(ctx, PermissionDashboard::class.java))
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Permission dashboard")
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        save()
                        ctx.startActivity(Intent(ctx, RemindersActivity::class.java))
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Reminders")
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        save()
                        ctx.startActivity(Intent(ctx, SelfTestActivity::class.java))
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Self-test: see what works")
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = Color(0xFF20404A))
                Spacer(Modifier.height(10.dp))
                Text("Permissions", color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Medium)

                // refresh makes the rows read the permission state again after a dialog closes
                key(refresh) {
                    Column {
                        Permissions.all.forEach { (permission, label) ->
                            val granted = Permissions.granted(ctx, permission)
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    label,
                                    color = if (granted) Mist else Color(0xFF8FB3B8),
                                    fontSize = 13.sp
                                )
                                Spacer(Modifier.weight(1f))
                                if (granted) {
                                    Text("On", color = Cyan, fontSize = 12.sp)
                                } else {
                                    TextButton(onClick = { permissionLauncher.launch(permission) }) {
                                        Text("Allow", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (Permissions.screeningRoleHeld(ctx) != null) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Call screening role", color = Mist, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        if (Permissions.screeningRoleHeld(ctx) == true) {
                            Text("On", color = Cyan, fontSize = 12.sp)
                        } else {
                            TextButton(onClick = { Permissions.askForScreeningRole(ctx) }) {
                                Text("Turn on", fontSize = 12.sp)
                            }
                        }
                    }
                }

                val assistantRole = Permissions.assistantRoleHeld(ctx)
                if (assistantRole != null) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Default assistant", color = Mist, fontSize = 13.sp)
                            Text(
                                if (assistantRole)
                                    "On. Long-press the home button or use the assistant gesture to open Sona."
                                else
                                    "Off. Make Sona your default assistant to open it with the home button.",
                                color = Color(0xFF8FB3B8),
                                fontSize = 11.sp
                            )
                        }
                        if (assistantRole) {
                            Text("On", color = Cyan, fontSize = 12.sp)
                        } else {
                            TextButton(onClick = {
                                val intent = Permissions.assistantRoleIntent(ctx)
                                if (intent != null) {
                                    try {
                                        assistantLauncher.launch(intent)
                                    } catch (_: Exception) {
                                        Permissions.askForAssistantRole(ctx)
                                    }
                                } else {
                                    Permissions.askForAssistantRole(ctx)
                                }
                            }) {
                                Text("Turn on", fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { finish() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save and close")
                }
            }
        }
    }
}
