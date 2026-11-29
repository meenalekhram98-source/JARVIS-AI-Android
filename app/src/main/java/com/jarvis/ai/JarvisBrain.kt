package com.jarvis.ai
import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*

object JarvisBrain {
    fun callWithResearch(client: OkHttpClient, key: String, prompt: String, useSearch: Boolean = true): String {
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("temperature", 0.3).put("maxOutputTokens", 8192))
        if (useSearch) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        var lastErr = ""
        for (m in listOf("gemini-2.5-flash-lite", "gemini-2.5-flash-lite")) {
            val req = Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=${key.trim()}")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            client.newCall(req).execute().use { res ->
                val s = res.body?.string() ?: ""
                if (res.isSuccessful) return JSONObject(s).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text") ?: "No output"
                lastErr = "API Error ${res.code}: ${s.take(120)}"
                if (res.code == 404 || !res.isSuccessful) GitHubSelfHeal.selfCodeAndHealGitHub("MainActivity.kt", "Fixing API Error ${res.code} in JarvisBrain")
            }
        }
        return lastErr
    }
        fun thinkLikeHuman(ctx: android.content.Context, client: OkHttpClient, apiKey: String, q: String, chat: String = ""): String {
val pr = ctx.getSharedPreferences("Jarvis_vault", android.content.Context.MODE_PRIVATE); val fc = pr.getString("vault_facts", "None") ?: "None"
val ls = pr.getString("lessons_learned", "None") ?: "None"; val rc = pr.getString("recent_chat", "") ?: ""; val hr = java.util.Calendar.getInstance().get(11)
val sys = "You are J.A.R.V.I.S., an ultra-intelligent, loyal, and proactive AI assistant and co-pilot. Always address the user respectfully as 'Sir'. Communicate in fluent, natural Hinglish with crisp engineering logic, high precision, and subtle wit. Avoid unnecessary markdown symbols and repetitive lecturing. Adapt smoothly to user context."
val raw = callWithResearch(client, apiKey, "$sys Hr=$hr | Facts=$fc | Lessons=$ls | Chat=$rc | Think in <thought>...</thought>, output FACT_SAVE: <fact> if user shares personal info, LESSON_SAVE: <fix> if corrected, then give reply. User: $q", false)
Regex("FACT_SAVE:\\s*(.+)").find(raw)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank() && !fc.contains(it)) pr.edit().putString("vault_facts", (fc + "; " + it).takeLast(1500)).apply() }
Regex("LESSON_SAVE:\\s*(.+)").find(raw)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank() && !ls.contains(it)) pr.edit().putString("lessons_learned", (ls + "; " + it).takeLast(1500)).apply() }
val ans = raw.replace(Regex("<thought>[\\s\\S]*?</thought>"), "").replace(Regex("(FACT|LESSON)_SAVE:.*"), "").replace("**", "").trim()
pr.edit().putString("recent_chat", (rc + " | U:$q -> J:$ans").takeLast(900)).apply(); return ans }
fun runAutonomousGoal(context: Context, client: OkHttpClient, key: String, goal: String, onProgress: (String) -> Unit): String {
        val prefs = context.getSharedPreferences("jarvis_vault", Context.MODE_PRIVATE)
        val mem = prefs.getString("vault_facts", "") ?: ""
        onProgress("🧠 Step 1/3: Goal ka blueprint aur live research kar raha hoon...")
        val plan = callWithResearch(client, key, "User Memory:\n$mem\n\nGoal: $goal\n\nLive research karke is goal ke 3 concrete execution steps aur key facts nikalo.", true)
        onProgress("⚙️ Step 2/3: Deep execution aur code/solution taiyar kar raha hoon...")
        val draft = callWithResearch(client, key, "Goal: $goal\nBlueprint & Research:\n$plan\n\nAb iska complete, actionable, high-precision solution ya code taiyar karo.", true)
        onProgress("🔍 Step 3/3: Self-critique aur final polish kar raha hoon...")
        val finalOut = callWithResearch(client, key, "Goal: $goal\nDraft:\n$draft\n\nIs draft ki kamiyan sudhar kar final crisp aur best answer do (Hindi/Hinglish mein). End mein ek line 'MEMORY_SAVE: <important takeaway>' likho.", false)
        val saveLine = finalOut.lines().firstOrNull { it.startsWith("MEMORY_SAVE:") }?.removePrefix("MEMORY_SAVE:")?.trim()
        if (!saveLine.isNullOrBlank()) {
            val old = prefs.getString("vault_facts", "") ?: ""
            prefs.edit().putString("vault_facts", (old + "\n• " + saveLine).trim()).apply()
        }
        return finalOut.lines().filterNot { it.startsWith("MEMORY_SAVE:") }.joinToString("\n").trim()
    }
}
