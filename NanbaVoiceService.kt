package com.nanba.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * Always-on Foreground Service that keeps listening for the "Nanba" wake word
 * even when the screen is off or the phone is locked.
 *
 * NOTE: For true ultra-low-battery lock-screen wake word ("Nanba"), plug in
 * Picovoice Porcupine inside `startListeningLoop()` using your AccessKey and
 * custom trained `nanba.ppn` model file in `app/src/main/assets/`.
 */
class NanbaVoiceService : Service() {

    private lateinit var speaker: TamilSpeaker
    private lateinit var actions: PhoneActionExecutor
    private lateinit var brain: NanbaCommandBrain

    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var isActive = false
    private var isProcessingCommand = false

    override fun onCreate() {
        super.onCreate()
        speaker = TamilSpeaker(this)
        actions = PhoneActionExecutor(this)
        brain = NanbaCommandBrain(speaker, actions) { status ->
            updateNotification(status)
        }
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("நண்பா காத்துட்டிருக்கேன்..."))

        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Nanba::VoiceWakeLock")
        wakeLock?.acquire(10 * 60 * 1000L) // Refresh cleanly in production

        isActive = true
        mainHandler.post { initAndStartSpeechLoop() }
    }

    private fun initAndStartSpeechLoop() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("இந்த போன்ல Speech Recognition கிடைக்கல.")
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (isActive && !isProcessingCommand) {
                        scheduleRestart(600)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val heard = matches?.firstOrNull()?.trim().orEmpty()
                    Log.d("NanbaVoice", "Heard: $heard")

                    val lower = heard.lowercase()
                    val woke = lower.contains("nanba") || heard.contains("நண்பா")

                    if (woke && !isProcessingCommand) {
                        isProcessingCommand = true
                        wakeScreenBriefly()
                        brain.handle(heard) {
                            isProcessingCommand = false
                            scheduleRestart(400)
                        }
                    } else {
                        scheduleRestart(350)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        startRecognizerOnce()
    }

    private fun startRecognizerOnce() {
        if (!isActive || isProcessingCommand) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try {
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            scheduleRestart(900)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.postDelayed({
            if (isActive && !isProcessingCommand) startRecognizerOnce()
        }, delayMs)
    }

    private fun wakeScreenBriefly() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {}
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nanba Always-On Voice",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("நண்பா Assistant")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        isActive = false
        mainHandler.removeCallbacksAndMessages(null)
        speechRecognizer?.destroy()
        speaker.shutdown()
        if (wakeLock?.isHeld == true) wakeLock?.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "nanba_voice_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
