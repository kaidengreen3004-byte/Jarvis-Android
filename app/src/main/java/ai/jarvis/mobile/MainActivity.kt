package ai.jarvis.mobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val Bg = Color(0xFF090B10)
private val Panel = Color(0xFF141923)
private val Orange = Color(0xFFFF8A24)
private val Muted = Color(0xFF9AA4B2)

data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speech: SpeechRecognizer? = null
    private var speechCallback: ((String) -> Unit)? = null
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListeningInternal()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        if (SpeechRecognizer.isRecognitionAvailable(this)) speech = SpeechRecognizer.createSpeechRecognizer(this)
        setContent {
            JarvisScreen(
                onSpeak = { speak(it) },
                onListen = { callback ->
                    speechCallback = callback
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startListeningInternal()
                    } else permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            )
        }
    }

    private fun startListeningInternal() {
        val recognizer = speech ?: return
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                speechCallback?.invoke(text)
            }
            override fun onError(error: Int) { speechCallback?.invoke("") }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-GB")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Jarvis")
        }
        recognizer.startListening(intent)
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale.UK
    }

    override fun onDestroy() {
        speech?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun JarvisScreen(onSpeak: (String) -> Unit, onListen: ((String) -> Unit) -> Unit) {
    var endpoint by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("openjarvis") }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(true) }
    val messages = remember { mutableStateListOf(ChatMessage("Hello. I'm Jarvis. Connect an OpenAI-compatible AI endpoint in settings to begin.", false)) }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Orange, background = Bg, surface = Panel, onSurface = Color.White
    )) {
        Column(Modifier.fillMaxSize().background(Bg).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(Orange.copy(alpha=.16f), CircleShape), Alignment.Center) {
                    Text("J", color=Orange, fontSize=24.sp, fontWeight=FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("JARVIS", color=Color.White, fontSize=22.sp, fontWeight=FontWeight.Bold, letterSpacing=3.sp)
                    Text("PERSONAL AI ASSISTANT", color=Muted, fontSize=10.sp, letterSpacing=1.5.sp)
                }
                Text("● ONLINE UI", color=Orange, fontSize=10.sp)
            }
            Spacer(Modifier.height(16.dp))
            Card(colors=CardDefaults.cardColors(containerColor=Panel), shape=RoundedCornerShape(20.dp), modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.size(104.dp).background(Orange.copy(alpha=.12f), CircleShape), Alignment.Center) {
                        Box(Modifier.size(76.dp).background(Orange.copy(alpha=.20f), CircleShape), Alignment.Center) {
                            Text("◉", color=Orange, fontSize=38.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("READY WHEN YOU ARE", color=Orange, fontSize=11.sp, letterSpacing=2.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (showSettings) {
                Card(colors=CardDefaults.cardColors(containerColor=Panel), shape=RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("AI CONNECTION", color=Orange, fontWeight=FontWeight.Bold)
                        Text("OpenJarvis / OpenAI-compatible chat endpoint", color=Muted, fontSize=11.sp)
                        OutlinedTextField(endpoint, { endpoint=it }, label={Text("Base URL (e.g. https://your-server/v1)")}, singleLine=true, modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(model, { model=it }, label={Text("Model name")}, singleLine=true, modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(apiKey, { apiKey=it }, label={Text("API key (if required)")}, singleLine=true, modifier=Modifier.fillMaxWidth())
                        Text("Your phone needs a reachable AI server. This app does not bundle the OpenJarvis Python runtime.", color=Muted, fontSize=11.sp)
                        TextButton(onClick={showSettings=false}) { Text("DONE") }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.End) {
                    TextButton(onClick={showSettings=true}) { Text("CONNECTION SETTINGS", color=Orange) }
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                items(messages) { msg ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement=if(msg.fromUser) Arrangement.End else Arrangement.Start) {
                        Surface(color=if(msg.fromUser) Color(0xFF3A2415) else Panel, shape=RoundedCornerShape(14.dp), modifier=Modifier.widthIn(max=310.dp)) {
                            Text(msg.text, color=Color.White, modifier=Modifier.padding(12.dp))
                        }
                    }
                }
            }
            OutlinedTextField(input, {input=it}, modifier=Modifier.fillMaxWidth(), placeholder={Text("Ask Jarvis anything…")}, shape=RoundedCornerShape(16.dp))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp), verticalAlignment=Alignment.CenterVertically) {
                Button(onClick={ onListen { heard -> if(heard.isNotBlank()) input=heard } }, modifier=Modifier.weight(1f), colors=ButtonDefaults.buttonColors(containerColor=Panel)) {
                    Text("🎙  SPEAK", color=Orange)
                }
                Button(
                    enabled=!busy && input.isNotBlank() && endpoint.isNotBlank(),
                    onClick={
                        val question=input.trim()
                        input=""
                        messages.add(ChatMessage(question,true))
                        busy=true
                        scope.launch {
                            val answer = withContext(Dispatchers.IO) { askJarvis(endpoint, model, apiKey, messages.toList()) }
                            messages.add(ChatMessage(answer,false))
                            onSpeak(answer)
                            busy=false
                        }
                    },
                    modifier=Modifier.weight(1f)
                ) { Text(if(busy) "THINKING…" else "SEND") }
            }
        }
    }
}

private fun askJarvis(base: String, model: String, key: String, history: List<ChatMessage>): String {
    return try {
        val cleanBase = base.trim().trimEnd('/')
        val url = URL(if(cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if(key.isNotBlank()) setRequestProperty("Authorization", "Bearer $key")
        }
        val msgs = JSONArray()
        msgs.put(JSONObject().put("role","system").put("content","You are Jarvis, a helpful personal AI assistant. Help with coding and practical tasks. Be clear and capable."))
        history.takeLast(20).forEach { msgs.put(JSONObject().put("role", if(it.fromUser) "user" else "assistant").put("content",it.text)) }
        val body = JSONObject().put("model",model).put("messages",msgs).put("stream",false).toString()
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val stream = if(conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val raw = stream.bufferedReader().use { it.readText() }
        if(conn.responseCode !in 200..299) "AI server error ${conn.responseCode}: $raw"
        else JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    } catch (e: Exception) {
        "I couldn't reach the AI server. Check the server URL and connection. Details: ${e.message}"
    }
}
