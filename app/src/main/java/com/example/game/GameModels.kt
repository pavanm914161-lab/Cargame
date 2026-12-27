package com.example.game

import androidx.compose.runtime.Immutable

enum class GamePhase {
    MENU,
    PLAYING,
    PAUSED,
    GAME_OVER,
}

enum class CameraMode(val label: String) {
    CHASE("CHASE"),
    LOW("LOW"),
    HIGH("HIGH"),
}

enum class CarPaint(
    val id: String,
    val label: String,
    val r: Float,
    val g: Float,
    val b: Float,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float,
) {
    CRIMSON("crimson", "Crimson", 0.88f, 0.09f, 0.16f, 0.0f, 0.90f, 1.0f),
    CYAN("cyan", "Cyan", 0.04f, 0.72f, 0.88f, 1.0f, 0.72f, 0.05f),
    AMBER("amber", "Solar", 0.98f, 0.56f, 0.04f, 0.15f, 0.18f, 0.24f),
    EMERALD("emerald", "Viper", 0.03f, 0.72f, 0.42f, 0.0f, 0.92f, 1.0f),
    PEARL("pearl", "Pearl", 0.90f, 0.93f, 0.97f, 0.98f, 0.18f, 0.26f),
    STEALTH("stealth", "Stealth", 0.19f, 0.23f, 0.31f, 0.0f, 0.90f, 1.0f),
}

enum class TrafficKind(
    val width: Float,
    val height: Float,
    val length: Float,
    val baseSpeed: Float,
) {
    SEDAN(1.90f, 1.38f, 4.40f, 22f),
    SUV(2.08f, 1.78f, 4.75f, 19f),
    COUPE(1.94f, 1.24f, 4.30f, 26f),
    VAN(2.14f, 2.22f, 5.20f, 16.5f),
}

enum class ObstacleKind(
    val width: Float,
    val height: Float,
    val length: Float,
) {
    BARRICADE(2.55f, 1.15f, 0.75f),
    CONES(1.85f, 0.85f, 1.20f),
    JERSEY_BARRIER(2.45f, 1.05f, 1.10f),
}

data class TrafficEntity(
    val id: Int,
    var x: Float,
    var z: Float,
    var speed: Float,
    val kind: TrafficKind,
    val lane: Int,
    val r: Float,
    val g: Float,
    val b: Float,
    var wheelAngle: Float = 0f,
    var nearMissAwarded: Boolean = false,
    var hitPlayer: Boolean = false,
)

data class ObstacleEntity(
    val id: Int,
    val x: Float,
    val z: Float,
    val kind: ObstacleKind,
    val lane: Int,
    var hitPlayer: Boolean = false,
)

data class NitroPickupEntity(
    val id: Int,
    val x: Float,
    val z: Float,
    var phase: Float = 0f,
    var collected: Boolean = false,
)

data class ParticleEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    var r: Float,
    var g: Float,
    var b: Float,
    var additive: Boolean = true,
)

data class BuildingEntity(
    val x: Float,
    val z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val styleIndex: Int,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val hasSpire: Boolean,
    val hasPodium: Boolean,
    val hasBeacon: Boolean,
    val hasTreeFront: Boolean,
    val treeOffsetZ: Float,
)

data class ControlInput(
    @Volatile var steerLeft: Boolean = false,
    @Volatile var steerRight: Boolean = false,
    @Volatile var gas: Boolean = false,
    @Volatile var brake: Boolean = false,
    @Volatile var nitro: Boolean = false,
)

enum class GameHapticEvent {
    NONE,
    COLLISION,
    CRASH,
    NEAR_MISS,
    PICKUP,
    NITRO_START,
}

@Immutable
data class HudSnapshot(
    val phase: GamePhase = GamePhase.MENU,
    val score: Long = 0L,
    val bestScore: Long = 0L,
    val isNewRecord: Boolean = false,
    val speedKmh: Int = 0,
    val maxSpeedKmh: Int = 0,
    val rpmRatio: Float = 0f,
    val gear: Int = 1,
    val nitro: Float = 1f,
    val nitroActive: Boolean = false,
    val isBraking: Boolean = false,
    val distanceMeters: Float = 0f,
    val health: Int = 3,
    val maxHealth: Int = 3,
    val nearMisses: Int = 0,
    val comboCount: Int = 0,
    val popupLabel: String = "",
    val popupKey: Int = 0,
    val crashFlashAlpha: Float = 0f,
    val paint: CarPaint = CarPaint.CRIMSON,
    val cameraMode: CameraMode = CameraMode.CHASE,
    val muted: Boolean = false,
    val speedRatio: Float = 0f,
    val steeringVisual: Float = 0f,
    val hapticEvent: GameHapticEvent = GameHapticEvent.NONE,
    val hapticSeq: Int = 0,
)
