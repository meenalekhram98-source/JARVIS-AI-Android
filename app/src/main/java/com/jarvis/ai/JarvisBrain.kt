package com.jarvis.ai
import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*
import android.telephony.SmsManager

object JarvisBrain {
    fun handleIncomingCall(context: Context, number: String) {
        val prefs = context.getSharedPreferences("jarvis_vault", Context.MODE_PRIVATE)
        if (prefs.getBoolean("busy_mode", false)) {
            SmsManager.getDefault().sendTextMessage(number, null, "Main abhi busy hoon, JARVIS aapka message note kar raha hai", null, null)
            val logs = prefs.getString("call_logs", "") ?: ""
            prefs.edit().putString("call_logs", "$logs\n$number at ${System.currentTimeMillis()}").apply()
        }
    }

    fun callWithResearch(client: OkHttpClient, key: String, prompt: String, useSearch: Boolean = true): String {
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("temperature", 0.3).put("maxOutputTokens", 8192))
        if (useSearch) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        var lastErr = ""
        for (m in listOf("gemini-flash-latest", "gemini-3-flash-preview", "gemini-2.5-flash-lite")) {
            val req = Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=${key.trim()}")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            client.newCall(req).execute().use { res ->
                val s = res.body?.string() ?: ""
                if (res.isSuccessful) return JSONObject(s).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text") ?: "No output"
                lastErr = "API Error ${res.code}: ${s.take(120)}"
            }
        }
        return lastErr
    }
    fun runAutonomousGoal(context: Context, client: OkHttpClient, key: String, goal: String, onProgress: (String) -> Unit): String {
        val prefs = context.getSharedPreferences("jarvis_vault", Context.MODE_PRIVATE)
        val isWeather = goal.contains("मौसम", true) || goal.contains("weather", true) || goal.contains("temperature", true)
        if (isWeather) onProgress("🌡️ Mausam ki jankari fetch kar raha hoon...")
        if (goal.contains("good night", true) || goal.contains("गुड नाइट", true)) {
            prefs.edit().putBoolean("offline_mode", true).apply()
            return "Shubh ratri! Main offline ho raha hoon. Agli baar milte hain."
        }
        if (goal.contains("गुरुदेव", true) || goal.contains("gurudev", true) || goal.contains("जार्विस", true)) {
            val identity = if (goal.contains("जार्विस", true)) "\n• User called me 'जार्विस' (Jarvis)" else "\n• User wants to be addressed as 'गुरुदेव' (Gurudev)"
            prefs.edit().putString("vault_facts", (prefs.getString("vault_facts", "") + identity).trim()).apply()
        }
        val mem = prefs.getString("vault_facts", "") ?: ""
        onProgress("🧠 Step 1/3: Goal ka blueprint aur live research kar raha hoon...")
        val weatherContext = if (isWeather) "Current weather, temperature, and forecast details nikalna zaroori hai." else ""
        val plan = callWithResearch(client, key, "User Memory:\n$mem\n\nGoal: $goal\n$weatherContext\n\nLive research karke is goal ke 3 concrete execution steps aur key facts nikalo.", true)
        onProgress("⚙️ Step 2/3: Deep execution aur code/solution taiyar kar raha hoon...")
        val draft = callWithResearch(client, key, "Goal: $goal\nBlueprint & Research:\n$plan\n\nAb iska complete, actionable, high-precision solution ya code taiyar karo.", true)
        onProgress("🔍 Step 3/3: Self-critique aur final polish kar raha hoon...")
        val finalOut = callWithResearch(client, key, "User Memory:\n$mem\nGoal: $goal\nDraft:\n$draft\n\nIs draft ki kamiyan sudhar kar final crisp aur best answer do (Hindi/Hinglish mein). Agar memory mein 'Gurudev' likha hai toh mujhe usi naam se sambodhit karein. End mein ek line 'MEMORY_SAVE: <important takeaway>' likho.", false)
        val saveLine = finalOut.lines().firstOrNull { it.startsWith("MEMORY_SAVE:") }?.removePrefix("MEMORY_SAVE:")?.trim()
        if (!saveLine.isNullOrBlank()) {
            val old = prefs.getString("vault_facts", "") ?: ""
            prefs.edit().putString("vault_facts", (old + "\n• " + saveLine).trim()).apply()
        }
        return finalOut.lines().filterNot { it.startsWith("MEMORY_SAVE:") }.joinToString("\n").trim()
    }
}
