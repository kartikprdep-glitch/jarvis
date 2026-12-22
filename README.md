# Jarvis Android prototype
Android 10 (API 29) and later. Kotlin/native Android UI; compile/target API 35. No cloud keys or permissions beyond delegated speech UI are required for this first test.

## Build online
Put these files at the root of your private Jarvis repository (including the hidden .github directory). Commit them to main. Under Actions > Build Jarvis APK, wait for a successful run or select Run workflow. Download Jarvis-debug-APK from Artifacts and extract its ZIP. Transfer app-debug.apk to the Motorola and install it from a trusted file manager. If Android asks, temporarily allow installing from that specific source and turn the allowance off after installation.

## Test
Open Jarvis, tap to speak, and try "Hello", "What time is it?", or "What is the date?". Text entry is a fallback if the device has no available speech recognition provider. Spoken output requires an installed, functional Android text-to-speech engine.

This is a deliberately local proof of concept. Gemini backend, Google TV pairing, infrared, wake-word listening and ESP32 support are not implemented yet. A debug APK is for testing only. Rebuilding on a fresh CI runner may change the debug signing key; uninstall the prior test APK if Android refuses an update. For regular releases use a securely stored persistent signing key.
