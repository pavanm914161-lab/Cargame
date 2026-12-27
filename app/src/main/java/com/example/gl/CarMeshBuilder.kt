package com.example.gl

import com.example.game.GameWorld
import com.example.game.TrafficKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class SportsCarMeshes(
    val bodyPaint: GlMesh,
    val darkTrim: GlMesh,
    val glass: GlMesh,
    val alloyAccent: GlMesh,
    val headlights: GlMesh,
    val taillights: GlMesh,
    val nitroFlameOuter: GlMesh,
    val nitroFlameCore: GlMesh,
    val wheelTire: GlMesh,
    val wheelRim: GlMesh,
    val brakeCaliper: GlMesh,
)

class TrafficCarMeshes(
    val body: GlMesh,
    val glass: GlMesh,
    val darkTrim: GlMesh,
    val headlights: GlMesh,
    val taillights: GlMesh,
    val wheels: GlMesh,
)

class SceneMeshes(
    val heroCar: SportsCarMeshes,
    val trafficByKind: Map<TrafficKind, TrafficCarMeshes>,
    val roadQuad: GlMesh,
    val curbLeft: GlMesh,
    val curbRight: GlMesh,
    val sidewalkLeft: GlMesh,
    val sidewalkRight: GlMesh,
    val guardrail: GlMesh,
    val lampPost: GlMesh,
    val lampBulb: GlMesh,
    val gantryFrame: GlMesh,
    val gantrySign: GlMesh,
    val unitBox: GlMesh,
    val treeTrunk: GlMesh,
    val treeFoliage: GlMesh,
    val barricadeBoard: GlMesh,
    val barricadeLegs: GlMesh,
    val coneBody: GlMesh,
    val coneBase: GlMesh,
    val jerseyBarrier: GlMesh,
    val nitroCanister: GlMesh,
    val nitroRing: GlMesh,
    val unitFlatQuad: GlMesh,
    val particleQuad: GlMesh,
)

object CarMeshBuilder {

    fun buildAll(): SceneMeshes {
        return SceneMeshes(
            heroCar = buildHeroSportsCar(),
            trafficByKind = mapOf(
                TrafficKind.SEDAN to buildTrafficSedan(),
                TrafficKind.SUV to buildTrafficSuv(),
                TrafficKind.COUPE to buildTrafficCoupe(),
                TrafficKind.VAN to buildTrafficVan(),
            ),
            roadQuad = buildRoadStrip(),
            curbLeft = buildCurbStrip(-GameWorld.ROAD_HALF_WIDTH - 0.35f),
            curbRight = buildCurbStrip(GameWorld.ROAD_HALF_WIDTH + 0.35f),
            sidewalkLeft = buildSidewalkStrip(-GameWorld.ROAD_HALF_WIDTH - 3.6f),
            sidewalkRight = buildSidewalkStrip(GameWorld.ROAD_HALF_WIDTH + 3.6f),
            guardrail = buildGuardrailSegment(),
            lampPost = buildStreetLampPost(),
            lampBulb = buildStreetLampBulb(),
            gantryFrame = buildGantryFrame(),
            gantrySign = buildGantrySignQuad(),
            unitBox = MeshBuilder().apply { addBox(0f, 0.5f, 0f, 1f, 1f, 1f, 1f, 2f, skipBottom = true) }.build(),
            treeTrunk = MeshBuilder().apply { addFrustumY(0f, 0f, 0f, 2.3f, 0.22f, 0.14f, 8) }.build(),
            treeFoliage = buildUrbanTreeFoliage(),
            barricadeBoard = buildBarricadeBoard(),
            barricadeLegs = buildBarricadeLegs(),
            coneBody = buildConesCluster(),
            coneBase = buildConesBases(),
            jerseyBarrier = buildJerseyBarrier(),
            nitroCanister = buildNitroCanister(),
            nitroRing = buildNitroRing(),
            unitFlatQuad = MeshBuilder().apply { addFlatQuadY(-0.5f, 0.5f, -0.5f, 0.5f, 0f) }.build(),
            particleQuad = MeshBuilder().apply { addQuadFacingNegZ(0.5f, 0.5f) }.build(),
        )
    }

