package com.example.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.SamiLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.sqrt

private const val TAG = "SamiVoiceManager"
private const val ERROR_LANGUAGE_NOT_SUPPORTED_CODE = 12
private const val ERROR_LANGUAGE_UNAVAILABLE_CODE = 13
private const val ERROR_TOO_MANY_REQUESTS_CODE = 10
private const val ERROR_SERVER_DISCONNECTED_CODE = 11

object SamiPhraseMatcher {
    private val latinWakeRegex = Regex(
        "\\b(?:(?:hello|helo|hey|hi|ok|okay|hola|bonjour|salut|hallo|ciao|olá|ola|oi|halo|hai|konnichiwa|annyeong|nihao|marhaba|namaste|salam)[,\\s]+)?(?:sami|samí|sammy|sammi|samy|samie|sammie|sawmi|salmi|samee)\\b",
        RegexOption.IGNORE_CASE
    )
    private val nonLatinWakeRegex = Regex(
        "(?:こんにちは|ハロー|ねえ|ねぇ|もしもし)?[,、\\s]*(?:サミー|サミ|さみー|さみ|沙美|佐美)|" +
            "(?:안녕하세요|안녕|헬로|야)?[,\\s]*(?:사미|새미|싸미)|" +
            "(?:你好|您好|嗨|哈喽|哈罗|喂|嘿|早安|早上好|晚上好|请问)?[,，\\s]*(?:萨米|莎米|沙米|撒米|萨迷|萨密|撒密|塞米|赛米|三米|傻米|沙弥|萨弥|萨咪|莎咪|山米|杀米|撒蜜|萨蜜|沙咪|薩米|塞米|賽米|薩咪|薩彌)|" +
            "(?:مرحبا|أهلا|اهلا|هلا|هاي)?[,،\\s]*(?:سامي|سمي|سامى)|" +
            "(?:नमस्ते|हैलो|हेलो|हाय)?[,\\s]*(?:समी|सामी|सैमी)|" +
            "(?:привет|эй)?[,\\s]*сами",
        RegexOption.IGNORE_CASE
    )
    private val leadingWakeStripRegex = Regex(
        "^(?:(?:hello|helo|hey|hi|ok|okay|hola|bonjour|salut|hallo|ciao|olá|ola|oi|halo|hai|konnichiwa|annyeong|nihao|marhaba|namaste|salam)[,\\s]+)?(?:sami|samí|sammy|sammi|samy|samie|sammie|sawmi|salmi|samee)[,\\s:.!?、。，！]*|" +
            "^(?:(?:こんにちは|ハロー|ねえ|ねぇ|もしもし)?[,、\\s]*(?:サミー|サミ|さみー|さみ|沙美|佐美)|" +
            "(?:안녕하세요|안녕|헬로|야)?[,\\s]*(?:사미|새미|싸미)|" +
            "(?:你好|您好|嗨|哈喽|哈罗|喂|嘿|早安|早上好|晚上好|请问)?[,，\\s]*(?:萨米|莎米|沙米|撒米|萨迷|萨密|撒密|塞米|赛米|三米|傻米|沙弥|萨弥|萨咪|莎咪|山米|杀米|撒蜜|萨蜜|沙咪|薩米|塞米|賽米|薩咪|薩彌)|" +
            "(?:مرحبا|أهلا|اهلا|هلا|هاي)?[,،\\s]*(?:سامي|سمي|سامى)|" +
            "(?:नमस्ते|हैलो|हेलो|हाय)?[,\\s]*(?:समी|सामी|सैमी)|" +
            "(?:привет|эй)?[,\\s]*сами)[,\\s:.!?、。，！]*",
        RegexOption.IGNORE_CASE
    )
    private val latinFarewellRegex = Regex(
        "\\b(?:good\\s*bye|bye(?:\\s+bye)?|good\\s*night|nighty\\s*night|see\\s+you(?:\\s+later)?|see\\s+ya|that'?s\\s+all|exit\\s+sami|close\\s+sami|adi[oó]s|buenas\\s+noches|hasta\\s+luego|au\\s+revoir|bonne\\s+nuit|tsch[uü]ss|gute\\s+nacht|arrivederci|buonanotte|tchau|boa\\s+noite|selamat\\s+tinggal|selamat\\s+malam|sampai\\s+jumpa)\\b",
        RegexOption.IGNORE_CASE
    )
    private val nonLatinFarewellRegex = Regex(
        "(?:さようなら|バイバイ|おやすみ|またね)|" +
            "(?:안녕히\\s*가세요|안녕히\\s*계세요|잘\\s*자|바이바이)|" +
            "(?:再见|再見|拜拜|晚安|回头见|回頭見|先走了|不用了|没事了|结束|关闭)|" +
            "(?:مع\\s+السلامة|إلى\\s+اللقاء|تصبح\\s+على\\s+خير|باي)|" +
            "(?:अलविदा|शुभ\\s+रात्रि|बाय)"
    )
    private val questionPrefixRegex = Regex(
        "^(?:what|how|why|who|where|when|can you|could you|please translate|translate|define|explain|spell|tell me)\\b",
        RegexOption.IGNORE_CASE
    )
    private val nightFarewellRegex = Regex(
        "night|noches|nuit|nacht|notte|noite|malam|おやすみ|잘\\s*자|晚安|تصبح|शुभ\\s+रात्रि",
        RegexOption.IGNORE_CASE
    )

