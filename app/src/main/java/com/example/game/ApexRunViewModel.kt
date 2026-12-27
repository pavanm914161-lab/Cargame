package com.example.game

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ApexRunViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val world = GameWorld()
    val input = ControlInput()
    val audio = EngineAudio()

    private val _hudState = MutableStateFlow(world.buildHudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private var lastHapticSeq = 0
    private val vibrator: Vibrator? = run {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            application.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    init {
        val savedBest = prefs.getLong(KEY_BEST_SCORE, 0L)
        world.setBestScorePersisted(savedBest)
        val savedMuted = prefs.getBoolean(KEY_MUTED, false)
        world.muted = savedMuted
        audio.setMuted(savedMuted)
        val savedPaintId = prefs.getString(KEY_PAINT, CarPaint.CRIMSON.id)
        CarPaint.entries.find { it.id == savedPaintId }?.let { world.playerPaint = it }
        _hudState.value = world.buildHudSnapshot()
    }

    fun onHudSnapshotFromGl(snapshot: HudSnapshot) {
        if (snapshot.bestScore > prefs.getLong(KEY_BEST_SCORE, 0L)) {
            prefs.edit().putLong(KEY_BEST_SCORE, snapshot.bestScore).apply()
        }

        audio.updateTelemetry(
            phase = snapshot.phase,
            rpm = snapshot.rpmRatio,
            speedNorm = snapshot.speedRatio,
            nitro = snapshot.nitroActive,
        )

        if (snapshot.hapticSeq != lastHapticSeq) {
            lastHapticSeq = snapshot.hapticSeq
            when (snapshot.hapticEvent) {
                GameHapticEvent.COLLISION -> {
                    audio.triggerBump()
                    vibrate(55L, 210)
                }
                GameHapticEvent.CRASH -> {
                    audio.triggerCrash()
                    vibrate(180L, 255)
                }
                GameHapticEvent.NEAR_MISS -> {
                    audio.triggerNearMiss()
                    vibrate(22L, 120)
                }
                GameHapticEvent.PICKUP -> {
                    audio.triggerPickup()
                    vibrate(32L, 150)
                }
                GameHapticEvent.NITRO_START -> vibrate(28L, 175)
                GameHapticEvent.NONE -> Unit
            }
        }

        _hudState.value = snapshot
    }

    fun startRace() {
        clearInputs()
        world.startNewRace()
        _hudState.value = world.buildHudSnapshot()
    }

    fun togglePause() {
        clearInputs()
        world.togglePause()
        _hudState.value = world.buildHudSnapshot()
    }

    fun selectPaint(paint: CarPaint) {
        world.playerPaint = paint
        prefs.edit().putString(KEY_PAINT, paint.id).apply()
        _hudState.value = world.buildHudSnapshot()
    }

    fun cycleCamera() {
        world.cycleCameraMode()
        _hudState.value = world.buildHudSnapshot()
    }

    fun toggleMute() {
        val next = !world.muted
        world.muted = next
        audio.setMuted(next)
        prefs.edit().putBoolean(KEY_MUTED, next).apply()
        _hudState.value = world.buildHudSnapshot()
    }

    fun clearInputs() {
        input.steerLeft = false
        input.steerRight = false
        input.gas = false
        input.brake = false
        input.nitro = false
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    override fun onCleared() {
        audio.stop()
        super.onCleared()
    }

    companion object {
        private const val PREFS_NAME = "apex_run_prefs"
        private const val KEY_BEST_SCORE = "best_score"
        private const val KEY_MUTED = "muted"
        private const val KEY_PAINT = "car_paint"
    }
}