    /**
     * Builds a sleek widebody mid-engine exotic sports car with smooth sculpted haunches,
     * aggressive front splitter, fastback cabin, rear aero wing, diffuser, quad exhausts,
     * full-width LED tailbar, multi-spoke wheels, and glowing twin nitro flames.
     */
    private fun buildHeroSportsCar(): SportsCarMeshes {
        val body = MeshBuilder()
        val trim = MeshBuilder()
        val glass = MeshBuilder()
        val alloy = MeshBuilder()
        val head = MeshBuilder()
        val tail = MeshBuilder()
        val flameOut = MeshBuilder()
        val flameCore = MeshBuilder()
        val tire = MeshBuilder()
        val rim = MeshBuilder()
        val caliper = MeshBuilder()

        // --- Sculpted lower widebody chassis ---
        // Center monocoque belly
        body.addTaperedBox(
            cx = 0f, z0 = -2.18f, z1 = 2.22f,
            yBot = 0.20f, yTop = 0.62f,
            wBotFront = 1.72f, wBotBack = 1.88f,
            wTopFront = 1.80f, wTopBack = 1.98f,
            zTopFront = 2.08f, zTopBack = -2.12f,
        )
        // Low sloping aerodynamic nosecone & front hood
        body.addTaperedBox(
            cx = 0f, z0 = 0.58f, z1 = 2.26f,
            yBot = 0.44f, yTop = 0.78f,
            wBotFront = 1.66f, wBotBack = 1.92f,
            wTopFront = 1.48f, wTopBack = 1.78f,
            zTopFront = 2.02f, zTopBack = 0.62f,
        )
        // Sculpted flared rear deck & engine cover
        body.addTaperedBox(
            cx = 0f, z0 = -2.16f, z1 = -0.35f,
            yBot = 0.54f, yTop = 0.88f,
            wBotFront = 1.98f, wBotBack = 1.94f,
            wTopFront = 1.80f, wTopBack = 1.74f,
            zTopFront = -0.42f, zTopBack = -2.10f,
        )
        // Muscular flared front & rear fenders
        for (side in -1..1 step 2) {
            val sx = side.toFloat()
            // Rear wide haunch
            body.addTaperedBox(
                cx = sx * 0.86f, z0 = -2.05f, z1 = -0.60f,
                yBot = 0.48f, yTop = 0.89f,
                wBotFront = 0.42f, wBotBack = 0.42f,
                wTopFront = 0.30f, wTopBack = 0.32f,
                zTopFront = -0.70f, zTopBack = -1.96f,
            )
            // Front fender arch crest
            body.addTaperedBox(
                cx = sx * 0.82f, z0 = 0.80f, z1 = 2.06f,
                yBot = 0.46f, yTop = 0.81f,
                wBotFront = 0.38f, wBotBack = 0.40f,
                wTopFront = 0.28f, wTopBack = 0.30f,
                zTopFront = 1.92f, zTopBack = 0.88f,
            )
            // Sculpted door & side aero mirror
            body.addBox(sx * 0.90f, 0.56f, 0.08f, 0.22f, 0.30f, 1.50f)
            body.addTaperedBox(
                cx = sx * 1.05f, z0 = 0.46f, z1 = 0.66f,
                yBot = 0.78f, yTop = 0.87f,
                wBotFront = 0.20f, wBotBack = 0.22f,
                wTopFront = 0.16f, wTopBack = 0.18f,
            )
            trim.addBox(sx * 0.96f, 0.77f, 0.56f, 0.16f, 0.05f, 0.09f)

            // Side skirt aero blade & deep intake vent
            trim.addBox(sx * 0.94f, 0.22f, 0.04f, 0.20f, 0.08f, 2.55f)
            trim.addBox(sx * 0.92f, 0.52f, -0.58f, 0.16f, 0.32f, 0.60f)

            // Rear wing endplates (body color accent)
            body.addTaperedBox(
                cx = sx * 0.94f, z0 = -2.26f, z1 = -1.78f,
                yBot = 1.00f, yTop = 1.24f,
                wBotFront = 0.05f, wBotBack = 0.05f,
                wTopFront = 0.04f, wTopBack = 0.04f,
                zTopFront = -1.86f, zTopBack = -2.30f,
            )
            // Dual carbon wing pylons
            trim.addBox(sx * 0.48f, 0.98f, -1.96f, 0.07f, 0.34f, 0.34f)
        }

        // Sleek swept roof arch painted over the cabin
        body.addTaperedBox(
            cx = 0f, z0 = -0.96f, z1 = 0.22f,
            yBot = 1.12f, yTop = 1.21f,
            wBotFront = 1.22f, wBotBack = 1.18f,
            wTopFront = 1.12f, wTopBack = 1.08f,
            zTopFront = 0.14f, zTopBack = -0.82f,
        )

        // Aggressive wide rear GT wing/spoiler airfoil
        body.addTaperedBox(
            cx = 0f, z0 = -2.24f, z1 = -1.82f,
            yBot = 1.11f, yTop = 1.17f,
            wBotFront = 1.92f, wBotBack = 1.92f,
            wTopFront = 1.90f, wTopBack = 1.90f,
            zTopFront = -1.84f, zTopBack = -2.28f,
        )

        // --- Carbon-fiber dark trim (splitter, diffuser, vents, underbody) ---
        trim.addBox(0f, 0.16f, 0.0f, 1.84f, 0.09f, 4.35f) // flat underbody
        trim.addTaperedBox(
            cx = 0f, z0 = 2.00f, z1 = 2.38f,
            yBot = 0.14f, yTop = 0.23f,
            wBotFront = 1.86f, wBotBack = 1.90f,
            wTopFront = 1.82f, wTopBack = 1.86f,
        ) // front splitter lip
        trim.addBox(0f, 0.28f, -2.18f, 1.72f, 0.28f, 0.22f) // rear diffuser housing
        // Vertical rear diffuser aero fins
        for (i in -3..3) {
            trim.addBox(i * 0.21f, 0.24f, -2.24f, 0.04f, 0.22f, 0.24f)
        }
        // Engine deck dark louvers
        for (i in 0..3) {
            trim.addBox(0f, 0.89f - i * 0.02f, -1.05f - i * 0.22f, 0.92f, 0.03f, 0.12f)
        }
        // Rear bumper vent strip above diffuser
        trim.addBox(0f, 0.56f, -2.16f, 1.80f, 0.16f, 0.12f)

        // --- Tinted reflective glass greenhouse ---
        glass.addTaperedBox(
            cx = 0f, z0 = -1.32f, z1 = 0.92f,
            yBot = 0.72f, yTop = 1.15f,
            wBotFront = 1.56f, wBotBack = 1.46f,
            wTopFront = 1.18f, wTopBack = 1.12f,
            zTopFront = 0.18f, zTopBack = -0.88f,
        )

        // --- Quad chrome/alloy exhaust tips ---
        for (side in -1..1 step 2) {
            alloy.addBox(side * 0.42f, 0.34f, -2.26f, 0.13f, 0.11f, 0.18f)
            alloy.addBox(side * 0.59f, 0.34f, -2.26f, 0.11f, 0.10f, 0.18f)
            trim.addBox(side * 0.42f, 0.34f, -2.35f, 0.09f, 0.08f, 0.02f)
            trim.addBox(side * 0.59f, 0.34f, -2.35f, 0.08f, 0.07f, 0.02f)
        }
        // Subtle alloy center rear emblem bar
        alloy.addBox(0f, 0.78f, -2.16f, 0.24f, 0.05f, 0.04f)

        // --- Bright LED headlights (front fascia) ---
        for (side in -1..1 step 2) {
            head.addBox(side * 0.66f, 0.56f, 2.24f, 0.38f, 0.09f, 0.08f)
            head.addBox(side * 0.72f, 0.62f, 2.16f, 0.24f, 0.04f, 0.20f)
        }

        // --- Aggressive full-width LED taillight bar (rear fascia) ---
        tail.addBox(0f, 0.69f, -2.18f, 1.62f, 0.07f, 0.08f)
        for (side in -1..1 step 2) {
            tail.addBox(side * 0.72f, 0.66f, -2.19f, 0.36f, 0.11f, 0.09f)
            // Lower fog/brake reflector accent
            tail.addBox(side * 0.76f, 0.46f, -2.20f, 0.20f, 0.05f, 0.06f)
        }

        // --- Twin dynamic nitro exhaust flames (origin at exhaust exit z = -2.32) ---
        for (side in -1..1 step 2) {
            flameOut.addConeNegZ(side * 0.46f, 0.34f, -2.30f, length = 1.85f, radius = 0.20f, segments = 12)
            flameCore.addConeNegZ(side * 0.46f, 0.34f, -2.30f, length = 1.15f, radius = 0.11f, segments = 10)
        }

        // --- Detailed spinning wheel (centered at origin for per-wheel rotation + front steering) ---
        tire.addCylinderX(0f, 0f, 0f, radius = 0.36f, width = 0.29f, segments = 20)
        rim.addCylinderX(0f, 0f, 0f, radius = 0.245f, width = 0.30f, segments = 14)
        // 5 sculpted twin alloy spokes + center cap protruding slightly
        for (i in 0 until 5) {
            val angle = (i * 2.0 * PI / 5.0).toFloat()
            val cy = cos(angle) * 0.12f
            val cz = sin(angle) * 0.12f
            rim.addBox(0.155f, cy, cz, 0.025f, 0.045f, 0.045f)
            rim.addBox(-0.155f, cy, cz, 0.025f, 0.045f, 0.045f)
        }
        caliper.addBox(0.12f, 0.10f, -0.10f, 0.08f, 0.14f, 0.11f)
        caliper.addBox(-0.12f, 0.10f, -0.10f, 0.08f, 0.14f, 0.11f)

        return SportsCarMeshes(
            bodyPaint = body.build(),
            darkTrim = trim.build(),
            glass = glass.build(),
            alloyAccent = alloy.build(),
            headlights = head.build(),
            taillights = tail.build(),
            nitroFlameOuter = flameOut.build(),
            nitroFlameCore = flameCore.build(),
            wheelTire = tire.build(),
            wheelRim = rim.build(),
            brakeCaliper = caliper.build(),
        )
    }

