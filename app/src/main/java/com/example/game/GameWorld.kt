package com.example.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin simulation core for Apex Run 3D.
 * Coordinate system:
 *  - X: lateral across the 4-lane highway (-ROAD_HALF_WIDTH .. +ROAD_HALF_WIDTH)
 *  - Y: vertical up (0f = asphalt surface)
 *  - Z: forward travel direction (+Z is forward along the highway away from chase camera)
 * The player car stays around z = 0 in render space while the world scrolls by -playerSpeed*dt.
 */
class GameWorld(
    private val random: Random = Random.Default,
) {
    companion object {
        const val LANE_COUNT = 4
        const val LANE_WIDTH = 3.25f
        const val ROAD_WIDTH = LANE_COUNT * LANE_WIDTH // 13.0 m
        const val ROAD_HALF_WIDTH = ROAD_WIDTH / 2f // 6.5 m
        const val CAR_MAX_X = ROAD_HALF_WIDTH - 1.15f // 5.35 m keeps car cleanly inside guardrails

        const val PLAYER_WIDTH = 1.96f
        const val PLAYER_LENGTH = 4.55f
        const val PLAYER_HITBOX_W = 1.66f // slightly forgiving arcade hitbox
        const val PLAYER_HITBOX_L = 4.05f

        const val CRUISE_MIN_SPEED = 0f
        const val MENU_CRUISE_SPEED = 24f // ~86 km/h scenic cruise behind title
        const val MAX_NORMAL_SPEED = 68f // ~245 km/h
        const val MAX_NITRO_SPEED = 94f // ~338 km/h
        const val SPEED_TO_KMH = 3.6f

        const val WORLD_DRAW_DISTANCE = 230f
        const val WORLD_DESPAWN_Z = -26f
        const val BUILDING_LOOP_SPAN = 280f
        const val MAX_HEALTH = 3
    }

    // Player physics
    var phase: GamePhase = GamePhase.MENU
        private set
    var playerPaint: CarPaint = CarPaint.CRIMSON
    var cameraMode: CameraMode = CameraMode.CHASE
    var muted: Boolean = false

    var playerX: Float = -LANE_WIDTH * 0.5f
        private set
    var playerVx: Float = 0f
        private set
    var playerSpeed: Float = MENU_CRUISE_SPEED
        private set
    var roadScrollZ: Float = 0f
        private set
    var wheelAngle: Float = 0f
        private set
    var steerVisual: Float = 0f
        private set
    var bodyRollRad: Float = 0f
        private set
    var bodyPitchRad: Float = 0f
        private set
    var suspensionBounce: Float = 0f
        private set
    var invulnTimer: Float = 0f
        private set

    // Nitro & state
    var nitro: Float = 1f
        private set
    var nitroActive: Boolean = false
        private set
    private var prevNitroActive: Boolean = false
    var isBraking: Boolean = false
        private set
    var health: Int = MAX_HEALTH
        private set

    // Camera FX
    var cameraShake: Float = 0f
        private set
    var crashFlashAlpha: Float = 0f
        private set
    var worldTime: Float = 0f
        private set

    // Score & telemetry
    var score: Float = 0f
        private set
    var bestScore: Long = 0L
    var isNewRecord: Boolean = false
        private set
    var distanceMeters: Float = 0f
        private set
    var maxSpeedKmh: Int = 0
        private set
    var nearMisses: Int = 0
        private set
    var comboCount: Int = 0
        private set
    private var comboTimer: Float = 0f
    private var popupLabel: String = ""
    private var popupKey: Int = 0
    private var popupTimer: Float = 0f

    // Haptics
    private var pendingHaptic: GameHapticEvent = GameHapticEvent.NONE
    private var hapticSeq: Int = 0

    // Spawners & entities
    private var nextId = 1
    private var trafficSpawnTimer = 0f
    private var obstacleSpawnTimer = 0f
    private var pickupSpawnTimer = 0f
    private var particleEmitTimer = 0f

    val traffic = ArrayList<TrafficEntity>(24)
    val obstacles = ArrayList<ObstacleEntity>(16)
    val pickups = ArrayList<NitroPickupEntity>(8)
    val particles = ArrayList<ParticleEntity>(160)
    val buildings = ArrayList<BuildingEntity>(48)

    private val trafficPalette = arrayOf(
        floatArrayOf(0.86f, 0.89f, 0.93f), // Silver white
        floatArrayOf(0.18f, 0.22f, 0.29f), // Graphite
        floatArrayOf(0.14f, 0.42f, 0.78f), // Deep Blue
        floatArrayOf(0.82f, 0.16f, 0.20f), // Ruby
        floatArrayOf(0.92f, 0.64f, 0.12f), // Taxi / Gold
        floatArrayOf(0.16f, 0.56f, 0.45f), // Teal Green
        floatArrayOf(0.55f, 0.59f, 0.66f), // Metallic Grey
        floatArrayOf(0.75f, 0.34f, 0.16f), // Burnt Copper
    )

    init {
        generateCitySkyline()
        seedMenuTraffic()
    }

    fun laneCenterX(lane: Int): Float = -ROAD_HALF_WIDTH + LANE_WIDTH * (lane + 0.5f)

    fun setBestScorePersisted(value: Long) {
        bestScore = max(bestScore, value)
    }

    fun startNewRace() {
        phase = GamePhase.PLAYING
        playerX = laneCenterX(1)
        playerVx = 0f
        playerSpeed = 20f // rolling launch for immediate excitement!
        wheelAngle = 0f
        steerVisual = 0f
        bodyRollRad = 0f
        bodyPitchRad = -0.025f
        suspensionBounce = 0f
        invulnTimer = 0f

        nitro = 1f
        nitroActive = false
        prevNitroActive = false
        isBraking = false
        health = MAX_HEALTH

        cameraShake = 0f
        crashFlashAlpha = 0f

        score = 0f
        isNewRecord = false
        distanceMeters = 0f
        maxSpeedKmh = (playerSpeed * SPEED_TO_KMH).toInt()
        nearMisses = 0
        comboCount = 0
        comboTimer = 0f
        popupLabel = ""
        popupTimer = 0f

        traffic.clear()
        obstacles.clear()
        pickups.clear()
        particles.clear()

        trafficSpawnTimer = 0.55f
        obstacleSpawnTimer = 2.6f
        pickupSpawnTimer = 3.2f

        // Seed a couple of distant cars ahead so the highway immediately looks alive
        spawnTrafficWave(zBase = 85f, maxCount = 2)
        spawnTrafficWave(zBase = 148f, maxCount = 2)
        spawnNitroPickup(z = 115f)
    }

    fun togglePause() {
        phase = when (phase) {
            GamePhase.PLAYING -> GamePhase.PAUSED
            GamePhase.PAUSED -> GamePhase.PLAYING
            else -> phase
        }
    }

    fun cycleCameraMode() {
        cameraMode = when (cameraMode) {
            CameraMode.CHASE -> CameraMode.LOW
            CameraMode.LOW -> CameraMode.HIGH
            CameraMode.HIGH -> CameraMode.CHASE
        }
    }

    fun step(rawDt: Float, input: ControlInput) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (dt <= 0f) return

        worldTime += dt

        if (phase == GamePhase.PAUSED) {
            return
        }

        if (phase == GamePhase.MENU) {
            stepMenuCruise(dt)
            return
        }

        if (phase == GamePhase.GAME_OVER) {
            // Smooth coast-down and keep smoke/spark particles animating
            playerSpeed = max(0f, playerSpeed - 18f * dt)
            roadScrollZ = (roadScrollZ + playerSpeed * dt) % 10000f
            scrollCity(playerSpeed * dt)
            wheelAngle += playerSpeed * dt * 2.1f
            bodyRollRad *= (1f - 5f * dt).coerceIn(0f, 1f)
            bodyPitchRad *= (1f - 5f * dt).coerceIn(0f, 1f)
            cameraShake = max(0f, cameraShake - 2.4f * dt)
            crashFlashAlpha = max(0f, crashFlashAlpha - 1.8f * dt)
            updateParticles(dt)
            emitCrashSmoke(dt)
            return
        }

        // === ACTIVE GAMEPLAY ===
        if (invulnTimer > 0f) {
            invulnTimer = max(0f, invulnTimer - dt)
        }
        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) comboCount = 0
        }
        if (popupTimer > 0f) {
            popupTimer -= dt
            if (popupTimer <= 0f) popupLabel = ""
        }
        cameraShake = max(0f, cameraShake - 2.8f * dt)
        crashFlashAlpha = max(0f, crashFlashAlpha - 2.2f * dt)

        // Nitro activation logic
        val wantsNitro = input.nitro && nitro > 0.03f && !input.brake
        nitroActive = wantsNitro && (playerSpeed > 8f || input.gas)
        if (nitroActive && !prevNitroActive) {
            triggerHaptic(GameHapticEvent.NITRO_START)
            cameraShake = max(cameraShake, 0.28f)
        }
        prevNitroActive = nitroActive

        if (nitroActive) {
            nitro = max(0f, nitro - 0.30f * dt)
        } else {
            // Slow passive trickle refill proportional to speed
            val passiveRate = 0.035f + (playerSpeed / MAX_NORMAL_SPEED) * 0.025f
            nitro = min(1f, nitro + passiveRate * dt)
        }

        // Longitudinal speed physics (acceleration, braking, nitro, drag)
        isBraking = input.brake && !nitroActive && playerSpeed > 1f
        val targetAccel = when {
            nitroActive -> 36f
            input.brake -> -46f
            input.gas -> {
                // Strong low-end pull tapering smoothly near top speed
                val ratio = (playerSpeed / MAX_NORMAL_SPEED).coerceIn(0f, 1.3f)
                24f * (1f - ratio * 0.55f) + 5f
            }
            else -> {
                // Natural rolling resistance / gentle engine braking
                if (playerSpeed > 12f) -8.5f else -4.0f
            }
        }

        playerSpeed += targetAccel * dt
        val topCap = if (nitroActive) MAX_NITRO_SPEED else MAX_NORMAL_SPEED
        if (!nitroActive && playerSpeed > MAX_NORMAL_SPEED) {
            // Ease down smoothly after nitro ends
            playerSpeed = max(MAX_NORMAL_SPEED, playerSpeed - 18f * dt)
        } else {
            playerSpeed = playerSpeed.coerceIn(CRUISE_MIN_SPEED, topCap)
        }

        // Steering physics (in right-handed OpenGL looking toward +Z, +X is screen LEFT and -X is screen RIGHT)
        val steerCmd = (if (input.steerLeft) 1f else 0f) - (if (input.steerRight) 1f else 0f)
        val speedFactor = (playerSpeed / 30f).coerceIn(0.35f, 1.15f)
        val maxLatVel = 10.6f * speedFactor
        val targetVx = steerCmd * maxLatVel
        val steerResponse = if (steerCmd != 0f) 13.5f else 11.5f
        playerVx += (targetVx - playerVx) * min(1f, steerResponse * dt)
        playerX += playerVx * dt

        // Guardrail soft bounce if pushing past edge
        if (playerX < -CAR_MAX_X) {
            playerX = -CAR_MAX_X
            if (playerVx < -1.5f) {
                cameraShake = max(cameraShake, 0.22f)
                spawnSparks(playerX - 0.9f, 0.45f, 0f, count = 6, sideDir = 1f)
            }
            playerVx = max(0f, playerVx * -0.25f)
        } else if (playerX > CAR_MAX_X) {
            playerX = CAR_MAX_X
            if (playerVx > 1.5f) {
                cameraShake = max(cameraShake, 0.22f)
                spawnSparks(playerX + 0.9f, 0.45f, 0f, count = 6, sideDir = -1f)
            }
            playerVx = min(0f, playerVx * -0.25f)
        }

        // Chassis dynamics (smooth visual feel)
        steerVisual += (steerCmd - steerVisual) * min(1f, 11f * dt)
        val targetRoll = steerVisual * 0.068f * (playerSpeed / MAX_NORMAL_SPEED).coerceIn(0.25f, 1.2f)
        bodyRollRad += (targetRoll - bodyRollRad) * min(1f, 9f * dt)
        val targetPitch = when {
            nitroActive -> -0.042f
            isBraking -> 0.048f
            input.gas -> -0.022f
            else -> 0f
        }
        bodyPitchRad += (targetPitch - bodyPitchRad) * min(1f, 8f * dt)
        suspensionBounce = sin(worldTime * (12f + playerSpeed * 0.45f)) * 0.012f *
            (playerSpeed / MAX_NORMAL_SPEED).coerceIn(0.1f, 1.2f)

        // Advance highway & score
        val dz = playerSpeed * dt
        roadScrollZ = (roadScrollZ + dz) % 10000f
        distanceMeters += dz
        wheelAngle += dz * 2.7f

        val currentKmh = (playerSpeed * SPEED_TO_KMH).toInt()
        if (currentKmh > maxSpeedKmh) maxSpeedKmh = currentKmh

        val scoreMult = if (nitroActive) 2.2f else 1f
        score += (dz * 1.45f + currentKmh * 0.08f * dt * 10f) * scoreMult
        val currentScoreLong = score.toLong()
        if (currentScoreLong > bestScore) {
            bestScore = currentScoreLong
            isNewRecord = true
        }

        scrollCity(dz)
        updateTraffic(dt)
        updateObstacles(dt)
        updatePickups(dt)
        checkCollisionsAndNearMisses()
        emitDriveParticles(dt)
        updateParticles(dt)
        spawnEntities(dt)
    }

    private fun stepMenuCruise(dt: Float) {
        playerSpeed = MENU_CRUISE_SPEED + sin(worldTime * 0.55f) * 2.5f
        val dz = playerSpeed * dt
        roadScrollZ = (roadScrollZ + dz) % 10000f
        wheelAngle += dz * 2.7f
        val targetX = sin(worldTime * 0.35f) * 2.2f
        playerVx = (targetX - playerX) * 2f
        playerX += playerVx * dt
        steerVisual = (playerVx * 0.25f).coerceIn(-0.6f, 0.6f)
        bodyRollRad = -steerVisual * 0.04f
        bodyPitchRad = 0f
        suspensionBounce = sin(worldTime * 11f) * 0.01f
        scrollCity(dz)

        for (i in traffic.indices.reversed()) {
            val car = traffic[i]
            car.z += (car.speed * 0.72f - playerSpeed) * dt
            car.wheelAngle += car.speed * 0.72f * dt * 2.3f
            if (car.z < WORLD_DESPAWN_Z) {
                car.z = WORLD_DRAW_DISTANCE - random.nextFloat() * 35f
            }
        }
        updateParticles(dt)
    }

    private fun scrollCity(dz: Float) {
        for (i in buildings.indices) {
            val b = buildings[i]
            var newZ = b.z - dz
            if (newZ < -45f) {
                newZ += BUILDING_LOOP_SPAN
            }
            buildings[i] = b.copy(z = newZ)
        }
    }

    private fun updateTraffic(dt: Float) {
        val iter = traffic.iterator()
        while (iter.hasNext()) {
            val car = iter.next()
            car.z += (car.speed - playerSpeed) * dt
            car.wheelAngle += car.speed * dt * 2.5f
            if (car.z < WORLD_DESPAWN_Z || car.z > WORLD_DRAW_DISTANCE + 40f) {
                iter.remove()
            }
        }
    }

    private fun updateObstacles(dt: Float) {
        val iter = obstacles.iterator()
        while (iter.hasNext()) {
            val obs = iter.next()
            val newZ = obs.z - playerSpeed * dt
            if (newZ < WORLD_DESPAWN_Z) {
                iter.remove()
            } else {
                val idx = obstacles.indexOf(obs)
                if (idx >= 0) obstacles[idx] = obs.copy(z = newZ)
            }
        }
    }

    private fun updatePickups(dt: Float) {
        val iter = pickups.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            val newZ = p.z - playerSpeed * dt
            if (p.collected || newZ < WORLD_DESPAWN_Z) {
                iter.remove()
            } else {
                val idx = pickups.indexOf(p)
                if (idx >= 0) {
                    pickups[idx] = p.copy(z = newZ, phase = p.phase + dt * 4.5f)
                }
            }
        }
    }

    private fun spawnEntities(dt: Float) {
        val difficulty = (distanceMeters / 1600f).coerceIn(0f, 1f)

        trafficSpawnTimer -= dt
        if (trafficSpawnTimer <= 0f) {
            val maxCars = if (difficulty > 0.45f) 3 else 2
            spawnTrafficWave(zBase = WORLD_DRAW_DISTANCE, maxCount = maxCars)
            trafficSpawnTimer = (1.85f - difficulty * 0.65f) * (0.85f + random.nextFloat() * 0.35f)
        }

        obstacleSpawnTimer -= dt
        if (obstacleSpawnTimer <= 0f) {
            spawnObstacle(z = WORLD_DRAW_DISTANCE + 10f)
            obstacleSpawnTimer = (4.6f - difficulty * 1.4f) * (0.85f + random.nextFloat() * 0.4f)
        }

        pickupSpawnTimer -= dt
        if (pickupSpawnTimer <= 0f) {
            spawnNitroPickup(z = WORLD_DRAW_DISTANCE + 5f)
            pickupSpawnTimer = 6.2f + random.nextFloat() * 4.2f
        }
    }

    private fun spawnTrafficWave(zBase: Float, maxCount: Int) {
        val laneOrder = (0 until LANE_COUNT).shuffled(random)
        // Always leave at least 1 clear escape lane!
        val desired = min(LANE_COUNT - 1, 1 + random.nextInt(maxCount))
        var spawned = 0
        for (lane in laneOrder) {
            if (spawned >= desired) break
            val x = laneCenterX(lane)
            // Keep clean spacing from existing traffic & obstacles
            val blocked = traffic.any { it.lane == lane && abs(it.z - zBase) < 28f } ||
                obstacles.any { it.lane == lane && abs(it.z - zBase) < 24f }
            if (blocked) continue

            val kind = TrafficKind.entries[random.nextInt(TrafficKind.entries.size)]
            val color = trafficPalette[random.nextInt(trafficPalette.size)]
            val jitterZ = random.nextFloat() * 14f
            val speed = kind.baseSpeed + random.nextFloat() * 8f
            traffic.add(
                TrafficEntity(
                    id = nextId++,
                    x = x,
                    z = zBase + jitterZ,
                    speed = speed,
                    kind = kind,
                    lane = lane,
                    r = color[0],
                    g = color[1],
                    b = color[2],
                )
            )
            spawned++
        }
    }

    private fun spawnObstacle(z: Float) {
        val lane = random.nextInt(LANE_COUNT)
        // Ensure we don't block the entire road near z
        val busyLanes = traffic.count { abs(it.z - z) < 22f } +
            obstacles.count { abs(it.z - z) < 22f }
        if (busyLanes >= LANE_COUNT - 1) return

        val alreadyHere = traffic.any { it.lane == lane && abs(it.z - z) < 24f } ||
            obstacles.any { it.lane == lane && abs(it.z - z) < 26f }
        if (alreadyHere) return

        val kind = ObstacleKind.entries[random.nextInt(ObstacleKind.entries.size)]
        obstacles.add(
            ObstacleEntity(
                id = nextId++,
                x = laneCenterX(lane),
                z = z,
                kind = kind,
                lane = lane,
            )
        )
    }

    private fun spawnNitroPickup(z: Float) {
        val lane = random.nextInt(LANE_COUNT)
        val blocked = traffic.any { it.lane == lane && abs(it.z - z) < 16f } ||
            obstacles.any { it.lane == lane && abs(it.z - z) < 16f }
        if (blocked) return
        pickups.add(
            NitroPickupEntity(
                id = nextId++,
                x = laneCenterX(lane),
                z = z,
                phase = random.nextFloat() * 6.28f,
            )
        )
    }

    private fun checkCollisionsAndNearMisses() {
        val halfPW = PLAYER_HITBOX_W * 0.5f
        val halfPL = PLAYER_HITBOX_L * 0.5f

        // 1. Nitro pickups
        for (i in pickups.indices) {
            val p = pickups[i]
            if (p.collected) continue
            if (abs(p.x - playerX) < halfPW + 1.0f && abs(p.z) < halfPL + 1.15f) {
                p.collected = true
                nitro = min(1f, nitro + 0.42f)
                score += 200f
                showPopup("NITRO +40%")
                triggerHaptic(GameHapticEvent.PICKUP)
                spawnNitroBurst(p.x, 1.0f, p.z, 16)
            }
        }

        // 2. Traffic collision & near-miss
        for (i in traffic.indices) {
            val car = traffic[i]
            val dx = abs(car.x - playerX)
            val dz = abs(car.z)
            val hitW = halfPW + car.kind.width * 0.44f
            val hitL = halfPL + car.kind.length * 0.45f

            if (dx < hitW && dz < hitL) {
                if (!car.hitPlayer && invulnTimer <= 0f) {
                    car.hitPlayer = true
                    val sideDir = if (playerX < car.x) -1f else 1f
                    handleCollision(
                        hitX = (playerX + car.x) * 0.5f,
                        hitZ = car.z * 0.5f,
                        sideDir = sideDir,
                        fatal = false,
                    )
                    // Nudge car away smoothly so player doesn't get stuck inside mesh
                    playerVx = sideDir * 7.5f
                    car.x -= sideDir * 0.65f
                }
            } else if (!car.nearMissAwarded && !car.hitPlayer && car.z < -0.5f && car.z > -4.5f) {
                val closeX = dx < (hitW + 1.45f)
                if (closeX && playerSpeed > 26f) {
                    car.nearMissAwarded = true
                    nearMisses++
                    comboCount = min(8, comboCount + 1)
                    comboTimer = 3.2f
                    val bonus = 150 * comboCount
                    score += bonus.toFloat()
                    nitro = min(1f, nitro + 0.14f)
                    showPopup(if (comboCount > 1) "NEAR MISS x$comboCount +$bonus" else "NEAR MISS +$bonus")
                    triggerHaptic(GameHapticEvent.NEAR_MISS)
                }
            }
        }

        // 3. Obstacle collision
        for (i in obstacles.indices) {
            val obs = obstacles[i]
            val dx = abs(obs.x - playerX)
            val dz = abs(obs.z)
            val hitW = halfPW + obs.kind.width * 0.44f
            val hitL = halfPL + obs.kind.length * 0.5f

            if (dx < hitW && dz < hitL && !obs.hitPlayer && invulnTimer <= 0f) {
                obs.hitPlayer = true
                val sideDir = if (playerX < obs.x) -1f else 1f
                handleCollision(
                    hitX = (playerX + obs.x) * 0.5f,
                    hitZ = obs.z,
                    sideDir = sideDir,
                    fatal = false,
                )
            }
        }
    }

    private fun handleCollision(hitX: Float, hitZ: Float, sideDir: Float, fatal: Boolean) {
        health = if (fatal) 0 else max(0, health - 1)
        comboCount = 0
        comboTimer = 0f
        crashFlashAlpha = 0.85f
        cameraShake = 0.95f
        spawnSparks(hitX, 0.7f, hitZ, count = 26, sideDir = sideDir)
        spawnCrashDebris(hitX, 0.85f, hitZ, count = 14)

        if (health <= 0) {
            phase = GamePhase.GAME_OVER
            nitroActive = false
            playerSpeed = max(8f, playerSpeed * 0.35f)
            if (score.toLong() >= bestScore) {
                bestScore = score.toLong()
            }
            triggerHaptic(GameHapticEvent.CRASH)
        } else {
            invulnTimer = 1.35f
            playerSpeed = max(12f, playerSpeed * 0.56f)
            nitroActive = false
            showPopup("IMPACT!")
            triggerHaptic(GameHapticEvent.COLLISION)
        }
    }

    private fun emitDriveParticles(dt: Float) {
        particleEmitTimer -= dt
        if (particleEmitTimer > 0f) return
        particleEmitTimer = if (nitroActive) 0.016f else 0.04f

        if (nitroActive) {
            // Twin cyan-blue plasma exhaust trail particles
            for (side in -1..1 step 2) {
                if (particles.size >= 155) break
                val px = playerX + side * 0.42f + (random.nextFloat() - 0.5f) * 0.12f
                particles.add(
                    ParticleEntity(
                        x = px,
                        y = 0.34f + (random.nextFloat() - 0.5f) * 0.08f,
                        z = -2.45f,
                        vx = (random.nextFloat() - 0.5f) * 1.4f,
                        vy = 0.25f + random.nextFloat() * 0.5f,
                        vz = -18f - random.nextFloat() * 14f,
                        life = 0.24f,
                        maxLife = 0.24f,
                        size = 0.24f + random.nextFloat() * 0.22f,
                        r = 0.1f + random.nextFloat() * 0.25f,
                        g = 0.78f + random.nextFloat() * 0.22f,
                        b = 1.0f,
                        additive = true,
                    )
                )
            }
        } else if (isBraking || abs(steerVisual) > 0.75f && playerSpeed > 32f) {
            // Tire smoke wisps on hard braking or sharp cornering
            for (side in -1..1 step 2) {
                if (particles.size >= 155) break
                particles.add(
                    ParticleEntity(
                        x = playerX + side * 0.86f,
                        y = 0.14f,
                        z = -1.55f,
                        vx = -playerVx * 0.18f + (random.nextFloat() - 0.5f) * 0.8f,
                        vy = 0.6f + random.nextFloat() * 0.6f,
                        vz = -8f - playerSpeed * 0.25f,
                        life = 0.38f,
                        maxLife = 0.38f,
                        size = 0.34f + random.nextFloat() * 0.24f,
                        r = 0.82f,
                        g = 0.84f,
                        b = 0.88f,
                        additive = false,
                    )
                )
            }
        }
    }

    private fun emitCrashSmoke(dt: Float) {
        particleEmitTimer -= dt
        if (particleEmitTimer > 0f || particles.size >= 155) return
        particleEmitTimer = 0.06f
        particles.add(
            ParticleEntity(
                x = playerX + (random.nextFloat() - 0.5f) * 0.9f,
                y = 0.95f,
                z = 1.1f + (random.nextFloat() - 0.5f) * 0.6f,
                vx = (random.nextFloat() - 0.5f) * 1.2f,
                vy = 1.9f + random.nextFloat() * 1.4f,
                vz = -playerSpeed * 0.25f,
                life = 0.85f,
                maxLife = 0.85f,
                size = 0.52f + random.nextFloat() * 0.45f,
                r = 0.22f,
                g = 0.22f,
                b = 0.25f,
                additive = false,
            )
        )
    }

    private fun spawnSparks(x: Float, y: Float, z: Float, count: Int, sideDir: Float) {
        repeat(count) {
            if (particles.size >= 160) return
            particles.add(
                ParticleEntity(
                    x = x,
                    y = y + random.nextFloat() * 0.3f,
                    z = z + (random.nextFloat() - 0.5f) * 0.8f,
                    vx = sideDir * (3f + random.nextFloat() * 7f) + (random.nextFloat() - 0.5f) * 4f,
                    vy = 2.5f + random.nextFloat() * 5.5f,
                    vz = (random.nextFloat() - 0.5f) * 12f - 4f,
                    life = 0.38f + random.nextFloat() * 0.25f,
                    maxLife = 0.62f,
                    size = 0.16f + random.nextFloat() * 0.18f,
                    r = 1.0f,
                    g = 0.62f + random.nextFloat() * 0.35f,
                    b = 0.12f + random.nextFloat() * 0.2f,
                    additive = true,
                )
            )
        }
    }

    private fun spawnCrashDebris(x: Float, y: Float, z: Float, count: Int) {
        repeat(count) {
            if (particles.size >= 160) return
            particles.add(
                ParticleEntity(
                    x = x + (random.nextFloat() - 0.5f) * 0.8f,
                    y = y,
                    z = z + (random.nextFloat() - 0.5f) * 0.8f,
                    vx = (random.nextFloat() - 0.5f) * 11f,
                    vy = 3.2f + random.nextFloat() * 6.5f,
                    vz = (random.nextFloat() - 0.5f) * 11f,
                    life = 0.65f + random.nextFloat() * 0.35f,
                    maxLife = 1.0f,
                    size = 0.25f + random.nextFloat() * 0.28f,
                    r = 0.95f,
                    g = 0.22f + random.nextFloat() * 0.28f,
                    b = 0.10f,
                    additive = true,
                )
            )
        }
    }

    private fun spawnNitroBurst(x: Float, y: Float, z: Float, count: Int) {
        repeat(count) {
            if (particles.size >= 160) return
            particles.add(
                ParticleEntity(
                    x = x + (random.nextFloat() - 0.5f) * 0.5f,
                    y = y + (random.nextFloat() - 0.5f) * 0.5f,
                    z = z,
                    vx = (random.nextFloat() - 0.5f) * 9f,
                    vy = 1.5f + random.nextFloat() * 4.5f,
                    vz = (random.nextFloat() - 0.5f) * 9f,
                    life = 0.45f,
                    maxLife = 0.45f,
                    size = 0.28f + random.nextFloat() * 0.2f,
                    r = 0.05f,
                    g = 0.90f,
                    b = 1.0f,
                    additive = true,
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            if (p.additive) {
                p.vy -= 8.5f * dt
                if (p.y < 0.06f) {
                    p.y = 0.06f
                    p.vy *= -0.35f
                }
            }
        }
    }

    private fun showPopup(text: String) {
        popupLabel = text
        popupKey++
        popupTimer = 1.35f
    }

    private fun triggerHaptic(event: GameHapticEvent) {
        pendingHaptic = event
        hapticSeq++
    }

    private fun generateCitySkyline() {
        buildings.clear()
        val slots = 16
        val slotDepth = BUILDING_LOOP_SPAN / slots
        val palette = arrayOf(
            floatArrayOf(0.84f, 0.89f, 0.97f),
            floatArrayOf(0.95f, 0.88f, 0.82f),
            floatArrayOf(0.76f, 0.85f, 0.96f),
            floatArrayOf(0.82f, 0.80f, 0.90f),
        )
        for (side in -1..1 step 2) {
            for (i in 0 until slots) {
                val z = -25f + i * slotDepth
                // Front row high-rises framing the highway
                val width = 10f + random.nextFloat() * 7.5f
                val depth = 11f + random.nextFloat() * 5.0f
                val height = 20f + random.nextFloat() * 44f
                val x = side * (ROAD_HALF_WIDTH + 5.8f + width * 0.5f + random.nextFloat() * 3.5f)
                val tint = palette[random.nextInt(palette.size)]
                buildings.add(
                    BuildingEntity(
                        x = x,
                        z = z,
                        width = width,
                        height = height,
                        depth = depth,
                        styleIndex = random.nextInt(3),
                        tintR = tint[0],
                        tintG = tint[1],
                        tintB = tint[2],
                        hasSpire = height > 44f && random.nextFloat() > 0.35f,
                        hasPodium = random.nextFloat() > 0.4f,
                        hasBeacon = height > 42f,
                        hasTreeFront = random.nextFloat() > 0.25f,
                        treeOffsetZ = (random.nextFloat() - 0.5f) * 6f,
                    )
                )
            }
            // Second distant towering skyline row for rich parallax depth
            for (i in 0 until 8) {
                val z = -20f + i * (BUILDING_LOOP_SPAN / 8f) + random.nextFloat() * 12f
                val width = 14f + random.nextFloat() * 10f
                val depth = 14f + random.nextFloat() * 8f
                val height = 38f + random.nextFloat() * 58f
                val x = side * (ROAD_HALF_WIDTH + 27f + width * 0.5f + random.nextFloat() * 8f)
                val tint = palette[random.nextInt(palette.size)]
                buildings.add(
                    BuildingEntity(
                        x = x,
                        z = z,
                        width = width,
                        height = height,
                        depth = depth,
                        styleIndex = random.nextInt(3),
                        tintR = tint[0] * 0.85f,
                        tintG = tint[1] * 0.85f,
                        tintB = tint[2] * 0.92f,
                        hasSpire = random.nextFloat() > 0.4f,
                        hasPodium = false,
                        hasBeacon = true,
                        hasTreeFront = false,
                        treeOffsetZ = 0f,
                    )
                )
            }
        }
    }

    private fun seedMenuTraffic() {
        traffic.clear()
        val demoLanes = intArrayOf(0, 2, 3, 1)
        val demoZ = floatArrayOf(45f, 78f, 118f, 155f)
        for (i in demoLanes.indices) {
            val kind = TrafficKind.entries[i % TrafficKind.entries.size]
            val col = trafficPalette[(i + 2) % trafficPalette.size]
            traffic.add(
                TrafficEntity(
                    id = nextId++,
                    x = laneCenterX(demoLanes[i]),
                    z = demoZ[i],
                    speed = kind.baseSpeed,
                    kind = kind,
                    lane = demoLanes[i],
                    r = col[0],
                    g = col[1],
                    b = col[2],
                )
            )
        }
    }

    fun buildHudSnapshot(): HudSnapshot {
        val speedKmh = (playerSpeed * SPEED_TO_KMH).toInt()
        val gearThresholds = intArrayOf(0, 46, 86, 128, 172, 218, 265, 345)
        var gear = 1
        for (g in 1..6) {
            if (speedKmh >= gearThresholds[g]) gear = g + 1
        }
        val low = gearThresholds[gear - 1].toFloat()
        val high = gearThresholds[gear].toFloat()
        val rpm = ((speedKmh - low) / max(1f, high - low)).coerceIn(0.12f, 1f)
        val normalizedSpeed = (playerSpeed / MAX_NITRO_SPEED).coerceIn(0f, 1f)

        return HudSnapshot(
            phase = phase,
            score = score.toLong(),
            bestScore = bestScore,
            isNewRecord = isNewRecord,
            speedKmh = speedKmh,
            maxSpeedKmh = maxSpeedKmh,
            rpmRatio = if (speedKmh < 3) 0.08f else if (nitroActive) 1f else rpm,
            gear = if (speedKmh < 2) 1 else gear,
            nitro = nitro,
            nitroActive = nitroActive,
            isBraking = isBraking,
            distanceMeters = distanceMeters,
            health = health,
            maxHealth = MAX_HEALTH,
            nearMisses = nearMisses,
            comboCount = comboCount,
            popupLabel = popupLabel,
            popupKey = popupKey,
            crashFlashAlpha = crashFlashAlpha,
            paint = playerPaint,
            cameraMode = cameraMode,
            muted = muted,
            speedRatio = normalizedSpeed,
            steeringVisual = steerVisual,
            hapticEvent = pendingHaptic,
            hapticSeq = hapticSeq,
        )
    }
}
