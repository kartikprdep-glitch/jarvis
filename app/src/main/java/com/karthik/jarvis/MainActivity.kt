package com.karthik.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.WindowManager
import java.util.concurrent.Executors
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

class MainActivity : Activity() {
    private var tts: TextToSpeech? = null
    private var voiceReady = false
    private lateinit var status: TextView
    private lateinit var heard: TextView
    private lateinit var reply: TextView
    private lateinit var input: EditText
    private lateinit var keyStore: ApiKeyStore
    private lateinit var keyButton: Button
    private lateinit var speakButton: Button
    private lateinit var sendButton: Button
    private var busy = false
    private val executor = Executors.newSingleThreadExecutor()
    private val history = mutableListOf<Pair<String, String>>()
    private val backgroundColor = Color.rgb(16, 27, 35)
    private val accent = Color.rgb(105, 232, 212)
    private val muted = Color.rgb(157, 181, 192)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keyStore = ApiKeyStore(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(backgroundColor)
            setPadding(dp(24), dp(18), dp(24), dp(18))
            setOnApplyWindowInsetsListener { v, i ->
                v.setPadding(dp(24) + i.systemWindowInsetLeft, dp(18) + i.systemWindowInsetTop,
                    dp(24) + i.systemWindowInsetRight, dp(18) + i.systemWindowInsetBottom)
                i
            }
        }
        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(backgroundColor)
            addView(root)
        }
        val title = label("J A R V I S", 27, Color.WHITE).apply {
            gravity = Gravity.CENTER
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        }
        root.addView(title)
        status = label("Starting voice services…", 14, muted).apply { gravity = Gravity.CENTER }
        root.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        root.addView(Orb(this), LinearLayout.LayoutParams(-1, dp(204)))
        heard = label("You: —", 15, muted)
        root.addView(heard, LinearLayout.LayoutParams(-1, -2))
        reply = label("Ready for your first command.", 22, Color.WHITE)
        root.addView(reply, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(16) })
        speakButton = Button(this).apply {
            text = "Tap to speak"
            isAllCaps = false
            setTextColor(backgroundColor)
            textSize = 17f
            background = shape(accent)
            setOnClickListener { listen() }
        }
        root.addView(speakButton, LinearLayout.LayoutParams(-1, dp(58)))
        input = EditText(this).apply {
            hint = "Or type a command"
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            textSize = 16f
        }
        root.addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        sendButton = Button(this).apply {
            text = "Send command"
            isAllCaps = false
            setOnClickListener {
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    input.text.clear()
                    handle(value)
                }
            }
        }
        root.addView(sendButton)
        keyButton = Button(this).apply {
            isAllCaps = false
            setOnClickListener { showKeyDialog() }
        }
        root.addView(keyButton)
        root.addView(label("Private test · requests go directly to Google Gemini", 12, muted).apply { gravity = Gravity.CENTER })
        refreshKeyStatus()
        setContentView(scroll)
        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                val language = tts?.setLanguage(Locale.US)
                voiceReady = language != null && language >= TextToSpeech.LANG_AVAILABLE
            }
            if (!busy) refreshKeyStatus()
        }
    }

    private fun listen() {
        if (busy) return
        tts?.stop()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Jarvis")
        }
        try {
            startActivityForResult(intent, 100)
        } catch (e: android.content.ActivityNotFoundException) {
            status.text = "Speech service unavailable · use text"
        } catch (e: SecurityException) {
            status.text = "Speech service not accessible · use text"
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK) {
            val command = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!command.isNullOrBlank()) handle(command)
        }
    }

    private fun refreshKeyStatus() {
        val configured = keyStore.hasKey()
        keyButton.text = if (configured) "Change or remove Gemini API key" else "Set Gemini API key"
        status.text = if (configured) "Gemini configured · ready to test" else "Gemini not configured"
    }

    private fun showKeyDialog() {
        if (busy) return
        val keyField = EditText(this).apply {
            hint = "Paste your Jarvis API key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(keyField)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Gemini API key")
            .setMessage("Use your separate Jarvis key. It is encrypted on this phone and is never included in the APK. Direct access is for personal testing only.")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Remove") { _, _ ->
                keyStore.clear()
                history.clear()
                refreshKeyStatus()
            }
            .setPositiveButton("Save", null)
            .create()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val key = keyField.text.toString().trim()
                if (key.isBlank() || key.length > 512 || key.any { it.isWhitespace() }) {
                    keyField.error = "Enter a valid API key"
                } else {
                    try {
                        keyStore.save(key)
                        keyField.text.clear()
                        history.clear()
                        refreshKeyStatus()
                        dialog.dismiss()
                    } catch (_: Exception) {
                        keyField.error = "Could not securely store the key"
                    }
                }
            }
        }
        dialog.show()
    }

    private fun setBusy(value: Boolean) {
        busy = value
        speakButton.isEnabled = !value
        sendButton.isEnabled = !value
        keyButton.isEnabled = !value
    }

    private fun respond(answer: String) {
        reply.text = answer
        if (voiceReady) tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "jarvis-response")
    }

    private fun handle(command: String) {
        if (busy) return
        tts?.stop()
        heard.text = "You: " + command
        if (command.length > 4000) {
            respond("Please use a shorter message.")
            return
        }
        val c = command.trim().lowercase(Locale.ROOT).trimEnd('?', '.', '!')
        val local = when (c) {
            "time", "what time is it", "what is the time", "tell me the time" ->
                "It is " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date()) + "."
            "date", "what is the date", "what's the date", "what is today's date", "tell me the date" ->
                "Today is " + DateFormat.getDateInstance(DateFormat.FULL).format(Date()) + "."
            else -> null
        }
        if (local != null) {
            respond(local)
            return
        }
        val key = try { keyStore.load() } catch (_: Exception) { null }
        if (key.isNullOrBlank()) {
            respond("Set your Jarvis Gemini API key first.")
            showKeyDialog()
            return
        }
        setBusy(true)
        status.text = "Gemini is thinking…"
        reply.text = "Waiting for reply…"
        val previous = history.toList()
        executor.execute {
            try {
                val answer = GeminiClient.ask(key, previous, command)
                runOnUiThread {
                    if (!isDestroyed && !isFinishing) {
                        history.add("user" to command)
                        history.add("model" to answer)
                        while (history.size > 12) history.removeAt(0)
                        setBusy(false)
                        status.text = "Gemini connected"
                        respond(answer)
                    }
                }
            } catch (e: GeminiException) {
                runOnUiThread {
                    if (!isDestroyed && !isFinishing) {
                        setBusy(false)
                        status.text = "Gemini request failed"
                        respond(e.message ?: "Gemini could not respond.")
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (!isDestroyed && !isFinishing) {
                        setBusy(false)
                        status.text = "Connection failed"
                        respond("I couldn't reach Gemini. Check your connection and try again.")
                    }
                }
            }
        }
    }

    private fun label(value: String, size: Int, color: Int) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
    }
    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    private fun shape(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(16).toFloat()
    }
    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        executor.shutdownNow()
        history.clear()
        super.onDestroy()
    }
}

private class Orb(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val x = width / 2f
        val y = height / 2f
        val r = min(width, height) * 0.35f
        val phase = (android.os.SystemClock.uptimeMillis() % 12000L) / 12000f * 360f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * resources.displayMetrics.density
        paint.color = Color.rgb(38, 75, 79)
        canvas.drawCircle(x, y, r, paint)
        canvas.drawCircle(x, y, r * .76f, paint)
        paint.color = Color.rgb(105, 232, 212)
        canvas.drawArc(RectF(x-r, y-r, x+r, y+r), phase, 75f, false, paint)
        canvas.drawArc(RectF(x-r*.76f, y-r*.76f, x+r*.76f, y+r*.76f), -phase, 110f, false, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(x, y, r * .17f, paint)
        postInvalidateDelayed(40)
    }
}
