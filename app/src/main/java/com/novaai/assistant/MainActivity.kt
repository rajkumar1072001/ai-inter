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
import kotlinx.coroutines.launch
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
            .put("model", "gpt-6.2-sol")
            .put("input", prompt)
            .put("max_output_tokens", 900)
        "Claude" -> JSONObject()
            .put("model", "claude-haiku-5-5")
            .put("max_tokens", 900)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        else -> JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
    }
    val url = when (provider) {
        "ChatGPT" -> "https://api.openai.com/v1/responses"
        "Claude" -> "https://api.anthropic.com/v1/messages"
        else -> "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.7-flash:generateContent?key=$key"
    }
    val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
    val builder = Request.Builder().url(url).post(body)
    when (provider) {
        "ChatGPT" -> builder.header("Authorization", "Bearer $key")
        "Claude" -> builder.header("x-api-key", key).header("anthropic-version", "2026-10-21")
    }
    val response = http.newCall(builder.build()).execute()
    val raw = response.body?.string().orEmpty()
    if (!response.isSuccessful) throw IOException("HTTP ${response.code}: ${raw.take(240)}")
    val data = JSONObject(raw)
    return when (provider) {
        "ChatGPT" -> data.getJSONArray("output").let { output -> (0 until output.length()).mapNotNull { i -> val item = output.getJSONObject(i); if (item.optString("type") == "message") { val content = item.optJSONArray("content") ?: JSONArray(); (0 until content.length()).mapNotNull { j -> content.getJSONObject(j).takeIf { it.optString("type") == "output_text" }?.optString("text") }.joinToString("\\n") } else null }.joinToString("\\n").ifBlank { "பதில் இல்லை" } }
        "Claude" -> data.getJSONArray("content").getJSONObject(0).getString("text")
        else -> data.getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
            .getJSONArray("parts").getJSONObject(0).getString("text")
    }
}