    private fun buildTrafficSedan(): TrafficCarMeshes = buildGenericTraffic(
        bodyW = 1.84f, bodyL = 4.35f, bodyTopY = 0.84f,
        cabinL = 2.15f, cabinW = 1.48f, cabinTopY = 1.38f,
        cabinZ = -0.12f, wheelBaseZ = 1.36f, wheelTrackX = 0.86f, wheelR = 0.34f,
        isBoxy = false
    )

    private fun buildTrafficSuv(): TrafficCarMeshes = buildGenericTraffic(
        bodyW = 2.00f, bodyL = 4.65f, bodyTopY = 1.02f,
        cabinL = 2.95f, cabinW = 1.72f, cabinTopY = 1.78f,
        cabinZ = -0.35f, wheelBaseZ = 1.45f, wheelTrackX = 0.94f, wheelR = 0.40f,
        isBoxy = true
    )

    private fun buildTrafficCoupe(): TrafficCarMeshes = buildGenericTraffic(
        bodyW = 1.90f, bodyL = 4.25f, bodyTopY = 0.76f,
        cabinL = 1.85f, cabinW = 1.42f, cabinTopY = 1.24f,
        cabinZ = -0.18f, wheelBaseZ = 1.34f, wheelTrackX = 0.88f, wheelR = 0.33f,
        isBoxy = false
    )

