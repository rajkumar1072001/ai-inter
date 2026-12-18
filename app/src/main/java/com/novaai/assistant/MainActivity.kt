package com.novaai.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaApp() {
    var prompt by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("NOVA Offline") }
    val messages = remember { mutableStateListOf("NOVA: வணக்கம்! நான் NOVA AI. எப்படி உதவலாம்?") }
    MaterialTheme {
        Scaffold(topBar = { TopAppBar(title = { Text("NOVA AI") }) }, bottomBar = {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.weight(1f), placeholder = { Text("தமிழில் கேளுங்கள்...") })
                Button(onClick = {
                    val q = prompt.trim()
                    if (q.isNotEmpty()) {
                        messages.add("நீங்கள்: $q")
                        messages.add("NOVA: இது ஆரம்ப offline பதிப்பு. இணைய AI இணைப்பு அடுத்த கட்டத்தில் சேர்க்கப்படும்.")
                        prompt = ""
                    }
                }) { Text("அனுப்பு") }
            }
        }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                Text("மாதிரி", style = MaterialTheme.typography.labelLarge)
                var expanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { expanded = true }) { Text(model) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        listOf("NOVA Offline", "ChatGPT", "Claude", "Gemini", "அனைத்தும்").forEach {
                            DropdownMenuItem(text = { Text(it) }, onClick = { model = it; expanded = false })
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages) { Text(it, style = MaterialTheme.typography.bodyLarge) }
                }
            }
        }
    }
}
