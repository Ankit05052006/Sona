package com.sona.assistant

import android.Manifest
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    /** True while the onboarding flow is shown. */
    private var onboarding by mutableStateOf(false)
    /** True when the permission ask came from a Talk tap, so listening starts after Allow. */
    private var startAfterAllow = false
    /** True when the notice was opened by a Talk tap, not by the first-run check. */
    private var noticeFromTalk = false
    /** True while the phone is locked with a PIN, pattern, password or biometric. */
    private var locked by mutableStateOf(false)
    /** True when the user turned on the Large text setting. */
    private var largeText by mutableStateOf(false)
    private var lockReceiverRegistered = false

    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    locked = LockPrivacy.isSecureLocked(this@MainActivity)
                }
                Intent.ACTION_USER_PRESENT -> {
                    locked = LockPrivacy.isSecureLocked(this@MainActivity)
                }
            }
        }
    }

    private val micLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (startAfterAllow) Sona.startListening()
            else if (Prefs.onboardingSeen(this)) {
                Sona.pushSystem("Microphone is on. Tap Talk to Sona to speak.")
            } else {
                onboarding = true
            }
        } else {
            Sona.pushSystem("I need the microphone to hear you. Allow it in Settings.")
        }
        startAfterAllow = false
    }

    private fun micGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sona.init(this)
        locked = LockPrivacy.isSecureLocked(this)
        largeText = Prefs.largeText(this)
        registerLockReceiver()
        handleLaunchIntent(intent)
        // Keep the wake word listener alive if the user turned it on.
        // Skip it when a wake word just started Sona, so it does not listen twice.
        if (Prefs.wakeEnabled(this) && micGranted() && Sona.state.value == SonaState.IDLE) {
            WakeService.start(this)
        }
        // First run: show onboarding instead of the microphone notice.
        if (!micGranted() && !Prefs.onboardingSeen(this) && !Prefs.micNoticeShown(this)) {
            onboarding = true
        }
        setContent {
            SonaTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    SonaScreen(
                        onTalk = { onTalkPressed() },
                        onboarding = onboarding,
                        locked = locked,
                        largeText = largeText,
                        onLargeTextChange = { largeText = it },
                        onMicContinue = {
                            Prefs.setOnboardingSeen(this, true)
                            onboarding = false
                            if (!micGranted()) {
                                startAfterAllow = true
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onMicClose = {
                            Prefs.setMicNoticeShown(this, true)
                            onboarding = false
                            startAfterAllow = false
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        AppForeground.setVisible(true)
        WakeService.instance?.onUiShown()
        locked = LockPrivacy.isSecureLocked(this)
        // Android may stop the wake service in the background. Bring it back when Sona is open.
        if (Prefs.wakeEnabled(this) && micGranted() && Sona.state.value == SonaState.IDLE) {
            WakeService.start(this)
        }
    }

    override fun onPause() {
        super.onPause()
        AppForeground.setVisible(false)
    }

    override fun onDestroy() {
        if (lockReceiverRegistered) {
            try {
                unregisterReceiver(lockReceiver)
            } catch (_: Exception) {
            }
            lockReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun registerLockReceiver() {
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(this, lockReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            lockReceiverRegistered = true
        } catch (e: Exception) {
            Log.w("SonaMain", "lock receiver failed", e)
        }
    }

    /**
     * Handles a wake word open or a default-assistant launch.
     * Shows over the lock screen and listens at once, like Siri on a locked iPhone.
     */
    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val wake = intent.getBooleanExtra(WakeService.EXTRA_WAKE, false)
        val assist = intent.getBooleanExtra(SonaAssist.EXTRA_ASSIST, false) ||
            intent.action == Intent.ACTION_ASSIST
        if (!wake && !assist) return
        showOverLock()
        // A wake word open already starts listening in WakeService.wake().
        if (wake) return
        if (micGranted()) {
            when (Sona.state.value) {
                SonaState.IDLE -> Sona.startListening()
                // Speaking: the assistant button stops the voice and listens (barge-in).
                SonaState.SPEAKING -> Sona.bargeIn()
                else -> {}
            }
        }
    }

    /** Turns the screen on and shows Sona over the lock screen. */
    private fun showOverLock() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        try {
            val km = getSystemService(KeyguardManager::class.java)
            if (km?.isKeyguardLocked == true && !km.isDeviceSecure) {
                km.requestDismissKeyguard(this, null)
            }
        } catch (_: Exception) {
        }
    }

    private fun onTalkPressed() {
        if (!micGranted()) {
            if (!Prefs.micNoticeShown(this) && !Prefs.onboardingSeen(this)) {
                onboarding = true
            } else {
                startAfterAllow = true
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            return
        }
        when (Sona.state.value) {
            SonaState.LISTENING -> Sona.stopListening()
            SonaState.SPEAKING -> Sona.bargeIn()
            else -> Sona.startListening()
        }
    }
}

@Composable
private fun SonaScreen(
    onTalk: () -> Unit,
    onboarding: Boolean,
    locked: Boolean,
    largeText: Boolean,
    onLargeTextChange: (Boolean) -> Unit,
    onMicContinue: () -> Unit,
    onMicClose: () -> Unit
) {
    val state by Sona.state.collectAsState()
    val lines by Sona.lines.collectAsState()
    val heard by Sona.heard.collectAsState()
    val notice by Sona.notice.collectAsState()
    val refused by Sona.licenceRefused.collectAsState()
    val confirmQuestion by PendingConfirm.question.collectAsState()
    val contactChoice by PendingCall.choiceFlow.collectAsState()
    val context = LocalContext.current
    var simple by remember { mutableStateOf(Prefs.simpleMode(context)) }
    // Read favourites on each recomposition, so a new favourite appears after the reply.
    val favourites = Prefs.favourites(context)
    // While the phone is locked, show the voice screen only: no chat, settings or private data.
    if (locked) {
        LockedScreen(state = state, heard = heard, notice = notice, onTalk = onTalk)
        return
    }
    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = baseDensity.density,
            fontScale = if (largeText) baseDensity.fontScale * 1.3f else baseDensity.fontScale
        )
    ) {
    var input by remember { mutableStateOf("") }
    var settings by remember { mutableStateOf(false) }
    val send: () -> Unit = {
        if (input.isNotBlank()) {
            Sona.submit(input)
            input = ""
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.size - 1)
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SONA", color = Cyan, fontSize = 15.sp, letterSpacing = 6.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { Sona.forgetChat() }) {
                Text("Forget this chat", color = Cyan.copy(alpha = 0.7f), fontSize = 12.sp)
            }
            TextButton(onClick = { settings = true }) {
                Text("Settings", color = Cyan.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }

        if (onboarding) {
            OnboardingScreen(onContinue = onMicContinue)
        } else if (!Prefs.reduceMotion(context)) {
            Orb(state, Modifier.fillMaxWidth().height(186.dp))
        } else {
            ColoredOrb(state, Modifier.fillMaxWidth().height(186.dp))
        }

        Text(
            text = statusText(state, heard),
            color = Color(0xFF8FB3B8),
            fontSize = 13.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            maxLines = 2
        )

        if (refused) {
            Spacer(Modifier.height(10.dp))
            LicenceNotice(id = Install.id(context), onClose = { Sona.clearLicenceRefused() })
        }

        if (confirmQuestion != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = InkSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(confirmQuestion.orEmpty(), color = Mist, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { Sona.submit("yes") },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text("Yes", fontSize = 13.sp)
                        }
                        TextButton(onClick = { Sona.submit("cancel") }) {
                            Text("Cancel", color = Mist, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        contactChoice?.let { choice ->
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = InkSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Choose a contact", color = Mist, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ChoiceCard.items(choice.options).forEach { item ->
                            TextButton(onClick = { Sona.submit(item.command) }) {
                                Text(item.label, color = Cyan, fontSize = 14.sp)
                            }
                        }
                        TextButton(onClick = { Sona.submit("cancel") }) {
                            Text("Cancel", color = Mist, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        if (simple) {
            Spacer(Modifier.height(8.dp))
            SimpleButtons(
                favourites = favourites,
                onCommand = { Sona.submit(it) },
                onOpen = { Actions.openApp(context, it) }
            )
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(lines) { line -> Bubble(line) }
        }

        // Context-aware suggestion chips, learned only from local time and usage.
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SuggestionRanker.chips().forEach { chip ->
                Surface(shape = RoundedCornerShape(999.dp), color = InkSoft) {
                    TextButton(onClick = { Sona.submit(chip) }) {
                        Text(chip, color = Cyan, fontSize = 12.sp)
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f).onPreviewKeyEvent { event ->
                    // a hardware Enter key should send, like the Send button
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter)
                    ) {
                        send()
                        true
                    } else {
                        false
                    }
                },
                placeholder = { Text("Type a command", fontSize = 14.sp) },
                textStyle = TextStyle(fontSize = 14.sp),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(onSend = { send() })
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = send,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text("Send")
            }
        }

        Button(
            onClick = onTalk,
            modifier = Modifier.fillMaxWidth().height(if (simple) 70.dp else 52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                when (state) {
                    SonaState.LISTENING -> "Stop"
                    SonaState.SPEAKING -> "Stop and talk"
                    else -> "Talk to Sona"
                },
                fontSize = if (simple) 19.sp else 15.sp
            )
        }
        Spacer(Modifier.height(10.dp))
    }

    if (settings) SettingsDialog(
        onClose = {
            settings = false
            simple = Prefs.simpleMode(context)
        },
        onLargeTextChange = onLargeTextChange
    )
    }
}

/** Big buttons for Simple mode: favourites, Call, Weather, Time and Help. */
@Composable
private fun SimpleButtons(
    favourites: List<String>,
    onCommand: (String) -> Unit,
    onOpen: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        favourites.forEach { name ->
            Button(
                onClick = { onCommand("call $name") },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Call $name", fontSize = 18.sp) }
        }
        Button(
            onClick = { onOpen("Phone") },
            modifier = Modifier.fillMaxWidth().height(62.dp),
            shape = RoundedCornerShape(16.dp)
        ) { Text("Call", fontSize = 20.sp) }
        Button(
            onClick = { onCommand("weather") },
            modifier = Modifier.fillMaxWidth().height(62.dp),
            shape = RoundedCornerShape(16.dp)
        ) { Text("Weather", fontSize = 20.sp) }
        Button(
            onClick = { onCommand("what time is it") },
            modifier = Modifier.fillMaxWidth().height(62.dp),
            shape = RoundedCornerShape(16.dp)
        ) { Text("Time", fontSize = 20.sp) }
        Button(
            onClick = { onCommand("what can you do") },
            modifier = Modifier.fillMaxWidth().height(62.dp),
            shape = RoundedCornerShape(16.dp)
        ) { Text("Help", fontSize = 20.sp) }
    }
}

/** Shown while the phone is locked. Voice works here, but private chat and settings stay hidden. */
@Composable
private fun LockedScreen(state: SonaState, heard: String, notice: String, onTalk: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("SONA", color = Cyan, fontSize = 15.sp, letterSpacing = 6.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(14.dp))
        Orb(state, Modifier.fillMaxWidth().height(150.dp))
        Text(
            text = statusText(state, heard),
            color = Color(0xFF8FB3B8),
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )
        if (notice.isNotBlank() && state == SonaState.IDLE) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = notice,
                color = Color(0xFFFFB86B),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onTalk,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                when (state) {
                    SonaState.LISTENING -> "Stop"
                    SonaState.SPEAKING -> "Stop and talk"
                    else -> "Talk to Sona"
                },
                fontSize = 17.sp
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Sona works on the lock screen. Unlock to see the chat.",
            color = Color(0xFF8FB3B8),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

/** Onboarding flow: 3 plain‑language screens that replace the microphone notice on first start. */
@Composable
private fun OnboardingScreen(onContinue: () -> Unit) {
    val ctx = LocalContext.current
    var page by remember { mutableStateOf(1) }

    when (page) {
        1 -> OnboardingPage(
            title = "Welcome to Sona",
            body = "Sona is your personal voice assistant. Tap Talk to speak, or type your command. Sona can make calls, set alarms, play music, answer questions, and much more.",
            onContinue = { page = 2 }
        )
        2 -> OnboardingPage(
            title = "Permissions",
            body = "Sona needs the microphone to hear you. It also needs phone and contacts permissions to place calls and block numbers. All voice data stays on your phone. No recordings are saved.",
            onContinue = { page = 3 }
        )
        3 -> OnboardingPage(
            title = "Get started",
            body = "Tap Talk and say a command like \"what time is it\" or \"open camera\". You can change permissions and settings anytime in the Settings screen.",
            onContinue = { onContinue() }
        )
    }
}

@Composable
private fun OnboardingPage(title: String, body: String, onContinue: () -> Unit) {
    Dialog(onDismissRequest = { onContinue() }) {
        Surface(shape = RoundedCornerShape(20.dp), color = InkSoft) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    title,
                    color = Cyan,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    body,
                    color = Mist,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Continue")
                }
            }
        }
    }
}

/** Short microphone disclosure shown once, before Android asks for the microphone permission. */
@Composable
private fun MicrophoneNotice(onContinue: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(20.dp), color = InkSoft) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "Sona uses your microphone",
                    color = Cyan,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Sona listens after you tap Talk to Sona. If you turn on the Hey Sona wake word in " +
                        "Settings, Sona also listens for that phrase while the phone is on. It turns your speech " +
                        "into text. The text goes to the AI model to get an answer. Sona does not save recordings. " +
                        "You can type your commands instead.",
                    color = Mist,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Continue")
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text("Not now", color = Mist, fontSize = 13.sp)
                }
            }
        }
    }
}

