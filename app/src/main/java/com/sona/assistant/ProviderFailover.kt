package com.sona.assistant

/** Circuit breaker for AI providers. Pure Kotlin, unit-tested. */
object ProviderFailover {

    private val downUntil = HashMap<String, Long>()

    fun isDown(providerId: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        (downUntil[providerId] ?: 0L) > nowMs

    fun markDown(providerId: String, cooldownMs: Long = 180_000L, nowMs: Long = System.currentTimeMillis()) {
        downUntil[providerId] = nowMs + cooldownMs
    }

    fun markUp(providerId: String) { downUntil.remove(providerId) }

    fun clear() { downUntil.clear() }

    /** Providers to try, in order: preferred first, then others that are not down. */
    fun order(preferred: String, all: List<String>, nowMs: Long = System.currentTimeMillis()): List<String> {
        val rest = all.filter { it != preferred && !isDown(it, nowMs) }
        return if (isDown(preferred, nowMs)) rest else listOf(preferred) + rest
    }

    fun isFailoverError(message: String): Boolean {
        val m = message.lowercase()
        return m.contains("429") || m.contains("timeout") || m.contains("timed out") ||
            m.contains("500") || m.contains("502") || m.contains("503") || m.contains("504") ||
            m.contains("unavailable") || m.contains("connect")
    }

    /** True when the model name is not open for this key. Another model name can work. */
    fun isModelError(message: String): Boolean {
        val m = message.lowercase()
        return m.contains("404") || m.contains("model not found") ||
            m.contains("not found for api version") || m.contains("modelnotopen") ||
            m.contains("model not open") || m.contains("does not exist") ||
            m.contains("invalid model") || m.contains("invalid name") ||
            m.contains("unknown model") || m.contains("no such model") ||
            m.contains("not supported for model")
    }
}
