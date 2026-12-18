package com.novaai.assistant

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF080D20)
private val Panel = Color(0xFF151D38)
private val Cyan = Color(0xFF45E4FF)
private val Violet = Color(0xFF9C7BFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNovaChannel(this)
        setContent { NovaApp() }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        createNovaChannel(context)
        val title = intent.getStringExtra("title") ?: "NOVA reminder"
        val notification = NotificationCompat.Builder(context, "nova_reminders")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("NOVA AI")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        ContextCompat.getSystemService(context, NotificationManager::class.java)?.notify(
            (System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification
        )
    }
}

private fun createNovaChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= 26) {
        val channel = NotificationChannel("nova_reminders", "NOVA reminders", NotificationManager.IMPORTANCE_HIGH)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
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
    var taskText by remember { mutableStateOf("") }
    var reminderText by remember { mutableStateOf("") }
    var reminderMinutes by remember { mutableStateOf("10") }
    var section by remember { mutableIntStateOf(0) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    val tasks = remember { mutableStateListOf<NovaTask>() }
    val messages = remember { mutableStateListOf<Pair<Boolean, String>>() }
    val isTamil = language == "ta"
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) prompt = spoken
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun saveTasks() {
        val array = JSONArray()
        tasks.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("done", it.done)) }
        prefs.edit().putString("tasks", array.toString()).apply()
    }
    fun speak(text: String) {
        val engine = tts ?: return
        engine.language = if (isTamil) Locale("ta", "IN") else Locale.US
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nova_reply")
    }
    fun scheduleReminder(title: String, minutes: Int) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).putExtra("title", title)
        val pending = PendingIntent.getBroadcast(context, (System.currentTimeMillis() % Int.MAX_VALUE).toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val at = System.currentTimeMillis() + minutes.coerceIn(1, 10080) * 60_000L
        if (Build.VERSION.SDK_INT >= 23) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        else alarm.set(AlarmManager.RTC_WAKEUP, at, pending)
    }
    fun sendMessage(questionRaw: String) {
        val question = questionRaw.trim()
        if (question.isEmpty()) return
        messages.add(true to question)
        prompt = ""
        val q = question.lowercase()
        val answer = when {
            q.contains("வணக்கம்") || q.contains("hello") || q.contains("hi") ->
                if (isTamil) "வணக்கம்! என்ன உதவி வேண்டும்?" else "Hello! How can I help?"
            q.contains("நேரம்") || q.contains("time") ->
                SimpleDateFormat("hh:mm a", if (isTamil) Locale("ta", "IN") else Locale.US).format(Date())
            q.contains("தேதி") || q.contains("date") ->
                SimpleDateFormat("dd MMMM yyyy", if (isTamil) Locale("ta", "IN") else Locale.US).format(Date())
            q.contains("பணி") || q.contains("task") ->
                if (isTamil) "உங்கள் பணிகளைப் பார்க்க 'பணிகள்' பகுதியைத் திறக்கவும்." else "Open Tasks to view and manage your list."
            q.contains("நினைவூட்டு") || q.contains("remind") ->
                if (isTamil) "நினைவூட்டலுக்கு நினைவூட்டல் பகுதியில் செய்தியையும் நிமிடங்களையும் உள்ளிடுங்கள்." else "Use Reminders to set a notification in a chosen number of minutes."
            else ->
                if (isTamil) "இது இணைய AI அல்ல; சாதனத்திலேயே இயங்கும் அடிப்படை உதவியாளர். பொதுவான உரையாடலுக்கு ஆன்லைன் AI இணைப்பு இன்னும் அமைக்கப்படவில்லை." else "This is an on-device basic assistant, not a cloud AI model. General AI chat is not connected yet."
        }
        messages.add(false to answer)
    }

    LaunchedEffect(Unit) {
        messages.add(false to if (isTamil) "வணக்கம்! நான் NOVA. தமிழ் மற்றும் ஆங்கிலத்தில் அடிப்படை உள்ளூர் உதவி, பணிகள், நினைவூட்டல்கள் செய்யலாம்." else "Hello! I'm NOVA. I support basic local help, tasks and reminders.")
        try {
            val arr = JSONArray(prefs.getString("tasks", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                tasks.add(NovaTask(o.getLong("id"), o.getString("title"), o.getBoolean("done")))
            }
        } catch (_: Exception) { tasks.clear() }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { }
        tts = engine
        onDispose { engine.stop(); engine.shutdown(); tts = null }
    }

    val nav = if (isTamil) listOf("அரட்டை", "பணிகள்", "நினைவூட்டல்", "அமைப்புகள்") else listOf("Chat", "Tasks", "Reminders", "Settings")
    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, secondary = Violet, background = Navy, surface = Panel)) {
        Scaffold(containerColor = Navy, topBar = {
            TopAppBar(title = { Column {
                Text("NOVA AI", fontWeight = FontWeight.Black)
                Text(if (isTamil) "இலவச உள்ளூர் உதவியாளர்" else "Free local assistant", color = Cyan, style = MaterialTheme.typography.labelSmall)
            } }, actions = {
                TextButton(onClick = {
                    language = if (language == "ta") "en" else "ta"
                    prefs.edit().putString("language", language).apply()
                }) { Text(if (isTamil) "English" else "தமிழ்", color = Cyan) }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Navy, titleContentColor = Color.White))
        }, bottomBar = {
            if (section == 0) Row(Modifier.fillMaxWidth().background(Panel).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(prompt, { prompt = it }, Modifier.weight(1f), placeholder = { Text(if (isTamil) "உங்கள் கேள்வி..." else "Ask NOVA...") }, maxLines = 3)
                IconButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isTamil) "ta-IN" else "en-US")
                        try { speechLauncher.launch(intent) } catch (_: Exception) { messages.add(false to if (isTamil) "இந்த சாதனத்தில் பேச்சு உள்ளீடு கிடைக்கவில்லை." else "Speech input is unavailable on this device.") }
                    } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("🎙", color = Cyan) }
                Button(onClick = { sendMessage(prompt) }, enabled = prompt.isNotBlank()) { Text(if (isTamil) "அனுப்பு" else "Send") }
            }
        }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().background(Brush.verticalGradient(listOf(Navy, Color(0xFF111B3D), Navy))).padding(horizontal = 14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    nav.forEachIndexed { i, label -> TextButton(onClick = { section = i }) { Text(label, color = if (section == i) Cyan else Color.LightGray) } }
                }
                when (section) {
                    0 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(58.dp).background(Brush.linearGradient(listOf(Violet, Cyan)), CircleShape), contentAlignment = Alignment.Center) {
                                Text("N", color = Navy, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("NOVA", color = Cyan, fontWeight = FontWeight.Bold)
                                Text(if (isTamil) "குரல் + உரை உதவி" else "Voice + text assistant", color = Color.LightGray)
                            }
                        }
                        LazyColumn(Modifier.weight(1f).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(messages) { line ->
                                Column(Modifier.fillMaxWidth().background(if (line.first) Color(0xFF20365A) else Panel, RoundedCornerShape(14.dp)).padding(12.dp)) {
                                    Text(if (line.first) { if (isTamil) "நீங்கள்" else "You" } else "NOVA", color = if (line.first) Cyan else Violet, fontWeight = FontWeight.Bold)
                                    Text(line.second, color = Color.White)
                                    if (!line.first) TextButton(onClick = { speak(line.second) }) { Text(if (isTamil) "குரலில் கேள்" else "Speak", color = Cyan) }
                                }
                            }
                        }
                    }
                    1 -> {
                        Text(if (isTamil) "என் பணிகள்" else "My tasks", color = Cyan, style = MaterialTheme.typography.headlineSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(taskText, { taskText = it }, Modifier.weight(1f), placeholder = { Text(if (isTamil) "புதிய பணி" else "New task") })
                            Button(onClick = { if (taskText.isNotBlank()) { tasks.add(NovaTask(System.currentTimeMillis(), taskText.trim(), false)); taskText = ""; saveTasks() } }) { Text(if (isTamil) "சேர்" else "Add") }
                        }
                        LazyColumn {
                            items(tasks, key = { it.id }) { task ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Panel, RoundedCornerShape(10.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(task.done, { checked -> val ix = tasks.indexOfFirst { it.id == task.id }; if (ix >= 0) tasks[ix] = task.copy(done = checked); saveTasks() })
                                    Text(task.title, Modifier.weight(1f), color = Color.White)
                                    TextButton(onClick = { tasks.removeAll { it.id == task.id }; saveTasks() }) { Text("×") }
                                }
                            }
                        }
                    }
                    2 -> {
                        Text(if (isTamil) "நினைவூட்டல்கள்" else "Reminders", color = Cyan, style = MaterialTheme.typography.headlineSmall)
                        Text(if (isTamil) "எத்தனை நிமிடங்களில் அறிவிப்பு வர வேண்டும்?" else "When should the notification appear?", color = Color.LightGray)
                        OutlinedTextField(reminderText, { reminderText = it }, Modifier.fillMaxWidth(), placeholder = { Text(if (isTamil) "நினைவூட்டல் செய்தி" else "Reminder message") })
                        OutlinedTextField(reminderMinutes, { reminderMinutes = it.filter(Char::isDigit).take(5) }, Modifier.fillMaxWidth(), placeholder = { Text(if (isTamil) "நிமிடங்கள் (எ.கா. 10)" else "Minutes (e.g. 10)") })
                        Button(onClick = {
                            val mins = reminderMinutes.toIntOrNull()
                            if (reminderText.isNotBlank() && mins != null && mins > 0) {
                                scheduleReminder(reminderText.trim(), mins)
                                messages.add(false to if (isTamil) "$mins நிமிடங்களில் நினைவூட்டல் அமைக்கப்பட்டது." else "Reminder scheduled in $mins minutes.")
                                reminderText = ""
                            }
                        }, enabled = reminderText.isNotBlank() && (reminderMinutes.toIntOrNull() ?: 0) > 0) { Text(if (isTamil) "நினைவூட்டலை அமை" else "Set reminder") }
                        Text(if (isTamil) "குறிப்பு: Android பேட்டரி/அறிவிப்பு அமைப்புகள் தாமதத்தை ஏற்படுத்தலாம்." else "Note: Android battery and notification settings may delay delivery.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                    }
                    else -> {
                        Text(if (isTamil) "அமைப்புகள்" else "Settings", color = Cyan, style = MaterialTheme.typography.headlineSmall)
                        Text(if (isTamil) "தமிழ் / English • உள்ளூர் பணிகள் • அறிவிப்புகள் • குரல் உள்ளீடு மற்றும் TTS" else "Tamil / English • local tasks • notifications • speech input and TTS", color = Color.White)
                        Spacer(Modifier.height(10.dp))
                        Text(if (isTamil) "ஆன்லைன் Gemini / Claude / ChatGPT இணைப்புகள் இன்னும் சேர்க்கப்படவில்லை. கட்டண சேவைகள் பயன்படுத்தப்படவில்லை." else "Online Gemini / Claude / ChatGPT connections are not included yet. No paid services are used.", color = Color.LightGray)
                        Spacer(Modifier.height(10.dp))
                        Text(if (isTamil) "இந்த பதிப்பில் 3D கதாபாத்திரம் மற்றும் பல AI மாடல்களின் ஒருங்கிணைந்த பதில் இன்னும் இல்லை." else "This version does not yet include the 3D companion or multi-model council.", color = Color.LightGray)
                    }
                }
            }
        }
    }
}
