package com.jarvis.ai
import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.*
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.core.content.*
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
data class ChatMsg(val sender: String, val text: String, val isUser: Boolean)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var sr: SpeechRecognizer? = null
        override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            p.launch(Manifest.permission.RECORD_AUDIO)
                }
                        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) tts?.language = Locale("hi", "IN") }
        setContent {
            JarvisHudScreen(
                                onSpeak = { t -> tts?.speak(t.take(400), TextToSpeech.QUEUE_FLUSH, null, "TTS") },
                onStartListening = { cb -> startVoice(cb) }
            )
        }
        }
            private fun startVoice(cb: (String) -> Unit) {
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
                                override fun onResults(r: Bundle?) {
                    r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) cb(it) }
                }
            })
        }
                sr?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        })
            }
                override fun onDestroy() { tts?.shutdown(); sr?.destroy(); super.onDestroy() }
}

@Composable
fun JarvisHudScreen(onSpeak: (String) -> Unit, onStartListening: ((String) -> Unit) -> Unit) {
        val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("jarvis_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
        var ghToken by remember { mutableStateOf(prefs.getString("gh_token", "") ?: "") }
    var isSelfCodeMode by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
        var voiceEnabled by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
        val messages = remember {
        mutableStateListOf(ChatMsg("JARVIS", "System Online Sir. Cloudflare Neural Core active.", false))
        }
            val cyan = Color(0xFF00F0FF)
    val bgDark = Color(0xFF060B14)
    val cardDark = Color(0xFF0D1726)
        LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
        }
            Column(modifier = Modifier.fillMaxSize().background(bgDark).padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().border(1.dp, cyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .background(cardDark, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
                        Column {
                Text("J.A.R.V.I.S", color = cyan, fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFamily = FontFamily.Monospace)
                Text(
                                        if (isSelfCodeMode) "MODE: SELF-CODE" else "MODE: AI BRAIN (CF)",
                    color = if (isSelfCodeMode) Color(0xFFFFB800) else Color(0xFF00FF88),
                    fontSize = 11.sp, fontFamily = FontFamily.Monospace
                )
                        }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { isSelfCodeMode = !isSelfCodeMode }) { Text("⇄", color = cyan, fontSize = 18.sp) }
                                TextButton(onClick = { voiceEnabled = !voiceEnabled }) { Text(if (voiceEnabled) "🔊" else "🔇", fontSize = 16.sp) }
                TextButton(onClick = {
                    scope.launch {
                                                messages.add(ChatMsg("SYSTEM", "Latest APK check ho raha hai...", false))
                        messages.add(ChatMsg("SYSTEM", downloadAndInstallApk(context, ghToken), false))
                    }
                }) { Text("⬇️", fontSize = 16.sp) }
                                TextButton(onClick = { showSettings = true }) { Text("⚙️", fontSize = 16.sp) }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages) { msg ->
                                val align = if (msg.isUser) Alignment.End else Alignment.Start
                val borderCol = if (msg.isUser) Color(0xFF3B82F6) else cyan.copy(alpha = 0.6f)
                                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
                    Box(modifier = Modifier.widthIn(max = 310.dp).border(1.dp, borderCol, RoundedCornerShape(12.dp))
                                            .background(cardDark, RoundedCornerShape(12.dp)).padding(12.dp)) {
                        Column {
                            Text(msg.sender, color = borderCol, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                                        Spacer(modifier = Modifier.height(2.dp))
                            Text(msg.text, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
                }
                        if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), color = cyan)
        Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                                value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                placeholder = { Text(if (isSelfCodeMode) "Code update likhein..." else "JARVIS se poochhein...", color = Color.Gray, fontSize = 13.sp) },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = cyan, unfocusedBorderColor = cyan.copy(alpha = 0.4f)),
                singleLine = true
            )
                        IconButton(onClick = { onStartListening { spoken -> input = spoken } }) { Text("🎙️", fontSize = 20.sp) }
            Button(
                onClick = {
                                        val prompt = input.trim()
                    if (prompt.isEmpty() || isLoading) return@Button
                    input = ""
                    messages.add(ChatMsg("YOU", prompt, true))
                                        isLoading = true
                    scope.launch {
                        val reply = withContext(Dispatchers.IO) {
                            if (isSelfCodeMode) executeSelfHeal(prompt, ghToken)
                                                        else try { AiEngine.askCloudflare(prompt) } catch (e: Exception) { "Network Error: ${e.message}" }
                        }
                        isLoading = false
                                                messages.add(ChatMsg("JARVIS", reply, false))
                        if (voiceEnabled && !isSelfCodeMode) onSpeak(reply)
                    }
                },
                                colors = ButtonDefaults.buttonColors(containerColor = cyan)
            ) { Text("➤", color = Color.Black, fontWeight = FontWeight.Bold) }
        }
            }
                if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false }, containerColor = cardDark,
            title = { Text("JARVIS Settings", color = cyan) },
                        text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Engine: Cloudflare Neural Core (Active)", color = Color(0xFF00FF88), fontSize = 12.sp)
                                        OutlinedTextField(
                        value = ghToken, onValueChange = { ghToken = it },
                        label = { Text("GitHub PAT (Sirf Self-Code ke liye)", color = Color.Gray) },
                                                                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                    )
                }
            },
                        confirmButton = {
                Button(onClick = { prefs.edit().putString("gh_token", ghToken.trim()).apply(); showSettings = false }, colors = ButtonDefaults.buttonColors(containerColor = cyan)) {
                                        Text("Save", color = Color.Black)
                }
            }
        )
    }
}
fun executeSelfHeal(instruction: String, ghToken: String): String {
    if (ghToken.isBlank()) return "❌ Pehle ⚙️ Settings mein GitHub PAT Token save karein."
    return try {
                val repoUrl = "https://api.github.com/repos/meenalekhram98-source/JARVIS-AI-Android/contents/app/src/main/java/com/jarvis/ai/MainActivity.kt"
                val getReq = Request.Builder().url(repoUrl).header("Authorization", "Bearer $ghToken").header("User-Agent", "JARVIS-Android").build()
                        val (currentCode, sha) = AiEngine.client.newCall(getReq).execute().use { res ->
            if (!res.isSuccessful) return "❌ GitHub Read Error ${res.code}"
                                        val json = JSONObject(res.body?.string() ?: "")
            Pair(String(Base64.decode(json.getString("content"), Base64.DEFAULT)), json.getString("sha"))
                        }
                                val aiPrompt = "Modify MainActivity.kt for: \"$instruction\". Reply ONLY with:\nSEARCH:\n<exact existing lines>\nREPLACE:\n<updated lines>\n\nCode:\n$currentCode"
                val patchText = AiEngine.askCloudflare(aiPrompt)
        val searchPart = patchText.substringAfter("SEARCH:", "").substringBefore("REPLACE:", "").trim()
                val replacePart = patchText.substringAfter("REPLACE:", "").trim()
        if (searchPart.isEmpty() || replacePart.isEmpty()) return "⚠️ Valid patch nahi mila"
                val (ok, resultOrMsg) = SelfHealManager.applySafePatch(currentCode, searchPart, replacePart)
        if (!ok) return resultOrMsg
                val putBody = JSONObject().put("message", "JARVIS Self-Code: ${instruction.take(40)}").put("content", Base64.encodeToString(resultOrMsg.toByteArray(), Base64.NO_WRAP)).put("sha", sha).toString()
                        val putReq = Request.Builder().url(repoUrl).header("Authorization", "Bearer $ghToken").header("User-Agent", "JARVIS-Android").put(putBody.toRequestBody("application/json".toMediaType())).build()
                                AiEngine.client.newCall(putReq).execute().use { res ->
            if (res.isSuccessful) "✅ Patch Pushed! ~55 sec baad ⬇️ se update karein." else "❌ Push Error ${res.code}"
        }
    } catch (e: Exception) { "❌ Self-Heal Error: ${e.message}" }
}
suspend fun downloadAndInstallApk(context: Context, ghToken: String): String = withContext(Dispatchers.IO) {
    try {
        val runsUrl = "https://api.github.com/repos/meenalekhram98-source/JARVIS-AI-Android/actions/runs?per_page=1"
                val reqBuilder = Request.Builder().url(runsUrl).header("User-Agent", "JARVIS-Android")
        if (ghToken.isNotBlank()) reqBuilder.header("Authorization", "Bearer $ghToken")
                val runId = AiEngine.client.newCall(reqBuilder.build()).execute().use { res ->
            val run = JSONObject(res.body?.string() ?: "{}").optJSONArray("workflow_runs")?.optJSONObject(0) ?: return@withContext "❌ Koi build nahi mila"
                                if (run.optString("status") != "completed") return@withContext "⏳ Build chal raha hai, 30 sec baad try karein."
            if (run.optString("conclusion") != "success") return@withContext "❌ Latest build fail hua hai."
            run.getLong("id")
            val relUrl = "https://github.com/meenalekhram98-source/JARVIS-AI-Android/releases/latest/download/app-debug.apk"
                    val apkFile = File(context.cacheDir, "jarvis_update_$runId.apk")
                    
                }
                        AiEngine.client.newCall(Request.Builder().url(relUrl).build()).execute().use { res ->
            if (!res.isSuccessful) return@withContext "⚠️ APK download failed (${res.code})"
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
