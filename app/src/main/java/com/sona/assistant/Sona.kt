package com.sona.assistant

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class SonaState { IDLE, LISTENING, THINKING, SPEAKING }

data class Line(val fromSona: Boolean, val text: String)

/** The small brain of the app: one place for state, speech and the command pipeline. */
object Sona {
    private const val TAG = "Sona"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(SonaState.IDLE)
    val state: StateFlow<SonaState> = _state

    private val _lines = MutableStateFlow(
        listOf(Line(true, "Sona is ready. Tap Talk, or type below."))
    )
    val lines: StateFlow<List<Line>> = _lines

    private val _heard = MutableStateFlow("")
    val heard: StateFlow<String> = _heard

    /** True when the licence server says this phone is not licensed. */
    private val _licenceRefused = MutableStateFlow(false)
    val licenceRefused: StateFlow<Boolean> = _licenceRefused

    fun forgetChat() {
        val c = context ?: return
        PendingConfirm.clear()
        PendingCall.clear()
        PendingReminder.clear()
        MemoryStore.clear(c)
        Prefs.setChatHistory(c, "")
        _lines.value = listOf(Line(true, "Sona is ready. Tap Talk, or type below."))
    }

    fun clearLicenceRefused() {
        _licenceRefused.value = false
    }

    private var context: Context? = null
    private var speechIn: SpeechIn? = null

    fun init(c: Context) {
        Prefs.applyBuiltInKeys(c)
        if (context == null) {
            context = c.applicationContext
            // Bring back the last chat lines after a restart.
            val saved = ChatHistory.decode(Prefs.chatHistory(context!!))
            if (saved.isNotEmpty()) _lines.value = saved
        }
        SpeechOut.init(c)
        Llm.onRefused = { _licenceRefused.value = true }
    }

    private fun saveHistory() {
        val c = context ?: return
        Prefs.setChatHistory(c, ChatHistory.encode(_lines.value))
    }

    private fun push(line: Line) {
        _lines.value = (_lines.value + line).takeLast(60)
        saveHistory()
    }

    fun pushSystem(text: String) = push(Line(true, text))

    private fun replaceLastFromSona(text: String) {
        val cur = _lines.value.toMutableList()
        val idx = cur.indexOfLast { it.fromSona }
        if (idx >= 0) cur[idx] = Line(true, text) else cur.add(Line(true, text))
        _lines.value = cur.takeLast(60)
        saveHistory()
    }

