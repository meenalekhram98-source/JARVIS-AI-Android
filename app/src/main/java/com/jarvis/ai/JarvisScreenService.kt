package com.jarvis.ai

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class JarvisScreenService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var bubbleLayout: LinearLayout? = null
    private var responseView: TextView? = null
    private var tts: TextToSpeech? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var isAnalyzing = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale("hi", "IN")
        }
        setupFloatingBubble()
    }

    private fun setupFloatingBubble() {
        if (bubbleLayout != null) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }

        val bubble = TextView(this).apply {
            text = "👁️"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(24, 20, 24, 20)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0D1B2A"))
                setStroke(4, Color.parseColor("#00E5FF"))
            }
        }

        val card = TextView(this).apply {
            visibility = View.GONE
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(28, 22, 28, 22)
            maxWidth = 720
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.parseColor("#EE0A1420"))
                setStroke(3, Color.parseColor("#00E5FF"))
            }
            setOnClickListener { visibility = View.GONE }
        }
        responseView = card

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 320
        }

        var initialY = 0
        var initialTouchY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dy) > 12) moved = true
                    params.y = initialY + dy
                    windowManager?.updateViewLayout(container, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) analyzeCurrentScreen()
                    true
                }
                else -> false
            }
        }

        container.addView(bubble)
        container.addView(card)
        bubbleLayout = container
        windowManager?.addView(container, params)
    }

    private fun extractScreenText(node: AccessibilityNodeInfo?, sb: StringBuilder) {
        if (node == null) return
        val pkg = node.packageName?.toString() ?: ""
        if (pkg == packageName) return
        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            if (sb.length < 3500) sb.append(it).append(" | ")
        }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            if (sb.length < 3500) sb.append(it).append(" | ")
        }
        for (i in 0 until node.childCount) {
            extractScreenText(node.getChild(i), sb)
        }
    }

    private fun analyzeCurrentScreen() {
        if (isAnalyzing) return
        val sb = StringBuilder()
        windows?.forEach { win -> extractScreenText(win.root, sb) }
        if (sb.isEmpty()) extractScreenText(rootInActiveWindow, sb)

        val screenContent = sb.toString().trim()
        if (screenContent.isEmpty()) {
            showCard("स्क्रीन पर पढ़ने लायक टेक्स्ट नहीं मिला।")
            return
        }

        isAnalyzing = true
        showCard("👁️ स्क्रीन देख रहा हूँ...")

        serviceScope.launch {
            val reply = withContext(Dispatchers.IO) {
                try {
                    val msgs = JSONArray()
                        .put(JSONObject().put("role", "system").put("content", AiEngine.JARVIS_SYSTEM_PROMPT))
                        .put(JSONObject().put("role", "user").put("content", "Reply strictly in Hinglish in 2-3 short clear lines. User ki mobile screen par abhi yeh dikh raha hai, samjhao kya chal raha hai:\n$screenContent"))
                    val body = JSONObject().put("messages", msgs).put("max_tokens", 300).toString()
                    val req = Request.Builder()
                        .url(AiEngine.CF_URL)
                        .post(body.toRequestBody("application/json".toMediaType()))
                        .build()
                    AiEngine.client.newCall(req).execute().use { res ->
                        val raw = res.body?.string() ?: ""
                        val j = JSONObject(raw)
                        j.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.takeIf { it.isNotBlank() }
                            ?: j.optString("response").takeIf { it.isNotBlank() }
                            ?: "स्क्रीन पढ़ ली है, पर जवाब साफ़ नहीं मिला।"
                    }
                } catch (e: Exception) {
                    "Screen read error: ${e.message}"
                }
            }
            isAnalyzing = false
            showCard(reply)
            tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "screen_read")
        }
    }

    private fun showCard(msg: String) {
        Handler(Looper.getMainLooper()).post {
            responseView?.text = "$msg\n\n(बंद करने के लिए टैप करें)"
            responseView?.visibility = View.VISIBLE
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        tts?.shutdown()
        bubbleLayout?.let { windowManager?.removeView(it) }
        bubbleLayout = null
    }
}
