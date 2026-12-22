# Nanba Android Voice Assistant (Starter Project)

A native Android (Kotlin) voice assistant that listens in the background via a **Foreground Service**, wakes up on **"Nanba"**, speaks in **everyday conversational Tamil** (naturally mixing small English words), and executes real phone actions (**Calls, SMS, Timers, App launches**) even when the screen is locked.

## How to Build & Run

1. Open **Android Studio** -> **Open** -> select this `NanbaAndroid` folder.
2. Let Gradle sync (compileSdk 34, minSdk 26).
3. Connect your Android phone with **USB Debugging** enabled, or build an APK via **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
4. Open the app once, tap **Start Nanba (Always-On)**, and grant Microphone, Call, Contacts, SMS, and Notification permissions.
5. In your phone's **Battery settings**, set **Nanba Assistant** to **Unrestricted** so Android doesn't kill the background listener when locked.

## Sample Commands (Spoken Everyday Tamil)

- `"Nanba call Appa"` / `"நண்பா அப்பாவுக்கு call பண்ணு"`
- `"Nanba Amma-க்கு message அனுப்பு: நான் வரேன்"`
- `"Nanba 2 நிமிடம் timer வை"`
- `"Nanba time என்ன?"`
- `"Nanba YouTube open பண்ணு"`

## Upgrading to Ultra-Low-Battery Wake Word (True Siri-style)

The starter uses Android `SpeechRecognizer` in a looping foreground service so you can test immediately without API keys.
For production **always-on locked-screen wake word** with minimal battery drain:

1. Create a free **Picovoice Console** account and train a custom wake word `"Nanba"` -> download `nanba.ppn`.
2. Place `nanba.ppn` in `app/src/main/assets/`.
3. Uncomment `ai.picovoice:porcupine-android:3.0.3` in `app/build.gradle.kts`.
4. Swap the idle listener in `NanbaVoiceService.kt` with Porcupine's `PorcupineManager`, and trigger `startRecognizerOnce()` only after the wake word fires.
