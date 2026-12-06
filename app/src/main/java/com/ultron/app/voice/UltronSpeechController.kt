package com.ultron.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class UltronSpeechController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var continuousMode = false
    private var activeLocale = "en-IN"
    private var onPartialCallback: ((String) -> Unit)? = null
    private var onFinalCallback: ((String) -> Unit)? = null
    private var onErrorCallback: ((String) -> Unit)? = null
    private var onEndCallback: (() -> Unit)? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startSingleListen(
        locale: String,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit,
        onEnded: () -> Unit
    ) {
        mainHandler.post {
            continuousMode = false
            activeLocale = locale
            onPartialCallback = onPartial
            onFinalCallback = onFinal
            onErrorCallback = onError
            onEndCallback = onEnded
            beginSession()
        }
    }

    fun startContinuousListen(
        locale: String,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        mainHandler.post {
            continuousMode = true
            activeLocale = locale
            onPartialCallback = onPartial
            onFinalCallback = onFinal
            onErrorCallback = onError
            onEndCallback = null
            beginSession()
        }
    }

    fun stop() {
        mainHandler.post {
            continuousMode = false
            destroyRecognizer()
        }
    }

    private fun beginSession() {
        if (!isAvailable()) {
            onErrorCallback?.invoke("Speech recognition service is not installed on this device. Type your message instead.")
            continuousMode = false
            onEndCallback?.invoke()
            return
        }

        destroyRecognizer()
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Speech recognition network error."
                    else -> "Speech recognition error ($error)."
                }

                if (continuousMode && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                    mainHandler.postDelayed({
                        if (continuousMode) beginSession()
                    }, 350L)
                    return
                }

                if (continuousMode && error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    onErrorCallback?.invoke(msg)
                    mainHandler.postDelayed({
                        if (continuousMode) beginSession()
                    }, 900L)
                } else {
                    continuousMode = false
                    onErrorCallback?.invoke(msg)
                    onEndCallback?.invoke()
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                if (text.isNotBlank()) {
                    onFinalCallback?.invoke(text)
                }
                if (continuousMode) {
                    mainHandler.postDelayed({
                        if (continuousMode) beginSession()
                    }, 250L)
                } else {
                    onEndCallback?.invoke()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    onPartialCallback?.invoke(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLocale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            sr.startListening(intent)
        } catch (e: Exception) {
            continuousMode = false
            onErrorCallback?.invoke(e.message ?: "Could not start microphone listening.")
            onEndCallback?.invoke()
        }
    }

    private fun destroyRecognizer() {
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
        }
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    fun shutdown() {
        stop()
    }
}
