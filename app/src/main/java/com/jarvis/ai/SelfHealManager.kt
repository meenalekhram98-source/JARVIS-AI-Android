package com.jarvis.ai

object SelfHealManager {
    private const val FALLBACK_REPLY = "कनेक्शन या रिस्पॉन्स में अस्थायी रुकावट आई है। कृपया कमांड दोहराएं।"

    fun applySafePatch(
        source: String,
        search: String,
        replace: String,
        autoHealFallback: String? = null
    ): Pair<Boolean, String> {
        val updated = when {
            source.contains(search) -> source.replaceFirst(search, replace)
            else -> {
                val normSrc = source.replace("\r\n", "\n")
                val normSrch = search.replace("\r\n", "\n").trim()
                if (normSrc.contains(normSrch)) {
                    normSrc.replaceFirst(normSrch, replace.trim())
                } else {
                    val rx = Regex(Regex.escape(normSrch).replace(Regex("\\s+"), "\\\\s+"))
                    if (rx.containsMatchIn(normSrc)) {
                        rx.replaceFirst(normSrc, Regex.escapeReplacement(replace.trim()))
                    } else if (autoHealFallback != null) {
                        autoHealFallback
                    } else {
                        return Pair(false, "❌ Exact code block nahi mila")
                    }
                }
            }
        }

        if (!isBalanced(updated)) {
            return Pair(false, "❌ Syntax Guard: Brackets/Braces mismatch, push roka gaya!")
        }
        return Pair(true, updated)
    }

    fun recoverFromResponse(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("CF Error")) {
            return FALLBACK_REPLY
        }
        return trimmed
    }

    fun recoverFromError(error: Exception): String {
        val msg = error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
        return "$FALLBACK_REPLY ($msg)"
    }

    private fun isBalanced(code: String): Boolean {
        var b = 0
        var p = 0
        for (c in code) {
            if (c == '{') b++
            else if (c == '}') b--
            else if (c == '(') p++
            else if (c == ')') p--
            if (b < 0 || p < 0) return false
        }
        return b == 0 && p == 0
    }
}
