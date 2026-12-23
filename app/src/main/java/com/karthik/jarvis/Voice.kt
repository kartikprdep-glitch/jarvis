package com.karthik.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.*
import android.speech.*

internal class Voice(
    private val host: Activity,
    private val status: (String) -> Unit,
    private val level: (Float) -> Unit,
    private val command: (String) -> Unit,
    private val disabled: () -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var engine: SpeechRecognizer? = null
    private var wake = false
    private var continuous = false
    private var waiting = false
    private var pendingPermission = false
    private var failures = 0

    fun cancel() {
        pendingPermission = false
        handler.removeCallbacksAndMessages(null)
        val old = engine
        engine = null
        old?.destroy()
        level(0f)
    }

    fun stop(message: String = "Ready") {
        cancel()
        wake = false
        continuous = false
        disabled()
        status(message)
    }

    fun start(armed: Boolean, follow: Boolean, manual: Boolean = false) {
        cancel()
        failures = 0
        wake = armed
        continuous = follow
        waiting = armed && !manual
        if (!manual && !armed && !follow) return stop()
        if (host.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingPermission = true
            host.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 71)
        } else listen()
    }

    fun permission(granted: Boolean) {
        if (!pendingPermission) return
        pendingPermission = false
        if (granted) listen() else stop("Microphone denied - use text or enable it in Settings")
    }

    fun afterReply() {
        waiting = !continuous
        if (continuous || wake) schedule() else status("Ready")
    }

    private fun schedule(delay: Long = 400) {
        status(if (waiting) "Waiting for Hey Jarvis" else "Getting ready to listen")
        handler.postDelayed({ listen() }, delay)
    }

    private fun listen() {
        cancel()
        try {
            val recognizer = if (wake) {
                if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(host))
                    return stop("Wake mode needs Android 12+ and on-device recognition")
                SpeechRecognizer.createOnDeviceSpeechRecognizer(host)
            } else SpeechRecognizer.createSpeechRecognizer(host)
            engine = recognizer
            status(if (waiting) "Say Hey Jarvis" else "Listening...")
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onEndOfSpeech() {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onRmsChanged(rmsdB: Float) {
                    if (engine === recognizer) level((rmsdB / 10f).coerceIn(0f, 1f))
                }
                override fun onResults(results: Bundle?) {
                    if (engine !== recognizer) return
                    val value = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim()
                    if (value.isNullOrEmpty()) return onError(SpeechRecognizer.ERROR_NO_MATCH)
                    failures = 0
                    cancel()
                    val tail = Commands.afterWake(value)
                    if (waiting && tail == null) return schedule()
                    waiting = false
                    val text = tail ?: value
                    if (text.isBlank()) return schedule(150)
                    if (text.lowercase().trimEnd('.', '!') in listOf("stop listening", "go to sleep"))
                        return stop("Listening stopped")
                    command(text)
                }
                override fun onError(error: Int) {
                    if (engine !== recognizer) return
                    cancel()
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            failures = 0
                            if (wake) {
                                waiting = true
                                schedule()
                            } else stop("Conversation paused - tap to speak")
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT ->
                            if (++failures <= 2) schedule(1000L * failures) else stop("Speech service busy")
                        12, 13 -> stop("Download English (US) for offline speech recognition")
                        else -> stop("Speech error $error - tap to retry")
                    }
                }
            })
            recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, wake)
            })
        } catch (_: Exception) { stop("Speech service unavailable - use text") }
    }
}
