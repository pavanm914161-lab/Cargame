package com.example.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.CameraMode
import com.example.game.ControlInput
import com.example.game.GamePhase
import com.example.game.GameWorld
import com.example.game.HudSnapshot
import com.example.game.ObstacleKind
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hardware-accelerated OpenGL ES 2.0 3D city highway & sports car renderer.
 * Runs the fixed-capped physics step on the GL thread for silky zero-jank frame pacing,
 * pushing throttled HudSnapshot updates to Jetpack Compose.
 */
class CityHighwayRenderer(
    val world: GameWorld,
    val input: ControlInput,
    private val onHudUpdate: (HudSnapshot) -> Unit,
) : GLSurfaceView.Renderer {

    private lateinit var carShader: CarPaintShader
    private lateinit var texShader: TexturedLitShader
    private lateinit var spriteShader: SpriteShader
    private lateinit var skyShader: SkyDomeShader
    private lateinit var textures: ProceduralTextures
    private lateinit var meshes: SceneMeshes
    private lateinit var skyQuadBuffer: FloatBuffer

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var surfaceWidth = 1080
    private var surfaceHeight = 1920
    private var aspect = 1080f / 1920f

    private var camX = 0f
    private var camY = 3.5f
    private var camZ = -8.5f
    private var currentFov = 58f
    private val fogColor = floatArrayOf(0.84f, 0.45f, 0.34f)
    private val sunDir = floatArrayOf(0.24f, 0.38f, 0.89f)

    private var lastFrameNanos = 0L
    private var hudEmitAccum = 0f
    private var lastPhase = GamePhase.MENU

    // Wheel offsets for hero sports car
    private val wheelCoords = arrayOf(
        floatArrayOf(-0.88f, 0.36f, 1.38f, 1f),   // Front Left (steerable)
        floatArrayOf(0.88f, 0.36f, 1.38f, 1f),    // Front Right (steerable)
        floatArrayOf(-0.92f, 0.36f, -1.32f, 0f),  // Rear Left
        floatArrayOf(0.92f, 0.36f, -1.32f, 0f),   // Rear Right
    )

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(fogColor[0], fogColor[1], fogColor[2], 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        carShader = CarPaintShader()
        texShader = TexturedLitShader()
        spriteShader = SpriteShader()
        skyShader = SkyDomeShader()
        textures = ProceduralTextures()
        meshes = CarMeshBuilder.buildAll()

        val quadVerts = floatArrayOf(
            -1f, -1f, 0f,
             1f, -1f, 0f,
            -1f,  1f, 0f,
             1f,  1f, 0f,
        )
        skyQuadBuffer = ByteBuffer.allocateDirect(quadVerts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(quadVerts)
                position(0)
            }

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNanos = now

        world.step(dt, input)
        updateCamera(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Atmospheric dusk sky dome
        renderSkyDome()

        // 2. Road, curbs, sidewalks, guardrails, streetlamps, gantries, city skyline
        renderHighwayAndCity()

        // 3. Soft contact shadows + headlight beams + streetlamp light pools
        renderGroundEffects()

        // 4. Traffic vehicles, road obstacles, and nitro pickups
        renderTraffic()
        renderObstacles()
        renderNitroPickups()

        // 5. Player sculpted 3D sports car (with blink immunity after scrape)
        val blinkHidden = world.invulnTimer > 0f && ((world.invulnTimer * 16f).toInt() % 2 == 0)
        if (!blinkHidden) {
            renderHeroSportsCar()
        }

        // 6. Dynamic glowing exhaust flames & particles (sparks, smoke, nitro trail)
        renderParticles()

        // 7. Throttled HUD update to Compose (~30 Hz + immediate on phase change)
        hudEmitAccum += dt
        if (hudEmitAccum >= 0.032f || world.phase != lastPhase) {
            hudEmitAccum = 0f
            lastPhase = world.phase
            onHudUpdate(world.buildHudSnapshot())
        }
    }

    private fun updateCamera(dt: Float) {
        val isPortrait = aspect < 0.85f
        val baseFov = when (world.cameraMode) {
            CameraMode.CHASE -> if (isPortrait) 64f else 56f
            CameraMode.LOW -> if (isPortrait) 70f else 62f
            CameraMode.HIGH -> if (isPortrait) 62f else 54f
        }
        val fovBoost = (world.playerSpeed / GameWorld.MAX_NORMAL_SPEED) * 8f +
            (if (world.nitroActive) 10f else 0f)
        val targetFov = baseFov + fovBoost
        currentFov += (targetFov - currentFov) * (dt * 6.5f).coerceIn(0f, 1f)
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspect, 0.4f, 320f)

        val targetCamX: Float
        val targetCamY: Float
        val targetCamZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float

        if (world.phase == GamePhase.MENU) {
            // Sweeping cinematic showcase camera orbiting gently behind the cruising sports car
            val sweep = sin(world.worldTime * 0.42f)
            targetCamX = world.playerX + sweep * (if (isPortrait) 2.2f else 3.4f)
            targetCamY = if (isPortrait) 2.45f else 2.05f
            targetCamZ = if (isPortrait) -7.4f else -6.2f
            lookX = world.playerX * 0.85f
            lookY = 0.85f
            lookZ = 10f
        } else {
            val nitroPull = if (world.nitroActive) -1.05f else 0f
            when (world.cameraMode) {
                CameraMode.CHASE -> {
                    targetCamX = world.playerX * 0.82f
                    targetCamY = if (isPortrait) 3.45f else 2.85f
                    targetCamZ = (if (isPortrait) -8.4f else -7.1f) + nitroPull
                    lookX = world.playerX * 0.92f
                    lookY = 1.05f
                    lookZ = 22f
                }
                CameraMode.LOW -> {
                    targetCamX = world.playerX * 0.92f
                    targetCamY = 1.68f
                    targetCamZ = (if (isPortrait) -6.8f else -5.7f) + nitroPull * 0.6f
                    lookX = world.playerX * 0.96f
                    lookY = 0.95f
                    lookZ = 28f
                }
                CameraMode.HIGH -> {
                    targetCamX = world.playerX * 0.72f
                    targetCamY = if (isPortrait) 6.2f else 5.0f
                    targetCamZ = (if (isPortrait) -11.2f else -9.5f) + nitroPull
                    lookX = world.playerX * 0.80f
                    lookY = 0.5f
                    lookZ = 20f
                }
            }
        }

        val followRate = (dt * 8.5f).coerceIn(0f, 1f)
        camX += (targetCamX - camX) * followRate
        camY += (targetCamY - camY) * followRate
        camZ += (targetCamZ - camZ) * followRate

        // Micro camera shake during nitro boost & big impacts
        var sx = 0f
        var sy = 0f
        if (world.cameraShake > 0.01f || world.nitroActive) {
            val amt = world.cameraShake * 0.34f + (if (world.nitroActive) 0.045f else 0f)
            sx = (Random.nextFloat() - 0.5f) * amt
            sy = (Random.nextFloat() - 0.5f) * amt * 0.75f
        }

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX + sx, camY + sy, camZ,
            lookX, lookY, lookZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    private fun renderSkyDome() {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(skyShader.program)
        GLES20.glUniform1f(skyShader.uTime, world.worldTime)
        GLES20.glUniform1f(skyShader.uAspect, aspect)
        skyQuadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(skyShader.aPos)
        GLES20.glVertexAttribPointer(skyShader.aPos, 3, GLES20.GL_FLOAT, false, 0, skyQuadBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun renderHighwayAndCity() {
        GLES20.glUseProgram(texShader.program)
        GLES20.glUniform3f(texShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(texShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES20.glUniform3f(texShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(texShader.uTex, 0)

        // Scrolling Asphalt Road (UV scroll matches world distance!)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(texShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(texShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(texShader.uTint, 1f, 1f, 1f)
        GLES20.glUniform1f(texShader.uEmissiveBoost, 0.04f)
        val roadV = (world.roadScrollZ * 0.081f) % 1f
        GLES20.glUniform2f(texShader.uUvOffset, 0f, roadV)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.roadTex)
        meshes.roadQuad.bindAndDraw(texShader.aPos, texShader.aNormal, texShader.aUv)

        // Red/White racing curbs along highway shoulders
        GLES20.glUniform2f(texShader.uUvOffset, 0f, (world.roadScrollZ * 0.162f) % 1f)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.curbTex)
        meshes.curbLeft.bindAndDraw(texShader.aPos, texShader.aNormal, texShader.aUv)
        meshes.curbRight.bindAndDraw(texShader.aPos, texShader.aNormal, texShader.aUv)

        // Raised concrete sidewalks flanking the highway
        GLES20.glUniform2f(texShader.uUvOffset, 0f, (world.roadScrollZ * 0.155f) % 1f)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.sidewalkTex)
        meshes.sidewalkLeft.bindAndDraw(texShader.aPos, texShader.aNormal, texShader.aUv)
        meshes.sidewalkRight.bindAndDraw(texShader.aPos, texShader.aNormal, texShader.aUv)

        // City Skyscrapers (textured glass towers with warm/cool lit windows)
        GLES20.glUniform2f(texShader.uUvOffset, 0f, 0f)
        GLES20.glUniform1f(texShader.uEmissiveBoost, 0.28f)
        for (i in world.buildings.indices) {
            val b = world.buildings[i]
            if (b.z > GameWorld.WORLD_DRAW_DISTANCE + 25f) continue
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.buildingTex[b.styleIndex])
            GLES20.glUniform3f(texShader.uTint, b.tintR, b.tintG, b.tintB)

            drawTransformedTexMesh(meshes.unitBox, b.x, 0f, b.z, b.width, b.height, b.depth)
            if (b.hasPodium) {
                drawTransformedTexMesh(
                    meshes.unitBox,
                    b.x, 0f, b.z,
                    b.width * 1.15f, 4.8f, b.depth * 1.12f
                )
            }
        }

        // Overhead highway gantry signs every 90m
        val gantrySpacing = 90f
        val gantryScroll = world.roadScrollZ % gantrySpacing
        for (k in 0..2) {
            val gz = 35f + k * gantrySpacing - gantryScroll
            if (gz < -15f || gz > GameWorld.WORLD_DRAW_DISTANCE) continue
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.gantrySignTex)
            GLES20.glUniform3f(texShader.uTint, 1f, 1f, 1f)
            GLES20.glUniform1f(texShader.uEmissiveBoost, 0.42f)
            drawTransformedTexMesh(meshes.gantrySign, 0f, 0f, gz, 1f, 1f, 1f)
        }

        // Metallic guardrails, arched streetlamps, gantry frames, skyscraper spires, and urban trees
        GLES20.glUseProgram(carShader.program)
        GLES20.glUniform3f(carShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(carShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES20.glUniform3f(carShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])

        // Guardrail segments scrolling smoothly
        val railSpacing = 14f
        val railScroll = world.roadScrollZ % railSpacing
        for (k in -1..16) {
            val rz = k * railSpacing - railScroll
            drawLitMesh(meshes.guardrail, -GameWorld.ROAD_HALF_WIDTH - 0.85f, 0f, rz, 0f, 0f, 0f, 0.62f, 0.66f, 0.72f, 38f, 0.35f, 0f)
            drawLitMesh(meshes.guardrail, GameWorld.ROAD_HALF_WIDTH + 0.85f, 0f, rz, 0f, 0f, 0f, 0.62f, 0.66f, 0.72f, 38f, 0.35f, 0f)
        }

        // Twin arched highway streetlamps every 26m
        val lampSpacing = 26f
        val lampScroll = world.roadScrollZ % lampSpacing
        for (k in 0..8) {
            val lz = k * lampSpacing - lampScroll
            if (lz < -12f || lz > GameWorld.WORLD_DRAW_DISTANCE) continue
            // Left pole (arm extends +X)
            drawLitMesh(meshes.lampPost, -GameWorld.ROAD_HALF_WIDTH - 1.35f, 0f, lz, 0f, 0f, 0f, 0.30f, 0.34f, 0.42f, 40f, 0.28f, 0f)
            drawLitMesh(meshes.lampBulb, -GameWorld.ROAD_HALF_WIDTH - 1.35f, 0f, lz, 0f, 0f, 0f, 1.0f, 0.88f, 0.58f, 10f, 0.1f, 0.95f)
            // Right pole rotated 180° (arm extends -X)
            drawLitMesh(meshes.lampPost, GameWorld.ROAD_HALF_WIDTH + 1.35f, 0f, lz, 0f, 180f, 0f, 0.30f, 0.34f, 0.42f, 40f, 0.28f, 0f)
            drawLitMesh(meshes.lampBulb, GameWorld.ROAD_HALF_WIDTH + 1.35f, 0f, lz, 0f, 180f, 0f, 1.0f, 0.88f, 0.58f, 10f, 0.1f, 0.95f)
        }

        // Gantry steel support trusses
        for (k in 0..2) {
            val gz = 35f + k * gantrySpacing - gantryScroll
            if (gz < -15f || gz > GameWorld.WORLD_DRAW_DISTANCE) continue
            drawLitMesh(meshes.gantryFrame, 0f, 0f, gz, 0f, 0f, 0f, 0.28f, 0.32f, 0.38f, 32f, 0.25f, 0f)
        }

        // Rooftop spires, aviation warning beacons, and sidewalk urban trees
        val beaconPulse = if (sin(world.worldTime * 4.5f) > 0.25f) 1.0f else 0.22f
        for (i in world.buildings.indices) {
            val b = world.buildings[i]
            if (b.z < -20f || b.z > GameWorld.WORLD_DRAW_DISTANCE + 20f) continue
            if (b.hasSpire) {
                drawScaledLitMesh(meshes.unitBox, b.x, b.height, b.z, 0.55f, 8.5f, 0.55f, 0.52f, 0.56f, 0.65f, 45f, 0.3f, 0f)
            }
            if (b.hasBeacon) {
                val by = if (b.hasSpire) b.height + 8.6f else b.height + 0.6f
                drawScaledLitMesh(meshes.unitBox, b.x, by, b.z, 0.95f, 0.95f, 0.95f, 1.0f, 0.18f, 0.18f, 8f, 0.05f, beaconPulse)
            }
            if (b.hasTreeFront) {
                val side = if (b.x < 0f) -1f else 1f
                val tx = side * (GameWorld.ROAD_HALF_WIDTH + 3.85f)
                val tz = b.z + b.treeOffsetZ
                drawLitMesh(meshes.treeTrunk, tx, 0f, tz, 0f, 0f, 0f, 0.36f, 0.24f, 0.16f, 8f, 0.05f, 0f)
                drawLitMesh(meshes.treeFoliage, tx, 0f, tz, 0f, 0f, 0f, 0.15f, 0.44f, 0.24f, 10f, 0.06f, 0f)
            }
        }
    }

    private fun renderGroundEffects() {
        GLES20.glUseProgram(spriteShader.program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(spriteShader.uTex, 0)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)

        // Normal alpha blend for soft dark contact shadows
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.shadowTex)

        // Player car contact shadow
        drawSpriteFlat(world.playerX, 0.03f, 0f, 3.05f, 6.2f, 0f, 0f, 0f, 0.78f)

        // Traffic & obstacle shadows
        for (i in world.traffic.indices) {
            val car = world.traffic[i]
            drawSpriteFlat(car.x, 0.03f, car.z, car.kind.width * 1.48f, car.kind.length * 1.28f, 0f, 0f, 0f, 0.72f)
        }
        for (i in world.obstacles.indices) {
            val obs = world.obstacles[i]
            drawSpriteFlat(obs.x, 0.03f, obs.z, obs.kind.width * 1.35f, obs.kind.length * 1.85f, 0f, 0f, 0f, 0.62f)
        }

        // Additive glow blend for warm streetlamp road pools, headlights, & taillight spill
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.glowTex)

        // Player headlight road projection cones
        drawSpriteFlat(world.playerX - 0.70f, 0.045f, 6.2f, 3.4f, 10.5f, 1.0f, 0.94f, 0.78f, 0.30f)
        drawSpriteFlat(world.playerX + 0.70f, 0.045f, 6.2f, 3.4f, 10.5f, 1.0f, 0.94f, 0.78f, 0.30f)

        // Rear crimson taillight / brake glow pool on asphalt
        val brakeAlpha = if (world.isBraking) 0.56f else 0.22f
        drawSpriteFlat(world.playerX, 0.04f, -2.9f, 2.8f, 2.6f, 1.0f, 0.08f, 0.14f, brakeAlpha)

        // Nitro cyan underglow spill on asphalt during boost!
        if (world.nitroActive) {
            val pulse = 0.42f + 0.18f * abs(sin(world.worldTime * 28f))
            drawSpriteFlat(world.playerX, 0.048f, -3.2f, 2.9f, 4.8f, 0.05f, 0.85f, 1.0f, pulse)
        }

        // Warm golden streetlamp pools across highway shoulders
        val lampSpacing = 26f
        val lampScroll = world.roadScrollZ % lampSpacing
        for (k in 0..7) {
            val lz = k * lampSpacing - lampScroll
            if (lz < -10f || lz > 180f) continue
            drawSpriteFlat(-GameWorld.ROAD_HALF_WIDTH + 1.8f, 0.036f, lz, 8.8f, 10.5f, 1.0f, 0.74f, 0.36f, 0.19f)
            drawSpriteFlat(GameWorld.ROAD_HALF_WIDTH - 1.8f, 0.036f, lz, 8.8f, 10.5f, 1.0f, 0.74f, 0.36f, 0.19f)
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun renderTraffic() {
        GLES20.glUseProgram(carShader.program)
        GLES20.glUniform3f(carShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(carShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES20.glUniform3f(carShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])

        for (i in world.traffic.indices) {
            val car = world.traffic[i]
            if (car.z < -20f || car.z > GameWorld.WORLD_DRAW_DISTANCE + 15f) continue
            val m = meshes.trafficByKind[car.kind] ?: continue
            // Metallic car paint
            drawLitMesh(m.body, car.x, 0f, car.z, 0f, 0f, 0f, car.r, car.g, car.b, 80f, 0.45f, 0.02f)
            // Reflective dark tinted glass
            drawLitMesh(m.glass, car.x, 0f, car.z, 0f, 0f, 0f, 0.07f, 0.10f, 0.16f, 128f, 0.85f, 0.02f)
            // Dark trim & bumpers
            drawLitMesh(m.darkTrim, car.x, 0f, car.z, 0f, 0f, 0f, 0.09f, 0.10f, 0.12f, 18f, 0.10f, 0f)
            // Rubber wheels
            drawLitMesh(m.wheels, car.x, 0f, car.z, 0f, 0f, 0f, 0.08f, 0.08f, 0.09f, 14f, 0.08f, 0f)
            // Glowing headlights & crisp red taillights
            drawLitMesh(m.headlights, car.x, 0f, car.z, 0f, 0f, 0f, 1.0f, 0.96f, 0.82f, 16f, 0.1f, 0.95f)
            drawLitMesh(m.taillights, car.x, 0f, car.z, 0f, 0f, 0f, 1.0f, 0.12f, 0.16f, 16f, 0.1f, 1.0f)
        }
    }

    private fun renderObstacles() {
        val flash = if (sin(world.worldTime * 8f) > 0f) 1.0f else 0.15f
        for (i in world.obstacles.indices) {
            val obs = world.obstacles[i]
            if (obs.z < -18f || obs.z > GameWorld.WORLD_DRAW_DISTANCE + 10f) continue
            when (obs.kind) {
                ObstacleKind.BARRICADE -> {
                    GLES20.glUseProgram(texShader.program)
                    GLES20.glUniform3f(texShader.uCameraPos, camX, camY, camZ)
                    GLES20.glUniform3f(texShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
                    GLES20.glUniform3f(texShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])
                    GLES20.glUniform2f(texShader.uUvOffset, 0f, 0f)
                    GLES20.glUniform3f(texShader.uTint, 1f, 1f, 1f)
                    GLES20.glUniform1f(texShader.uEmissiveBoost, 0.25f)
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.barricadeTex)
                    drawTransformedTexMesh(meshes.barricadeBoard, obs.x, 0f, obs.z, 1f, 1f, 1f)

                    GLES20.glUseProgram(carShader.program)
                    GLES20.glUniform3f(carShader.uCameraPos, camX, camY, camZ)
                    GLES20.glUniform3f(carShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
                    GLES20.glUniform3f(carShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])
                    drawLitMesh(meshes.barricadeLegs, obs.x, 0f, obs.z, 0f, 0f, 0f, 0.22f, 0.24f, 0.28f, 18f, 0.1f, 0f)
                    // Flashing amber warning beacons atop barricade
                    drawScaledLitMesh(meshes.unitBox, obs.x - 0.96f, 1.08f, obs.z, 0.22f, 0.22f, 0.22f, 1.0f, 0.65f, 0.05f, 12f, 0.1f, flash)
                    drawScaledLitMesh(meshes.unitBox, obs.x + 0.96f, 1.08f, obs.z, 0.22f, 0.22f, 0.22f, 1.0f, 0.65f, 0.05f, 12f, 0.1f, flash)
                }
                ObstacleKind.CONES -> {
                    GLES20.glUseProgram(carShader.program)
                    GLES20.glUniform3f(carShader.uCameraPos, camX, camY, camZ)
                    GLES20.glUniform3f(carShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
                    GLES20.glUniform3f(carShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])
                    drawLitMesh(meshes.coneBody, obs.x, 0f, obs.z, 0f, 0f, 0f, 1.0f, 0.36f, 0.04f, 24f, 0.18f, 0.22f)
                    drawLitMesh(meshes.coneBase, obs.x, 0f, obs.z, 0f, 0f, 0f, 0.12f, 0.12f, 0.14f, 10f, 0.05f, 0f)
                }
                ObstacleKind.JERSEY_BARRIER -> {
                    GLES20.glUseProgram(carShader.program)
                    GLES20.glUniform3f(carShader.uCameraPos, camX, camY, camZ)
                    GLES20.glUniform3f(carShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
                    GLES20.glUniform3f(carShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])
                    drawLitMesh(meshes.jerseyBarrier, obs.x, 0f, obs.z, 0f, 0f, 0f, 0.68f, 0.70f, 0.73f, 8f, 0.04f, 0f)
                    drawScaledLitMesh(meshes.unitBox, obs.x, 0.90f, obs.z, 2.25f, 0.14f, 0.45f, 1.0f, 0.72f, 0.06f, 16f, 0.1f, 0.45f * flash)
                }
            }
        }
    }

    private fun renderNitroPickups() {
        GLES20.glUseProgram(carShader.program)
        GLES20.glUniform3f(carShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(carShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES20.glUniform3f(carShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])

        for (i in world.pickups.indices) {
            val p = world.pickups[i]
            if (p.collected || p.z < -15f || p.z > GameWorld.WORLD_DRAW_DISTANCE) continue
            val bobY = sin(p.phase) * 0.22f
            val rotDeg = p.phase * 57.3f
            drawLitMesh(meshes.nitroCanister, p.x, bobY, p.z, 0f, rotDeg, 18f, 0.02f, 0.92f, 1.0f, 96f, 0.7f, 0.85f)
            drawLitMesh(meshes.nitroRing, p.x, bobY, p.z, 0f, -rotDeg * 1.4f, 0f, 0.28f, 0.95f, 1.0f, 20f, 0.4f, 1.0f)
        }
    }

    private fun renderHeroSportsCar() {
        val m = meshes.heroCar
        val paint = world.playerPaint
        val rollDeg = Math.toDegrees(world.bodyRollRad.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(world.bodyPitchRad.toDouble()).toFloat()
        val yawDeg = world.steerVisual * 5.2f // +Y rotation swings +Z nose toward +X (screen left)
        val py = world.suspensionBounce

        // Build shared hero chassis transform
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, world.playerX, py, 0f)
        Matrix.rotateM(tempMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(tempMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(tempMatrix, 0, rollDeg, 0f, 0f, 1f)

        GLES20.glUseProgram(carShader.program)
        GLES20.glUniform3f(carShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(carShader.uSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES20.glUniform3f(carShader.uFogColor, fogColor[0], fogColor[1], fogColor[2])

        // 1. Glossy metallic painted body with clearcoat reflections
        drawCarPart(m.bodyPaint, tempMatrix, paint.r, paint.g, paint.b, 108f, 0.62f, 0.05f, 1f)
        // 2. Carbon-fiber trim / splitter / diffuser / wing pylons
        drawCarPart(m.darkTrim, tempMatrix, 0.08f, 0.09f, 0.12f, 26f, 0.16f, 0f, 1f)
        // 3. Tinted reflective sky-gloss greenhouse windows
        drawCarPart(m.glass, tempMatrix, 0.06f, 0.10f, 0.17f, 140f, 0.90f, 0.02f, 1f)
        // 4. Chrome quad exhaust tips & emblem
        drawCarPart(m.alloyAccent, tempMatrix, 0.80f, 0.85f, 0.92f, 120f, 0.78f, 0.06f, 1f)
        // 5. Crisp LED headlights
        drawCarPart(m.headlights, tempMatrix, 1.0f, 0.98f, 0.90f, 20f, 0.2f, 1.0f, 1f)
        // 6. Full-width LED taillight bar (flares super bright when braking!)
        val brakeBoost = if (world.isBraking) 1.65f else 0.72f
        drawCarPart(m.taillights, tempMatrix, 1.0f, 0.06f, 0.12f, 16f, 0.1f, brakeBoost, 1f)

        // 7. Four spinning wheels (front wheels visually turn left/right as player steers!)
        val spinDeg = Math.toDegrees(world.wheelAngle.toDouble()).toFloat() % 360f
        val steerWheelDeg = world.steerVisual * 22f
        for (wc in wheelCoords) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, world.playerX, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, wc[0], wc[1], wc[2])
            if (wc[3] > 0.5f) {
                Matrix.rotateM(modelMatrix, 0, steerWheelDeg, 0f, 1f, 0f)
            }
            // Caliper stays non-spinning
            drawCarPart(m.brakeCaliper, modelMatrix, paint.accentR, paint.accentG, paint.accentB, 42f, 0.25f, 0.25f, 1f)
            // Spin tire + alloy spokes
            Matrix.rotateM(modelMatrix, 0, spinDeg, 1f, 0f, 0f)
            drawCarPart(m.wheelTire, modelMatrix, 0.07f, 0.075f, 0.085f, 14f, 0.06f, 0f, 1f)
            drawCarPart(m.wheelRim, modelMatrix, 0.76f, 0.81f, 0.88f, 110f, 0.72f, 0.04f, 1f)
        }

        // 8. Twin additive Nitro plasma flame cones shooting out of exhausts!
        if (world.nitroActive) {
            val flicker = 0.86f + 0.34f * abs(sin(world.worldTime * 42f))
            Matrix.scaleM(tempMatrix, 0, 1f, 1f, 1f)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            GLES20.glDepthMask(false)
            GLES20.glDisable(GLES20.GL_CULL_FACE)

            // Stretch flame along Z using pivot at exhaust (-2.30)
            System.arraycopy(tempMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, -2.30f)
            Matrix.scaleM(modelMatrix, 0, 1f, 1f, flicker)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, 2.30f)
            drawCarPart(m.nitroFlameOuter, modelMatrix, 0.04f, 0.65f, 1.0f, 10f, 0f, 1.8f, 0.82f)
            drawCarPart(m.nitroFlameCore, modelMatrix, 0.85f, 0.98f, 1.0f, 10f, 0f, 2.2f, 0.95f)

            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
    }

    private fun renderParticles() {
        if (world.particles.isEmpty()) return
        GLES20.glUseProgram(spriteShader.program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(spriteShader.uTex, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.glowTex)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        for (i in world.particles.indices) {
            val p = world.particles[i]
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            val s = p.size * (0.45f + (1f - t) * 1.15f)
            if (p.additive) {
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            } else {
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.scaleM(modelMatrix, 0, s, s, 1f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(spriteShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(spriteShader.uColor, p.r, p.g, p.b, t * if (p.additive) 0.92f else 0.55f)
            meshes.particleQuad.bindAndDraw(spriteShader.aPos, -1, spriteShader.aUv)
        }

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawTransformedTexMesh(mesh: GlMesh, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(texShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(texShader.uModel, 1, false, modelMatrix, 0)
        mesh.bindAndDraw(texShader.aPos, texShader.aNormal, texShader.aUv)
    }

    private fun drawLitMesh(
        mesh: GlMesh,
        x: Float, y: Float, z: Float,
        rotX: Float, rotY: Float, rotZ: Float,
        r: Float, g: Float, b: Float,
        shininess: Float, reflectivity: Float, emissive: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        drawCarPart(mesh, modelMatrix, r, g, b, shininess, reflectivity, emissive, 1f)
    }

    private fun drawScaledLitMesh(
        mesh: GlMesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        shininess: Float, reflectivity: Float, emissive: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawCarPart(mesh, modelMatrix, r, g, b, shininess, reflectivity, emissive, 1f)
    }

    private fun drawCarPart(
        mesh: GlMesh,
        mat: FloatArray,
        r: Float, g: Float, b: Float,
        shininess: Float, reflectivity: Float, emissive: Float, alpha: Float,
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, mat, 0)
        GLES20.glUniformMatrix4fv(carShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(carShader.uModel, 1, false, mat, 0)
        GLES20.glUniform3f(carShader.uBaseColor, r, g, b)
        GLES20.glUniform4f(carShader.uParams, shininess, reflectivity, emissive, alpha)
        mesh.bindAndDraw(carShader.aPos, carShader.aNormal, -1)
    }

    private fun drawSpriteFlat(
        x: Float, y: Float, z: Float,
        width: Float, length: Float,
        r: Float, g: Float, b: Float, alpha: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, width, 1f, length)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(spriteShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(spriteShader.uColor, r, g, b, alpha)
        meshes.unitFlatQuad.bindAndDraw(spriteShader.aPos, -1, spriteShader.aUv)
    }
}