    private fun buildTrafficVan(): TrafficCarMeshes = buildGenericTraffic(
        bodyW = 2.08f, bodyL = 5.10f, bodyTopY = 1.28f,
        cabinL = 4.05f, cabinW = 1.94f, cabinTopY = 2.22f,
        cabinZ = -0.32f, wheelBaseZ = 1.62f, wheelTrackX = 0.96f, wheelR = 0.38f,
        isBoxy = true
    )

    private fun buildGenericTraffic(
        bodyW: Float, bodyL: Float, bodyTopY: Float,
        cabinL: Float, cabinW: Float, cabinTopY: Float,
        cabinZ: Float, wheelBaseZ: Float, wheelTrackX: Float, wheelR: Float,
        isBoxy: Boolean,
    ): TrafficCarMeshes {
        val body = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val head = MeshBuilder()
        val tail = MeshBuilder()
        val wheels = MeshBuilder()

        val hz = bodyL * 0.5f
        body.addTaperedBox(
            cx = 0f, z0 = -hz, z1 = hz,
            yBot = wheelR * 0.75f, yTop = bodyTopY,
            wBotFront = bodyW * 0.95f, wBotBack = bodyW,
            wTopFront = bodyW * 0.92f, wTopBack = bodyW * 0.96f,
            zTopFront = hz - 0.14f, zTopBack = -hz + 0.10f,
        )
        // Upper roof/cabin cap
        val topScale = if (isBoxy) 0.92f else 0.76f
        body.addBox(0f, cabinTopY - 0.05f, cabinZ - (if (isBoxy) 0.05f else 0.10f), cabinW * topScale, 0.11f, cabinL * (if (isBoxy) 0.92f else 0.68f))

        // Cabin windows
        glass.addTaperedBox(
            cx = 0f, z0 = cabinZ - cabinL * 0.52f, z1 = cabinZ + cabinL * 0.52f,
            yBot = bodyTopY - 0.06f, yTop = cabinTopY - 0.06f,
            wBotFront = cabinW, wBotBack = cabinW,
            wTopFront = cabinW * topScale, wTopBack = cabinW * topScale,
            zTopFront = cabinZ + cabinL * (if (isBoxy) 0.44f else 0.30f),
            zTopBack = cabinZ - cabinL * (if (isBoxy) 0.46f else 0.36f),
        )

        // Bumpers & underbody
        trim.addBox(0f, wheelR * 0.68f, 0f, bodyW * 0.92f, 0.14f, bodyL * 0.98f)
        trim.addBox(0f, 0.42f, -hz - 0.03f, bodyW * 0.94f, 0.22f, 0.10f)
        trim.addBox(0f, 0.42f, hz + 0.03f, bodyW * 0.92f, 0.20f, 0.10f)

        // Headlights & Taillights
        for (side in -1..1 step 2) {
            head.addBox(side * bodyW * 0.34f, bodyTopY * 0.72f, hz + 0.02f, 0.34f, 0.13f, 0.08f)
            tail.addBox(side * bodyW * 0.34f, bodyTopY * 0.76f, -hz - 0.02f, 0.40f, 0.14f, 0.08f)
            wheels.addCylinderX(side * wheelTrackX, wheelR, wheelBaseZ, wheelR, 0.25f, 14)
            wheels.addCylinderX(side * wheelTrackX, wheelR, -wheelBaseZ, wheelR, 0.25f, 14)
        }

        return TrafficCarMeshes(body.build(), glass.build(), trim.build(), head.build(), tail.build(), wheels.build())
    }

