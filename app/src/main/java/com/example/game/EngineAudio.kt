package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural racing sound synthesizer using AudioTrack.
 * Generates continuous dual-harmonic V8/V10 sports car engine hum tracking speed/gear/RPM,
 * roaring nitro turbine boost, crash impact burst, and crisp near-miss / pickup chimes.
 * Runs safely off the UI thread and releases cleanly on pause/destroy.
 */
class EngineAudio {
    @Volatile private var running = false
    @Volatile private var muted = false
    @Volatile private var rpmRatio = 0.2f
    @Volatile private var speedRatio = 0f
    @Volatile private var nitroActive = false
    @Volatile private var playingActive = false
    @Volatile private var crashBurstSamples = 0
    @Volatile private var chimeSamples = 0
    @Volatile private var chimeFreq = 880f

    private var worker: Thread? = null
    private val sampleRate = 22050

    fun setMuted(value: Boolean) {
        muted = value
    }

    fun updateTelemetry(
        phase: GamePhase,
        rpm: Float,
        speedNorm: Float,
        nitro: Boolean,
    ) {
        playingActive = phase == GamePhase.PLAYING
        rpmRatio = rpm.coerceIn(0f, 1.2f)
        speedRatio = speedNorm.coerceIn(0f, 1f)
        nitroActive = nitro
    }

    fun triggerCrash() {
        crashBurstSamples = (sampleRate * 0.42f).toInt()
    }

    fun triggerBump() {
        crashBurstSamples = (sampleRate * 0.16f).toInt()
    }

    fun triggerNearMiss() {
        chimeFreq = 920f
        chimeSamples = (sampleRate * 0.18f).toInt()
    }

    fun triggerPickup() {
        chimeFreq = 1180f
        chimeSamples = (sampleRate * 0.24f).toInt()
    }

    fun start() {
        if (running) return
        running = true
        worker = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                running = false
                return@Thread
            }

            try {
                track.play()
                val chunk = ShortArray(512)
                var phase1 = 0.0
                var phase2 = 0.0
                var chimePhase = 0.0
                val rng = Random(7)

                while (running) {
                    val isMuted = muted
                    val isPlaying = playingActive
                    val rpm = rpmRatio
                    val spd = speedRatio
                    val boost = nitroActive

                    val baseFreq = 62.0 + rpm * 128.0 + spd * 54.0 + (if (boost) 36.0 else 0.0)
                    val dtPhase1 = 2.0 * PI * baseFreq / sampleRate
                    val dtPhase2 = 2.0 * PI * (baseFreq * 1.98) / sampleRate
                    val dtChime = 2.0 * PI * chimeFreq / sampleRate

                    for (i in chunk.indices) {
                        var sample = 0.0
                        if (!isMuted) {
                            if (isPlaying) {
                                // Dual harmonic growl with soft saturation
                                val engine = sin(phase1) * 0.52 +
                                    sin(phase2) * 0.28 +
                                    sin(phase1 * 3.0) * 0.14
                                val gain = 0.065 + spd * 0.075
                                sample += engine * gain
                                if (boost) {
                                    // Electric turbine jet roar
                                    sample += (rng.nextFloat() * 2f - 1f) * 0.11 +
                                        sin(phase2 * 2.5) * 0.05
                                }
                            }
                            if (crashBurstSamples > 0) {
                                val env = crashBurstSamples.toFloat() / (sampleRate * 0.42f)
                                sample += (rng.nextFloat() * 2f - 1f) * 0.36 * env.coerceIn(0f, 1f)
                                crashBurstSamples--
                            }
                            if (chimeSamples > 0) {
                                val env = chimeSamples.toFloat() / (sampleRate * 0.24f)
                                sample += sin(chimePhase) * 0.18 * env.coerceIn(0f, 1f)
                                chimePhase += dtChime
                                chimeSamples--
                            }
                        }
                        phase1 += dtPhase1
                        phase2 += dtPhase2
                        if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                        if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI

                        val clamped = (sample * 32767.0).toInt().coerceIn(-32767, 32767)
                        chunk[i] = clamped.toShort()
                    }
                    track.write(chunk, 0, chunk.size)
                }
            } catch (_: Throwable) {
                // Gracefully exit audio loop on shutdown/device error
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }, "ApexEngineAudio").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        worker = null
    }
}
