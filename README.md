# Jarvis 0.3 for Android

## Build and install

Use the contents of this folder at the root of your private GitHub repo, including .github/workflows/build.yml. Push to main or master, or run Build Jarvis APK under Actions. The workflow runs command tests and builds Jarvis-debug-APK. Extract app-debug.apk from the artifact. For a local build use JDK 17, Android SDK 35 and Gradle 8.9 with gradle :app:testDebugUnitTest :app:assembleDebug. Output goes to app/build/outputs/apk/debug/.

Debug builds can have different signing keys. If Android rejects an update, use the original signing key to retain data. Uninstalling clears the stored Gemini key and device settings.

## Voice

Grant microphone access when prompted. Set the Gemini key for chat. Time, date and supported device commands work independently. Chat sends text and up to six recent exchanges to Gemini. Unsupported phrases may go to Gemini. Only the local parser can issue device actions.

* Tap to speak once or type. The default speech provider may process audio online.
* Enable Hey Jarvis in the open app on Android 12+ with an on-device English (US) speech model. Try "Hey Jarvis, what time is it?" or say "Hey Jarvis" and wait for Listening before the next phrase. Other standby speech is discarded.
* Enable Auto follow-up for another turn after each reply. With both options enabled, silence returns to wake mode. With follow-up alone, silence ends the session.
* Say "stop listening" during an active turn or "Hey Jarvis, stop listening" in standby. The Stop listening button also interrupts speech. Leaving the app ends voice mode.
* Voice modes keep the screen awake. Recognition restarts between utterances and can miss speech during restarts, beep or consume extra battery. This does not listen behind the lock screen. The orb reacts to microphone level when available and pulses during speech synthesis.

## Wi-Fi devices

A running Home Assistant server is required for either integration. Use an HTTPS origin reachable from the phone with a certificate Android trusts.

1. Pair the Haier Google TV in Home Assistant under Settings > Devices & services > Add integration > Android TV Remote. Enter the TV pairing code. Find its remote entity ID. Test power and key commands in Home Assistant first. Power-on depends on network standby support.
2. For ESP32, jarvis-esp32.yaml is an ESPHome example for esp32dev, GPIO25 light and GPIO26 fan, both active high. Confirm board and pin compatibility before flashing. Start with disconnected loads and test with low-voltage indicators. Use appropriately rated isolated hardware and a qualified installer for mains equipment. In ESPHome secrets.yaml define wifi_ssid, wifi_password and jarvis_api_key (a fresh ESPHome API encryption key, 32 random bytes encoded in base64, separate from Gemini). Validate and install via ESPHome Device Builder over USB. Add the ESPHome device in Home Assistant and copy its switch entity IDs.
3. Create a long-lived access token in the Home Assistant user profile under Security. Use a dedicated non-admin account. In Jarvis > Devices enter the server origin, token and actual entity IDs in order, TV remote, light, fan. Unused devices can stay blank. The token and settings are stored encrypted separately from Gemini. Forget clears the local copy. Revoke tokens in Home Assistant.
4. Try typed commands before voice. "TV home", "TV back", "TV left", "TV select", "TV volume up", "TV volume down", "TV mute" (toggle), "TV play", "TV pause", "turn off the TV", "turn on the lights", "fan off". A sent confirmation means Home Assistant accepted the request. Verify device state separately. Anyone within earshot can issue commands while listening is active.

See [Android TV Remote](https://www.home-assistant.io/integrations/androidtv_remote/) and [REST API](https://developers.home-assistant.io/docs/api/rest/).
