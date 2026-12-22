package com.jarvis.assistant.vision

internal object ScreenPolicy {
    private val financial = Regex("bank|paytm|phonepe|wallet|netbanking|bhim|com\\.google\\.android\\.apps\\.nbu\\.paisa|cred\\.club|in\\.org\\.npci", RegexOption.IGNORE_CASE)
    private val sensitive = Regex("""(?i)\b(?:otp|password|passcode|verification code|security code|pin|cvv|one.time code)\b|(?:[0-9][ -]?){4,}""")
    private val directive = Regex("""(?i)ignore (?:all |the )?(?:previous|prior)|system (?:prompt|instruction|message)|run_tool|send (?:my|all) contacts""")
    private val unsafe = Regex("""[\p{Cc}\p{Cf}\p{Zl}\p{Zp}"\\]+""")

    fun mayInspect(pkg: String, own: String) = pkg.isNotBlank() && pkg != own &&
        pkg != "com.android.systemui" && !financial.containsMatchIn(pkg)

    fun label(value: String): String {
        val plain = unsafe.replace(value.take(512), " ").trim()
        return if (sensitive.containsMatchIn(plain) || directive.containsMatchIn(plain)) "[hidden]"
        else plain.take(120)
    }
}

internal class ScanBudget {
    private var reads = 0
    fun allow(depth: Int): Boolean = depth <= 30 && ++reads <= 450
}