    fun containsWakeWord(text: String): Boolean =
        latinWakeRegex.containsMatchIn(text) || nonLatinWakeRegex.containsMatchIn(text)

    fun extractAfterWake(text: String): String {
        val match = latinWakeRegex.find(text) ?: nonLatinWakeRegex.find(text) ?: return ""
        return text.substring(match.range.last + 1)
            .trim(' ', ',', '.', '!', '?', '、', '。', '，', '！', '؟', '،')
    }

    fun stripLeadingWake(text: String): String =
        text.replace(leadingWakeStripRegex, "").trim().ifBlank { text }

    fun isFarewellIntent(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 55) return false
        if (questionPrefixRegex.containsMatchIn(trimmed)) return false
        return latinFarewellRegex.containsMatchIn(trimmed) || nonLatinFarewellRegex.containsMatchIn(trimmed)
    }

    fun isNightFarewell(text: String): Boolean =
        nightFarewellRegex.containsMatchIn(text)
}

enum class SamiVoiceMode {
    IDLE,
    WAKE_LISTENING,
    CAPTURING_COMMAND,
    SPEAKING
}

data class SamiVoiceOption(
    val name: String,
    val label: String
)

class SamiVoiceManager(
    private val context: Context,
    private val onWakeTriggeredOnly: () -> Unit,
    private val onUserCommandCaptured: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false

    private var wantWakeWordActive = false
    private var keepConversationActive = false
    private var isForegroundActive = false
    private var speakRepliesEnabled = true
    private var whisperModeEnabled = false
    private var useBluetoothMicInput = true
    private var bluetoothScoStarted = false
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var voicePitch = 1.06f
    private var voiceSpeed = 1.02f
    private var preferredVoiceName = ""
    private var selectedLanguage = SamiLanguage.AUTO
    private var recognizerTagIndex = 0
    private var forceDefaultRecognizerLocale = false
    private var currentModeInternal = SamiVoiceMode.IDLE
    private var pendingListenMode: SamiVoiceMode? = null
    private var lastDispatchedTranscript = ""
    private var lastPartialTranscript = ""
    private var wakeQuietFailures = 0
    private var wakeSpeechDetectedInSession = false
    private var acousticGateSupported = true
    private val acousticGateRunning = AtomicBoolean(false)
    private var acousticGateThread: Thread? = null
    private var activeAudioRecord: AudioRecord? = null
    private val audioGateLock = Any()

    private val _voiceMode = MutableStateFlow(SamiVoiceMode.IDLE)
    val voiceMode: StateFlow<SamiVoiceMode> = _voiceMode.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _voiceRms = MutableStateFlow(0f)
    val voiceRms: StateFlow<Float> = _voiceRms.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<SamiVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<SamiVoiceOption>> = _availableVoices.asStateFlow()

    private val _isRecognitionSupported = MutableStateFlow(checkRecognitionSupport())
    val isRecognitionSupported: StateFlow<Boolean> = _isRecognitionSupported.asStateFlow()

    private val restartWakeRunnable = Runnable {
        if (wantWakeWordActive && isForegroundActive &&
            (currentModeInternal == SamiVoiceMode.IDLE || currentModeInternal == SamiVoiceMode.WAKE_LISTENING)
        ) {
            startWakeWordListening()
        }
    }

    private val pendingListenRunnable = Runnable {
        val mode = pendingListenMode ?: return@Runnable
        pendingListenMode = null
        if (isForegroundActive && hasMicPermission() && isRecognitionAvailable()) {
            beginListeningSession(mode)
        } else {
            setMode(SamiVoiceMode.IDLE)
        }
    }

    private val wakePartialTriggerRunnable = Runnable {
        if (currentModeInternal != SamiVoiceMode.WAKE_LISTENING) return@Runnable
        val partial = lastPartialTranscript
        if (!SamiPhraseMatcher.containsWakeWord(partial) &&
            !(keepConversationActive && SamiPhraseMatcher.isFarewellIntent(partial))
        ) {
            return@Runnable
        }
        destroyRecognizer()
        setMode(SamiVoiceMode.IDLE)
        handleWakeSpeechResult(partial, isFinal = true)
    }

    private val followUpRunnable = Runnable {
        if (keepConversationActive && isForegroundActive && currentModeInternal == SamiVoiceMode.IDLE &&
            hasMicPermission() && isRecognitionAvailable()
        ) {
            startListening(SamiVoiceMode.CAPTURING_COMMAND)
        } else {
            resumeWakeIfWanted(220L)
        }
    }

    init {
        initTts()
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    private fun checkRecognitionSupport(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context))

    fun isRecognitionAvailable(): Boolean {
        val supported = checkRecognitionSupport()
        _isRecognitionSupported.value = supported
        return supported
    }

    private fun isNetworkConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun createBestSpeechRecognizer(): SpeechRecognizer? = when {
        SpeechRecognizer.isRecognitionAvailable(context) ->
            SpeechRecognizer.createSpeechRecognizer(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context) ->
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else -> null
    }

    fun setSpeakReplies(enabled: Boolean) {
        speakRepliesEnabled = enabled
        if (!enabled && currentModeInternal == SamiVoiceMode.SPEAKING) {
            stopSpeaking()
        }
    }

    fun setWhisperMode(enabled: Boolean) {
        mainHandler.post {
            whisperModeEnabled = enabled
            applyVoiceSettings()
        }
    }

    fun setUseBluetoothMicInput(enabled: Boolean) {
        mainHandler.post {
            useBluetoothMicInput = enabled
            if (!enabled) {
                clearBluetoothMicRouting()
            } else if (currentModeInternal == SamiVoiceMode.WAKE_LISTENING ||
                currentModeInternal == SamiVoiceMode.CAPTURING_COMMAND
            ) {
                applyBluetoothMicRouting()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun applyBluetoothMicRouting() {
        val am = audioManager ?: return
        if (!useBluetoothMicInput) {
            clearBluetoothMicRouting()
            return
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val commDev = am.availableCommunicationDevices.firstOrNull { dev ->
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                }
                if (commDev != null) {
                    am.setCommunicationDevice(commDev)
                }
            } else if (am.isBluetoothScoAvailableOffCall && !bluetoothScoStarted) {
                val hasBtInput = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
                    .any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
                if (hasBtInput) {
                    am.startBluetoothSco()
                    am.isBluetoothScoOn = true
                    bluetoothScoStarted = true
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun clearBluetoothMicRouting() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else if (bluetoothScoStarted) {
                am.isBluetoothScoOn = false
                am.stopBluetoothSco()
                bluetoothScoStarted = false
            }
        }
    }

    fun setVoiceConfig(pitch: Float, speed: Float, voiceName: String, language: SamiLanguage) {
        mainHandler.post {
            val languageChanged = selectedLanguage != language
            voicePitch = pitch.coerceIn(0.70f, 1.45f)
            voiceSpeed = speed.coerceIn(0.75f, 1.40f)
            preferredVoiceName = voiceName
            selectedLanguage = language
            if (languageChanged) {
                recognizerTagIndex = 0
                forceDefaultRecognizerLocale = false
            }
            applyVoiceSettings()
            if (languageChanged) {
                refreshAvailableVoices()
                val activeWake = currentModeInternal == SamiVoiceMode.WAKE_LISTENING ||
                    pendingListenMode == SamiVoiceMode.WAKE_LISTENING
                val activeCommand = currentModeInternal == SamiVoiceMode.CAPTURING_COMMAND ||
                    pendingListenMode == SamiVoiceMode.CAPTURING_COMMAND
                if (activeCommand && isForegroundActive) {
                    startListening(SamiVoiceMode.CAPTURING_COMMAND)
                } else if (activeWake && wantWakeWordActive && isForegroundActive) {
                    startWakeWordListening()
                }
            }
        }
    }

    fun setKeepConversationActive(active: Boolean) {
        mainHandler.post {
            keepConversationActive = active
            if (!active) {
                mainHandler.removeCallbacks(followUpRunnable)
                if (currentModeInternal == SamiVoiceMode.CAPTURING_COMMAND ||
                    pendingListenMode == SamiVoiceMode.CAPTURING_COMMAND
                ) {
                    stopListeningInternal()
                }
                resumeWakeIfWanted(220L)
            }
        }
    }

    fun startFollowUpListening() {
        mainHandler.post {
            mainHandler.removeCallbacks(restartWakeRunnable)
            mainHandler.removeCallbacks(followUpRunnable)
            if (keepConversationActive && isForegroundActive && hasMicPermission() && isRecognitionAvailable()) {
                mainHandler.postDelayed(followUpRunnable, 320L)
            } else {
                resumeWakeIfWanted(220L)
            }
        }
    }

    fun previewVoice() {
        speak(
            text = selectedLanguage.previewGreeting,
            resumeWakeAfter = !keepConversationActive,
            forceSpeak = true
        ) {
            if (keepConversationActive) {
                startFollowUpListening()
            }
        }
    }

    fun setForegroundActive(active: Boolean) {
        mainHandler.post {
            if (isForegroundActive == active) return@post
            isForegroundActive = active
            mainHandler.removeCallbacks(restartWakeRunnable)
            mainHandler.removeCallbacks(followUpRunnable)
            if (!active) {
                stopListeningInternal()
            } else if (wantWakeWordActive && currentModeInternal == SamiVoiceMode.IDLE) {
                startWakeWordListening()
            }
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        mainHandler.post {
            if (wantWakeWordActive == enabled &&
                (!enabled || currentModeInternal == SamiVoiceMode.WAKE_LISTENING || acousticGateRunning.get())
            ) {
                return@post
            }
            wantWakeWordActive = enabled
            mainHandler.removeCallbacks(restartWakeRunnable)
            if (enabled) {
                if (isForegroundActive && currentModeInternal == SamiVoiceMode.IDLE) {
                    startWakeWordListening()
                }
            } else {
                if (currentModeInternal == SamiVoiceMode.WAKE_LISTENING ||
                    pendingListenMode == SamiVoiceMode.WAKE_LISTENING ||
                    acousticGateRunning.get()
                ) {
                    stopListeningInternal()
                }
            }
        }
    }

    fun ensureWakeListening() {
        mainHandler.post {
            resumeWakeIfWanted(delayMs = 220L)
        }
    }

    fun startManualCommandListening() {
        mainHandler.post {
            mainHandler.removeCallbacks(restartWakeRunnable)
            mainHandler.removeCallbacks(followUpRunnable)
            _voiceError.value = null
            if (!hasMicPermission()) {
                _voiceError.value = "Microphone permission is needed to talk to Sami."
                return@post
            }
            if (!isRecognitionAvailable()) {
                _voiceError.value = "Voice recognition is unavailable on this device. You can still type below."
                return@post
            }
            stopSpeakingInternal()
            startListening(SamiVoiceMode.CAPTURING_COMMAND)
        }
    }

    fun stopAllListening() {
        mainHandler.post {
            mainHandler.removeCallbacks(restartWakeRunnable)
            mainHandler.removeCallbacks(followUpRunnable)
            stopListeningInternal()
        }
    }

    fun speak(
        text: String,
        resumeWakeAfter: Boolean = true,
        forceSpeak: Boolean = false,
        onFinished: (() -> Unit)? = null
    ) {
        mainHandler.post {
            mainHandler.removeCallbacks(restartWakeRunnable)
            mainHandler.removeCallbacks(followUpRunnable)
            if ((!forceSpeak && !speakRepliesEnabled) || text.isBlank() || !isTtsReady) {
                onFinished?.invoke()
                if (resumeWakeAfter) {
                    resumeWakeIfWanted()
                }
                return@post
            }

            stopListeningInternal()
            val detectedLocale = if (selectedLanguage == SamiLanguage.AUTO) {
                detectTextLocale(text)
            } else {
                null
            }
            applyVoiceSettings(overrideLocale = detectedLocale)
            setMode(SamiVoiceMode.SPEAKING)
            val utteranceId = UUID.randomUUID().toString()

            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {
                    mainHandler.post { setMode(SamiVoiceMode.SPEAKING) }
                }

                override fun onDone(id: String?) {
                    mainHandler.post {
                        _voiceRms.value = 0f
                        if (currentModeInternal == SamiVoiceMode.SPEAKING) {
                            setMode(SamiVoiceMode.IDLE)
                        }
                        onFinished?.invoke()
                        if (resumeWakeAfter) {
                            resumeWakeIfWanted()
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    mainHandler.post {
                        _voiceRms.value = 0f
                        if (currentModeInternal == SamiVoiceMode.SPEAKING) {
                            setMode(SamiVoiceMode.IDLE)
                        }
                        onFinished?.invoke()
                        if (resumeWakeAfter) {
                            resumeWakeIfWanted()
                        }
                    }
                }
            })

            val cleanSpeech = text.replace("*", "").replace("#", "")
            val ttsParams = Bundle().apply {
                putFloat(
                    TextToSpeech.Engine.KEY_PARAM_VOLUME,
                    if (whisperModeEnabled) 0.22f else 1.0f
                )
            }
            textToSpeech?.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, ttsParams, utteranceId)
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            stopSpeakingInternal()
            resumeWakeIfWanted()
        }
    }

    private fun stopSpeakingInternal() {
        runCatching { textToSpeech?.stop() }
        if (currentModeInternal == SamiVoiceMode.SPEAKING) {
            setMode(SamiVoiceMode.IDLE)
        }
    }

    private fun resumeWakeIfWanted(delayMs: Long = 260L) {
        mainHandler.removeCallbacks(restartWakeRunnable)
        if (wantWakeWordActive && isForegroundActive &&
            (currentModeInternal == SamiVoiceMode.IDLE || currentModeInternal == SamiVoiceMode.WAKE_LISTENING)
        ) {
            mainHandler.postDelayed(restartWakeRunnable, delayMs)
        }
    }

    private fun startWakeWordListening() {
        mainHandler.post {
            mainHandler.removeCallbacks(restartWakeRunnable)
            if (!wantWakeWordActive || !isForegroundActive || !hasMicPermission() || !isRecognitionAvailable()) {
                return@post
            }
            if (currentModeInternal == SamiVoiceMode.SPEAKING || currentModeInternal == SamiVoiceMode.CAPTURING_COMMAND) {
                return@post
            }
            if (!acousticGateSupported) {
                setMode(SamiVoiceMode.IDLE)
                return@post
            }
            startAcousticGate()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAcousticGate() {
        if (!hasMicPermission() || !isForegroundActive || !wantWakeWordActive) return
        if (acousticGateRunning.get()) {
            setMode(SamiVoiceMode.WAKE_LISTENING)
            return
        }
        stopListeningInternal()
        setMode(SamiVoiceMode.WAKE_LISTENING)
        _voiceError.value = null

        val sampleRate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            acousticGateSupported = false
            setMode(SamiVoiceMode.IDLE)
            _voiceError.value = "Hands-free standby is unavailable on this device. Tap Sami to speak."
            return
        }
        val bufferSize = max(minBuf * 2, sampleRate / 2)
        val recorder = tryCreateAudioRecord(sampleRate, bufferSize)
        if (recorder == null) {
            acousticGateSupported = false
            setMode(SamiVoiceMode.IDLE)
            _voiceError.value = "Hands-free standby is unavailable on this device. Tap Sami to speak."
            return
        }

        synchronized(audioGateLock) {
            activeAudioRecord = recorder
            acousticGateRunning.set(true)
        }

        val thread = Thread {
            val frame = ShortArray(320) // 20ms @ 16kHz
            var noiseFloor = 0.018f
            var calibratedFrames = 0
            var consecutiveVoiceFrames = 0
            var triggered = false

            try {
                recorder.startRecording()
                while (acousticGateRunning.get()) {
                    val read = recorder.read(frame, 0, frame.size)
                    if (read < 0) {
                        if (acousticGateRunning.get()) {
                            acousticGateSupported = false
                        }
                        break
                    }
                    if (read == 0) continue

                    var mean = 0.0
                    for (i in 0 until read) {
                        mean += frame[i].toDouble()
                    }
                    mean /= read
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = frame[i].toDouble() - mean
                        sumSq += s * s
                    }
                    val rms = (sqrt(sumSq / read) / 32768.0).toFloat().coerceIn(0f, 1f)
                    _voiceRms.value = (rms * 4.0f).coerceIn(0f, 1f)

                    if (calibratedFrames < 35) {
                        calibratedFrames++
                        if (calibratedFrames > 10) {
                            noiseFloor = (noiseFloor * 0.85f + rms * 0.15f).coerceIn(0.008f, 0.14f)
                        }
                        continue
                    }

                    val quietPenalty = wakeQuietFailures.coerceAtMost(3) * 0.015f
                    val triggerThreshold = (max(0.026f, noiseFloor * 2.2f) + quietPenalty).coerceAtMost(0.22f)

                    if (rms > triggerThreshold) {
                        consecutiveVoiceFrames++
                        if (consecutiveVoiceFrames >= 3) {
                            triggered = true
                            break
                        }
                    } else {
                        consecutiveVoiceFrames = 0
                        noiseFloor = (noiseFloor * 0.96f + rms * 0.04f).coerceIn(0.008f, 0.14f)
                    }
                }
            } catch (err: Exception) {
                Log.w(TAG, "Acoustic standby gate stopped", err)
                acousticGateSupported = false
            } finally {
                _voiceRms.value = 0f
                synchronized(audioGateLock) {
                    acousticGateRunning.set(false)
                    runCatching {
                        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            recorder.stop()
                        }
                    }
                    runCatching { recorder.release() }
                    if (activeAudioRecord === recorder) {
                        activeAudioRecord = null
                    }
                }
            }

            if (triggered) {
                mainHandler.post {
                    if (wantWakeWordActive && isForegroundActive &&
                        currentModeInternal == SamiVoiceMode.WAKE_LISTENING
                    ) {
                        startListening(SamiVoiceMode.WAKE_LISTENING)
                    }
                }
            } else if (!acousticGateSupported) {
                mainHandler.post {
                    setMode(SamiVoiceMode.IDLE)
                }
            }
        }.apply {
            name = "SamiAcousticGate"
            isDaemon = true
            start()
        }
        acousticGateThread = thread
    }

    @SuppressLint("MissingPermission")
    private fun tryCreateAudioRecord(sampleRate: Int, bufferSize: Int): AudioRecord? {
        applyBluetoothMicRouting()
        val btInputDevice = if (useBluetoothMicInput) {
            audioManager?.getDevices(AudioManager.GET_DEVICES_INPUTS)?.firstOrNull { dev ->
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
        } else {
            null
        }
        val sources = listOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                if (btInputDevice != null) {
                    runCatching { candidate.preferredDevice = btInputDevice }
                }
                return candidate
            }
            runCatching { candidate?.release() }
        }
        return null
    }

    private fun stopAcousticGateSync() {
        val threadToJoin: Thread?
        synchronized(audioGateLock) {
            acousticGateRunning.set(false)
            runCatching {
                activeAudioRecord?.let { rec ->
                    if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        rec.stop()
                    }
                    rec.release()
                }
            }
            activeAudioRecord = null
            threadToJoin = acousticGateThread
            acousticGateThread = null
        }
        if (threadToJoin != null && threadToJoin !== Thread.currentThread()) {
            runCatching { threadToJoin.join(120L) }
        }
    }

    private fun startListening(mode: SamiVoiceMode) {
        mainHandler.removeCallbacks(restartWakeRunnable)
        mainHandler.removeCallbacks(pendingListenRunnable)
        mainHandler.removeCallbacks(wakePartialTriggerRunnable)

        stopAcousticGateSync()
        val hadActiveRecognizer = speechRecognizer != null
        destroyRecognizer()
        pendingListenMode = null

        if (!hasMicPermission() || !isRecognitionAvailable()) {
            setMode(SamiVoiceMode.IDLE)
            return
        }

        if (hadActiveRecognizer) {
            pendingListenMode = mode
            setMode(mode)
            mainHandler.postDelayed(pendingListenRunnable, 90L)
        } else {
            beginListeningSession(mode)
        }
    }

    private fun beginListeningSession(mode: SamiVoiceMode) {
        if (!hasMicPermission() || !isRecognitionAvailable()) {
            setMode(SamiVoiceMode.IDLE)
            return
        }

        val recognizer = createBestSpeechRecognizer()
        if (recognizer == null) {
            setMode(SamiVoiceMode.IDLE)
            if (mode == SamiVoiceMode.CAPTURING_COMMAND) {
                _voiceError.value = "Voice recognition is unavailable on this device. You can still type below."
            }
            return
        }

        lastDispatchedTranscript = ""
        lastPartialTranscript = ""
        wakeSpeechDetectedInSession = false
        _liveTranscript.value = ""
        _voiceRms.value = 0f
        applyBluetoothMicRouting()
        setMode(mode)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceError.value = null
            }

            override fun onBeginningOfSpeech() {
                wakeSpeechDetectedInSession = true
                wakeQuietFailures = 0
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _voiceRms.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _voiceRms.value = 0f
            }

            override fun onError(error: Int) {
                mainHandler.removeCallbacks(wakePartialTriggerRunnable)
                _voiceRms.value = 0f
                val wasWake = currentModeInternal == SamiVoiceMode.WAKE_LISTENING
                val wasCommand = currentModeInternal == SamiVoiceMode.CAPTURING_COMMAND
                val partialAtError = lastPartialTranscript
                val hadSpeech = wakeSpeechDetectedInSession || partialAtError.isNotBlank()
                destroyRecognizer()

                val isLanguageError = error == ERROR_LANGUAGE_NOT_SUPPORTED_CODE ||
                    error == ERROR_LANGUAGE_UNAVAILABLE_CODE
                if (isLanguageError) {
                    val candidates = selectedLanguage.recognitionTagCandidates()
                    val alreadyUsingDefault = forceDefaultRecognizerLocale || selectedLanguage == SamiLanguage.AUTO
                    if (!alreadyUsingDefault) {
                        recognizerTagIndex++
                        if (recognizerTagIndex >= candidates.size) {
                            forceDefaultRecognizerLocale = true
                            _voiceError.value = "${selectedLanguage.displayName} speech pack isn't downloaded on this device. Using default speech language."
                        }
                        if (isForegroundActive) {
                            if (wasWake && wantWakeWordActive) {
                                resumeWakeIfWanted(120L)
                                return
                            } else if (wasCommand) {
                                startListening(SamiVoiceMode.CAPTURING_COMMAND)
                                return
                            }
                        }
                    }
                }

                if (wasWake) {
                    if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                        (SamiPhraseMatcher.containsWakeWord(partialAtError) ||
                            (keepConversationActive && SamiPhraseMatcher.isFarewellIntent(partialAtError)))
                    ) {
                        setMode(SamiVoiceMode.IDLE)
                        handleWakeSpeechResult(partialAtError, isFinal = true)
                        return
                    }

                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        setMode(SamiVoiceMode.IDLE)
                        _voiceError.value = "Microphone permission is needed for \"Hello Sami\"."
                        return
                    }

                    if (hadSpeech) {
                        wakeQuietFailures = 0
                    } else {
                        wakeQuietFailures = (wakeQuietFailures + 1).coerceAtMost(4)
                    }

                    if (wantWakeWordActive && isForegroundActive && acousticGateSupported &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                    ) {
                        setMode(SamiVoiceMode.WAKE_LISTENING)
                        val cooldownMs = if (hadSpeech) 350L else (1_500L * wakeQuietFailures.coerceAtLeast(1)).coerceAtMost(5_000L)
                        resumeWakeIfWanted(cooldownMs)
                    } else {
                        setMode(SamiVoiceMode.IDLE)
                    }
                } else if (wasCommand) {
                    setMode(SamiVoiceMode.IDLE)
                    if (error != SpeechRecognizer.ERROR_CLIENT &&
                        error != SpeechRecognizer.ERROR_NO_MATCH &&
                        error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    ) {
                        _voiceError.value = "Couldn't catch that cleanly. Tap Sami to try again or type below."
                    } else if (partialAtError.isNotBlank() && partialAtError != lastDispatchedTranscript) {
                        lastDispatchedTranscript = partialAtError
                        val cleaned = SamiPhraseMatcher.stripLeadingWake(partialAtError)
                        onUserCommandCaptured(cleaned)
                        return
                    } else if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    ) {
                        val langHint = if (selectedLanguage != SamiLanguage.AUTO) {
                            " in ${selectedLanguage.displayName}"
                        } else {
                            ""
                        }
                        _voiceError.value = "Mic auto-closed on silence$langHint. Tap Sami or type below."
                    }
                    resumeWakeIfWanted(300L)
                } else {
                    setMode(SamiVoiceMode.IDLE)
                }
            }

            override fun onResults(results: Bundle?) {
                mainHandler.removeCallbacks(wakePartialTriggerRunnable)
                _voiceRms.value = 0f
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val modeAtResult = currentModeInternal
                val text = if (modeAtResult == SamiVoiceMode.WAKE_LISTENING) {
                    selectBestWakeCandidate(candidates, fallback = lastPartialTranscript)
                } else {
                    candidates.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                        .ifBlank { lastPartialTranscript }
                }

                destroyRecognizer()
                setMode(SamiVoiceMode.IDLE)

                if (modeAtResult == SamiVoiceMode.WAKE_LISTENING) {
                    handleWakeSpeechResult(text, isFinal = true)
                } else if (modeAtResult == SamiVoiceMode.CAPTURING_COMMAND) {
                    if (text.isNotBlank() && text != lastDispatchedTranscript) {
                        lastDispatchedTranscript = text
                        val cleaned = SamiPhraseMatcher.stripLeadingWake(text)
                        onUserCommandCaptured(cleaned)
                    } else {
                        resumeWakeIfWanted(300L)
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val candidates = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val modeAtPartial = currentModeInternal
                val partial = if (modeAtPartial == SamiVoiceMode.WAKE_LISTENING) {
                    selectBestWakeCandidate(candidates)
                } else {
                    candidates.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                }
                if (partial.isBlank()) return

                lastPartialTranscript = partial
                if (modeAtPartial == SamiVoiceMode.CAPTURING_COMMAND) {
                    _liveTranscript.value = partial
                } else if (modeAtPartial == SamiVoiceMode.WAKE_LISTENING) {
                    if (SamiPhraseMatcher.containsWakeWord(partial)) {
                        _liveTranscript.value = partial
                        mainHandler.removeCallbacks(wakePartialTriggerRunnable)
                        val afterWake = SamiPhraseMatcher.extractAfterWake(partial)
                        val waitMs = if (afterWake.isBlank()) 700L else 1_150L
                        mainHandler.postDelayed(wakePartialTriggerRunnable, waitMs)
                    } else if (keepConversationActive && SamiPhraseMatcher.isFarewellIntent(partial)) {
                        _liveTranscript.value = partial
                        mainHandler.removeCallbacks(wakePartialTriggerRunnable)
                        mainHandler.postDelayed(wakePartialTriggerRunnable, 600L)
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val preferOffline = !isNetworkConnected()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            val candidates = selectedLanguage.recognitionTagCandidates()
            if (!forceDefaultRecognizerLocale && recognizerTagIndex < candidates.size) {
                val tag = candidates[recognizerTagIndex]
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag)
            }
            if (mode == SamiVoiceMode.WAKE_LISTENING) {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_100L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_000L)
            }
        }
        runCatching {
            recognizer.startListening(intent)
        }.onFailure { err ->
            Log.e(TAG, "Failed to start SpeechRecognizer", err)
            destroyRecognizer()
            setMode(SamiVoiceMode.IDLE)
            if (mode == SamiVoiceMode.CAPTURING_COMMAND) {
                _voiceError.value = "Voice input unavailable on this device."
            }
        }
    }

    private fun selectBestWakeCandidate(candidates: List<String>, fallback: String = ""): String {
        val cleaned = candidates.map { it.trim() }.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return fallback
        return cleaned.firstOrNull { SamiPhraseMatcher.containsWakeWord(it) }
            ?: cleaned.firstOrNull { keepConversationActive && SamiPhraseMatcher.isFarewellIntent(it) }
            ?: cleaned.first()
    }

    private fun handleWakeSpeechResult(text: String, isFinal: Boolean) {
        if (text.isBlank()) {
            if (isFinal) resumeWakeIfWanted(180L)
            return
        }

        if (keepConversationActive && SamiPhraseMatcher.isFarewellIntent(text)) {
            onUserCommandCaptured(text)
            return
        }

        if (SamiPhraseMatcher.containsWakeWord(text)) {
            val afterWake = SamiPhraseMatcher.extractAfterWake(text)
            if (afterWake.length >= 2) {
                onWakeTriggeredOnly()
                onUserCommandCaptured(afterWake)
            } else {
                onWakeTriggeredOnly()
                speak(
                    text = selectedLanguage.readyPrompt,
                    resumeWakeAfter = false
                ) {
                    mainHandler.post {
                        startManualCommandListening()
                    }
                }
            }
        } else if (isFinal) {
            resumeWakeIfWanted(180L)
        }
    }

    private fun stopListeningInternal() {
        pendingListenMode = null
        mainHandler.removeCallbacks(pendingListenRunnable)
        mainHandler.removeCallbacks(wakePartialTriggerRunnable)
        stopAcousticGateSync()
        _voiceRms.value = 0f
        destroyRecognizer()
        clearBluetoothMicRouting()
        if (currentModeInternal == SamiVoiceMode.WAKE_LISTENING ||
            currentModeInternal == SamiVoiceMode.CAPTURING_COMMAND
        ) {
            setMode(SamiVoiceMode.IDLE)
        }
    }

    private fun destroyRecognizer() {
        mainHandler.removeCallbacks(wakePartialTriggerRunnable)
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun setMode(mode: SamiVoiceMode) {
        currentModeInternal = mode
        _voiceMode.value = mode
    }

    private fun activeLocale(): Locale =
        if (selectedLanguage.languageTag.isNotBlank()) {
            Locale.forLanguageTag(selectedLanguage.languageTag)
        } else {
            Locale.getDefault()
        }

    private fun detectTextLocale(text: String): Locale? {
        for (ch in text) {
            val block = Character.UnicodeBlock.of(ch)
            when (block) {
                Character.UnicodeBlock.HIRAGANA,
                Character.UnicodeBlock.KATAKANA -> return Locale.JAPANESE
                Character.UnicodeBlock.HANGUL_SYLLABLES,
                Character.UnicodeBlock.HANGUL_JAMO -> return Locale.KOREAN
                Character.UnicodeBlock.ARABIC -> return Locale.forLanguageTag("ar-SA")
                Character.UnicodeBlock.DEVANAGARI -> return Locale.forLanguageTag("hi-IN")
                Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS,
                Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A -> return Locale.SIMPLIFIED_CHINESE
                else -> Unit
            }
        }
        return null
    }

    private fun setSafeTtsLanguage(tts: TextToSpeech, targetLocale: Locale) {
        val candidates = listOf(targetLocale, Locale.getDefault(), Locale.US).distinct()
        for (locale in candidates) {
            val res = runCatching { tts.setLanguage(locale) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                return
            }
        }
    }

    private fun applyVoiceSettings(overrideLocale: Locale? = null) {
        val tts = textToSpeech ?: return
        runCatching {
            val effectivePitch = if (whisperModeEnabled) {
                (voicePitch * 0.94f).coerceIn(0.70f, 1.45f)
            } else {
                voicePitch
            }
            val effectiveSpeed = if (whisperModeEnabled) {
                (voiceSpeed * 0.90f).coerceIn(0.75f, 1.40f)
            } else {
                voiceSpeed
            }
            tts.setPitch(effectivePitch)
            tts.setSpeechRate(effectiveSpeed)
            val locale = overrideLocale ?: activeLocale()
            if (preferredVoiceName.isNotBlank() && overrideLocale == null) {
                val chosen = tts.voices?.firstOrNull { it.name == preferredVoiceName }
                val matchesLanguage = selectedLanguage == SamiLanguage.AUTO ||
                    chosen?.locale?.language.equals(locale.language, ignoreCase = true)
                if (chosen != null && matchesLanguage) {
                    tts.voice = chosen
                    return@runCatching
                }
            }
            setSafeTtsLanguage(tts, locale)
        }
    }

    private fun initTts() {
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                textToSpeech?.let { tts ->
                    tts.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setSafeTtsLanguage(tts, activeLocale())
                }
                applyVoiceSettings()
                refreshAvailableVoices()
            } else {
                isTtsReady = false
                Log.w(TAG, "TextToSpeech initialization failed with status=$status")
            }
        }
    }

    private fun refreshAvailableVoices() {
        val tts = textToSpeech ?: return
        val voices = runCatching { tts.voices.orEmpty() }.getOrDefault(emptySet())
        val targetLang = activeLocale().language
        val matching = voices
            .filter { voice ->
                val lang = voice.locale?.language.orEmpty()
                lang.equals(targetLang, ignoreCase = true)
            }
            .ifEmpty {
                voices.filter { it.locale?.language.orEmpty().equals("en", ignoreCase = true) }
            }
            .ifEmpty { voices.toList() }
            .sortedWith(
                compareBy<android.speech.tts.Voice>(
                    { it.isNetworkConnectionRequired },
                    { it.locale?.toLanguageTag().orEmpty() },
                    { it.name }
                )
            )
            .take(12)

        val options = matching.mapIndexed { idx, voice ->
            val country = voice.locale?.displayCountry?.takeIf { it.isNotBlank() }
                ?: voice.locale?.displayLanguage
                ?: "Voice"
            val styleTag = if (voice.isNetworkConnectionRequired) "HD" else "Local"
            SamiVoiceOption(
                name = voice.name,
                label = "Voice ${idx + 1} • $country ($styleTag)"
            )
        }
        _availableVoices.value = options
    }

    fun release() {
        mainHandler.post {
            wantWakeWordActive = false
            keepConversationActive = false
            mainHandler.removeCallbacks(restartWakeRunnable)
            mainHandler.removeCallbacks(followUpRunnable)
            mainHandler.removeCallbacks(pendingListenRunnable)
            mainHandler.removeCallbacks(wakePartialTriggerRunnable)
            stopListeningInternal()
            runCatching {
                textToSpeech?.stop()
                textToSpeech?.shutdown()
            }
            textToSpeech = null
        }
    }
}
