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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Navy = Color(0xFF080D24)
private val Panel = Color(0xFF151D3B)
private val Cyan = Color(0xFF45E4FF)
private val Violet = Color(0xFF9C7BFF)
private val httpClient = OkHttpClient()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaApp() }
    }
}

private data class ChatLine(val who: String, val body: String, val fromUser: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NovaApp() {
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("அனைத்தும்") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showKeys by remember { mutableStateOf(false) }
    var openAiKey by remember { mutableStateOf("") }
    var claudeKey by remember { mutableStateOf("") }
    var geminiKey by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(ChatLine("NOVA", "வணக்கம்! நான் NOVA. என்ன உதவி வேண்டும்?", false))
    }

    fun sendMessage() {
        val question = prompt.trim()
        if (question.isEmpty() || busy) return
        prompt = ""
        messages.add(ChatLine("நீங்கள்", question, true))
        busy = true
        scope.launch {
            val providers = when (model) {
                "ChatGPT" -> listOf("ChatGPT")
                "Claude" -> listOf("Claude")
                "Gemini" -> listOf("Gemini")
                else -> listOf("ChatGPT", "Claude", "Gemini")
            }
            val results = mutableListOf<Pair<String, String>>()
            for (provider in providers) {
                val key = when (provider) {
                    "ChatGPT" -> openAiKey
                    "Claude" -> claudeKey
                    else -> geminiKey
                }
                val answer = if (key.isBlank()) {
                    "API key சேர்க்கப்படவில்லை. API KEYS பொத்தானில் சேர்க்கவும்."
                } else {
                    try {
                        withContext(Dispatchers.IO) { askProvider(provider, key, question) }
                    } catch (error: Exception) {
                        "இணைப்பு பிழை: ${error.message ?: "மீண்டும் முயற்சிக்கவும்"}"
                    }
                }
                results.add(provider to answer)
                messages.add(ChatLine(provider, answer, false))
            }
            if (providers.size > 1) {
                val valid = results.filterNot {
                    it.second.startsWith("API key") || it.second.startsWith("இணைப்பு பிழை")
                }
                if (valid.isNotEmpty()) {
                    messages.add(
                        ChatLine(
                            "NOVA • ஒருங்கிணைந்த பதில்கள்",
                            valid.joinToString("\n\n") { "${it.first}: ${it.second}" },
                            false
                        )
                    )
                }
            }
            busy = false
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            secondary = Violet,
            background = Navy,
            surface = Panel,
            onPrimary = Navy,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Navy,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("NOVA AI", fontWeight = FontWeight.Black)
                            Text(
                                "உங்கள் 3-AI உதவியாளர்",
                                color = Cyan,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    },
                    actions = {
                        TextButton(onClick = { showKeys = true }) {
                            Text("API KEYS", color = Cyan)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Navy,
                        titleContentColor = Color.White
                    )
                )
            },
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().background(Panel).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("தமிழில் கேளுங்கள்...") },
                        maxLines = 4
                    )
                    Button(
                        enabled = prompt.isNotBlank() && !busy,
                        onClick = { sendMessage() }
                    ) { Text("அனுப்பு") }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Navy, Color(0xFF111B3D), Navy)))
                    .padding(horizontal = 14.dp)
            ) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .background(
                                Brush.linearGradient(listOf(Violet, Cyan, Color(0xFF252F68))),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✦", color = Color.White, style = MaterialTheme.typography.displayMedium)
                    }
                    Column {
                        Text("NOVA • 3D ANIME", color = Cyan, fontWeight = FontWeight.Bold)
                        Text("ChatGPT · Claude · Gemini", color = Color.LightGray)
                        Box {
                            OutlinedButton(onClick = { menuExpanded = true }) { Text(model) }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                listOf("அனைத்தும்", "ChatGPT", "Claude", "Gemini").forEach { choice ->
                                    DropdownMenuItem(
                                        text = { Text(choice) },
                                        onClick = {
                                            model = choice
                                            menuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { line ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (line.fromUser) Color(0xFF20365A) else Panel,
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Text(
                                line.who,
                                color = if (line.fromUser) Cyan else Violet,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(line.body, color = Color.White)
                        }
                    }
                    if (busy) {
                        item { Text("NOVA பதில் தயாரிக்கிறது…", color = Cyan) }
                    }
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
                    Text(
                        "ஒவ்வொரு சேவைக்கும் தனி API key தேவை. இவை இப்போது நினைவகத்தில் மட்டும் இருக்கும்; செயலியை மூடினால் மீண்டும் உள்ளிட வேண்டும்.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = openAiKey,
                        onValueChange = { openAiKey = it },
                        label = { Text("OpenAI API key") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = claudeKey,
                        onValueChange = { claudeKey = it },
                        label = { Text("Claude API key") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Gemini API key") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showKeys = false }) { Text("சரி") }
            },
            dismissButton = {
                TextButton(onClick = {
                    openAiKey = ""
                    claudeKey = ""
                    geminiKey = ""
                    showKeys = false
                }) { Text("அழி") }
            }
        )
    }
}

private suspend fun askProvider(provider: String, key: String, prompt: String): String {
    val payload = when (provider) {
        "ChatGPT" -> JSONObject()
            .put("model", "gpt-4o-mini")
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            .put("max_tokens", 900)
        "Claude" -> JSONObject()
            .put("model", "claude-3-5-haiku-latest")
            .put("max_tokens", 900)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        else -> JSONObject()
            .put("contents", JSONArray().put(JSONObject().put(
                "parts", JSONArray().put(JSONObject().put("text", prompt))
            )))
    }
    val endpoint = when (provider) {
        "ChatGPT" -> "https://api.openai.com/v1/chat/completions"
        "Claude" -> "https://api.anthropic.com/v1/messages"
        else -> "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$key"
    }
    val requestBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
    val request = Request.Builder().url(endpoint).post(requestBody).apply {
        when (provider) {
            "ChatGPT" -> header("Authorization", "Bearer $key")
            "Claude" -> {
                header("x-api-key", key)
                header("anthropic-version", "2023-06-01")
            }
        }
    }.build()

    val response = httpClient.newCall(request).execute()
    val raw = response.body?.string().orEmpty()
    if (!response.isSuccessful) throw IOException("HTTP ${response.code}: ${raw.take(200)}")
    val data = JSONObject(raw)
    return when (provider) {
        "ChatGPT" -> data.getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
        "Claude" -> data.getJSONArray("content").getJSONObject(0).getString("text")
        else -> data.getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
    }
}
