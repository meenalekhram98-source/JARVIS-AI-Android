package com.jarvis.ai
object SelfHealManager {
    fun applySafePatch(source: String, search: String, replace: String): Pair<Boolean, String> {
        val updated = when {
            source.contains(search) -> source.replaceFirst(search, replace)
            else -> {
                val normSrc = source.replace("\r\n", "\n")
                val normSrch = search.replace("\r\n", "\n").trim()
                if (normSrc.contains(normSrch)) normSrc.replaceFirst(normSrch, replace.trim())
                else {
                    val rx = Regex(Regex.escape(normSrch).replace(Regex("""\\s+"""), """\\s+"""))
                    if (rx.containsMatchIn(normSrc)) rx.replaceFirst(normSrc, Regex.escapeReplacement(replace.trim()))
                    else return Pair(false, "❌ Exact code block nahi mila")
                }
            }
        }
        if (!isBalanced(updated)) return Pair(false, "❌ Syntax Guard: Brackets/Braces mismatch, push roka gaya!")
        return Pair(true, updated)
    }
    private fun isBalanced(code: String): Boolean {
        var b = 0; var p = 0
        for (c in code) { if (c == '{') b++; else if (c == '}') b--; else if (c == '(') p++; else if (c == ')') p--; if (b < 0 || p < 0) return false }
        return b == 0 && p == 0
    }
}
