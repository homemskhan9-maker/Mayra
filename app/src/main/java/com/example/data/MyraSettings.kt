package com.example.data

enum class MyraVoice(
    val apiName: String,
    val displayName: String,
    val characterNote: String
) {
    SULAFAT("Sulafat", "Sulafat (Warm)", "Warm, affectionate & natural"),
    ACHERNAR("Achernar", "Achernar (Soft)", "Soft, soothing & delicate"),
    VINDEMIATRIX("Vindemiatrix", "Vindemiatrix (Gentle)", "Gentle, calm & graceful"),
    AOEDE("Aoede", "Aoede (Breezy)", "Lively, bright & friendly"),
    LEDA("Leda", "Leda (Youthful)", "Youthful, sweet & expressive"),
    DESPINA("Despina", "Despina (Smooth)", "Smooth, poised & clear")
}

enum class MyraLanguage(
    val label: String,
    val speechLocaleTag: String,
    val hint: String
) {
    HINGLISH("Hinglish", "hi-IN", "Natural Hindi + English mix"),
    HINDI("Hindi (हिंदी)", "hi-IN", "Pure conversational Hindi"),
    ENGLISH("English", "en-IN", "Clear Indian & global English")
}

enum class AvatarView(val label: String, val targetRotationY: Float) {
    FRONT("Front", 0f),
    SIDE("Side", 42f),
    BACK("Back", 180f)
}

enum class AnimationQuality(val label: String, val particleCount: Int) {
    HIGH("High (120Hz POCO F7)", 28),
    BALANCED("Balanced (Battery Saver)", 10)
}

data class MyraSettings(
    val wakeWordEnabled: Boolean = true,
    val alwaysListeningEnabled: Boolean = false,
    val selectedVoice: MyraVoice = MyraVoice.SULAFAT,
    val voiceSpeed: Float = 1.0f,
    val voiceVolume: Float = 0.92f,
    val speakerEnabled: Boolean = true,
    val languageMode: MyraLanguage = MyraLanguage.HINGLISH,
    val avatarView: AvatarView = AvatarView.FRONT,
    val animationQuality: AnimationQuality = AnimationQuality.HIGH,
    val showLiveSubtitles: Boolean = true,
    val smartLockBiometricGate: Boolean = true
)
