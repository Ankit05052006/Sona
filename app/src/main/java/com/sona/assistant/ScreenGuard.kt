package com.sona.assistant

/**
 * Safety rules for the direct-build screen agent (Phase 5).
 * Banking, payment, password and OTP screens are always refused.
 * Pure Kotlin, so it has unit tests.
 */
object ScreenGuard {

    /** Package prefixes of banking and payment apps. */
    val FORBIDDEN_PACKAGES: List<String> = listOf(
        "com.paytm",
        "net.one97.paytm",
        "com.phonepe.app",
        "com.google.android.apps.nbu.paisa.user",
        "in.org.npci.upiapp",
        "com.sbi",
        "com.icicibank",
        "com.hdfcbank",
        "com.axis.mobile",
        "com.kotak"
    )

    private val FORBIDDEN_TEXT = Regex(
        "(?i)\\b(password|passcode|otp|one time password|cvv|upi pin|mpin|net banking|" +
            "internet banking|card number|bank account|ifsc|payment|pay now|transfer money|" +
            "confirm payment|enter your pin|aadhaar number|debit card|credit card)\\b"
    )

    private val IRREVERSIBLE = Regex(
        "(?i)\\b(delete|remove|erase|uninstall|format|reset|send|pay|buy|purchase|order|book|" +
            "transfer|logout|log out|confirm|submit|post|share|call|message|unfriend|block|report)\\b"
    )

    fun isForbiddenPackage(pkg: String): Boolean =
        FORBIDDEN_PACKAGES.any { pkg == it || pkg.startsWith("$it.") }

    fun isForbiddenScreen(pkg: String, screenText: String): Boolean =
        isForbiddenPackage(pkg) || FORBIDDEN_TEXT.containsMatchIn(screenText)

    /** The plain refusal, or null when the screen is safe for the agent. */
    fun refusal(pkg: String, screenText: String): String? =
        if (isForbiddenScreen(pkg, screenText)) {
            "I will not act on a banking, payment, password or OTP screen."
        } else null

    /** True when tapping this label could delete, send, pay or change something for good. */
    fun isIrreversible(label: String): Boolean = IRREVERSIBLE.containsMatchIn(label)
}