    private fun buildRoadStrip(): GlMesh {
        val m = MeshBuilder()
        val hw = GameWorld.ROAD_HALF_WIDTH
        m.addFlatQuadY(-hw, hw, -32f, GameWorld.WORLD_DRAW_DISTANCE + 20f, 0f, 0f, 1f, 0f, 22f)
        return m.build()
    }

    private fun buildCurbStrip(centerX: Float): GlMesh {
        val m = MeshBuilder()
        m.addBox(centerX, 0.10f, 104f, 0.70f, 0.20f, 272f, 1f, 44f, skipBottom = true)
        return m.build()
    }

    private fun buildSidewalkStrip(centerX: Float): GlMesh {
        val m = MeshBuilder()
        m.addBox(centerX, 0.14f, 104f, 6.2f, 0.28f, 272f, 2f, 42f, skipBottom = true)
        return m.build()
    }

    private fun buildGuardrailSegment(): GlMesh {
        val m = MeshBuilder()
        // Horizontal steel W-beam rail
        m.addBox(0f, 0.72f, 0f, 0.18f, 0.28f, 14.0f)
        // Support posts
        for (i in -1..1) {
            m.addBox(0f, 0.42f, i * 4.6f, 0.16f, 0.84f, 0.16f)
        }
        return m.build()
    }

    private fun buildStreetLampPost(): GlMesh {
        val m = MeshBuilder()
        // Tall slender metallic pole at x = 0 rising to y = 7.4m, curving inward toward +X
        m.addFrustumY(0f, 0f, 0f, 7.2f, 0.18f, 0.10f, 8)
        m.addBox(1.55f, 7.15f, 0f, 3.2f, 0.14f, 0.16f)
        m.addBox(2.9f, 7.05f, 0f, 0.72f, 0.12f, 0.36f)
        return m.build()
    }

    private fun buildStreetLampBulb(): GlMesh {
        val m = MeshBuilder()
        m.addBox(2.9f, 6.96f, 0f, 0.58f, 0.08f, 0.28f)
        return m.build()
    }

