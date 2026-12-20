package com.sakura.japanese.audio

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Speaks Japanese with the phone's text-to-speech engine. This is a synthetic voice, not a
 * recording of a native speaker. It works offline once the Japanese voice is installed.
 */
class Speaker(private val context: Context) {
    enum class Status { LOADING, READY, UNAVAILABLE }

    var status by mutableStateOf(Status.LOADING)
        private set

    private var tts: TextToSpeech? = null

    init {
        connect()
    }

    fun connect() {
        tts?.shutdown()
        status = Status.LOADING
        tts = TextToSpeech(context.applicationContext) { result -> onReady(result) }
    }

    private fun onReady(result: Int) {
        val engine = tts
        if (result != TextToSpeech.SUCCESS || engine == null) {
            status = Status.UNAVAILABLE
            return
        }
        val language = engine.setLanguage(Locale.JAPAN)
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
            status = Status.UNAVAILABLE
            return
        }
        // Prefer a voice that is already on the device.
        runCatching {
            engine.voices
                ?.filter { it.locale.language == "ja" && !it.isNetworkConnectionRequired }
                ?.filter { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
                ?.maxByOrNull { it.quality }
                ?.let { engine.setVoice(it) }
        }
        status = Status.READY
    }

    /**
     * Set by the audio library. When it plays a recording of [text] it returns true, and the
     * synthetic voice stays silent.
     */
    var recordingPlayer: ((String) -> Boolean)? = null

    /** Set by the audio library: tells whether a recording of the text exists. Used for the voice labels. */
    var hasRecording: ((String) -> Boolean)? = null

    fun isRecorded(text: String): Boolean = text.isNotBlank() && hasRecording?.invoke(text) == true

    /** Speaks several lines one after another with the synthetic voice (used for dialogues). */
    fun speakLines(lines: List<String>, slow: Boolean = false) {
        if (status != Status.READY) return
        val spoken = lines.filter { it.isNotBlank() }
        if (spoken.isEmpty()) return
        tts?.setSpeechRate(if (slow) 0.55f else 1.0f)
        spoken.forEachIndexed { i, line ->
            tts?.speak(line, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "sakura-line-$i")
        }
    }

    fun speak(text: String, slow: Boolean = false) {
        if (text.isNotBlank() && recordingPlayer?.invoke(text) == true) {
            tts?.stop()
            return
        }
        speakSynthetic(text, slow)
    }

    fun speakSynthetic(text: String, slow: Boolean = false) {
        if (status != Status.READY || text.isBlank()) return
        tts?.setSpeechRate(if (slow) 0.55f else 1.0f)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sakura")
    }

    fun installVoice() {
        val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }
}
