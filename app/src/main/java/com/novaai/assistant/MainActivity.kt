package com.novaai.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val navy = Color(0xFF080D24)
private val panel = Color(0xFF151D3B)
private val cyan = Color(0xFF45E4FF)
private val violet = Color(0xFF9C7BFF)
private val http = OkHttpClient()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaApp() }
    }
}

private data class ChatLine(val who: String, val body: String, val fromUser: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaApp() {
    var prompt by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("அனைத்தும்") }
    var menu by remember { mutableStateOf(false) }
    var showKeys by remember { mutableStateOf(false) }
    var openAiKey by remember { mutableStateOf("") }
    var claudeKey by remember { mutableStateOf("") }
    var geminiKey by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val lines = remember { mutableStateListOf(ChatLine("NOVA", "வணக்கம்! நான் NOVA. என்ன உதவி வேண்டும்?", false)) }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = cyan, secondary = violet, background = navy,
        surface = panel, onPrimary = navy, onBackground = Color.White,
        onSurface = Color.White
    )) {
        Scaffold(containerColor = navy, topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("NOVA AI", fontWeight = FontWeight.Black)
                        Text("உங்கள் 3-AI உதவியாளர்", style = MaterialTheme.typography.labelSmall, color = cyan)
                    }
                },
                actions = {
                    TextButton(onClick = { showKeys = true }) { Text("API KEYS", color = cyan) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = navy, titleContentColor = Color.White)
            )
        }, bottomBar = {
            Row(
                Modifier.fillMaxWidth().background(panel).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = prompt, onValueChange = { prompt = it }, modifier = Modifier.weight(1f),
                    placeholder = { Text("தமிழில் கேளுங்கள்...") }, maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = cyan, unfocusedBorderColor = violet
                    )
                )
                Button(
                    enabled = !busy && prompt.isNotBlank(),
                    onClick = {
                        val q = prompt.trim()
                        prompt = ""
                        lines.add(ChatLine("நீங்கள்", q, true))
                        busy = true
                        // API calls are performed below through the composable coroutine scope.
                    }
                ) { Text("அனுப்பு") }
            }
        }) { padding ->
            val scope = rememberCoroutineScope()
            // The send action is handled by the button below using this scope.
            Column(Modifier.padding(padding).fillMaxSize().background(
                Brush.verticalGradient(listOf(navy, Color(0xFF111B3D), navy))
            ).padding(horizontal = 14.dp)) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(76.dp).background(
                            Brush.linearGradient(listOf(Color(0xFF7B5CFF), Color(0xFF13CDEB), Color(0xFF252F68))),
                            CircleShape
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✦", color = Color.White, style = MaterialTheme.typography.displayMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("NOVA • 3D ANIME", color = cyan, fontWeight = FontWeight.Bold)
                        Text("ChatGPT  ·  Claude  ·  Gemini", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        Text("மாதிரி தேர்வு", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        Box {
                            OutlinedButton(onClick = { menu = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                                Text(model)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                listOf("அனைத்தும்", "ChatGPT", "Claude", "Gemini").forEach { item ->
                                    DropdownMenuItem(text = { Text(item) }, onClick = { model = item; menu = false })
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(lines) { line ->
                        Column(
                            Modifier.fillMaxWidth().background(
                                if (line.fromUser) Color(0xFF20365A) else panel,
                                RoundedCornerShape(16.dp)
                            ).padding(12.dp)
                        ) {
                            Text(line.who, color = if (line.fromUser) cyan else violet, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(line.body, color = Color.White)
                        }
                    }
                    if (busy) item { Text("NOVA பதில் தயாரிக்கிறது…", color = cyan) }
                }
                // Separate send control keeps the network work in a lifecycle-aware coroutine.
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.End) {
                    Button(enabled = !busy && prompt.isNotBlank(), onClick = {
                        val q = prompt.trim()
                        prompt = ""
                        lines.add(ChatLine("நீங்கள்", q, true))
                        busy = true
                        scope.launch {
                            val selected = model
                            val results = mutableListOf<Pair<String, String>>()
                            val requested = when (selected) {
                                "ChatGPT" -> listOf("ChatGPT")
                                "Claude" -> listOf("Claude")
                                "Gemini" -> listOf("Gemini")
                                else -> listOf("ChatGPT", "Claude", "Gemini")
                            }
                            for (provider in requested) {
                                val key = when (provider) {
                                    "ChatGPT" -> openAiKey
                                    "Claude" -> claudeKey
                                    else -> geminiKey
                                }
                                if (key.isBlank()) {
                                    results.add(provider to "API key சேர்க்கப்படவில்லை. மேலே API KEYS-ல் சேர்க்கவும்.")
                                } else {
                                    val answer = try {
                                        withContext(Dispatchers.IO) { askProvider(provider, key, q) }
                                    } catch (e: Exception) {
                                        "இணைப்பு பிழை: ${e.message ?: "மீண்டும் முயற்சிக்கவும்"}"
                                    }
                                    results.add(provider to answer)
                                }
                            }
                            results.forEach { (name, answer) -> lines.add(ChatLine(name, answer, false)) }
                            if (requested.size > 1) {
                                val valid = results.filter { !it.second.startsWith("API key") && !it.second.startsWith("இணைப்பு பிழை") }
                                if (valid.isNotEmpty()) {
                                    lines.add(ChatLine("NOVA • ஒருங்கிணைப்பு", valid.joinToString("\n\n") { "${it.first}: ${it.second}" }, false))
                                }
                            }
                            busy = false
                        }
                    }) { Text("அனுப்பு") }
                }
            }
        }
    }

    if (showKeys) {
        AlertDialog(
            onDismissRequest = { showKeys = false },
            title = { Text("AI API Keys") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ஒவ்வொரு சேவைக்கும் உங்களுடைய API key தேவை. இந்த திரையில் மட்டும் வைத்திருக்கப்படும்; செயலியை மூடினால் மீண்டும் உள்ளிட வேண்டும்.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(openAiKey, { openAiKey = it }, label = { Text("OpenAI API key") }, singleLine = true)
                    OutlinedTextField(claudeKey, { claudeKey = it }, label = { Text("Anthropic / Claude API key") }, singleLine = true)
                    OutlinedTextField(geminiKey, { geminiKey = it }, label = { Text("Google Gemini API key") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { showKeys = false }) { Text("சரி") } },
            dismissButton = { TextButton(onClick = { openAiKey = ""; claudeKey = ""; geminiKey = ""; showKeys = false }) { Text("அழி") } }
        )
    }
}

private suspend fun askProvider(provider: String, key: String, prompt: String): String {
    val json = when (provider) {
        "ChatGPT" -> JSONObject()
            .put("model", "gpt-4o-mini")
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            .put("max_tokens", 900)
        "Claude" -> JSONObject()
            .put("model", "claude-3-5-haiku-latest")
            .put("max_tokens", 900)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        else -> JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
    }
    val url = when (provider) {
        "ChatGPT" -> "https://api.openai.com/v1/chat/completions"
        "Claude" -> "https://api.anthropic.com/v1/messages"
        else -> "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$key"
    }
    val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
    val builder = Request.Builder().url(url).post(body)
    when (provider) {
        "ChatGPT" -> builder.header("Authorization", "Bearer $key")
        "Claude" -> builder.header("x-api-key", key).header("anthropic-version", "2023-06-01")
    }
    val response = http.newCall(builder.build()).execute()
    val raw = response.body?.string().orEmpty()
    if (!response.isSuccessful) throw IOException("HTTP ${response.code}: ${raw.take(240)}")
    val data = JSONObject(raw)
    return when (provider) {
        "ChatGPT" -> data.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        "Claude" -> data.getJSONArray("content").getJSONObject(0).getString("text")
        else -> data.getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
            .getJSONArray("parts").getJSONObject(0).getString("text")
    }
}
