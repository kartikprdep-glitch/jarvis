package com.karthik.jarvis

internal data class Action(val device: String, val service: String, val key: String? = null)

internal object Commands {
    private val wake = Regex("""^(?:hey|hi|okay|ok) jarvis\b[\s,!.?]*""", RegexOption.IGNORE_CASE)
    fun afterWake(text: String): String? =
        wake.find(text.trim())?.let { text.trim().drop(it.value.length) }

    private val power = Regex("""(?:(?:turn|switch) )?(?:(on|off) )?(?:the )?(lights?|fan|tv|television)(?: (on|off))?""")
    private val keys = mapOf(
        "volume up" to "VOLUME_UP", "volume down" to "VOLUME_DOWN",
        "mute" to "VOLUME_MUTE", "unmute" to "VOLUME_MUTE",
        "home" to "HOME", "back" to "BACK", "pause" to "MEDIA_PAUSE",
        "play" to "MEDIA_PLAY", "up" to "DPAD_UP", "down" to "DPAD_DOWN",
        "left" to "DPAD_LEFT", "right" to "DPAD_RIGHT", "select" to "DPAD_CENTER"
    )

    fun parse(text: String): Action? {
        val c = text.lowercase().trim().trimEnd('.', '!', '?').removePrefix("please ")
            .removeSuffix(" please").replace("t.v.", "tv")
        power.matchEntire(c)?.let {
            val (before, name, after) = it.destructured
            if (before.isEmpty() == after.isEmpty()) return null
            val device = when (name) {
                "television" -> "tv"
                "lights" -> "light"
                else -> name
            }
            return Action(device, "turn_" + before + after)
        }
        val key = when {
            c.startsWith("tv ") -> c.drop(3)
            c.endsWith(" tv") -> c.removeSuffix(" tv").removeSuffix(" the")
            else -> return null
        }
        return keys[key]?.let { Action("tv", "send_command", it) }
    }
}
