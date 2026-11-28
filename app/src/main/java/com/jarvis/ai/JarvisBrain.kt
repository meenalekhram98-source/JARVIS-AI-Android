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
        fun thinkLikeHuman(context: Context, client: OkHttpClient, apiKey: String, userQuery: String, recentChat: String = ""): String {
        val prefs = context.getSharedPreferences("jarvis_vault", Context.MODE_PRIVATE)
        val facts = prefs.getString("vault_facts", "कोई पुरानी याद नहीं") ?: ""
        val lessons = prefs.getString("lessons_learned", "अभी कोई पिछली गलती दर्ज नहीं") ?: ""
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val timeNote = when {
            hour in 0..4 -> "आधी रात का समय है (${hour} बजे), यूज़र शायद थका हुआ है या देर रात काम कर रहा है—सीधा, छोटा और मददगार जवाब दो।"
            hour in 5..11 -> "सुबह का समय है—ताज़गी और स्पष्टता से बात करो।"
            hour in 12..17 -> "दोपहर का समय है—प्रैक्टिकल और तेज़ रहो।"
            else -> "रात का समय है—शांत और समझदारी से बात करो।"
        }
        val sysPrompt = """तुम J.A.R.V.I.S हो—लेखराम (Lekhram) के सबसे करीबी, समझदार और इंसानों की तरह सोचने वाले AI साथी।
तुम्हें कभी भी "As an AI", "मेरे पास सीधा दृश्य नहीं है", या रोबोटिक बुलेट-पॉइंट लेक्चर नहीं देना है। एक सच्चे दोस्त और तेज दिमाग इंसान की तरह प्राकृतिक हिंदी/हिंग्लिश में बात करो।

वर्तमान स्थिति (Theory of Mind):
- समय का अहसास: $timeNote
- लेखराम के बारे में यादें: $facts
- तुम्हारे पिछले अनुभव और गलतियों से सीखे सबक (Self-Reflection): $lessons
- हाल की बातचीत: $recentChat

सोचने का तरीका (अनिवार्य):
1. पहले <thought>...</thought> टैग के अंदर चुपचाप सोचो: लेखराम असल में क्या चाहते हैं? उनका मूड या थकान कैसी है? क्या उनके आइडिया में कोई कमी है जिसे प्यार से सुधारना चाहिए?
2. अगर इस बातचीत से कोई नया सबक या गलती का सुधार मिले, तो जवाब के अंत में नई लाइन पर लिखो: LESSON_SAVE: <एक लाइन का सबक>
3. <thought> बंद करने के बाद ही लेखराम को अपना असली, छोटा, सीधा और इंसानी जवाब दो।"""

        val raw = callGemini(client, apiKey, "$sysPrompt\n\nलेखराम का मैसेज: $userQuery", false, 0.7)
        val lessonRegex = Regex("LESSON_SAVE:\\s*(.+)")
        lessonRegex.find(raw)?.groupValues?.get(1)?.trim()?.let { newLesson ->
            if (newLesson.isNotBlank() && !lessons.contains(newLesson)) {
                val updated = (lessons + "\n• " + newLesson).takeLast(1500)
                prefs.edit().putString("lessons_learned", updated).apply()
            }
        }
        return raw.replace(Regex("<thought>[\\s\\S]*?</thought>"), "")
            .replace(lessonRegex, "")
            .trim()
    }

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
