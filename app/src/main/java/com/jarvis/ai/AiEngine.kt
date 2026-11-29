package com.jarvis.ai
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object AiEngine {
    const val CF_URL = "https://tiny-water-014c.meenalekhram98.workers.dev"
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS).build()

    fun askCloudflare(prompt: String): String {
        val body = JSONObject().put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt))).toString()
        val req = Request.Builder().url(CF_URL).post(body.toRequestBody("application/json".toMediaType())).build()
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string() ?: ""
            if (!res.isSuccessful) return "CF Error ${res.code}: $raw"
            val json = JSONObject(raw)
            return json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content") ?: json.optString("response", raw)
        }
    }
}