    /** Run one sentence through the command layer, then the model. */
    fun submit(input: String) {
        val text = input.trim()
        val c = context ?: return
        if (text.isEmpty()) return
        // Never handle private data while the phone is locked with a secure lock.
        if (LockPrivacy.isSecureLocked(c)) return
        FindPhone.stop()
        WakeService.instance?.pauseLoop()
        _heard.value = ""
        push(Line(false, text))
        // Expand follow-ups ("call him") from EARLIER turns, before this text is saved.
        // Follow-up memory is short: only recent turns count.
        val priorTurns = if (FollowUpWindow.within(MemoryStore.lastTurnAt(c), System.currentTimeMillis()))
            MemoryStore.turns(c) else emptyList()
        val expanded = if (FollowUpResolver.isFollowUp(text)) {
            FollowUpResolver.expandFollowUp(text, priorTurns)
        } else text
        MemoryStore.append(c, MemoryTurn(false, text))
        // Common mixed Hindi-English commands become plain English commands.
        val mixed = MixedLanguage.normalize(text)
        val routed = if (mixed != null) mixed else expanded
        val lang = AnswerLanguage.forQuestion(c, text)
        scope.launch {
            _state.value = SonaState.THINKING
            var earlySpoken = false
            val reply = try {
                // Local device commands run first, with no key.
                // Several steps in one sentence run only when every step is a local tool.
                var handled: String? = null
                val steps = MultiStep.split(routed)
                if (steps.size > 1) handled = Agent.runLocalSteps(c, steps, lang)
                // A pronoun call like "call him" must use the earlier name first.
                val pronounCall = expanded != text && mixed == null &&
                    Regex("\\b(him|her|them)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)
                if (handled == null) {
                    handled = if (pronounCall) {
                        CommandRouter.handle(c, expanded, lang) ?: CommandRouter.handle(c, text, lang)
                    } else {
                        CommandRouter.handle(c, routed, lang) ?: CommandRouter.handle(c, expanded, lang)
                    }
                }
                if (handled == null) {
                    Log.i(TAG, "question type: " + IntentClassifier.classify(routed).name)
                    val guess = Llm.pickCommand(c, routed)
                    if (guess != null) handled = CommandRouter.handle(c, guess, lang)
                }
                // Model tool calling: one model call, then validated local actions.
                // Plain answers start speaking at the first sentence.
                handled ?: run {
                    val early = askModelEarly(c, routed, lang)
                    earlySpoken = early.second
                    early.first
                }
            } catch (e: Exception) {
                Log.w(TAG, "pipeline failed", e)
                "Something went wrong."
            }
            push(Line(true, reply))
            MemoryStore.append(c, MemoryTurn(true, reply))
            if (!earlySpoken) speakReply(c, reply, lang)
        }
    }

    /** Model call that speaks the first sentence as soon as it arrives. */
    private suspend fun askModelEarly(c: Context, question: String, lang: String): Pair<String, Boolean> {
        val canSpeak = Prefs.voiceOn(c) && !LockPrivacy.isSecureLocked(c)
        val streamed = java.util.concurrent.atomic.AtomicBoolean(false)
        if (canSpeak) SpeechOut.beginStream(lang)
        val result = try {
            Agent.askWithToolsResult(c, question, lang) { sentence ->
                if (!canSpeak) return@askWithToolsResult
                if (SpeechOut.appendStream(sentence)) {
                    if (streamed.compareAndSet(false, true)) {
                        scope.launch {
                            _state.value = SonaState.SPEAKING
                            WakeService.instance?.startBargeIn()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Drop any partial speech and let the caller speak the error reply.
            if (canSpeak) SpeechOut.cancelStream()
            throw e
        }
        val didStream = streamed.get()
        if (didStream && result.fromTools) {
            // The model wrote a short preface before a tool call. Stop it and speak the action reply.
            SpeechOut.cancelStream()
            return result.text to false
        }
        if (didStream) {
            SpeechOut.endStream {
                if (_state.value == SonaState.SPEAKING) idleAndWake()
            }
        } else if (canSpeak) {
            SpeechOut.cancelStream()
        }
        return result.text to didStream
    }

    private fun speakReply(c: Context, reply: String, language: String) {
        // "I am here." for find-phone is not private and must always speak, even when Speak answers is off.
        if (reply == "I am here.") {
            _state.value = SonaState.SPEAKING
            WakeService.instance?.startBargeIn()
            SpeechOut.speak(reply, language) {
                if (_state.value == SonaState.SPEAKING) idleAndWake()
                FindPhone.ringNow()
            }
            return
        }
        // Do not speak the reply while the phone is locked with a secure lock.
        if (!Prefs.voiceOn(c) || LockPrivacy.isSecureLocked(c)) {
            idleAndWake()
            return
        }
        _state.value = SonaState.SPEAKING
        // Let "Hey Sona" interrupt the answer when the wake word is on.
        WakeService.instance?.startBargeIn()
        SpeechOut.speak(reply, language) {
            // Ignore a late callback when the user already tapped Talk again.
            if (_state.value == SonaState.SPEAKING) idleAndWake()
        }
    }

    private fun idleAndWake() {
        _state.value = SonaState.IDLE
        val c = context ?: return
        if (Prefs.wakeEnabled(c)) {
            val wake = WakeService.instance
            if (wake != null) wake.resumeLoop() else WakeService.start(c)
        }
    }

    /** The user interrupted Sona while it spoke. Stop the voice and listen to the new command. */
    fun bargeIn() {
        val c = context ?: return
        if (LockPrivacy.isSecureLocked(c)) return
        if (_state.value == SonaState.SPEAKING) startListening()
    }

    /** The screen turned off with a secure lock. Stop listening and speaking at once. */
    fun onDeviceLocked() {
        val c = context ?: return
        if (!LockPrivacy.isSecureLocked(c)) return
        PendingConfirm.clear()
        PendingCall.clear()
        PendingReminder.clear()
        speechIn?.stop()
        if (_state.value == SonaState.LISTENING || _state.value == SonaState.SPEAKING) {
            _state.value = SonaState.IDLE
        }
        SpeechOut.stop()
        FindPhone.stop()
        try {
            SonaService.stop(c)
        } catch (e: Exception) {
            Log.w(TAG, "service stop failed", e)
        }
        // Keep "Hey Sona" on when the user turned it on. The wake word only opens the lock card.
        if (Prefs.wakeEnabled(c)) WakeService.instance?.resumeLoop() else WakeService.instance?.pauseLoop()
    }

    fun startListening() {
        val c = context ?: return
        // No microphone while the phone is locked with a secure lock.
        if (LockPrivacy.isSecureLocked(c)) return
        FindPhone.stop()
        WakeService.instance?.pauseLoop()
        SpeechOut.stop()
        if (speechIn == null) {
            speechIn = SpeechIn(
                context = c,
                onPartial = { _heard.value = it },
                onFinal = { text ->
                    stopListening()
                    submit(text)
                },
                onError = { message ->
                    stopListening()
                    push(Line(true, message))
                }
            )
        }
        _heard.value = ""
        _state.value = SonaState.LISTENING
        try {
            SonaService.start(c)
        } catch (e: Exception) {
            Log.w(TAG, "foreground service failed", e)
        }
        // Clear any old microphone session first, so a new tap always starts.
        speechIn?.stop()
        speechIn?.start()
    }

    fun stopListening() {
        val c = context
        speechIn?.stop()
        if (_state.value == SonaState.LISTENING) idleAndWake()
        if (c != null) {
            try {
                SonaService.stop(c)
            } catch (e: Exception) {
                Log.w(TAG, "service stop failed", e)
            }
        }
    }
}
