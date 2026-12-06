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

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("en", "IN")
                ttsReady = true
            }
        }
    }

    fun play(
        audioBase64: String?,
        fallbackText: String?,
        allowDeviceTtsFallback: Boolean,
        onStarted: (source: String) -> Unit,
        onCompleted: () -> Unit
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
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                            speakWithTts(fallbackText, onStarted, onCompleted)
                        } else {
                            mainHandler.post { onCompleted() }
                        }
                        true
                    }
                    prepareAsync()
                }
                mediaPlayer = player
                return
            } catch (_: Exception) {
                releasePlayer()
            }
        }

        if (allowDeviceTtsFallback && !fallbackText.isNullOrBlank()) {
            speakWithTts(fallbackText, onStarted, onCompleted)
        } else {
            mainHandler.post { onCompleted() }
        }
    }

    private fun speakWithTts(
        text: String,
        onStarted: (source: String) -> Unit,
        onCompleted: () -> Unit
    ) {
        val engine = tts
        if (engine == null || !ttsReady) {
            mainHandler.post { onCompleted() }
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
                if (id == utteranceId) mainHandler.post { onCompleted() }
            }
        })
        mainHandler.post { onStarted("Device TTS") }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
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
