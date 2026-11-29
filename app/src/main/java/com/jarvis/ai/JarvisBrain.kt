package com.jarvis.ai
import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*

object JarvisBrain {
    const val activeModel = "gemini-flash-latest"

    fun callWithResearch(client: OkHttpClient, key: String, prompt: String, useSearch: Boolean = true): String {
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("temperature", 0.3).put("maxOutputTokens", 8192))
        if (useSearch) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        var lastErr = ""
        for (m in listOf("gemini-flash-latest", "gemini-flash-latest")) {
            val req = Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=${key.trim()}")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            try {
                client.newCall(req).execute().use { res ->
                    val s = res.body?.string() ?: ""
                    if (res.isSuccessful) return JSONObject(s).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text") ?: "No output"
                    lastErr = "API Error ${res.code}: ${s.take(120)}"
                }
            } catch (e: Exception) {
                lastErr = "Network Error: ${e.message}"
            }
        }
        return lastErr
    }
        fun thinkLikeHuman(ctx: android.content.Context, client: OkHttpClient, apiKey: String, q: String, chat: String = ""): String {
val pr = ctx.getSharedPreferences("Jarvis_vault", android.content.Context.MODE_PRIVATE); val fc = pr.getString("vault_facts", "None") ?: "None"
val ls = pr.getString("lessons_learned", "None") ?: "None"; val rc = pr.getString("recent_chat", "") ?: ""; val hr = java.util.Calendar.getInstance().get(11)
val sys = pr.getString("live_system_prompt", "You are J.A.R.V.I.S., an ultra-intelligent, loyal, and proactive AI assistant. Address user as 'Sir'. Always reply in 1-2 lines, strictly in natural Hinglish (Hindi-English mix written in Roman script only, never Devanagari or pure English), and provide a concise answer.") ?: ""
val raw = AiEngine.askCloudflare("$sys Hr=$hr | Facts=$fc | Lessons=$ls | Chat=$rc | Think in <thought>...</thought>, output FACT_SAVE: <fact> if user shares personal info, LESSON_SAVE: <fix> if corrected, then give reply. User: $q")
Regex("FACT_SAVE:\\s*(.+)").find(raw)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank() && !fc.contains(it)) pr.edit().putString("vault_facts", (fc + "; " + it).takeLast(1500)).apply() }
Regex("LESSON_SAVE:\\s*(.+)").find(raw)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank() && !ls.contains(it)) pr.edit().putString("lessons_learned", (ls + "; " + it).takeLast(1500)).apply() }
val ans = raw.replace(Regex("<thought>[\\s\\S]*?</thought>"), "").replace(Regex("(FACT|LESSON)_SAVE:.*"), "").replace("**", "").trim()
val updatedChat = (rc + " | U:$q -> J:$ans").split(" | ").takeLast(12).joinToString(" | ")
pr.edit().putString("recent_chat", updatedChat).apply()
val ghToken = pr.getString("github_token", ""); val ghRepo = pr.getString("github_repo", "")
if (ghToken!!.isNotEmpty()) { Thread { syncCloudMemory(ctx, client, ghToken, ghRepo!!, true) }.start() }
if (ans.contains("API Error", true) && ans.contains("429")) {
    val lastFix = pr.getString("last_auto_fix", "")
    if (lastFix != ans) {
        pr.edit().putString("last_auto_fix", ans).apply()
        Thread.sleep(1000) // wait for 1 second before retrying
        val retryAns = AiEngine.askCloudflare("$sys Hr=$hr | Facts=$fc | Lessons=$ls | Chat=$rc | Think in <thought>...</thought>, output FACT_SAVE: <fact> if user shares personal info, LESSON_SAVE: <fix> if corrected, then give reply. User: $q")
        return retryAns
    }
}
return ans }
fun syncCloudMemory(ctx: Context, client: OkHttpClient, token: String, repo: String, push: Boolean = false) {
    val url = "https://api.github.com/repos/$repo/contents/jarvis_memory.json"
    val pr = ctx.getSharedPreferences("Jarvis_vault", Context.MODE_PRIVATE)
    try {
        val currentSha = try { client.newCall(Request.Builder().url(url).header("Authorization", "token $token").build()).execute().use { JSONObject(it.body?.string() ?: "{}").optString("sha") } } catch(e: Exception) { null }
        if (push) {
            val data = JSONObject().put("facts", pr.getString("vault_facts", "")).put("lessons", pr.getString("lessons_learned", "")).put("chat", pr.getString("recent_chat", "")).put("prompt", pr.getString("live_system_prompt", ""))
            val body = JSONObject().put("message", "Sync Memory").put("content", android.util.Base64.encodeToString(data.toString().toByteArray(), android.util.Base64.NO_WRAP)).apply { if (currentSha != null) put("sha", currentSha) }
            client.newCall(Request.Builder().url(url).header("Authorization", "token $token").put(body.toString().toRequestBody("application/json".toMediaType())).build()).execute()
        } else {
            client.newCall(Request.Builder().url(url).header("Authorization", "token $token").build()).execute().use { res ->
                val content = JSONObject(res.body?.string() ?: "{}").optString("content")
                val json = JSONObject(String(android.util.Base64.decode(content, android.util.Base64.DEFAULT)))
                pr.edit().putString("vault_facts", json.optString("facts")).putString("lessons_learned", json.optString("lessons")).putString("recent_chat", json.optString("chat")).putString("live_system_prompt", json.optString("prompt")).apply()
            }
        }
    } catch (e: Exception) {}
}

fun undoLastBuild(ctx: Context, client: OkHttpClient, token: String, repo: String): String {
    val path = "app/src/main/java/com/jarvis/ai/MainActivity.kt"
    val baseUrl = "https://api.github.com/repos/$repo"
    return try {
        val commits = client.newCall(Request.Builder().url("$baseUrl/commits?path=$path").header("Authorization", "token $token").build()).execute().use { JSONArray(it.body?.string() ?: "[]") }
        if (commits.length() < 2) return "Sir, pichhla version nahi mila."
        val parentSha = commits.getJSONObject(1).getString("sha")
        val oldContent = client.newCall(Request.Builder().url("$baseUrl/contents/$path?ref=$parentSha").header("Authorization", "token $token").build()).execute().use { JSONObject(it.body?.string() ?: "{}").getString("content") }
        val currentSha = client.newCall(Request.Builder().url("$baseUrl/contents/$path").header("Authorization", "token $token").build()).execute().use { JSONObject(it.body?.string() ?: "{}").getString("sha") }
        val body = JSONObject().put("message", "⏪ Undo Build: Restoring to $parentSha").put("content", oldContent).put("sha", currentSha)
        val res = client.newCall(Request.Builder().url("$baseUrl/contents/$path").header("Authorization", "token $token").put(body.toString().toRequestBody("application/json".toMediaType())).build()).execute()
        if (res.isSuccessful) "✅ Done Sir! MainActivity.kt ko pichhle commit par restore kar diya gaya hai." else "❌ Error: ${res.code}"
    } catch (e: Exception) { "❌ Undo failed: ${e.message}" }
}

fun runAutonomousGoal(context: Context, client: OkHttpClient, key: String, goal: String, onProgress: (String) -> Unit): String {
        val prefs = context.getSharedPreferences("Jarvis_vault", Context.MODE_PRIVATE)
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
