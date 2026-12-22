package com.nanba.assistant

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Understands everyday spoken Tamil mixed with common English words
 * (e.g., "Nanba call Appa", "Amma-க்கு message அனுப்பு: நான் வரேன்", "2 நிமிடம் timer வை")
 * and narrates each step aloud in natural Tamil.
 */
class NanbaCommandBrain(
    private val speaker: TamilSpeaker,
    private val actions: PhoneActionExecutor,
    private val onStatus: (String) -> Unit
) {
    fun handle(rawInput: String, onFinished: () -> Unit) {
        val text = rawInput.trim()
        val lower = text.lowercase()

        // Strip wake word if present at start
        val cleaned = text
            .replace(Regex("^(hey\\s+|ஏய்\\s*)?(நண்பா|nanba)[,\\s]*", RegexOption.IGNORE_CASE), "")
            .trim()
        val cmd = if (cleaned.isEmpty()) "wake" else cleaned
        val cmdLower = cmd.lowercase()

        when {
            cmd == "wake" -> {
                val reply = "சொல்லுங்க! நான் கேட்கிறேன். Call பண்ணணுமா, message அனுப்பணுமா, இல்ல timer வைக்கணுமா?"
                onStatus(reply)
                speaker.speak(reply, onFinished)
            }

            cmdLower.contains("call") || cmdLower.contains("கால்") || cmdLower.contains("அழைப்பு") -> {
                val target = extractContactName(cmd)
                val step1 = "சரி, $target-க்கு call connect பண்ணிட்டு இருக்கேன்..."
                onStatus(step1)
                speaker.speak(step1) {
                    val ok = actions.placeCall(target)
                    val done = if (ok) {
                        "$target-க்கு call போகுது!"
                    } else {
                        "Sorry, $target number contacts-ல கிடைக்கல."
                    }
                    onStatus(done)
                    speaker.speak(done, onFinished)
                }
            }

            cmdLower.contains("message") || cmdLower.contains("msg") ||
                cmdLower.contains("sms") || cmdLower.contains("மெசேஜ்") || cmdLower.contains("செய்தி") -> {
                val (to, body) = extractMessageParts(cmd)
                val step1 = "சரி, $to-க்கு message அனுப்பிட்டிருக்கேன்..."
                onStatus(step1)
                speaker.speak(step1) {
                    val ok = actions.sendSms(to, body)
                    val done = if (ok) {
                        "$to-க்கு message அனுப்பிட்டேன்! வேற ஏதாவது செய்யணுமா?"
                    } else {
                        "Message அனுப்ப முடியல — $to number அல்லது SMS permission check பண்ணுங்க."
                    }
                    onStatus(done)
                    speaker.speak(done, onFinished)
                }
            }

            cmdLower.contains("timer") || cmdLower.contains("டைமர்") -> {
                val numMatch = Regex("(\\d+)\\s*(sec|second|min|minute|வினாடி|நிமிடம்)?", RegexOption.IGNORE_CASE)
                    .find(cmdLower)
                val count = numMatch?.groupValues?.get(1)?.toIntOrNull() ?: 2
                val unit = numMatch?.groupValues?.get(2).orEmpty()
                val isSeconds = unit.contains("sec") || unit.contains("வினாடி")
                val totalSeconds = if (isSeconds) count else count * 60
                val unitLabel = if (isSeconds) "second" else "minute"

                val step1 = "சரி, $count $unitLabel timer set பண்றேன்..."
                onStatus(step1)
                speaker.speak(step1) {
                    val ok = actions.setTimer(totalSeconds, "Nanba Timer")
                    val done = if (ok) "$count $unitLabel timer இப்போ ஓடிட்டிருக்கு!" else "Timer set பண்ண முடியல."
                    onStatus(done)
                    speaker.speak(done, onFinished)
                }
            }

            cmdLower.contains("time") || cmdLower.contains("நேரம்") || cmdLower.contains("மணி") -> {
                val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                val reply = "இப்போ time $now."
                onStatus(reply)
                speaker.speak(reply, onFinished)
            }

            cmdLower.contains("open") || cmdLower.contains("திற") -> {
                val app = cmd.replace(Regex("(open|திற|பண்ணு|pannu)", RegexOption.IGNORE_CASE), "").trim()
                val step1 = "சரி, $app open பண்ணிட்டிருக்கேன்..."
                onStatus(step1)
                speaker.speak(step1) {
                    val ok = actions.openAppByName(app)
                    val done = if (ok) "$app open பண்ணிட்டேன்!" else "$app app phone-ல கிடைக்கல."
                    onStatus(done)
                    speaker.speak(done, onFinished)
                }
            }

            else -> {
                val reply = "சரி, நீங்கள் '$cmd'ன்னு சொன்னீங்க. Call, message, timer, இல்ல app open பண்ணச் சொல்லுங்க — நான் செஞ்சு சொல்றேன்!"
                onStatus(reply)
                speaker.speak(reply, onFinished)
            }
        }
    }

    private fun extractContactName(cmd: String): String {
        val lower = cmd.lowercase()
        return when {
            "amma" in lower || "அம்மா" in cmd -> "Amma"
            "appa" in lower || "அப்பா" in cmd -> "Appa"
            "ravi" in lower || "ரவி" in cmd -> "Ravi"
            else -> {
                val afterCall = Regex("call\\s+([A-Za-z0-9]+)", RegexOption.IGNORE_CASE).find(cmd)
                afterCall?.groupValues?.get(1) ?: "Appa"
            }
        }
    }

    private fun extractMessageParts(cmd: String): Pair<String, String> {
        val to = extractContactName(cmd)
        val body = if (cmd.contains(":")) {
            cmd.substringAfter(":").trim().ifEmpty { "நான் வரேன்." }
        } else {
            "நான் வரேன்."
        }
        return to to body
    }
}
