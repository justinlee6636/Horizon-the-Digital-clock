package com.example.model

import java.time.ZonedDateTime
import java.util.TimeZone

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class TemperatureUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F")
}

enum class WindUnit(val label: String) {
    KMH("km/h"),
    MPH("mph")
}

enum class SamiVoicePreset(
    val label: String,
    val pitch: Float,
    val speed: Float
) {
    CUTE("Cute & Bright", 1.18f, 1.04f),
    NATURAL("Natural", 1.04f, 1.00f),
    WARM("Warm & Calm", 0.88f, 0.94f),
    SNAPPY("Snappy", 1.08f, 1.22f)
}

enum class SamiLanguage(
    val displayName: String,
    val languageTag: String,
    val readyPrompt: String,
    val previewGreeting: String,
    val farewellText: String
) {
    AUTO(
        displayName = "Auto",
        languageTag = "",
        readyPrompt = "Yes?",
        previewGreeting = "Hi, I'm Sami! Say Sami or Hello Sami in your language anytime.",
        farewellText = "Goodbye! Just say Sami anytime you need me."
    ),
    ENGLISH(
        displayName = "English",
        languageTag = "en-US",
        readyPrompt = "Yes?",
        previewGreeting = "Hi, I'm Sami! Here is how my voice sounds.",
        farewellText = "Goodbye! Just say Sami anytime you need me."
    ),
    SPANISH(
        displayName = "Español",
        languageTag = "es-ES",
        readyPrompt = "¿Sí?",
        previewGreeting = "Hola, soy Sami. Así suena mi voz.",
        farewellText = "¡Adiós! Di Sami cuando me necesites."
    ),
    FRENCH(
        displayName = "Français",
        languageTag = "fr-FR",
        readyPrompt = "Oui ?",
        previewGreeting = "Bonjour, je suis Sami. Voici ma voix.",
        farewellText = "Au revoir ! Dis Sami quand tu veux."
    ),
    GERMAN(
        displayName = "Deutsch",
        languageTag = "de-DE",
        readyPrompt = "Ja?",
        previewGreeting = "Hallo, ich bin Sami. So klingt meine Stimme.",
        farewellText = "Tschüss! Sag einfach Sami, wenn du mich brauchst."
    ),
    ITALIAN(
        displayName = "Italiano",
        languageTag = "it-IT",
        readyPrompt = "Sì?",
        previewGreeting = "Ciao, sono Sami. Ecco come suona la mia voce.",
        farewellText = "Ciao! Di' pure Sami quando vuoi."
    ),
    PORTUGUESE(
        displayName = "Português",
        languageTag = "pt-BR",
        readyPrompt = "Oi?",
        previewGreeting = "Oi, eu sou a Sami. É assim que minha voz soa.",
        farewellText = "Tchau! É só dizer Sami quando precisar."
    ),
    JAPANESE(
        displayName = "日本語",
        languageTag = "ja-JP",
        readyPrompt = "はい？",
        previewGreeting = "こんにちは、サミです。私の声はこんな感じです。",
        farewellText = "さようなら！またいつでもサミと呼んでくださいね。"
    ),
    KOREAN(
        displayName = "한국어",
        languageTag = "ko-KR",
        readyPrompt = "네?",
        previewGreeting = "안녕하세요, 사미예요. 제 목소리는 이렇게 들려요.",
        farewellText = "안녕히 가세요! 필요할 때 언제든 사미를 불러주세요."
    ),
    CHINESE(
        displayName = "中文",
        languageTag = "zh-CN",
        readyPrompt = "我在？",
        previewGreeting = "你好，我是萨米。这就是我的声音。",
        farewellText = "再见！需要我时随时叫萨米。"
    ),
    ARABIC(
        displayName = "العربية",
        languageTag = "ar-SA",
        readyPrompt = "نعم؟",
        previewGreeting = "مرحباً، أنا سامي. هكذا يبدو صوتي.",
        farewellText = "مع السلامة! نادِ سامي في أي وقت."
    ),
    HINDI(
        displayName = "हिन्दी",
        languageTag = "hi-IN",
        readyPrompt = "हाँ?",
        previewGreeting = "नमस्ते, मैं समी हूँ। मेरी आवाज़ ऐसी लगती है।",
        farewellText = "अलविदा! जब भी ज़रूरत हो, बस समी कहें।"
    ),
    INDONESIAN(
        displayName = "Bahasa",
        languageTag = "id-ID",
        readyPrompt = "Ya?",
        previewGreeting = "Halo, aku Sami. Beginilah suara saya terdengar.",
        farewellText = "Sampai jumpa! Panggil saja Sami kapan pun kamu butuh."
    ),
    MALAY(
        displayName = "Melayu",
        languageTag = "ms-MY",
        readyPrompt = "Ya?",
        previewGreeting = "Hai, saya Sami. Beginilah bunyi suara saya.",
        farewellText = "Selamat tinggal! Sebut sahaja Sami bila-bila masa."
    );

    fun recognitionTagCandidates(): List<String> = when (this) {
        AUTO -> emptyList()
        ENGLISH -> listOf("en-US", "en-GB", "en")
        SPANISH -> listOf("es-ES", "es-US", "es")
        FRENCH -> listOf("fr-FR", "fr")
        GERMAN -> listOf("de-DE", "de")
        ITALIAN -> listOf("it-IT", "it")
        PORTUGUESE -> listOf("pt-BR", "pt-PT", "pt")
        JAPANESE -> listOf("ja-JP", "ja")
        KOREAN -> listOf("ko-KR", "ko")
        CHINESE -> listOf("zh-CN", "cmn-Hans-CN", "zh-TW", "zh")
        ARABIC -> listOf("ar-SA", "ar-EG", "ar")
        HINDI -> listOf("hi-IN", "hi")
        INDONESIAN -> listOf("id-ID", "in-ID", "id")
        MALAY -> listOf("ms-MY", "ms")
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val alwaysOnKeepScreenAwake: Boolean = true,
    val aodBrightness: Float = 0.72f,
    val immersiveFullscreen: Boolean = false,
    val autoLocationTimezone: Boolean = true,
    val use24HourFormat: Boolean = false,
    val showSeconds: Boolean = true,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    val homeTimezoneId: String = TimeZone.getDefault().id,
    val samiWakeWordEnabled: Boolean = false,
    val samiMuteMicAtNight: Boolean = true,
    val pauseMicWhileMusicPlaying: Boolean = true,
    val samiSpeakReplies: Boolean = true,
    val samiVoicePitch: Float = 1.06f,
    val samiVoiceSpeed: Float = 1.02f,
    val samiVoiceName: String = "",
    val samiLanguage: SamiLanguage = SamiLanguage.AUTO,
    val autoNightDimEnabled: Boolean = true,
    val nightDimBrightness: Float = 0.14f,
    val nightDimStartHour: Int = 21,
    val nightDimEndHour: Int = 6,
    val autoNightDarkMode: Boolean = true,
    val whisperModeEnabled: Boolean = false,
    val lowBatteryNightToneEnabled: Boolean = true,
    val unpluggedNightPopupEnabled: Boolean = true,
    val stayTrackingResidencesOnly: Boolean = true,
    val useBluetoothMicInput: Boolean = true
) {
    companion object {
        const val NIGHT_MIC_OFF_START_HOUR = 21 // 9:00 PM
        const val NIGHT_MIC_OFF_END_HOUR = 6    // 6:00 AM

        fun isInNightMicOffWindow(dateTime: ZonedDateTime): Boolean {
            val hour = dateTime.hour
            return hour >= NIGHT_MIC_OFF_START_HOUR || hour < NIGHT_MIC_OFF_END_HOUR
        }
    }
}
