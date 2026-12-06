package com.ultron.app.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

class VoiceAudioPlayer(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitFailed = false

    private data class PendingTts(
        val text: String,
        val onStarted: (String) -> Unit,
        val onCompleted: () -> Unit,
        val onUnavailable: (String) -> Unit
    )

    private var pendingTts: PendingTts? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            mainHandler.post {
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("en", "IN")
                    ttsReady = true
                    ttsInitFailed = false
                    val queued = pendingTts
                    pendingTts = null
                    if (queued != null) {
                        speakWithTts(queued.text, queued.onStarted, queued.onCompleted, queued.onUnavailable)
                    }
                } else {
                    ttsReady = false
                    ttsInitFailed = true
                    val queued = pendingTts
                    pendingTts = null
                    if (queued != null) {
                        queued.onUnavailable("Android TextToSpeech failed to initialize.")
                        queued.onCompleted()
                    }
                }
            }
        }
    }

    fun play(
        audioBase64: String?,
        fallbackText: String?,
        allowDeviceTtsFallback: Boolean,
        onStarted: (source: String) -> Unit,
        onCompleted: () -> Unit,
        onUnavailable: (String) -> Unit = {}
    ) {
        stop()

        if (!audioBase64.isNullOrBlank()) {
            try {
                val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
                val outFile = File(context.cacheDir, "ultron_voice_reply.mp3")
                FileOutputStream(outFile).use { it.write(bytes) }

                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(outFile.absolutePath)
                    setOnPreparedListener { mp ->
                        mainHandler.post { onStarted("ElevenLabs") }
                        mp.start()
                    }
                    setOnCompletionListener {
                        releasePlayer()
                        mainHandler.post { onCompleted() }
                    }
                    setOnErrorListener { _, _, _ ->
                        releasePlayer()
                        if (allowDeviceTtsFallback && !fallbackText.isNullOrBlank()) {
                            mainHandler.post { onUnavailable("ElevenLabs audio playback failed; falling back to device speech.") }
                            speakWithTts(fallbackText, onStarted, onCompleted, onUnavailable)
                        } else {
                            mainHandler.post {
                                onUnavailable("ElevenLabs audio playback failed.")
                                onCompleted()
                            }
                        }
                        true
                    }
                    prepareAsync()
                }
                mediaPlayer = player
                return
            } catch (e: Exception) {
                releasePlayer()
                mainHandler.post { onUnavailable("Could not decode ElevenLabs audio: ${e.message ?: "error"}") }
            }
        }

        if (allowDeviceTtsFallback && !fallbackText.isNullOrBlank()) {
            speakWithTts(fallbackText, onStarted, onCompleted, onUnavailable)
        } else {
            mainHandler.post { onCompleted() }
        }
    }

    private fun speakWithTts(
        text: String,
        onStarted: (source: String) -> Unit,
        onCompleted: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        val engine = tts
        if (engine == null || ttsInitFailed) {
            mainHandler.post {
                onUnavailable("Android TextToSpeech is unavailable on this device.")
                onCompleted()
            }
            return
        }
        if (!ttsReady) {
            pendingTts = PendingTts(text, onStarted, onCompleted, onUnavailable)
            return
        }
        val utteranceId = UUID.randomUUID().toString()
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {
                if (id == utteranceId) mainHandler.post { onStarted("Device TTS") }
            }

            override fun onDone(id: String?) {
                if (id == utteranceId) mainHandler.post { onCompleted() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) {
                    mainHandler.post {
                        onUnavailable("Android TextToSpeech playback failed.")
                        onCompleted()
                    }
                }
            }
        })
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            mainHandler.post {
                onUnavailable("Android TextToSpeech could not speak this reply.")
                onCompleted()
            }
        } else {
            mainHandler.post { onStarted("Device TTS") }
        }
    }

    fun stop() {
        pendingTts = null
        releasePlayer()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    private fun releasePlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    fun shutdown() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
