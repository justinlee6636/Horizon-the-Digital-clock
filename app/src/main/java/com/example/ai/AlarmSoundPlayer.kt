package com.example.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.model.AlarmSoundStyle
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val TAG = "AlarmSoundPlayer"

class AlarmSoundPlayer(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private var fallbackThread: Thread? = null
    private var fadeThread: Thread? = null
    @Volatile
    private var isRinging = false

    fun startAlarmRing(
        soundStyle: AlarmSoundStyle = AlarmSoundStyle.SYSTEM_DEFAULT,
        volume: Float = 0.85f,
        gradualFadeIn: Boolean = true,
        vibrate: Boolean = true
    ) {
        stopAlarmRing()
        isRinging = true
        val targetVol = volume.coerceIn(0.15f, 1.0f)

        if (vibrate) {
            vibratePulse(repeat = true)
        }

        if (soundStyle == AlarmSoundStyle.SILENT_VOICE_ONLY) {
            return
        }

        if (soundStyle == AlarmSoundStyle.SYSTEM_DEFAULT) {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            val startedSystem = if (alarmUri != null) {
                runCatching {
                    val startVol = if (gradualFadeIn) targetVol * 0.15f else targetVol
                    val player = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        setDataSource(context, alarmUri)
                        isLooping = true
                        setOnCompletionListener { mp ->
                            if (isRinging && mediaPlayer === mp) {
                                runCatching {
                                    mp.seekTo(0)
                                    mp.start()
                                }
                            }
                        }
                        setVolume(startVol, startVol)
                        prepare()
                        start()
                    }
                    mediaPlayer = player
                    if (gradualFadeIn) {
                        startMediaPlayerFadeIn(player, targetVol)
                    }
                    true
                }.onFailure { err ->
                    Log.w(TAG, "System alarm ringtone unavailable, using chime synth", err)
                }.getOrDefault(false)
            } else {
                false
            }

            if (startedSystem) return
        }

        startSynthAlarmLoop(
            soundStyle = if (soundStyle == AlarmSoundStyle.SYSTEM_DEFAULT) {
                AlarmSoundStyle.GENTLE_CHIME
            } else {
                soundStyle
            },
            targetVolume = targetVol,
            gradualFadeIn = gradualFadeIn
        )
    }

    private fun startMediaPlayerFadeIn(player: MediaPlayer, targetVol: Float) {
        fadeThread = Thread {
            val steps = 16
            for (step in 1..steps) {
                if (!isRinging || Thread.currentThread().isInterrupted) break
                val fraction = 0.15f + 0.85f * (step.toFloat() / steps)
                val vol = (targetVol * fraction).coerceIn(0.05f, 1.0f)
                runCatching {
                    if (mediaPlayer === player && isRinging) {
                        player.setVolume(vol, vol)
                    }
                }
                try {
                    Thread.sleep(500L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.apply {
            name = "AlarmMediaFadeIn"
            isDaemon = true
            start()
        }
    }

    fun stopAlarmRing() {
        isRinging = false
        fadeThread?.interrupt()
        fadeThread = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        fallbackThread?.interrupt()
        fallbackThread = null
        runCatching { getVibrator()?.cancel() }
    }

    fun playGentleBatteryChime(whisperMode: Boolean) {
        Thread {
            playSoftChimeSequence(
                frequenciesHz = listOf(523.25, 659.25, 783.99), // Gentle C5 -> E5 -> G5
                noteDurationMs = 260,
                amplitude = if (whisperMode) 0.14 else 0.28,
                usage = AudioAttributes.USAGE_NOTIFICATION
            )
        }.apply {
            name = "GentleBatteryTone"
            isDaemon = true
            start()
        }
        vibrateSingle(durationMs = 180L)
    }

    private fun startSynthAlarmLoop(
        soundStyle: AlarmSoundStyle,
        targetVolume: Float,
        gradualFadeIn: Boolean
    ) {
        val (frequencies, noteMs, pauseMs, baseAmp) = when (soundStyle) {
            AlarmSoundStyle.SUNRISE_HARP -> Quad(
                listOf(392.0, 493.88, 587.33, 783.99, 987.77, 783.99, 587.33, 493.88), // ~4.5s warm sunrise arpeggio
                560,
                280L,
                0.50
            )
            AlarmSoundStyle.CLASSIC_PULSE -> Quad(
                listOf(880.0, 880.0, 1046.5, 1046.5, 880.0, 1046.5, 1174.66, 1046.5), // ~3.2s crisp wake pattern
                400,
                220L,
                0.56
            )
            else -> Quad(
                listOf(523.25, 659.25, 783.99, 1046.5, 783.99, 659.25, 587.33, 523.25), // ~3.8s sustained chime
                480,
                260L,
                0.52
            )
        }

        fallbackThread = Thread {
            val startTimeMs = System.currentTimeMillis()
            while (isRinging && !Thread.currentThread().isInterrupted) {
                val fadeMultiplier = if (gradualFadeIn) {
                    val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
                    (0.20 + 0.80 * (elapsed / 8_000.0)).coerceIn(0.20, 1.0)
                } else {
                    1.0
                }
                playSoftChimeSequence(
                    frequenciesHz = frequencies,
                    noteDurationMs = noteMs,
                    amplitude = (baseAmp * targetVolume * fadeMultiplier).coerceIn(0.05, 0.72),
                    usage = AudioAttributes.USAGE_ALARM
                )
                try {
                    Thread.sleep(pauseMs)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.apply {
            name = "SynthAlarmLoop"
            isDaemon = true
            start()
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun playSoftChimeSequence(
        frequenciesHz: List<Double>,
        noteDurationMs: Int,
        amplitude: Double,
        usage: Int
    ) {
        val sampleRate = 22_050
        val noteSamples = (sampleRate * noteDurationMs) / 1000
        val totalSamples = noteSamples * frequenciesHz.size
        val pcm = ShortArray(totalSamples)

        frequenciesHz.forEachIndexed { idx, freq ->
            val offset = idx * noteSamples
            for (i in 0 until noteSamples) {
                val t = i.toDouble() / sampleRate
                val attack = (i / (sampleRate * 0.025)).coerceAtMost(1.0)
                val decay = exp(-1.75 * (i.toDouble() / noteSamples))
                val wave = sin(2.0 * PI * freq * t) * 0.78 + sin(2.0 * PI * freq * 2.0 * t) * 0.22
                val sample = wave * attack * decay * amplitude
                pcm[offset + i] = (sample * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
        }

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((frequenciesHz.size * noteDurationMs + 120).toLong())
        } catch (_: InterruptedException) {
            // Cancelled cleanly
        } catch (err: Exception) {
            Log.w(TAG, "AudioTrack chime failed", err)
        } finally {
            runCatching {
                track?.stop()
                track?.release()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    @Suppress("DEPRECATION")
    private fun vibratePulse(repeat: Boolean) {
        runCatching {
            val v = getVibrator() ?: return
            if (!v.hasVibrator()) return
            val pattern = longArrayOf(0L, 450L, 350L, 450L, 700L)
            val repeatIndex = if (repeat) 0 else -1
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, repeatIndex))
            } else {
                v.vibrate(pattern, repeatIndex)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateSingle(durationMs: Long) {
        runCatching {
            val v = getVibrator() ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v.vibrate(durationMs)
            }
        }
    }

    fun isDeviceMuted(): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.ringerMode == AudioManager.RINGER_MODE_SILENT
    }
}