    private fun buildGantryFrame(): GlMesh {
        val m = MeshBuilder()
        val span = GameWorld.ROAD_WIDTH + 3.2f
        val halfSpan = span * 0.5f
        m.addBox(-halfSpan, 4.4f, 0f, 0.58f, 8.8f, 0.58f)
        m.addBox(halfSpan, 4.4f, 0f, 0.58f, 8.8f, 0.58f)
        m.addBox(0f, 8.4f, 0f, span + 0.6f, 0.48f, 0.48f)
        m.addBox(0f, 6.8f, 0f, span + 0.6f, 0.32f, 0.38f)
        return m.build()
    }

    private fun buildGantrySignQuad(): GlMesh {
        val m = MeshBuilder()
        // Facing -Z toward the player camera (+X is screen left when looking toward +Z)
        m.addQuadFlat(5.8f, 6.65f, -0.32f, -5.8f, 6.65f, -0.32f, -5.8f, 8.95f, -0.32f, 5.8f, 8.95f, -0.32f, 0f, 1f, 1f, 0f)
        return m.build()
    }

    private fun buildUrbanTreeFoliage(): GlMesh {
        val m = MeshBuilder()
        m.addFrustumY(0f, 1.9f, 0f, 3.8f, 1.35f, 0.65f, 9, capTop = true, capBottom = true)
        m.addFrustumY(0f, 3.2f, 0f, 4.8f, 1.05f, 0.12f, 9, capTop = true)
        return m.build()
    }

    private fun buildBarricadeBoard(): GlMesh {
        val m = MeshBuilder()
        m.addBox(0f, 0.80f, 0f, 2.50f, 0.44f, 0.14f, 2f, 1f)
        m.addBox(0f, 0.34f, 0f, 2.50f, 0.24f, 0.14f, 2f, 1f)
        return m.build()
    }

    private fun buildBarricadeLegs(): GlMesh {
        val m = MeshBuilder()
        m.addBox(-0.98f, 0.56f, 0f, 0.12f, 1.12f, 0.52f)
        m.addBox(0.98f, 0.56f, 0f, 0.12f, 1.12f, 0.52f)
        return m.build()
    }

    private fun buildConesCluster(): GlMesh {
        val m = MeshBuilder()
        val offsets = arrayOf(floatArrayOf(-0.62f, 0.25f), floatArrayOf(0f, -0.25f), floatArrayOf(0.62f, 0.20f))
        for (o in offsets) {
            m.addFrustumY(o[0], 0.08f, o[1], 0.88f, 0.22f, 0.05f, 10, capTop = true)
        }
        return m.build()
    }

    private fun buildConesBases(): GlMesh {
        val m = MeshBuilder()
        val offsets = arrayOf(floatArrayOf(-0.62f, 0.25f), floatArrayOf(0f, -0.25f), floatArrayOf(0.62f, 0.20f))
        for (o in offsets) {
            m.addBox(o[0], 0.045f, o[1], 0.52f, 0.09f, 0.52f)
        }
        return m.build()
    }

    private fun buildJerseyBarrier(): GlMesh {
        val m = MeshBuilder()
        m.addTaperedBox(
            cx = 0f, z0 = -0.45f, z1 = 0.45f,
            yBot = 0f, yTop = 1.02f,
            wBotFront = 2.40f, wBotBack = 2.40f,
            wTopFront = 2.28f, wTopBack = 2.28f,
            zTopFront = 0.20f, zTopBack = -0.20f,
        )
        return m.build()
    }

    private fun buildNitroCanister(): GlMesh {
        val m = MeshBuilder()
        m.addFrustumY(0f, 0.55f, 0f, 1.55f, 0.34f, 0.34f, 14, capTop = true, capBottom = true)
        m.addFrustumY(0f, 1.55f, 0f, 1.78f, 0.26f, 0.14f, 12, capTop = true)
        return m.build()
    }

    private fun buildNitroRing(): GlMesh {
        val m = MeshBuilder()
        val segs = 16
        val r = 0.78f
        val step = (2.0 * PI / segs).toFloat()
        for (i in 0 until segs) {
            val a = i * step
            m.addBox(cos(a) * r, 1.1f + sin(a) * r * 0.25f, sin(a) * r, 0.18f, 0.10f, 0.18f)
        }
        return m.build()
    }
}
