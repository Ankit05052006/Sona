package com.sona.assistant

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One step to run after the user says yes: a tool call or an already chosen contact. */
sealed class PlannedStep {
    data class Tool(val call: ToolCall) : PlannedStep()

    /** A contact that is already chosen. It runs without asking again. */
    data class Contact(
        val kind: PendingKind,
        val name: String,
        val number: String,
        val text: String = ""
    ) : PlannedStep()
}

/** Words for a confirmation question. Pure Kotlin, so it has unit tests. */
object PlanText {
    fun describe(step: PlannedStep): String = when (step) {
        is PlannedStep.Tool -> ToolRegistry.describe(step.call)
        is PlannedStep.Contact -> when (step.kind) {
            PendingKind.CALL -> "Call ${step.name}."
            PendingKind.WHATSAPP_CALL ->
                "Open WhatsApp chat with ${step.name}. Sona cannot start the call itself."
            PendingKind.WHATSAPP_CHAT ->
                if (step.text.isBlank()) "Open WhatsApp chat with ${step.name}."
                else "Send this WhatsApp message to ${step.name}: ${step.text}."
            PendingKind.SMS ->
                if (step.text.isBlank()) "Open a text message to ${step.name}."
                else "Open a text message to ${step.name} with this text typed in: ${step.text}."
            PendingKind.SHARE ->
                "Share with ${step.name}."
        }
    }

    fun confirmQuestion(steps: List<PlannedStep>): String {
        if (steps.isEmpty()) return "Say yes or cancel."
        if (steps.size == 1) return describe(steps[0]) + " Say yes or cancel."
        return "I will do this: " + steps.joinToString(" ") { describe(it) } + " Say yes or cancel."
    }

    /** True when the plan needs a yes question. A call alone dials directly. */
    fun needsConfirm(steps: List<PlannedStep>): Boolean = steps.any { step ->
        when (step) {
            is PlannedStep.Contact -> step.kind != PendingKind.CALL
            is PlannedStep.Tool -> ToolRegistry.find(step.call.name)?.needsConfirm == true
        }
    }

        fun describeBrief(kind: PendingKind, name: String): String = when (kind) {
        PendingKind.CALL -> "Call $name."
        PendingKind.SMS -> "Text $name."
        PendingKind.WHATSAPP_CHAT -> "WhatsApp chat with $name."
        PendingKind.WHATSAPP_CALL -> "WhatsApp call with $name."
        PendingKind.SHARE -> "Share with $name."
    }
}

/** The action or the list of steps that waits for a yes or cancel. */
sealed class PendingAction {
    /** A local sentence, such as "silent" or "block 9876". It runs again with confirmation set. */
    data class Phrase(val raw: String, val lang: String?) : PendingAction()

    /** Chosen contacts and validated tool calls. They run in order after the user says yes. */
    data class Steps(val steps: List<PlannedStep>, val lang: String?) : PendingAction()
}

/**
 * One risky action list waiting for a spoken or tapped yes or cancel.
 * [question] is shown on screen so the user can also tap Yes or Cancel.
 */
object PendingConfirm {
    private val _question = MutableStateFlow<String?>(null)
    val question: StateFlow<String?> = _question

    @Volatile
    private var waiting: PendingAction? = null

    fun ask(question: String, action: PendingAction) {
        waiting = action
        _question.value = question
    }

    /** Asks once for a chosen contact, then calls or opens the WhatsApp chat after yes. */
    fun askContact(
        kind: PendingKind,
        name: String,
        number: String,
        text: String = "",
        lang: String? = null
    ): String {
        val step = PlannedStep.Contact(kind, name, number, text)
        val question = PlanText.confirmQuestion(listOf(step))
        ask(question, PendingAction.Steps(listOf(step), lang))
        return question
    }

    fun get(): PendingAction? = waiting

    fun isWaiting(): Boolean = waiting != null

    fun clear() {
        waiting = null
        _question.value = null
    }

    private val YES = Regex(
        """^(yes|yeah|yep|ya|haan|han|ha|do it|ok|okay|confirm|sure)\b""",
        RegexOption.IGNORE_CASE
    )
    private val NO = Regex(
        """^(no|nope|nah|nahi|nahin|cancel|stop|keep)\b""",
        RegexOption.IGNORE_CASE
    )

    fun isYes(raw: String): Boolean = YES.containsMatchIn(raw.trim())

    fun isNo(raw: String): Boolean = NO.containsMatchIn(raw.trim())
}
