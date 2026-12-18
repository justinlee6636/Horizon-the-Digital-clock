package com.example.audio

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.app.SearchManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.example.model.AmbientSoundType
import com.example.model.BluetoothAudioDeviceInfo
import com.example.model.MusicPlayerState
import com.example.model.MusicServiceSource
import com.example.model.MusicTrack
import com.example.model.defaultAmbientTracks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "HorizonMusicManager"

class HorizonMusicManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaPlayer: MediaPlayer? = null
    private var synthThread: Thread? = null
    @Volatile
    private var synthRunning = false

    private val mediaSession: MediaSession = MediaSession(context, "HorizonAudioSession").apply {
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                playCurrent()
            }

            override fun onPause() {
                pause()
            }

            override fun onSkipToNext() {
                nextTrack()
            }

            override fun onSkipToPrevious() {
                previousTrack()
            }

            override fun onStop() {
                pause()
            }
        })
        isActive = true
    }

    private val _state = MutableStateFlow(
        MusicPlayerState(
            tracks = defaultAmbientTracks(),
            currentTrackId = defaultAmbientTracks().first().id
        )
    )
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshAudioAndBluetoothState()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshAudioAndBluetoothState()
        }
    }

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refreshAudioAndBluetoothState()
        }
    }

    @Volatile
    private var suppressExternalPlaybackDetection = false

    private val audioPlaybackCallback: AudioManager.AudioPlaybackCallback? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                    val hasMediaConfig = configs.orEmpty().any { cfg ->
                        val usage = cfg.audioAttributes.usage
                        usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME
                    }
                    updateExternalPlaybackState(hasMediaConfig)
                }
            }
        } else {
            null
        }

    private val delayedPlaybackCheckRunnable = Runnable {
        refreshExternalPlaybackState()
    }

    init {
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioPlaybackCallback != null) {
            audioManager?.registerAudioPlaybackCallback(audioPlaybackCallback, mainHandler)
        }
        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction("android.bluetooth.device.action.ACL_CONNECTED")
            addAction("android.bluetooth.device.action.ACL_DISCONNECTED")
            addAction("android.bluetooth.adapter.action.STATE_CHANGED")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(btReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(btReceiver, filter)
            }
        }
        refreshAudioAndBluetoothState()
        refreshExternalPlaybackState()
    }

    fun setSavedUserTracks(userTracks: List<MusicTrack>) {
        val merged = defaultAmbientTracks() + userTracks
        _state.update { curr ->
            val validCurrentId = if (merged.any { it.id == curr.currentTrackId }) {
                curr.currentTrackId
            } else {
                merged.firstOrNull()?.id
            }
            curr.copy(tracks = merged, currentTrackId = validCurrentId)
        }
    }

    fun addUserAudioUris(uris: List<Uri>): List<MusicTrack> {
        val newTracks = mutableListOf<MusicTrack>()
        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val title = queryDisplayName(uri) ?: "Local Audio"
            newTracks += MusicTrack(
                id = "user_${UUID.randomUUID()}",
                title = title.substringBeforeLast('.'),
                subtitle = "Local Device File • Offline",
                uriString = uri.toString(),
                ambientType = null
            )
        }
        val combined = _state.value.tracks.filter { it.uriString != null } + newTracks
        setSavedUserTracks(combined)
        if (newTracks.isNotEmpty()) {
            selectAndPlay(newTracks.first().id)
        }
        return combined
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    fun selectMusicService(service: MusicServiceSource) {
        if (service != MusicServiceSource.BUILTIN_OFFLINE) {
            stopPlaybackEnginesOnly()
            updateMediaSessionPlaybackState(PlaybackState.STATE_PAUSED)
        }
        _state.update {
            it.copy(
                selectedService = service,
                isPlaying = if (service == MusicServiceSource.BUILTIN_OFFLINE) it.isPlaying else false,
                statusMessage = null
            )
        }
        refreshAudioAndBluetoothState()
    }

    fun openMusicService(service: MusicServiceSource, query: String = "") {
        if (service == MusicServiceSource.BUILTIN_OFFLINE) {
            selectMusicService(MusicServiceSource.BUILTIN_OFFLINE)
            playCurrent()
            return
        }

        stopPlaybackEnginesOnly()
        updateMediaSessionPlaybackState(PlaybackState.STATE_PAUSED)
        _state.update {
            it.copy(
                selectedService = service,
                isPlaying = false,
                statusMessage = null
            )
        }

        val pkg = service.packageName
        val trimmedQuery = query.trim()

        val launched = if (trimmedQuery.isNotBlank() && pkg != null) {
            launchSearchInService(service, pkg, trimmedQuery)
        } else {
            launchServiceAppOrWeb(service, pkg)
        }

        if (!launched) {
            _state.update {
                it.copy(
                    statusMessage = "Couldn't open ${service.label} or a web browser on this device."
                )
            }
        }
        refreshAudioAndBluetoothState()
        scheduleDelayedPlaybackRecheck()
    }

    private fun scheduleDelayedPlaybackRecheck() {
        mainHandler.removeCallbacks(delayedPlaybackCheckRunnable)
        mainHandler.postDelayed(delayedPlaybackCheckRunnable, 600L)
    }

    fun setSuppressExternalPlaybackDetection(suppress: Boolean) {
        suppressExternalPlaybackDetection = suppress
        if (!suppress) {
            refreshExternalPlaybackState()
        }
    }

    fun refreshExternalPlaybackState() {
        if (suppressExternalPlaybackDetection) return
        val hasMediaConfig = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioManager?.activePlaybackConfigurations.orEmpty().any { cfg ->
                val usage = cfg.audioAttributes.usage
                usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME
            }
        } else {
            false
        }
        updateExternalPlaybackState(hasMediaConfig)
    }

    private fun updateExternalPlaybackState(hasMediaConfig: Boolean) {
        if (suppressExternalPlaybackDetection) return
        val isBuiltInPlaying = _state.value.isPlaying
        val sysMusicActive = audioManager?.isMusicActive == true
        val externalActive = !isBuiltInPlaying && (sysMusicActive || hasMediaConfig)
        if (_state.value.isExternalMediaPlaying != externalActive) {
            _state.update { it.copy(isExternalMediaPlaying = externalActive) }
        }
    }

    private fun launchSearchInService(
        service: MusicServiceSource,
        packageName: String,
        query: String
    ): Boolean {
        val searchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            setPackage(packageName)
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (searchIntent.resolveActivity(context.packageManager) != null) {
            val started = runCatching { context.startActivity(searchIntent) }.isSuccess
            if (started) return true
        }

        val encoded = Uri.encode(query)
        val deepLinkUri = when (service) {
            MusicServiceSource.SPOTIFY -> Uri.parse("https://open.spotify.com/search/$encoded")
            MusicServiceSource.YOUTUBE_MUSIC -> Uri.parse("https://music.youtube.com/search?q=$encoded")
            MusicServiceSource.BUILTIN_OFFLINE -> return false
        }
        val appUriIntent = Intent(Intent.ACTION_VIEW, deepLinkUri).apply {
            setPackage(packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (appUriIntent.resolveActivity(context.packageManager) != null) {
            val started = runCatching { context.startActivity(appUriIntent) }.isSuccess
            if (started) return true
        }

        val webFallback = Intent(Intent.ACTION_VIEW, deepLinkUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(webFallback) }.isSuccess
    }

    private fun launchServiceAppOrWeb(
        service: MusicServiceSource,
        packageName: String?
    ): Boolean {
        val appLaunch = packageName?.let {
            context.packageManager.getLaunchIntentForPackage(it)
        }?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (appLaunch != null) {
            val started = runCatching { context.startActivity(appLaunch) }.isSuccess
            if (started) return true
        }
        val webUrl = service.webUrl ?: return false
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(webIntent) }.isSuccess
    }

    private fun dispatchSystemMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }.onFailure { err ->
            Log.w(TAG, "Failed to dispatch media key $keyCode", err)
        }
        scheduleDelayedPlaybackRecheck()
    }

    fun selectAndPlay(trackId: String) {
        _state.update {
            it.copy(
                selectedService = MusicServiceSource.BUILTIN_OFFLINE,
                currentTrackId = trackId,
                statusMessage = null
            )
        }
        playCurrent()
    }

    fun togglePlayPause() {
        if (_state.value.selectedService != MusicServiceSource.BUILTIN_OFFLINE ||
            _state.value.isExternalMediaPlaying
        ) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            return
        }
        if (_state.value.isPlaying) {
            pause()
        } else {
            playCurrent()
        }
    }

    fun playCurrent() {
        if (_state.value.selectedService != MusicServiceSource.BUILTIN_OFFLINE) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            return
        }
        val track = _state.value.currentTrack ?: return
        stopPlaybackEnginesOnly()

        if (track.uriString != null) {
            val started = startUriPlayback(Uri.parse(track.uriString))
            if (!started) {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        statusMessage = "Couldn't read that audio file. Pick it again or play built-in offline tracks."
                    )
                }
                updateMediaSessionPlaybackState(PlaybackState.STATE_PAUSED)
                return
            }
        } else {
            startAmbientSynth(track.ambientType ?: AmbientSoundType.WARM_BROWN_NOISE)
        }

        _state.update { it.copy(isPlaying = true, currentTrackId = track.id, statusMessage = null) }
        updateMediaSessionPlaybackState(PlaybackState.STATE_PLAYING)
        refreshAudioAndBluetoothState()
    }

    fun pause() {
        if (_state.value.selectedService != MusicServiceSource.BUILTIN_OFFLINE ||
            _state.value.isExternalMediaPlaying
        ) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        }
        stopPlaybackEnginesOnly()
        _state.update { it.copy(isPlaying = false) }
        updateMediaSessionPlaybackState(PlaybackState.STATE_PAUSED)
    }

    fun nextTrack() {
        if (_state.value.selectedService != MusicServiceSource.BUILTIN_OFFLINE ||
            _state.value.isExternalMediaPlaying
        ) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            return
        }
        val list = _state.value.tracks
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == _state.value.currentTrackId }.coerceAtLeast(0)
        val next = list[(idx + 1) % list.size]
        selectAndPlay(next.id)
    }

    fun previousTrack() {
        if (_state.value.selectedService != MusicServiceSource.BUILTIN_OFFLINE ||
            _state.value.isExternalMediaPlaying
        ) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return
        }
        val list = _state.value.tracks
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == _state.value.currentTrackId }.coerceAtLeast(0)
        val prev = list[(idx - 1 + list.size) % list.size]
        selectAndPlay(prev.id)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0.05f, 1.0f)
        _state.update { it.copy(volume = clamped) }
        runCatching { mediaPlayer?.setVolume(clamped, clamped) }
    }

    fun toggleRepeatOne() {
        val next = !_state.value.isRepeatOne
        _state.update { it.copy(isRepeatOne = next) }
        runCatching { mediaPlayer?.isLooping = next }
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun refreshAudioAndBluetoothState() {
        val hasPerm = hasBluetoothConnectPermission()
        var btActive = false
        var activeName = "Phone Speaker"

        val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        val btOutput = outputs.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        val wiredOutput = outputs.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }

        if (btOutput != null) {
            btActive = true
            activeName = btOutput.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio"
        } else if (wiredOutput != null) {
            activeName = wiredOutput.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired Audio"
        }

        val inputs = audioManager?.getDevices(AudioManager.GET_DEVICES_INPUTS).orEmpty()
        val btInput = inputs.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        val wiredInput = inputs.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val btInputActive = btInput != null
        val activeInputName = when {
            btInput != null ->
                btInput.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Mic"
            wiredInput != null ->
                wiredInput.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired Headset Mic"
            else -> "Phone Mic"
        }

        val pairedDevices = if (hasPerm) {
            runCatching {
                val btMgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                btMgr?.adapter?.bondedDevices.orEmpty().map { dev ->
                    val name = dev.name ?: "Bluetooth Device"
                    BluetoothAudioDeviceInfo(
                        name = name,
                        isConnectedOutput = btActive && activeName.equals(name, ignoreCase = true)
                    )
                }.sortedByDescending { it.isConnectedOutput }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val spotifyInstalled = MusicServiceSource.SPOTIFY.packageName?.let {
            context.packageManager.getLaunchIntentForPackage(it) != null
        } ?: false
        val ytMusicInstalled = MusicServiceSource.YOUTUBE_MUSIC.packageName?.let {
            context.packageManager.getLaunchIntentForPackage(it) != null
        } ?: false

        _state.update {
            it.copy(
                isSpotifyInstalled = spotifyInstalled,
                isYouTubeMusicInstalled = ytMusicInstalled,
                activeAudioOutput = activeName,
                isBluetoothOutputActive = btActive,
                activeAudioInput = activeInputName,
                isBluetoothInputActive = btInputActive,
                pairedBluetoothDevices = pairedDevices,
                hasBluetoothConnectPermission = hasPerm
            )
        }
    }

    private fun startUriPlayback(uri: Uri): Boolean {
        return runCatching {
            val vol = _state.value.volume
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, uri)
                setVolume(vol, vol)
                isLooping = _state.value.isRepeatOne
                setOnCompletionListener {
                    if (!_state.value.isRepeatOne) {
                        mainHandler.post { nextTrack() }
                    }
                }
                prepare()
                start()
                mediaPlayer = this
            }
            true
        }.onFailure { err ->
            Log.w(TAG, "Failed to play URI audio", err)
        }.getOrDefault(false)
    }

    private fun startAmbientSynth(type: AmbientSoundType) {
        synthRunning = true
        synthThread = Thread {
            val sampleRate = 22_050
            val chunkSamples = 2_048
            val bufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 2)

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()

                val pcm = ShortArray(chunkSamples)
                val rng = Random(42)
                var brown = 0.0
                var lpRain = 0.0
                var phase1 = 0.0
                var phase2 = 0.0
                var phase3 = 0.0
                var lfoPhase = 0.0

                while (synthRunning && !Thread.currentThread().isInterrupted) {
                    val vol = _state.value.volume.toDouble() * 0.45
                    for (i in 0 until chunkSamples) {
                        val white = rng.nextDouble(-1.0, 1.0)
                        val sample = when (type) {
                            AmbientSoundType.WARM_BROWN_NOISE -> {
                                brown = (brown + 0.028 * white) / 1.028
                                brown * 2.6
                            }
                            AmbientSoundType.RAIN_SHOWER -> {
                                lpRain = lpRain * 0.84 + white * 0.16
                                brown = (brown + 0.015 * white) / 1.015
                                lpRain * 1.1 + brown * 1.4
                            }
                            AmbientSoundType.OCEAN_WAVES -> {
                                brown = (brown + 0.024 * white) / 1.024
                                lfoPhase += 2.0 * PI * 0.14 / sampleRate
                                val waveEnv = 0.35 + 0.65 * ((sin(lfoPhase) + 1.0) * 0.5)
                                brown * 2.9 * waveEnv
                            }
                            AmbientSoundType.CHIME_DRIFT -> {
                                phase1 += 2.0 * PI * 220.0 / sampleRate
                                phase2 += 2.0 * PI * 277.18 / sampleRate
                                phase3 += 2.0 * PI * 329.63 / sampleRate
                                lfoPhase += 2.0 * PI * 0.18 / sampleRate
                                val swell = 0.55 + 0.45 * sin(lfoPhase)
                                (sin(phase1) * 0.45 + sin(phase2) * 0.30 + sin(phase3) * 0.25) * 0.45 * swell
                            }
                        }
                        val scaled = (sample * vol * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = scaled.toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
            } catch (err: Exception) {
                Log.w(TAG, "Ambient music synth stopped", err)
            } finally {
                runCatching {
                    track?.stop()
                    track?.release()
                }
            }
        }.apply {
            name = "HorizonAmbientSynth"
            isDaemon = true
            start()
        }
    }

    private fun stopPlaybackEnginesOnly() {
        synthRunning = false
        synthThread?.interrupt()
        synthThread = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun updateMediaSessionPlaybackState(state: Int) {
        val playbackState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_STOP
            )
            .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
            .build()
        mediaSession.setPlaybackState(playbackState)
    }

    fun release() {
        mainHandler.removeCallbacks(delayedPlaybackCheckRunnable)
        stopPlaybackEnginesOnly()
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioPlaybackCallback != null) {
            audioManager?.unregisterAudioPlaybackCallback(audioPlaybackCallback)
        }
        runCatching { context.unregisterReceiver(btReceiver) }
        runCatching { mediaSession.release() }
    }
}
