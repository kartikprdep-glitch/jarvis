package com.karthik.jarvis

import org.junit.Assert.*
import org.junit.Test

class CommandsTest {
    @Test fun activation() {
        assertNull(Commands.afterWake("I said hey Jarvis"))
        assertNull(Commands.afterWake("Hey Jarvison"))
        assertEquals("", Commands.afterWake("Hey Jarvis!"))
        assertEquals("TV home", Commands.afterWake("Hey Jarvis, TV home"))
    }

    @Test fun deviceCommands() {
        assertEquals(Action("tv", "turn_off"), Commands.parse("Turn off the television."))
        assertEquals(Action("tv", "send_command", "VOLUME_UP"), Commands.parse("TV volume up"))
        assertEquals(Action("tv", "send_command", "VOLUME_MUTE"), Commands.parse("mute the TV"))
        assertEquals(Action("light", "turn_on"), Commands.parse("Switch the lights on"))
        assertEquals(Action("fan", "turn_off"), Commands.parse("Fan off"))
    }

    @Test fun noAccidentalActions() {
        for (phrase in listOf("TV", "turn on fan off", "don't turn on the lights",
            "how do I turn off the fan?", "turn off fan and TV", "home", "play")) {
            assertNull(phrase, Commands.parse(phrase))
        }
    }
}
