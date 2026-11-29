package com.jarvis.ai

object SelfHealManager {
    fun isBalanced(code: String): Boolean {
        return code.count { it == '{' } == code.count { it == '}' } &&
               code.count { it == '(' } == code.count { it == ')' }
    }

    fun applySafePatch(source: String, search: String, replace: String): Pair<Boolean, String> {
        if (!source.contains(search)) return Pair(false, "❌ Exact code block nahi mila")
        val updated = source.replaceFirst(search, replace)
        if (!isBalanced(updated)) return Pair(false, "❌ Syntax Guard: Brackets/Braces mismatch, push roka gaya!")
        return Pair(true, updated)
    }
}
