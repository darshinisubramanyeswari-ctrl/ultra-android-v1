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
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var statusText: TextView
    private lateinit var resultText: TextView
    private var tts: TextToSpeech? = null
    private var ttsReady = false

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
                    resultText.text = spoken
                    val reply = "మీరు చెప్పింది: $spoken"
                    speakTelugu(reply)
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
            text = "ఇక్కడ మీ వాయిస్ టెక్స్ట్ కనిపిస్తుంది"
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
