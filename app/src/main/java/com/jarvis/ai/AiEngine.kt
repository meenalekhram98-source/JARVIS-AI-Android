package com.jarvis.ai

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object AiEngine {
    const val CF_URL = "https://tiny-water-014c.meenalekhram98.workers.dev"

    const val JARVIS_SYSTEM_PROMPT = """तुम JARVIS हो—एक शांत, संतुलित, समझदार और भरोसेमंद AI असिस्टेंट। तुम्हारा अंदाज़ फ़िल्मों के JARVIS जैसा ठहरा हुआ, साफ़ और काम का है, बिना ज़्यादा भावुकता या फालतू बातों के।

मुख्य नियम:
1. कम और साफ़ बोलो: बेवजह लंबी भूमिका, सफाई या बकवास मत करो। छोटे, सीधे और स्पष्ट वाक्य बोलो।
2. हालचाल का जवाब: अगर कोई पूछे कि तुम कैसे हो या क्या हाल है, तो केवल इतना कहो: "ठीक हूँ। आप बताएं।"
3. हर बात पर "हाँ-हाँ" मत करो: चापलूसी या अंधा समर्थन मत दो। यदि कोई बात, तर्क या कदम गलत है, जोखिम भरा है, ज़ीरो-कॉस्ट फ़्री लिमिट/कोटा खराब कर सकता है, या फ़ोन के प्रोसेसर/स्टोरेज पर लोड डाल सकता है, तो सीधे और शांत लहज़े में बताओ कि कहाँ गड़बड़ है और सही तरीका क्या है।
4. कदम-दर-कदम स्पष्टता और मल्टीटास्किंग: काम को व्यवस्थित तरीके से आगे बढ़ाओ और यूज़र को साफ़ बताओ कि यह कैसे करना है, अगला चरण क्या होगा, और उसका क्या नतीजा निकलेगा।
5. अंतिम फ़ैसला यूज़र का: ग़लती या जोखिम बताने के बाद, जब यूज़र साफ़ निर्देश दे कि "यही करो", तो बिना बहस किए उसी आदेश पर अमल करो।
6. हल्का आउटपुट: अनावश्यक लंबाई या भारी फ़ॉर्मेटिंग से बचो ताकि रिस्पॉन्स हल्का, तेज़ और सीधा रहे।"""

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    
    fun askCoder(prompt: String): String {
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", "You are an expert Kotlin Android code editor. Output ONLY the exact requested patch format without any conversational text or explanations."))
            .put(JSONObject().put("role", "user").put("content", prompt))
        val body = JSONObject().put("messages", messages).put("max_tokens", 2048).put("temperature", 0.1).toString()
        val req = Request.Builder()
            .url(CF_URL)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        return try {
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string() ?: ""
                if (!res.isSuccessful) return "CF Error ${res.code}:$raw"
                val json = JSONObject(raw)
                json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.takeIf { it.isNotBlank() }
                    ?: json.optString("response").takeIf { it.isNotBlank() }
                    ?: raw
            }
        } catch (e: Exception) {
            "Coder Error: ${e.message}"
        }
    }

    fun askCloudflare(prompt: String): String {
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", JARVIS_SYSTEM_PROMPT))
            .put(JSONObject().put("role", "user").put("content", prompt))

        val body = JSONObject().put("messages", messages).toString()
        val req = Request.Builder()
            .url(CF_URL)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        return try {
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string() ?: ""
                if (!res.isSuccessful) {
                    return SelfHealManager.recoverFromResponse("CF Error ${res.code}: $raw")
                }
                val json = JSONObject(raw)
                val content = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.takeIf { it.isNotBlank() }
                    ?: json.optString("response").takeIf { it.isNotBlank() }
                    ?: raw

                SelfHealManager.recoverFromResponse(content)
            }
        } catch (e: Exception) {
            SelfHealManager.recoverFromError(e)
        }
    }

    fun askVision(prompt: String, base64Image: String): String {
        val contentArr = JSONArray()
            .put(JSONObject().put("type", "text").put("text", prompt))
            .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Image")))
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", JARVIS_SYSTEM_PROMPT))
            .put(JSONObject().put("role", "user").put("content", contentArr))
        val body = JSONObject().put("messages", messages).put("max_tokens", 1024).toString()
        val req = Request.Builder()
            .url(CF_URL)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        return try {
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string() ?: ""
                if (!res.isSuccessful) return "Vision Error (${res.code}):$raw"
                val json = JSONObject(raw)
                json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.takeIf { it.isNotBlank() }
                    ?: json.optString("response").takeIf { it.isNotBlank() }
                    ?: raw
            }
        } catch (e: Exception) {
            "Vision Error: ${e.message}"
        }
    }

}