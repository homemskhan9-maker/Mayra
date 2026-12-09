package com.example.wakeword

data class WakeDetection(
    val detected: Boolean,
    val trailingCommand: String = ""
)

object WakeWordMatcher {

    private val wakeTriggers = listOf(
        "hey myra",
        "hey mira",
        "hey mayra",
        "hey maira",
        "hey maera",
        "he myra",
        "ok myra",
        "hi myra",
        "हे मायरा",
        "हे मीरा",
        "मायरा"
    )

    fun match(transcript: String): WakeDetection {
        val normalized = transcript.trim().lowercase()
        if (normalized.isEmpty()) return WakeDetection(false)

        for (trigger in wakeTriggers) {
            val idx = normalized.indexOf(trigger)
            if (idx >= 0) {
                val after = transcript.substring(idx + trigger.length)
                    .trimStart(',', '.', '!', '?', ':', ';', '-', ' ')
                    .trim()
                return WakeDetection(detected = true, trailingCommand = after)
            }
        }
        return WakeDetection(false)
    }
}