/** Shown when the licence server refuses this phone. The id is easy to copy. */
@Composable
private fun LicenceNotice(id: String, onClose: () -> Unit) {
    var copied by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    Surface(
        color = Color(0xFF3A1E24),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "This phone is not licensed. Send this licence id to support.",
                color = Color(0xFFF3C6CB),
                fontSize = 13.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(id, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(id))
                        copied = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(if (copied) "Copied" else "Copy id", fontSize = 13.sp)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onClose) {
                    Text("Close", color = Mist, fontSize = 13.sp)
                }
            }
        }
    }
}

private fun statusText(state: SonaState, heard: String): String = when (state) {
    SonaState.LISTENING -> if (heard.isBlank()) "Listening" else "“$heard”"
    SonaState.THINKING -> "Working on it"
    SonaState.SPEAKING -> "Speaking"
    SonaState.IDLE -> "Sona is ready"
}

@Composable
private fun ColoredOrb(state: SonaState, modifier: Modifier = Modifier) {
    val color = when (state) {
        SonaState.LISTENING -> Color(0xFF2DE2E6)
        SonaState.THINKING -> Color(0xFFFD4DA6)
        SonaState.SPEAKING -> Color(0xFFFFB86B)
        SonaState.IDLE -> Color(0xFF12101F)
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(color = color, radius = size.minDimension / 2f, center = center)
        }
    }
}

