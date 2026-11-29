                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quantum Neural Core: Active", color = Color(0xFF00FF88), fontSize = 12.sp)
                    OutlinedTextField(value = ghToken, onValueChange = { ghToken = it }, label = { Text("GitHub PAT", color = Color.Gray) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                    TextButton(onClick = { messages.clear(); saveMsgs(prefs, messages); showSettings = false }) { Text("Clear Chat Memory", color = Color(0xFFFF1744)) }
                }
            }, confirmButton = { Button(onClick = { prefs.edit().putString("gh_token", ghToken.trim()).apply(); showSettings = false }, colors = ButtonDefaults.buttonColors(containerColor = cyan)) { Text("Save", color = Color.Black) } })
        }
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
