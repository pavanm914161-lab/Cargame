package com.example.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lightweight GPU-ready non-indexed triangle mesh holding position (3), normal (3), and uv (2).
 */
class GlMesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / FLOATS_PER_VERTEX
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    fun bindAndDraw(posHandle: Int, normalHandle: Int, uvHandle: Int) {
        val stride = FLOATS_PER_VERTEX * 4
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)

        if (normalHandle >= 0) {
            buffer.position(3)
            GLES20.glEnableVertexAttribArray(normalHandle)
            GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)
        }

        if (uvHandle >= 0) {
            buffer.position(6)
            GLES20.glEnableVertexAttribArray(uvHandle)
            GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, stride, buffer)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    companion object {
        const val FLOATS_PER_VERTEX = 8
    }
}

class MeshBuilder {
    private val data = ArrayList<Float>(1024)

    fun build(): GlMesh = GlMesh(data.toFloatArray())

    fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(u); data.add(v)
    }

    /** Adds a flat-shaded triangle computing its outward normal from CCW winding. */
    fun addTriFlat(
        x1: Float, y1: Float, z1: Float, u1: Float = 0f, v1: Float = 0f,
        x2: Float, y2: Float, z2: Float, u2: Float = 1f, v2: Float = 0f,
        x3: Float, y3: Float, z3: Float, u3: Float = 0f, v3: Float = 1f,
    ) {
        val ax = x2 - x1; val ay = y2 - y1; val az = z2 - z1
        val bx = x3 - x1; val by = y3 - y1; val bz = z3 - z1
        var nx = ay * bz - az * by
        var ny = az * bx - ax * bz
        var nz = ax * by - ay * bx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) {
            nx /= len; ny /= len; nz /= len
        } else {
            nx = 0f; ny = 1f; nz = 0f
        }
        addVertex(x1, y1, z1, nx, ny, nz, u1, v1)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2)
        addVertex(x3, y3, z3, nx, ny, nz, u3, v3)
    }

    fun addQuadFlat(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        uMin: Float = 0f, vMin: Float = 0f, uMax: Float = 1f, vMax: Float = 1f,
    ) {
        addTriFlat(x1, y1, z1, uMin, vMin, x2, y2, z2, uMax, vMin, x3, y3, z3, uMax, vMax)
        addTriFlat(x1, y1, z1, uMin, vMin, x3, y3, z3, uMax, vMax, x4, y4, z4, uMin, vMax)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        uScale: Float = 1f, vScale: Float = 1f,
        skipBottom: Boolean = false,
        skipTop: Boolean = false,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        // Front (+Z) — outward normal (0, 0, +1)
        addQuadFlat(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, vScale, uScale, 0f)
        // Back (-Z) — outward normal (0, 0, -1)
        addQuadFlat(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, vScale, uScale, 0f)
        // Right (+X) — outward normal (+1, 0, 0)
        addQuadFlat(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, vScale, uScale, 0f)
        // Left (-X) — outward normal (-1, 0, 0)
        addQuadFlat(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, vScale, uScale, 0f)
        // Top (+Y) — outward normal (0, +1, 0)
        if (!skipTop) {
            addQuadFlat(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 0f, uScale, vScale)
        }
        // Bottom (-Y) — outward normal (0, -1, 0)
        if (!skipBottom) {
            addQuadFlat(x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0f, 0f, uScale, vScale)
        }
    }

    /**
     * Adds a tapered box where top rectangle can be narrower/shorter and shifted along Z
     * — great for hoods, cabins, spoilers, fenders, and barriers.
     */
    fun addTaperedBox(
        cx: Float, z0: Float, z1: Float, yBot: Float, yTop: Float,
        wBotFront: Float, wBotBack: Float,
        wTopFront: Float, wTopBack: Float,
        zTopFront: Float = z1, zTopBack: Float = z0,
    ) {
        val bx0f = cx - wBotFront * 0.5f; val bx1f = cx + wBotFront * 0.5f
        val bx0b = cx - wBotBack * 0.5f; val bx1b = cx + wBotBack * 0.5f
        val tx0f = cx - wTopFront * 0.5f; val tx1f = cx + wTopFront * 0.5f
        val tx0b = cx - wTopBack * 0.5f; val tx1b = cx + wTopBack * 0.5f

        // Front (+Z)
        addQuadFlat(bx0f, yBot, z1, bx1f, yBot, z1, tx1f, yTop, zTopFront, tx0f, yTop, zTopFront)
        // Back (-Z)
        addQuadFlat(bx1b, yBot, z0, bx0b, yBot, z0, tx0b, yTop, zTopBack, tx1b, yTop, zTopBack)
        // Right (+X)
        addQuadFlat(bx1f, yBot, z1, bx1b, yBot, z0, tx1b, yTop, zTopBack, tx1f, yTop, zTopFront)
        // Left (-X)
        addQuadFlat(bx0b, yBot, z0, bx0f, yBot, z1, tx0f, yTop, zTopFront, tx0b, yTop, zTopBack)
        // Top (+Y)
        addQuadFlat(tx0b, yTop, zTopBack, tx0f, yTop, zTopFront, tx1f, yTop, zTopFront, tx1b, yTop, zTopBack)
        // Bottom (-Y)
        addQuadFlat(bx0f, yBot, z1, bx0b, yBot, z0, bx1b, yBot, z0, bx1f, yBot, z1)
    }

    /**
     * Cylinder oriented along the X axis (used for car wheels & tires).
     */
    fun addCylinderX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segments: Int = 18,
    ) {
        val x0 = cx - width * 0.5f
        val x1 = cx + width * 0.5f
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val y0 = cy + radius * c0; val z0 = cz + radius * s0
            val y1 = cy + radius * c1; val z1 = cz + radius * s1

            // Smooth outer tread normal (CCW outward)
            addVertex(x0, y0, z0, 0f, c0, s0, 0f, 0f)
            addVertex(x1, y1, z1, 0f, c1, s1, 1f, 1f)
            addVertex(x1, y0, z0, 0f, c0, s0, 1f, 0f)

            addVertex(x0, y0, z0, 0f, c0, s0, 0f, 0f)
            addVertex(x0, y1, z1, 0f, c1, s1, 0f, 1f)
            addVertex(x1, y1, z1, 0f, c1, s1, 1f, 1f)

            // Outer cap (+X)
            addVertex(x1, cy, cz, 1f, 0f, 0f, 0.5f, 0.5f)
            addVertex(x1, y0, z0, 1f, 0f, 0f, 0.5f + 0.5f * c0, 0.5f + 0.5f * s0)
            addVertex(x1, y1, z1, 1f, 0f, 0f, 0.5f + 0.5f * c1, 0.5f + 0.5f * s1)

            // Inner cap (-X)
            addVertex(x0, cy, cz, -1f, 0f, 0f, 0.5f, 0.5f)
            addVertex(x0, y1, z1, -1f, 0f, 0f, 0.5f + 0.5f * c1, 0.5f + 0.5f * s1)
            addVertex(x0, y0, z0, -1f, 0f, 0f, 0.5f + 0.5f * c0, 0.5f + 0.5f * s0)
        }
    }

    /**
     * Vertical cylinder/cone along Y axis (trees, cones, lamp posts, nitro canisters).
     */
    fun addFrustumY(
        cx: Float, y0: Float, cz: Float, y1: Float,
        r0: Float, r1: Float, segments: Int = 14,
        capTop: Boolean = true, capBottom: Boolean = false,
    ) {
        val step = (2.0 * PI / segments).toFloat()
        val dy = y1 - y0
        val slope = r0 - r1
        val nLen = sqrt(dy * dy + slope * slope).coerceAtLeast(1e-5f)
        val nyConst = slope / nLen
        val nrConst = dy / nLen

        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            val x0b = cx + r0 * c0; val z0b = cz + r0 * s0
            val x1b = cx + r0 * c1; val z1b = cz + r0 * s1
            val x0t = cx + r1 * c0; val z0t = cz + r1 * s0
            val x1t = cx + r1 * c1; val z1t = cz + r1 * s1

            addVertex(x0b, y0, z0b, c0 * nrConst, nyConst, s0 * nrConst, 0f, 1f)
            addVertex(x0t, y1, z0t, c0 * nrConst, nyConst, s0 * nrConst, 0f, 0f)
            addVertex(x1t, y1, z1t, c1 * nrConst, nyConst, s1 * nrConst, 1f, 0f)

            addVertex(x0b, y0, z0b, c0 * nrConst, nyConst, s0 * nrConst, 0f, 1f)
            addVertex(x1t, y1, z1t, c1 * nrConst, nyConst, s1 * nrConst, 1f, 0f)
            addVertex(x1b, y0, z1b, c1 * nrConst, nyConst, s1 * nrConst, 1f, 1f)

            if (capTop && r1 > 0.001f) {
                addVertex(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f)
                addVertex(x1t, y1, z1t, 0f, 1f, 0f, 1f, 0f)
                addVertex(x0t, y1, z0t, 0f, 1f, 0f, 0f, 0f)
            }
            if (capBottom && r0 > 0.001f) {
                addVertex(cx, y0, cz, 0f, -1f, 0f, 0.5f, 0.5f)
                addVertex(x0b, y0, z0b, 0f, -1f, 0f, 0f, 1f)
                addVertex(x1b, y0, z1b, 0f, -1f, 0f, 1f, 1f)
            }
        }
    }

    /**
     * Horizontal flame cone pointing toward -Z (nitro exhaust flames).
     */
    fun addConeNegZ(cx: Float, cy: Float, zStart: Float, length: Float, radius: Float, segments: Int = 10) {
        val zTip = zStart - length
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addVertex(cx + radius * c0, cy + radius * s0, zStart, c0, s0, -0.3f, 0f, 0f)
            addVertex(cx, cy, zTip, 0f, 0f, -1f, 0.5f, 1f)
            addVertex(cx + radius * c1, cy + radius * s1, zStart, c1, s1, -0.3f, 1f, 0f)
        }
    }

    /** Horizontal flat quad lying at y = height (road, shadows, light pools). */
    fun addFlatQuadY(
        x0: Float, x1: Float, z0: Float, z1: Float, y: Float,
        u0: Float = 0f, u1: Float = 1f, v0: Float = 0f, v1: Float = 1f,
    ) {
        addVertex(x0, y, z0, 0f, 1f, 0f, u0, v0)
        addVertex(x0, y, z1, 0f, 1f, 0f, u0, v1)
        addVertex(x1, y, z1, 0f, 1f, 0f, u1, v1)

        addVertex(x0, y, z0, 0f, 1f, 0f, u0, v0)
        addVertex(x1, y, z1, 0f, 1f, 0f, u1, v1)
        addVertex(x1, y, z0, 0f, 1f, 0f, u1, v0)
    }

    /** Billboarded-style centered quad facing -Z (camera) for glowing flares / particles. */
    fun addQuadFacingNegZ(halfW: Float, halfH: Float) {
        addVertex(-halfW, -halfH, 0f, 0f, 0f, -1f, 0f, 1f)
        addVertex(halfW, -halfH, 0f, 0f, 0f, -1f, 1f, 1f)
        addVertex(halfW, halfH, 0f, 0f, 0f, -1f, 1f, 0f)

        addVertex(-halfW, -halfH, 0f, 0f, 0f, -1f, 0f, 1f)
        addVertex(halfW, halfH, 0f, 0f, 0f, -1f, 1f, 0f)
        addVertex(-halfW, halfH, 0f, 0f, 0f, -1f, 0f, 0f)
    }
}
