package com.ultra.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var statusText: TextView
    private lateinit var resultText: TextView
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val apiKey: String = BuildConfig.GEMINI_API_KEY

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startTeluguSpeech()
            else statusText.text = "Mic permission required"
        }

    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    resultText.text = "మీరు: $spoken\n\nఆలోచిస్తోంది..."
                    askGemini(spoken)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 48)
        }

        statusText = TextView(this).apply {
            text = "ULTRA Assistant Ready"
            textSize = 24f
        }

        val micButton = Button(this).apply {
            text = "🎤 Speak Telugu"
            setOnClickListener {
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED
                ) {
                    startTeluguSpeech()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        resultText = TextView(this).apply {
            text = "ఇక్కడ మీ వాయిస్ టెక్స్ట్ మరియు Gemini సమాధానం కనిపిస్తాయి"
            textSize = 18f
            setPadding(0, 32, 0, 0)
        }

        layout.addView(statusText)
        layout.addView(micButton)
        layout.addView(resultText)
        setContentView(layout)
    }

    private fun startTeluguSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "te-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "తెలుగులో మాట్లాడండి...")
        }
        speechLauncher.launch(intent)
    }

    private fun askGemini(prompt: String) {
        if (apiKey.isBlank()) {
            val msg = "GEMINI_API_KEY సెట్ కాలేదు."
            resultText.text = msg
            speakTelugu(msg)
            return
        }

        thread {
            try {
                val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
                val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    doOutput = true
                }

                val part = JSONObject().put("text", "తెలుగులో క్లుప్తంగా, సహజంగా సమాధానం ఇవ్వండి: $prompt")
                val content = JSONObject().put("parts", JSONArray().put(part))
                val payload = JSONObject().put("contents", JSONArray().put(content))

                OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(payload.toString()) }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val responseBody = BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
                conn.disconnect()

                val reply = if (code in 200..299) {
                    val json = JSONObject(responseBody)
                    val candidates = json.optJSONArray("candidates")
                    val firstPart = candidates?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                    firstPart?.optString("text").orEmpty().ifBlank { "సమాధానం రాలేదు." }
                } else {
                    "API Error ($code)"
                }

                runOnUiThread {
                    resultText.text = "మీరు: $prompt\n\nULTRA: $reply"
                    speakTelugu(reply)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    val err = "నెట్‌వర్క్ ఎర్రర్: ${e.message}"
                    resultText.text = err
                    speakTelugu("నెట్‌వర్క్ సమస్య వచ్చింది.")
                }
            }
        }
    }

    private fun speakTelugu(text: String) {
        if (!ttsReady) return
        tts?.language = Locale("te", "IN")
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ultra_reply")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.language = Locale("te", "IN")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
