package com.jarvis.ai
import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.*
import android.speech.tts.TextToSpeech
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.core.content.*
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*
import java.io.File
import java.util.Locale
import kotlin.math.*
data class ChatMsg(val sender: String, val text: String, val isUser: Boolean)
fun saveMsgs(p: SharedPreferences, list: List<ChatMsg>, key: String = "ai_brain_msgs") {
    val arr = JSONArray()
    list.takeLast(60).forEach { arr.put(JSONObject().put("s", it.sender).put("t", it.text).put("u", it.isUser)) }
    p.edit().putString("chat_hist", arr.toString()).commit()
}
fun loadMsgs(p: SharedPreferences, key: String = "ai_brain_msgs"): List<ChatMsg> {
    val raw = p.getString("chat_hist", null) ?: return listOf(ChatMsg("JARVIS", "Quantum Neural Core Online Sir.", false))
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i -> val o = arr.getJSONObject(i); ChatMsg(o.getString("s"), o.getString("t"), o.getBoolean("u")) }
    } catch (_: Exception) { listOf(ChatMsg("JARVIS", "Quantum Neural Core Online Sir.", false)) }
}
class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var sr: SpeechRecognizer? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) p.launch(Manifest.permission.RECORD_AUDIO)
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) tts?.language = Locale("hi", "IN") }
        setContent { JarvisHudScreen(
            onSpeak = { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, null) },
            onStartListening = { cb ->
                sr?.destroy()
                sr = SpeechRecognizer.createSpeechRecognizer(this).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(b: Bundle?) {}
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(r: Float) {}
                        override fun onBufferReceived(b: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onError(e: Int) {}
                        override fun onPartialResults(b: Bundle?) {}
                        override fun onEvent(t: Int, b: Bundle?) {}
                        override fun onResults(r: Bundle?) { r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) cb(it) } }
                    })
                    startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN") })
                }
            },
            onPowerOff = {
                try { tts?.stop(); tts?.shutdown(); tts = null } catch (_: Exception) {}
                try { sr?.cancel(); sr?.destroy(); sr = null } catch (_: Exception) {}
                finishAndRemoveTask()
            }
        ) }
    }
    override fun onDestroy() { try { tts?.shutdown(); sr?.destroy() } catch (_: Exception) {}; super.onDestroy() }
}
@Composable
fun QuantumSphere(active: Boolean) {
    val inf = rememberInfiniteTransition(label = "q")
    val rot by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(if (active) 4000 else 14000, easing = LinearEasing)), label = "r")
    val pulse by inf.animateFloat(0.95f, 1.05f, infiniteRepeatable(tween(if (active) 700 else 2000), RepeatMode.Reverse), label = "p")
    Canvas(modifier = Modifier.size(210.dp)) {
        val c = center; val rad = size.minDimension * 0.44f * pulse
        drawCircle(Brush.radialGradient(listOf(Color(0x4400F0FF), Color(0x289333EA), Color.Transparent)), rad * 1.25f, c)
        drawCircle(Color(0x3300F0FF), rad * 0.98f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        val pts = ArrayList<Pair<Offset, Double>>(105)
        for (i in 0 until 105) {
            val phi = acos(1.0 - 2.0 * (i + 0.5) / 105.0); val th = PI * (1.0 + sqrt(5.0)) * i + Math.toRadians(rot.toDouble())
            pts.add(Offset(c.x + (rad * sin(phi) * cos(th)).toFloat(), c.y + (rad * cos(phi)).toFloat()) to (sin(phi) * sin(th)))
        }
        for (i in pts.indices) for (j in i + 1 until pts.size) {
            val d = (pts[i].first - pts[j].first).getDistance()
            if (d < rad * 0.36f) drawLine((if ((i + j) % 3 == 0) Color(0xFFA855F7) else Color(0xFF00F0FF)).copy(alpha = (1f - d / (rad * 0.36f)) * 0.42f), pts[i].first, pts[j].first, 0.8.dp.toPx())
        }
        pts.forEach { (pt, z) -> drawCircle((if (z > 0.1) Color(0xFF00F0FF) else Color(0xFFA855F7)).copy(alpha = if (z > 0) 0.95f else 0.45f), if (z > 0) 2.1.dp.toPx() else 1.2.dp.toPx(), pt) }
    }
}
@Composable
fun VoiceWave(active: Boolean) {
    val inf = rememberInfiniteTransition(label = "w")
    val ph by inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "ph")
    Canvas(modifier = Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 8.dp)) {
        val mid = size.height / 2f; val w = size.width; val path = Path().apply { moveTo(0f, mid) }
        for (i in 0..90) {
            val env = sin(PI * i / 90).toFloat().pow(1.6f)
            path.lineTo(w * i / 90, mid + sin(ph + i * 0.35f) * (if (active) 0.85f else 0.32f) * mid * env * cos(i * 0.12f))
        }
        drawPath(path, Brush.horizontalGradient(listOf(Color(0xFF00F0FF), Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFFEC4899))), style = androidx.compose.ui.graphics.drawscope.Stroke(2.2.dp.toPx()))
    }
}
@Composable
fun JarvisHudScreen(onSpeak: (String) -> Unit, onStartListening: ((String) -> Unit) -> Unit, onPowerOff: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("jarvis_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope(); val listState = rememberLazyListState()
    var ghToken by remember { mutableStateOf(prefs.getString("gh_token", "") ?: "") }
    var isSelfCodeMode by remember { mutableStateOf(false) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) selectedImageUri = uri
    }
    var isShutdown by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(prefs.getBoolean("voice_on", true)) }
    var input by remember { mutableStateOf("") }; var isLoading by remember { mutableStateOf(false) }
    val chatMsgs = remember { mutableStateListOf<ChatMsg>().apply { addAll(loadMsgs(prefs, "ai_brain_msgs")) } }; val codeMsgs = remember { mutableStateListOf<ChatMsg>().apply { addAll(loadMsgs(prefs, "self_code_msgs")) } }; val messages = if (isSelfCodeMode) codeMsgs else chatMsgs
    val cyan = Color(0xFF00F0FF); val bgDark = Color(0xFF04070D); val cardDark = Color(0x66111B2E)
    fun addAndSave(m: ChatMsg) { if (isSelfCodeMode) { codeMsgs.add(m); saveMsgs(prefs, codeMsgs, "self_code_msgs") } else { chatMsgs.add(m); saveMsgs(prefs, chatMsgs, "ai_brain_msgs") } }
    val pickImg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val q = input.ifBlank { "Is photo ka analysis karein" }; input = ""
            addAndSave(ChatMsg("YOU [📷]", q, true)); isLoading = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    try {
                        val b = context.contentResolver.openInputStream(it)?.readBytes() ?: byteArrayOf()
                        val b64 = Base64.encodeToString(b, Base64.NO_WRAP).take(2000)
                        AiEngine.askCloudflare("User uploaded an image (base64 prefix: $b64). User question: $q")
                    } catch (e: Exception) { "Photo Error: ${e.message}" }
                }
                isLoading = false; addAndSave(ChatMsg("JARVIS", res, false))
                if (voiceEnabled) onSpeak(res)
            }
        }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }
    Column(modifier = Modifier.fillMaxSize().background(bgDark).statusBarsPadding().navigationBarsPadding().imePadding().padding(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("J.A.R.V.I.S.", color = cyan, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, letterSpacing = 2.sp, fontFamily = FontFamily.Monospace)
                Text(if (isSelfCodeMode) "SELF-CODE MODE" else "QUANTUM CORE (CF)", color = if (isSelfCodeMode) Color(0xFFFFB800) else Color(0xFF00FF88), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { isSelfCodeMode = !isSelfCodeMode }, modifier = Modifier.size(32.dp)) { Text("⇄", color = cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                IconButton(onClick = { voiceEnabled = !voiceEnabled; prefs.edit().putBoolean("voice_on", voiceEnabled).apply() }, modifier = Modifier.size(32.dp)) { Text(if (voiceEnabled) "◉" else "◌", color = if (voiceEnabled) cyan else Color.Gray, fontSize = 20.sp) }
                IconButton(onClick = { scope.launch { addAndSave(ChatMsg("SYSTEM", "जार्विस अपडेट चेक करो", false)); addAndSave(ChatMsg("SYSTEM", downloadAndInstallApk(context, ghToken), false)) } }, modifier = Modifier.size(32.dp)) { Text("↓", color = cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                IconButton(onClick = { showSettings = true }, modifier = Modifier.size(32.dp)) { Text("⚙", color = cyan, fontSize = 20.sp) }
                Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(0x33FF1744)).border(1.5.dp, Color(0xFFFF1744), CircleShape).clickable { saveMsgs(prefs, messages); isShutdown = !isShutdown; addAndSave(ChatMsg("SYSTEM", if (isShutdown) "JARVIS Shutdown." else "JARVIS Online.", false)) }, contentAlignment = Alignment.Center) {
                    Text("⏻", color = Color(0xFFFF1744), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()){if (isShutdown) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("JARVIS OFFLINE", color = Color(0xFFFF1744), fontFamily = FontFamily.Monospace) } } else { Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){QuantumSphere(isLoading)}
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { msg ->
                val bCol = if (msg.isUser) Color(0xFF8B5CF6) else cyan.copy(0.6f)
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start) {
                    Box(modifier = Modifier.widthIn(max = 310.dp).border(1.dp, bCol, RoundedCornerShape(12.dp)).background(cardDark, RoundedCornerShape(12.dp)).padding(10.dp)) {
                        Column {
                            Text(msg.sender, color = bCol, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Text(msg.text, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        }
        }
        VoiceWave(isLoading)
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(enabled = !isShutdown, onClick = { pickImg.launch("image/*") }, modifier = Modifier.size(40.dp)) { Text("⊞", color = cyan, fontSize = 21.sp) }
            if (selectedImageUri != null) {
                        Surface(color = cyan.copy(alpha = 0.15f), shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(end = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                Text("🖼️", fontSize = 14.sp)
                                Spacer(Modifier.width(4.dp))
                                Text("✕", color = cyan, fontSize = 13.sp, modifier = Modifier.clickable { selectedImageUri = null })
                            }
                        }
                    }
                    IconButton(enabled = !isShutdown && !isSelfCodeMode, onClick = { imagePickerLauncher.launch("image/*") }, modifier = Modifier.size(38.dp)) {
                        Text("+", color = cyan, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(enabled = !isShutdown, value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(24.dp), placeholder = { Text(if (isSelfCodeMode) "Code update..." else "JARVIS se poochhein...", color = Color.Gray, fontSize = 12.sp) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = cyan, unfocusedBorderColor = cyan.copy(0.4f)), singleLine = true)
            IconButton(enabled = !isShutdown, onClick = { onStartListening { spoken -> input = spoken } }, modifier = Modifier.size(40.dp)) { Text("🎙", color = cyan, fontSize = 18.sp) }
            Button(enabled = !isShutdown, onClick = {
                val prompt = input.trim()
                    val imgUri = selectedImageUri
                    if ((prompt.isEmpty() && imgUri == null) || isLoading) return@Button
                    if (imgUri != null) {
                        val userQ = if (prompt.isEmpty()) "Is image ko dekho aur samjhao." else prompt
                        input = ""
                        selectedImageUri = null
                        addAndSave(ChatMsg("YOU", "🖼️ $userQ", true))
                        isLoading = true
                        scope.launch {
                            val reply = withContext(Dispatchers.IO) {
                                try {
                                    val stream = context.contentResolver.openInputStream(imgUri)
                                    val bmp = BitmapFactory.decodeStream(stream)
                                    stream?.close()
                                    val scale = minOf(1024f / bmp.width, 1024f / bmp.height, 1f)
                                    val resized = Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
                                    val baos = ByteArrayOutputStream()
                                    resized.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                                    val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                                    AiEngine.askVision("Reply strictly in Hinglish: $userQ", b64)
                                } catch (e: Exception) { "Image padhne mein error: ${e.message}" }
                            }
                            isLoading = false
                            addAndSave(ChatMsg("JARVIS", reply, false))
                            if (voiceEnabled && !isSelfCodeMode) onSpeak(reply)
                        }
                        return@Button
                    }
                input = ""; addAndSave(ChatMsg("YOU", prompt, true)); isLoading = true
                scope.launch {
                        val reply = withContext(Dispatchers.IO) { if (isSelfCodeMode) { if (prompt.equals("undo", true)) JarvisBrain.undoLastBuild(context, AiEngine.client, ghToken, "meenalekhram98-source/JARVIS-AI-Android") else if (prompt.startsWith("agent:", true)) JarvisBrain.runAutonomousGoal(context, AiEngine.client, ghToken, prompt.drop(6).trim()) { } else executeSelfHeal(prompt, ghToken) } else { handleDeviceCommand(context, prompt) ?: JarvisBrain.thinkLikeHuman(context, AiEngine.client, "", "Reply strictly in Hinglish: " + prompt, chatMsgs.takeLast(6).joinToString("\n") { "${it.sender}: ${it.text}" }) } }
                    isLoading = false; addAndSave(ChatMsg("JARVIS", reply, false))
                    if (voiceEnabled && !isSelfCodeMode) onSpeak(reply)
                }
            }, shape = CircleShape, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(42.dp), colors = ButtonDefaults.buttonColors(containerColor = cyan)) { Text("➤", color = Color.Black, fontWeight = FontWeight.Bold) }
        }
        if (showSettings) {
            AlertDialog(onDismissRequest = { showSettings = false }, containerColor = cardDark, title = { Text("JARVIS Settings", color = cyan) }, text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quantum Neural Core: Active", color = Color(0xFF00FF88), fontSize = 12.sp)
                    OutlinedTextField(value = ghToken, onValueChange = { ghToken = it }, label = { Text("GitHub PAT", color = Color.Gray) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                    TextButton(onClick = { messages.clear(); saveMsgs(prefs, messages, if (isSelfCodeMode) "self_code_msgs" else "ai_brain_msgs"); showSettings = false }) { Text("Clear Chat Memory", color = Color(0xFFFF1744)) }
                            TextButton(onClick = { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); showSettings = false }) { Text("Enable Live Screen Bubble (👁️)", color = cyan) }
                }
            }, confirmButton = { Button(onClick = { prefs.edit().putString("gh_token", ghToken.trim()).apply(); showSettings = false }, colors = ButtonDefaults.buttonColors(containerColor = cyan)) { Text("Save", color = Color.Black) } })
        }
    }
}
fun executeSelfHeal(instruction: String, ghToken: String): String {
    if (ghToken.isBlank()) return "❌ Pehle ⚙️ Settings mein GitHub PAT Token save karein."
    return try {
                val targetFile = when {
            instruction.contains("JarvisActions", true) || instruction.contains("call", true) || instruction.contains("dial", true) || instruction.contains("action", true) -> "JarvisActions.kt"
            instruction.contains("AiEngine", true) || instruction.contains("cloudflare", true) || instruction.contains("model", true) -> "AiEngine.kt"
            instruction.contains("SelfHealManager", true) -> "SelfHealManager.kt"
            instruction.contains("MainActivity", true) -> "MainActivity.kt"
            instruction.contains("brain", true) || instruction.contains("sir", true) || instruction.contains("language", true) || instruction.contains("hinglish", true) || instruction.contains("prompt", true) || instruction.contains("memory", true) -> "JarvisBrain.kt"
            else -> "MainActivity.kt"
        }; val repoUrl = "https://api.github.com/repos/meenalekhram98-source/JARVIS-AI-Android/contents/app/src/main/java/com/jarvis/ai/$targetFile"
                val getReq = Request.Builder().url(repoUrl).header("Authorization", "Bearer $ghToken").header("User-Agent", "JARVIS-Android").build()
                        val (currentCode, sha) = AiEngine.client.newCall(getReq).execute().use { res ->
            if (!res.isSuccessful) return "❌ GitHub Read Error ${res.code}"
                                        val json = JSONObject(res.body?.string() ?: "")
            Pair(String(Base64.decode(json.getString("content"), Base64.DEFAULT)), json.getString("sha"))
                        }
                fun extractPatch(rawText: String): Pair<String, String> {
                    val cleaned = rawText.replace(Regex("```[a-zA-Z]*"), "").replace("```", "").trim()
        val rx = Regex("(?s)(?:\\*\\*|###)?\\s*SEARCH:?\\s*\n(.*?)\n(?:\\*\\*|###)?\\s*REPLACE:?\\s*\n(.*)")
        val m = rx.find(cleaned)
        if (m != null) return Pair(m.groupValues[1].trim(), m.groupValues[2].trim())
                    val s = cleaned.substringAfter("SEARCH:", "").substringBefore("REPLACE:", "").trim()
                    val r = cleaned.substringAfter("REPLACE:", "").trim()
                    return Pair(s, r)
                }

                val aiPrompt = "Modify $targetFile for: \"$instruction\". Rules: 1) No markdown backticks. 2) Keep SEARCH block short (only 2-4 exact lines from Code). 3) Reply ONLY in this exact format:\nSEARCH:\n<2-4 exact lines>\nREPLACE:\n<updated lines>\n\nCode:\n$currentCode"
                val patchText = AiEngine.askCoder(aiPrompt)
                var (searchPart, replacePart) = extractPatch(patchText)
                if (searchPart.isEmpty() || replacePart.isEmpty()) return "⚠️ Valid patch nahi mila | AI Raw: ${patchText.take(180)}"

                var (ok, resultOrMsg) = SelfHealManager.applySafePatch(currentCode, searchPart, replacePart)
                if (!ok) {
                    val retryPrompt = "Previous SEARCH block did not match exact source. Modify $targetFile for: \"$instruction\". Reply ONLY with raw SEARCH: and REPLACE: using exact verbatim lines from Code, no markdown.\n\nCode:\n$currentCode"
                    val retryText = AiEngine.askCoder(retryPrompt)
                    val (retrySearch, retryReplace) = extractPatch(retryText)
                    if (retrySearch.isNotEmpty() && retryReplace.isNotEmpty()) {
                        val retryRes = SelfHealManager.applySafePatch(currentCode, retrySearch, retryReplace)
                        ok = retryRes.first
                        resultOrMsg = retryRes.second
                    }
                }
                if (!ok) return SelfHealManager.recoverFromResponse("$resultOrMsg — कृपया फ़ाइल की सटीक 2–4 लाइनें दें।")
                val putBody = JSONObject().put("message", "JARVIS Self-Code: ${instruction.take(40)}").put("content", Base64.encodeToString(resultOrMsg.toByteArray(), Base64.NO_WRAP)).put("sha", sha).toString()
                        val putReq = Request.Builder().url(repoUrl).header("Authorization", "Bearer $ghToken").header("User-Agent", "JARVIS-Android").put(putBody.toRequestBody("application/json".toMediaType())).build()
                                AiEngine.client.newCall(putReq).execute().use { res ->
            if (res.isSuccessful) "✅ Patch Pushed! ~55 sec baad ⬇️ se update karein." else "❌ Push Error ${res.code}"
        }
    } catch (e: Exception) { "❌ Self-Heal Error: ${e.message}" }
}
suspend fun downloadAndInstallApk(context: Context, ghToken: String): String = withContext(Dispatchers.IO) {
    try {
        val relUrl = "https://github.com/meenalekhram98-source/JARVIS-AI-Android/releases/latest/download/app-debug.apk"
        val apkFile = File(context.cacheDir, "jarvis_update.apk")
        AiEngine.client.newCall(Request.Builder().url(relUrl).build()).execute().use { res ->
            if (!res.isSuccessful) return@withContext "⚠️ Failed (${res.code})"
            apkFile.writeBytes(res.body!!.bytes())
        }
        withContext(Dispatchers.Main) {
            val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        "✅ Installer khul raha hai..."
    } catch (e: Exception) { "❌ Update Error: ${e.message}" }
}