@Composable
private fun Orb(state: SonaState, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(
                durationMillis = if (state == SonaState.THINKING) 1500 else 9000,
                easing = LinearEasing
            )
        ),
        label = "spin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val glow = when (state) {
        SonaState.LISTENING -> 0.55f
        SonaState.THINKING -> 0.40f
        SonaState.SPEAKING -> 0.34f
        SonaState.IDLE -> 0.20f
    }
    val orbColor = when (state) {
        SonaState.LISTENING -> Color(0xFF2DE2E6)
        SonaState.THINKING -> Color(0xFFFD4DA6)
        SonaState.SPEAKING -> Color(0xFFFFB86B)
        SonaState.IDLE -> Cyan
    }

    Canvas(modifier) {
        val radius = size.minDimension / 2f
        val c = center
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orbColor.copy(alpha = glow), Color.Transparent),
                center = c,
                radius = radius
            ),
            radius = radius * pulse,
            center = c
        )
        drawCircle(
            color = Mist.copy(alpha = 0.07f),
            radius = radius * 0.66f,
            center = c,
            style = Stroke(1.dp.toPx())
        )
        rotate(spin) {
            drawArc(
                color = orbColor,
                startAngle = -20f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(c.x - radius * 0.66f, c.y - radius * 0.66f),
                size = Size(radius * 1.32f, radius * 1.32f),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        rotate(-spin * 1.7f) {
            drawArc(
                color = orbColor.copy(alpha = 0.45f),
                startAngle = 120f,
                sweepAngle = 40f,
                useCenter = false,
                topLeft = Offset(c.x - radius * 0.44f, c.y - radius * 0.44f),
                size = Size(radius * 0.88f, radius * 0.88f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        drawCircle(color = orbColor.copy(alpha = 0.9f), radius = radius * 0.13f * pulse, center = c)
    }
}

@Composable
private fun Bubble(line: Line) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (line.fromSona) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            color = if (line.fromSona) InkSoft else Color(0xFF13333B),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Text(
                text = line.text,
                color = if (line.fromSona) Mist else Cyan,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}
