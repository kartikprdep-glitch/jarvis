package com.karthik.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.view.WindowManager
import android.widget.*
import org.json.JSONObject
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal class Devices(private val activity: Activity) {
    private val store = ApiKeyStore(activity, "_home")

    fun configure() {
        val saved = runCatching { JSONObject(store.load() ?: "{}") }.getOrDefault(JSONObject())
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 8, 40, 8)
        }
        fun field(id: String, prompt: String) = EditText(activity).apply {
            hint = prompt
            setSingleLine()
            isSaveEnabled = false
            if (id == "token") {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
            } else setText(saved.optString(id))
            box.addView(this)
        }
        val url = field("url", "https://your-home.example")
        val token = field("token", "Long-lived access token")
        val tv = field("tv", "remote.haier_tv")
        val light = field("light", "switch.jarvis_light")
        val fan = field("fan", "switch.jarvis_fan")
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Home Assistant")
            .setMessage("Enter the HTTPS server and entity IDs. Leave unused devices blank. Enter a new token when changing servers.")
            .setView(ScrollView(activity).apply { addView(box) })
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Forget") { _, _ -> store.clear() }
            .setPositiveButton("Save", null).create()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            fun EditText.value() = text.toString().trim()
            val base = url.value().trimEnd('/')
            val uri = runCatching { URI(base) }.getOrNull()
            if (uri?.scheme != "https" || uri.host == null || uri.userInfo != null ||
                uri.rawPath != "" || uri.query != null || uri.fragment != null) {
                url.error = "Use an HTTPS origin without a path"
                return@setOnClickListener
            }
            val secret = token.value().ifEmpty {
                if (base == saved.optString("url")) saved.optString("token") else ""
            }
            if (secret.isBlank() || secret.any { it.isWhitespace() }) {
                token.error = "Enter the access token"
                return@setOnClickListener
            }
            for ((field, domain) in listOf(tv to "remote", light to "(light|switch)", fan to "(fan|switch)")) {
                if (field.value().isNotEmpty() && !Regex("$domain[.][a-z0-9_]+").matches(field.value())) {
                    field.error = "Expected $domain entity ID"
                    return@setOnClickListener
                }
            }
            try {
                store.save(JSONObject().put("url", base).put("token", secret)
                    .put("tv", tv.value()).put("light", light.value()).put("fan", fan.value()).toString())
                dialog.dismiss()
            } catch (_: Exception) { token.error = "Could not save settings" }
        }
    }

    fun send(action: Action): String {
        try {
            val settings = JSONObject(store.load() ?: return "Open Devices to connect Home Assistant.")
            val id = settings.optString(action.device)
            if (id.isBlank()) return "Set the ${action.device} entity in Devices."
            val domain = id.substringBefore('.')
            val base = settings.getString("url")
            val conn = URI("$base/api/services/$domain/${action.service}").toURL().openConnection() as HttpsURLConnection
            try {
                conn.connectTimeout = 5000
                conn.readTimeout = 10000
                conn.instanceFollowRedirects = false
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Authorization", "Bearer " + settings.getString("token"))
                conn.setRequestProperty("Content-Type", "application/json")
                val body = JSONObject().put("entity_id", id)
                action.key?.let { body.put("command", it) }
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                return when (conn.responseCode) {
                    in 200..299 -> "Sent the ${action.device} command."
                    401, 403 -> "Check your Home Assistant token and permissions."
                    else -> "Home Assistant rejected the command. Check Devices."
                }
            } finally { conn.disconnect() }
        } catch (_: Exception) { return "Could not confirm delivery. Check Home Assistant and Wi-Fi." }
    }
}
