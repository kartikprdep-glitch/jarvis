package com.karthik.jarvis

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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
    private val backgroundColor = Color.rgb(16, 27, 35)
    private val accent = Color.rgb(105, 232, 212)
    private val muted = Color.rgb(157, 181, 192)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        root.addView(Button(this).apply {
            text = "Tap to speak"
            isAllCaps = false
            setTextColor(backgroundColor)
            textSize = 17f
            background = shape(accent)
            setOnClickListener { listen() }
        }, LinearLayout.LayoutParams(-1, dp(58)))
        input = EditText(this).apply {
            hint = "Or type a command"
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            textSize = 16f
        }
        root.addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        root.addView(Button(this).apply {
            text = "Send command"
            isAllCaps = false
            setOnClickListener {
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    input.text.clear()
                    handle(value)
                }
            }
        })
        root.addView(label("Prototype · local replies only", 12, muted).apply { gravity = Gravity.CENTER })
        setContentView(scroll)
        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                val language = tts?.setLanguage(Locale.US)
                voiceReady = language != null && language >= TextToSpeech.LANG_AVAILABLE
            }
            status.text = if (voiceReady) "Ready to listen" else "Voice playback unavailable · text still works"
        }
    }

    private fun listen() {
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

    private fun handle(command: String) {
        heard.text = "You: " + command
        val c = command.lowercase(Locale.ROOT)
        val answer = when {
            c.contains("time") -> "It is " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date()) + "."
            c.contains("date") -> "Today is " + DateFormat.getDateInstance(DateFormat.FULL).format(Date()) + "."
            c.contains("youtube") || c.contains("netflix") || c.contains("tv") || c.contains("volume") ->
                "TV control is not paired yet. We will add that in the next build."
            c.contains("hello") || c.contains("hey jarvis") || c.contains("hi jarvis") -> "Hello. Jarvis is online."
            c.contains("how are you") -> "I'm ready to help."
            c.contains("your name") || c.contains("who are you") -> "I'm Jarvis, your personal assistant prototype."
            else -> "I heard you. Gemini is not connected yet."
        }
        reply.text = answer
        if (voiceReady) tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "jarvis-response")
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
