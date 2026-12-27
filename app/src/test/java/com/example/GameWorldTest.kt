package com.example

import com.example.game.ControlInput
import com.example.game.GamePhase
import com.example.game.GameWorld
import com.example.game.ObstacleEntity
import com.example.game.ObstacleKind
import com.example.game.TrafficEntity
import com.example.game.TrafficKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameWorldTest {

    @Test
    fun accelerationBrakingAndSteeringStayWithinRoadBounds() {
        val world = GameWorld(Random(1))
        world.startNewRace()
        assertEquals(GamePhase.PLAYING, world.phase)
        val initialSpeed = world.playerSpeed

        val gas = ControlInput(gas = true)
        repeat(40) { world.step(0.03f, gas) }
        assertTrue("Expected speed to increase on gas", world.playerSpeed > initialSpeed + 10f)
        assertTrue("Expected score to grow while driving", world.score > 10f)

        val peakSpeed = world.playerSpeed
        val brake = ControlInput(brake = true)
        repeat(20) { world.step(0.03f, brake) }
        assertTrue("Expected braking to slow the car", world.playerSpeed < peakSpeed - 10f)
        assertTrue("Expected braking light state", world.isBraking)

        val left = ControlInput(steerLeft = true, gas = true)
        repeat(80) { world.step(0.03f, left) }
        assertTrue("Car must clamp inside left guardrail", world.playerX >= -GameWorld.CAR_MAX_X - 0.001f)

        val right = ControlInput(steerRight = true, gas = true)
        repeat(120) { world.step(0.03f, right) }
        assertTrue("Car must clamp inside right guardrail", world.playerX <= GameWorld.CAR_MAX_X + 0.001f)
    }

    @Test
    fun nitroBoostIncreasesTopSpeedAndDrainsGauge() {
        val world = GameWorld(Random(2))
        world.startNewRace()
        val input = ControlInput(gas = true, nitro = true)
        repeat(40) { world.step(0.03f, input) }
        assertTrue("Nitro should be active", world.nitroActive)
        assertTrue("Nitro gauge should drain while boosting", world.nitro < 0.85f)
        assertTrue("Nitro should exceed normal cruising speed", world.playerSpeed > 40f)
    }

    @Test
    fun collisionsReduceHealthAndTriggerGameOverAndRestartResets() {
        val world = GameWorld(Random(3))
        world.startNewRace()
        world.traffic.clear()
        world.obstacles.clear()

        // Hit 1
        world.obstacles.add(ObstacleEntity(id = 999, x = world.playerX, z = 0.5f, kind = ObstacleKind.BARRICADE, lane = 1))
        world.step(0.02f, ControlInput(gas = true))
        assertEquals(2, world.health)
        assertEquals(GamePhase.PLAYING, world.phase)

        // Wait out invulnerability window
        repeat(60) { world.step(0.03f, ControlInput(gas = true)) }

        // Hit 2
        world.obstacles.add(ObstacleEntity(id = 1000, x = world.playerX, z = 0.2f, kind = ObstacleKind.JERSEY_BARRIER, lane = 1))
        world.step(0.02f, ControlInput(gas = true))
        assertEquals(1, world.health)

        repeat(60) { world.step(0.03f, ControlInput(gas = true)) }

        // Hit 3 -> Game Over
        world.traffic.add(
            TrafficEntity(id = 1001, x = world.playerX, z = 0.1f, speed = 10f, kind = TrafficKind.SEDAN, lane = 1, r = 1f, g = 0f, b = 0f)
        )
        world.step(0.02f, ControlInput(gas = true))
        assertEquals(0, world.health)
        assertEquals(GamePhase.GAME_OVER, world.phase)

        // Restart cleanly resets health, score, and phase
        world.startNewRace()
        assertEquals(GamePhase.PLAYING, world.phase)
        assertEquals(GameWorld.MAX_HEALTH, world.health)
        assertEquals(0L, world.score.toLong())
        assertEquals(1f, world.nitro, 0.001f)
    }
}
