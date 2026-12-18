package com.novaai.assistant

import android.os.Bundle
import android.speech.tts.TextToSpeech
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
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val Navy = Color(0xFF080D20)
private val Panel = Color(0xFF151D38)
private val Cyan = Color(0xFF45E4FF)
private val Violet = Color(0xFF9C7BFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaApp() }
    }
}

private data class NovaTask(val id: Long, val title: String, val done: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NovaApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("nova_local", 0) }
    var language by remember { mutableStateOf(prefs.getString("language", "ta") ?: "ta") }
    var prompt by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("Offline") }
    var modelMenu by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf(0) }
    var taskText by remember { mutableStateOf("") }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    val tasks = remember { mutableStateListOf<NovaTask>() }
    val messages = remember { mutableStateListOf<Pair<Boolean, String>>() }
    val isTamil = language == "ta"
    val scope = rememberCoroutineScope()

    val nav = if (isTamil) listOf("அரட்டை", "AI மையம்", "பணிகள்", "அமைப்புகள்")
              else listOf("Chat", "AI Hub", "Tasks", "Settings")
    val placeholder = if (isTamil) "உங்கள் கேள்வியை எழுதுங்கள்..." else "Type your question..."
    val welcome = if (isTamil) "வணக்கம்! நான் NOVA. இணையம் இல்லாமலும் அடிப்படை உதவிகளைச் செய்யலாம்." else "Hello! I'm NOVA. I can help with basic tasks offline."
    val freeLabel = if (isTamil) "முழுக்க இலவச உள்ளூர் முறை" else "Free local mode"
    val replyNote = if (isTamil)
        "இது NOVA-வின் உள்ளூர் முன்னோட்டப் பதில். வெளிப்புற கட்டண API பயன்படுத்தப்படவில்லை. இணைய AI மாடல்களைப் பயன்படுத்த விரும்பினால், அவற்றின் இலவச வரம்புகள் மற்றும் தனி கணக்கு தேவைப்படலாம்."
    else
        "This is NOVA's local preview response. No paid API is used. Online AI models may require separate accounts and have changing free-tier limits."

    fun saveTasks() {
        val array = JSONArray()
        tasks.forEach { task ->
            array.put(JSONObject().put("id", task.id).put("title", task.title).put("done", task.done))
        }
        prefs.edit().putString("tasks", array.toString()).apply()
    }

    LaunchedEffect(Unit) {
        messages.add(false to welcome)
        val saved = prefs.getString("tasks", "[]") ?: "[]"
        try {
            val array = JSONArray(saved)
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                tasks.add(NovaTask(item.getLong("id"), item.getString("title"), item.getBoolean("done")))
            }
        } catch (_: Exception) {
            tasks.clear()
        }
    }

    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engineLanguage@ run {
                    val locale = if (language == "ta") Locale("ta", "IN") else Locale.US
                    tts?.language = locale
                }
            }
        }
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            tts = null
        }
    }

    fun send() {
        val question = prompt.trim()
        if (question.isEmpty()) return
        messages.add(true to question)
        prompt = ""
        val answer = when {
            question.contains("நேரம்") || question.contains("time", true) ->
                if (isTamil) "உங்கள் சாதனத்தின் நேரத்தைப் பார்க்கவும். இணைய இணைப்பு இல்லாமல் நேரடி தகவலை நான் சரிபார்க்க முடியாது." else "Please check your device clock. I cannot verify live information offline."
            question.contains("வணக்கம்") || question.contains("hello", true) ->
                if (isTamil) "வணக்கம்! இன்று உங்களுக்கு என்ன உதவி வேண்டும்?" else "Hello! What would you like help with today?"
            else -> replyNote
        }
        messages.add(false to answer)
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, secondary = Violet, background = Navy, surface = Panel)) {
        Scaffold(
            containerColor = Navy,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("NOVA AI", fontWeight = FontWeight.Black)
                            Text(freeLabel, color = Cyan, style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    actions = {
                        TextButton(onClick = {
                            language = if (language == "ta") "en" else "ta"
                            prefs.edit().putString("language", language).apply()
                            tts?.language = if (language == "ta") Locale("ta", "IN") else Locale.US
                        }) { Text(if (isTamil) "English" else "தமிழ்", color = Cyan) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Navy, titleContentColor = Color.White)
                )
            },
            bottomBar = {
                if (section == 0) {
                    Row(
                        Modifier.fillMaxWidth().background(Panel).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = prompt, onValueChange = { prompt = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(placeholder) }, maxLines = 3
                        )
                        Button(onClick = { send() }, enabled = prompt.isNotBlank()) {
                            Text(if (isTamil) "அனுப்பு" else "Send")
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Navy, Color(0xFF111B3D), Navy)))
                    .padding(horizontal = 14.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    nav.forEachIndexed { index, label ->
                        TextButton(onClick = { section = index }) {
                            Text(label, color = if (section == index) Cyan else Color.LightGray)
                        }
                    }
                }
                when (section) {
                    0 -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(64.dp).background(Brush.linearGradient(listOf(Violet, Cyan)), CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Text("✦", color = Navy, style = MaterialTheme.typography.headlineLarge) }
                            Column(Modifier.weight(1f)) {
                                Text("NOVA", color = Cyan, fontWeight = FontWeight.Bold)
                                Text(if (isTamil) "உள்ளூர் உதவியாளர்" else "Local assistant", color = Color.LightGray)
                            }
                            Box {
                                OutlinedButton(onClick = { modelMenu = true }) { Text(model) }
                                DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                                    listOf("Offline", "Free online (setup needed)").forEach {
                                        DropdownMenuItem(text = { Text(it) }, onClick = { model = it; modelMenu = false })
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(messages) { line ->
                                Column(
                                    Modifier.fillMaxWidth()
                                        .background(if (line.first) Color(0xFF20365A) else Panel, RoundedCornerShape(14.dp))
                                        .padding(12.dp)
                                ) {
                                    Text(if (line.first) { if (isTamil) "நீங்கள்" else "You" } else "NOVA",
                                        color = if (line.first) Cyan else Violet, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Text(line.second, color = Color.White)
                                    if (!line.first) {
                                        TextButton(onClick = {
                                            tts?.language = if (isTamil) Locale("ta", "IN") else Locale.US
                                            tts?.speak(line.second, TextToSpeech.QUEUE_FLUSH, null, "nova_reply")
                                        }) { Text(if (isTamil) "குரலில் கேள்" else "Speak", color = Cyan) }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        Text(if (isTamil) "AI மாடல்கள்" else "AI models", style = MaterialTheme.typography.headlineSmall, color = Cyan)
                        Spacer(Modifier.height(12.dp))
                        Text(replyNote, color = Color.LightGray)
                        Spacer(Modifier.height(12.dp))
                        listOf("Gemini Free Tier", "Groq Free Tier", "OpenRouter Free Models", "Offline assistant").forEach {
                            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(it, fontWeight = FontWeight.Bold)
                                    Text(if (isTamil) "இணைக்கப்படவில்லை — இலவச அணுகல் கிடைத்தால் பின்னர் அமைக்கலாம்." else "Not connected — can be configured later if free access is available.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    2 -> {
                        Text(if (isTamil) "என் பணிகள்" else "My tasks", style = MaterialTheme.typography.headlineSmall, color = Cyan)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(taskText, { taskText = it }, Modifier.weight(1f), placeholder = { Text(if (isTamil) "புதிய பணி..." else "New task...") }, singleLine = true)
                            Button(onClick = {
                                if (taskText.isNotBlank()) {
                                    tasks.add(NovaTask(System.currentTimeMillis(), taskText.trim(), false))
                                    taskText = ""
                                    saveTasks()
                                }
                            }) { Text(if (isTamil) "சேர்" else "Add") }
                        }
                        LazyColumn(Modifier.weight(1f)) {
                            items(tasks, key = { it.id }) { task ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                        .background(Panel, RoundedCornerShape(12.dp)).padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = task.done, onCheckedChange = { checked ->
                                        val index = tasks.indexOfFirst { it.id == task.id }
                                        if (index >= 0) tasks[index] = task.copy(done = checked)
                                        saveTasks()
                                    })
                                    Text(task.title, Modifier.weight(1f), color = if (task.done) Color.Gray else Color.White)
                                    TextButton(onClick = { tasks.removeAll { it.id == task.id }; saveTasks() }) { Text("×") }
                                }
                            }
                        }
                    }
                    else -> {
                        Text(if (isTamil) "அமைப்புகள்" else "Settings", style = MaterialTheme.typography.headlineSmall, color = Cyan)
                        Spacer(Modifier.height(12.dp))
                        Text(if (isTamil) "மொழி: தமிழ் / English" else "Language: Tamil / English", color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Text(freeLabel, color = Cyan)
                        Text(if (isTamil) "கட்டண API அழைப்புகள் இல்லை. இலவச சேவைகளின் வரம்புகள் மாறலாம்." else "No paid API calls. Free service limits may change.", color = Color.LightGray)
                    }
                }
            }
        }
    }
}
