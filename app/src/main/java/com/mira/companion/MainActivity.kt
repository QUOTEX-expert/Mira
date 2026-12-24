package com.mira.companion
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    private lateinit var voice: Voice
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        voice = Voice(this)
        setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFFC77DFF), secondary = Color(0xFFFF79C6),
                background = Color(0xFF12071F), surface = Color(0xFF1E0D33))) { App() }
        }
    }
    override fun onStop() { voice.stop(); super.onStop() }
    override fun onDestroy() { voice.close(); super.onDestroy() }

    @Composable fun App() {
        val prefs = remember { getSharedPreferences("mira", MODE_PRIVATE) }
        val dao = remember { Db.get(this).notes() }
        val scope = rememberCoroutineScope()
        var tab by remember { mutableStateOf("Chat") }
        var notes by remember { mutableStateOf(listOf<Note>()) }
        var input by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        fun pref(k: String, d: String) = prefs.getString(k, d)!!
        var mode by remember { mutableStateOf(pref("mode", "Girlfriend")) }
        var url by remember { mutableStateOf(pref("url", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions")) }
        var model by remember { mutableStateOf(pref("model", "gemini-flash-latest")) }
        var key by remember { mutableStateOf(pref("key", "")) }
        var speed by remember { mutableFloatStateOf(prefs.getFloat("speed", 1f)) }
        LaunchedEffect(Unit) { notes = dao.all() }
        fun change(block: suspend () -> Unit) { scope.launch { block(); notes = dao.all() } }

        fun send() {
            val text = input.trim()
            if (text.isEmpty() || busy) return
            input = ""; busy = true
            scope.launch {
                if (text.startsWith("remember ", true)) dao.add(Note(kind = "memory", text = text.drop(9)))
                dao.add(Note(kind = "user", text = text))
                notes = dao.all()
                val raw = command(this@MainActivity, text)
                    ?: if (text.startsWith("remember ", true)) "Saved to memory."
                    else if (key.isBlank()) "Offline mode: add an API key in Settings to chat. Phone commands still work."
                    else withContext(Dispatchers.IO) { askAi(url, key, model, mode, notes) }
                val reply = if (raw.startsWith("CMD:")) command(this@MainActivity, raw.removePrefix("CMD:").trim())
                    ?: "Ye kaam abhi mere bas mein nahi." else raw
                dao.add(Note(kind = "assistant", text = reply))
                notes = dao.all(); busy = false
                voice.speed = speed
                voice.speak(reply)
            }
        }
        var lang by remember { mutableStateOf(pref("lang", "en-US")) }
        var hair by remember { mutableIntStateOf(prefs.getInt("hair", 0)) }
        var version by remember { mutableIntStateOf(0) }
        val hairs = listOf("Violet" to Color(0xFF5A189A), "Pink" to Color(0xFFC9447F), "Midnight" to Color(0xFF24123F))
        val photo = remember { java.io.File(filesDir, "avatar") }
        SideEffect { voice.lang = lang; voice.onText = { input = it; send() } }
        val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) voice.start() }
        val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) scope.launch {
                withContext(Dispatchers.IO) { contentResolver.openInputStream(uri)?.use { i -> photo.outputStream().use { i.copyTo(it) } } }
                version++
            }
        }

        Scaffold(bottomBar = {
            NavigationBar {
                listOf("Chat" to "💬", "Memories" to "💜", "Settings" to "⚙️").forEach { (name, icon) ->
                    NavigationBarItem(tab == name, { tab = name }, { Text(icon) }, label = { Text(name) })
                }
            }
        }) { pad ->
            Column((if (tab == "Settings") Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(pad).padding(16.dp).fillMaxSize().imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tab == "Chat") {
                    Box(Modifier.align(Alignment.CenterHorizontally)) {
                        Avatar(voice.phase, hairs[hair].second, photo, version) { if (voice.live) voice.listen() }
                    }
                    Text("$mode mode", Modifier.align(Alignment.CenterHorizontally))
                    LazyColumn(Modifier.weight(1f), reverseLayout = true) {
                        items(notes.filter { it.kind != "memory" }.reversed()) {
                            Card(Modifier.fillMaxWidth().padding(4.dp)) {
                                Text((if (it.kind == "user") "You: " else "MIRA: ") + it.text, Modifier.padding(12.dp))
                            }
                        }
                    }
                    OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), placeholder = { Text("Message MIRA") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ send() }, enabled = !busy) { Text("Send") }
                        Button({
                            if (voice.live) voice.stop() else mic.launch(android.Manifest.permission.RECORD_AUDIO)
                        }) { Text(if (voice.live) "End live talk" else "Start live talk") }
                    }
                } else if (tab == "Memories") {
                    Text("Type “remember …” in chat to save something.")
                    LazyColumn(Modifier.weight(1f)) {
                        items(notes.filter { it.kind == "memory" }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(it.text, Modifier.weight(1f))
                                TextButton({ change { dao.delete(it) } }) { Text("Delete") }
                            }
                        }
                    }
                    Button({
                        val data = notes.joinToString("\n") { "${it.kind}: ${it.text}" }
                        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, data), "Export"))
                    }) { Text("Export memories and chat") }
                    TextButton({ change { dao.clearChat() } }) { Text("Clear chat history") }
                } else {
                    modes.keys.forEach { m ->
                        FilterChip(mode == m, { mode = m; prefs.edit().putString("mode", m).apply() }, { Text(m) })
                    }
                    OutlinedTextField(url, { url = it; prefs.edit().putString("url", it).apply() }, label = { Text("API URL") }, singleLine = true)
                    OutlinedTextField(model, { model = it; prefs.edit().putString("model", it).apply() }, label = { Text("Model") }, singleLine = true)
                    OutlinedTextField(key, { key = it; prefs.edit().putString("key", it).apply() }, label = { Text("API key") },
                        singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    Row { listOf("English / Roman" to "en-US", "اردو" to "ur-PK").forEach { (n, v) ->
                        FilterChip(lang == v, { lang = v; prefs.edit().putString("lang", v).apply() }, { Text(n) }) } }
                    Row { hairs.forEachIndexed { i, h -> FilterChip(hair == i, { hair = i; prefs.edit().putInt("hair", i).apply() }, { Text(h.first) }) } }
                    Row {
                        TextButton({ pick.launch("image/*") }) { Text("Use my AI picture") }
                        TextButton({ photo.delete(); version++ }) { Text("Use drawn avatar") }
                    }
                    TextButton({ command(this@MainActivity, "accessibility settings") }) { Text("Turn on phone control") }
                    Text("Voice speed")
                    Slider(speed, { speed = it; prefs.edit().putFloat("speed", it).apply() }, valueRange = 0.5f..1.5f)
                }
            }
        }
    }
}
