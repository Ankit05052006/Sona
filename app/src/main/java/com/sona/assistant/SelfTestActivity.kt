package com.sona.assistant

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Opens from Settings. It shows what works on this phone and what needs a fix. */
class SelfTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sona.init(this)
        setContent {
            SonaTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    SelfTestScreen(onClose = { finish() })
                }
            }
        }
    }
}

private data class Check(val label: String, val value: String, val ok: Boolean?)

private val Good = Cyan
private val Bad = Color(0xFFFF8F7A)
private val Unknown = Color(0xFF8FB3B8)

@Composable
private fun SelfTestScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var voiceResult by remember { mutableStateOf("Not tried yet") }
    var voiceOk by remember { mutableStateOf<Boolean?>(null) }
    var modelResult by remember { mutableStateOf("Not tried yet") }
    var modelOk by remember { mutableStateOf<Boolean?>(null) }
    var modelBusy by remember { mutableStateOf(false) }
    var quickBusy by remember { mutableStateOf(false) }
    var quickResults by remember { mutableStateOf(emptyList<Check>()) }
    val quickFinished = quickResults.isNotEmpty() && quickResults.all { it.ok != null }
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh++ }
    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refresh++ }
    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refresh++ }
    val assistantLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refresh++ }

    val wakeOn = remember(refresh) { Prefs.wakeEnabled(ctx) }
    val overlayOk = remember(refresh) { Permissions.canOpenFromBackground(ctx) }
    val batteryOk = remember(refresh) { Permissions.ignoresBatteryOptimisation(ctx) }

    val permissionChecks = remember(refresh) {
        Permissions.all.map { (permission, label) ->
            val granted = Permissions.granted(ctx, permission)
            Check(label, if (granted) "On" else "Off", granted) to permission
        }
    }
    val voiceReady = remember(refresh) { SpeechOut.isReady() }
    val speechIn = remember(refresh) { SpeechRecognizer.isRecognitionAvailable(ctx) }
    val screeningRole = remember(refresh) { Permissions.screeningRoleHeld(ctx) }
    val assistantRole = remember(refresh) { Permissions.assistantRoleHeld(ctx) }
    val keySet = remember(refresh) { Prefs.anyApiKey(ctx) }
    val geminiKeySet = remember(refresh) { Prefs.userApiKeyFor(ctx, "gemini").isNotBlank() }
    val byteplusKeySet = remember(refresh) { Prefs.userApiKeyFor(ctx, "byteplus").isNotBlank() }
    val providerId = remember(refresh) { Prefs.aiProvider(ctx) }
    val providerLabel = remember(refresh) { AiProviders.byId(providerId).label }
    val modelName = remember(refresh) { AiProviders.modelFor(providerId, Prefs.aiModel(ctx)) }

    val problems = permissionChecks.count { it.first.ok != true } +
        (if (!voiceReady) 1 else 0) +
        (if (!speechIn) 1 else 0) +
        (if (modelOk == false) 1 else 0) +
        (if (voiceOk == false) 1 else 0) +
        (if (wakeOn && !overlayOk) 1 else 0) +
        (if (wakeOn && !batteryOk) 1 else 0)

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Self-test", color = Cyan, fontSize = 15.sp, letterSpacing = 4.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close", color = Cyan.copy(alpha = 0.85f), fontSize = 13.sp) }
        }

        Text(
            text = if (problems == 0) "Everything Sona needs is ready." else "$problems item(s) need a fix.",
            color = if (problems == 0) Good else Bad,
            fontSize = 14.sp,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Section("Quick check")
        Text(
            "One tap checks the microphone, speech, key and permissions. Nothing is saved.",
            color = Unknown,
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Button(
            onClick = {
                if (quickBusy) return@Button
                quickBusy = true
                quickResults = listOf("Microphone", "Speech", "Key", "Permissions")
                    .map { Check(it, "Checking…", null) }
                scope.launch {
                    try {
                        PhoneCheck.run(ctx) { r ->
                            val detail = (if (r.ok) "Pass: " else "Fail: ") + r.detail
                            quickResults = quickResults.map { old ->
                                if (old.label == r.label) Check(r.label, detail, r.ok) else old
                            }
                        }
                    } catch (_: Exception) {
                        quickResults = quickResults.map { old ->
                            if (old.ok == null) Check(old.label, "Fail: check stopped", false) else old
                        }
                    } finally {
                        quickBusy = false
                    }
                }
            },
            enabled = !quickBusy,
            shape = RoundedCornerShape(12.dp)
        ) { Text(if (quickBusy) "Checking…" else "Run quick check", fontSize = 13.sp) }
        Spacer(Modifier.height(6.dp))
        quickResults.forEach { CheckRow(it) }
        if (quickFinished) {
            val failed = quickResults.count { it.ok == false }
            Text(
                if (failed == 0) "All quick checks passed." else "$failed quick check(s) failed.",
                color = if (failed == 0) Good else Bad,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        Section("Permissions")
        permissionChecks.forEach { (check, permission) ->
            if (check.ok == true) {
                CheckRow(check)
            } else {
                CheckRow(check) {
                    TextButton(onClick = { permissionLauncher.launch(permission) }) {
                        Text("Allow", fontSize = 12.sp)
                    }
                }
            }
        }

        Section("Voice")
        CheckRow(Check("Speech input", if (speechIn) "Available" else "No speech service", speechIn))
        CheckRow(Check("Voice engine", if (voiceReady) "Ready" else "Not ready", voiceReady))
        Button(
            onClick = {
                voiceOk = null
                voiceResult = "Speaking"
                SpeechOut.speak("Sona voice test. One, two, three.") { ok ->
                    voiceOk = ok
                    voiceResult = if (ok) "Voice output works" else "No voice came out"
                }
            },
            shape = RoundedCornerShape(12.dp)
        ) { Text("Play test sound", fontSize = 13.sp) }
        Spacer(Modifier.height(6.dp))
        ResultText(voiceResult, voiceOk)

        Section("Brain")
        CheckRow(Check("AI service", providerLabel, null))
        CheckRow(Check("Gemini key", if (geminiKeySet) "Set" else "Not set", if (geminiKeySet) null else false))
        CheckRow(Check("BytePlus key", if (byteplusKeySet) "Set" else "Not set", if (byteplusKeySet) null else false))
        CheckRow(Check("Questions sent this week", Prefs.aiCallsThisWeek(ctx).toString(), null))
        CheckRow(Check("Local-only mode", if (Prefs.localOnly(ctx)) "On" else "Off", null))
        Button(
            onClick = {
                modelOk = null
                modelBusy = true
                modelResult = "Asking"
                scope.launch {
                    val reply = Llm.probe(ctx)
                    modelResult = reply
                    modelOk = reply.startsWith("Key works")
                    modelBusy = false
                }
            },
            enabled = !modelBusy,
            shape = RoundedCornerShape(12.dp)
        ) { Text(if (modelBusy) "Asking…" else "Ask the model", fontSize = 13.sp) }
        Spacer(Modifier.height(6.dp))
        ResultText(modelResult, modelOk)

        Section("Phone")
        CheckRow(
            Check(
                "Call screening role",
                when (screeningRole) {
                    true -> "On"
                    false -> "Off"
                    null -> "Not on this phone"
                },
                screeningRole
            )
        ) {
            if (screeningRole == false) {
                TextButton(onClick = { Permissions.askForScreeningRole(ctx) }) {
                    Text("Turn on", fontSize = 12.sp)
                }
            }
        }
        CheckRow(
            Check(
                "Default assistant",
                when (assistantRole) {
                    true -> "On"
                    false -> "Off"
                    null -> "Not on this phone"
                },
                assistantRole
            )
        ) {
            if (assistantRole == false) {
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
        CheckRow(
            Check(
                "Notification access",
                if (Permissions.notificationListenerEnabled(ctx)) "On" else "Off",
                Permissions.notificationListenerEnabled(ctx)
            )
        )
        CheckRow(
            Check(
                "Modify system settings",
                if (Permissions.canWriteSettings(ctx)) "On (brightness works)" else "Off (brightness needs it)",
                Permissions.canWriteSettings(ctx)
            )
        )
        CheckRow(Check("Android version", Build.VERSION.RELEASE, null))
        CheckRow(Check("Edition", if (BuildConfig.FLAVOR == "direct") "Direct" else "Play", null))

        Section("Build")
        CheckRow(Check("Model", modelName, null))
        CheckRow(Check("Key in app file", "No", null))
        CheckRow(Check("Language", Languages.nameFor(Prefs.language(ctx)), null))
        CheckRow(Check("Licence server", Prefs.serverUrl(ctx).ifBlank { "Not set" }, null))
        CheckRow(
            Check(
                "Blocked numbers",
                CallRules.list(ctx).joinToString(", ").ifBlank { "None" },
                null
            )
        )
        // Wake word: Android blocks background opens and microphone services without these.
        Section("Hey Sona")
        CheckRow(Check("Wake word", if (wakeOn) "On" else "Off", null))
        CheckRow(
            Check(
                "Display over other apps",
                if (overlayOk) "On (Sona can open the screen and dialer from the background)"
                else if (wakeOn) "Off (Android blocks Sona from opening the screen or dialer in the background)"
                else "Off",
                if (overlayOk) true else if (wakeOn) false else null
            )
        ) {
            if (!overlayOk) {
                TextButton(onClick = {
                    try { overlayLauncher.launch(Permissions.overlayIntent(ctx)) }
                    catch (_: Exception) { Permissions.openOverlaySettings(ctx) }
                }) {
                    Text("Allow", fontSize = 12.sp)
                }
            }
        }
        CheckRow(
            Check(
                "Battery optimisation",
                if (batteryOk) "Off (good for Hey Sona)"
                else if (wakeOn) "On (Android may stop Hey Sona)"
                else "On",
                if (batteryOk) true else if (wakeOn) false else null
            )
        ) {
            if (!batteryOk) {
                TextButton(onClick = {
                    try { batteryLauncher.launch(Permissions.batteryIntent(ctx)) }
                    catch (_: Exception) { Permissions.openBatterySettings(ctx) }
                }) {
                    Text("Open", fontSize = 12.sp)
                }
            }
        }
        // TTS voice: is a voice ready for the chosen language?
        val chosen = Prefs.language(ctx)
        val voiceForLang = SpeechOut.isReady() && SpeechOut.hasVoice(chosen)
        CheckRow(Check("Voice for this language", if (voiceForLang) "Ready" else "Not ready (English will be used)", voiceForLang))
        Spacer(Modifier.height(12.dp))
        Button(onClick = { shareReport(ctx) }, shape = RoundedCornerShape(12.dp)) {
            Text("Share report", fontSize = 13.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Send this to me when something fails.",
            color = Unknown,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(10.dp))
        TextButton(onClick = { refresh++ }) { Text("Refresh checks", color = Cyan, fontSize = 13.sp) }
        Spacer(Modifier.height(24.dp))
    }
}

private fun shareReport(ctx: android.content.Context) {
    val text = Report.build(ctx)
    try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Sona report")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(send, "Share Sona report"))
    } catch (_: Exception) {
    }
}

@Composable
private fun Section(title: String) {
    Text(
        text = title,
        color = Cyan,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun CheckRow(check: Check, action: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(check.label, color = Mist, fontSize = 13.sp)
            Text(check.value, color = when (check.ok) { true -> Good; false -> Bad; null -> Unknown }, fontSize = 12.sp)
        }
        if (action != null) action()
    }
}

@Composable
private fun ResultText(text: String, ok: Boolean?) {
    Text(
        text = text,
        color = when (ok) { true -> Good; false -> Bad; null -> Unknown },
        fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
}
