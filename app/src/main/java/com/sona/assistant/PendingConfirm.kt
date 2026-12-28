package com.sona.assistant

/** One step to run for a spoken action: a tool call or an already chosen contact. */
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

/** Plain words for a planned action. Pure Kotlin, so it has unit tests. */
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

}

