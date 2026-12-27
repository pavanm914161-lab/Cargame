package com.example.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

class ProceduralTextures {
    val roadTex: Int = upload(createAsphaltRoadBitmap(), repeatX = false, repeatY = true)
    val sidewalkTex: Int = upload(createSidewalkBitmap(), repeatX = true, repeatY = true)
    val curbTex: Int = upload(createCurbBitmap(), repeatX = false, repeatY = true)
    val buildingTex: IntArray = intArrayOf(
        upload(createSkyscraperBitmap(0), repeatX = true, repeatY = true),
        upload(createSkyscraperBitmap(1), repeatX = true, repeatY = true),
        upload(createSkyscraperBitmap(2), repeatX = true, repeatY = true),
    )
    val barricadeTex: Int = upload(createBarricadeBitmap(), repeatX = true, repeatY = false)
    val gantrySignTex: Int = upload(createGantrySignBitmap(), repeatX = false, repeatY = false)
    val glowTex: Int = upload(createRadialGlowBitmap(), repeatX = false, repeatY = false)
    val shadowTex: Int = upload(createContactShadowBitmap(), repeatX = false, repeatY = false)

    private fun upload(bitmap: Bitmap, repeatX: Boolean, repeatY: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR_MIPMAP_LINEAR
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_S,
            if (repeatX) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_T,
            if (repeatY) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        )
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return id
    }

    private fun createAsphaltRoadBitmap(): Bitmap {
        val w = 512
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(34, 38, 46))

        val rng = Random(42)
        val p = Paint()

        // Subtle longitudinal tire wear bands in each of the 4 lanes
        for (lane in 0..3) {
            val lc = (lane + 0.5f) * (w / 4f)
            p.color = Color.argb(38, 12, 14, 18)
            canvas.drawRect(lc - 32f, 0f, lc - 12f, h.toFloat(), p)
            canvas.drawRect(lc + 12f, 0f, lc + 32f, h.toFloat(), p)
        }

        // Crisp mineral asphalt grain
        for (i in 0 until 4500) {
            val gx = rng.nextInt(w).toFloat()
            val gy = rng.nextInt(h).toFloat()
            val shade = 28 + rng.nextInt(32)
            p.color = Color.rgb(shade, shade + 2, shade + 6)
            canvas.drawRect(gx, gy, gx + 2f, gy + 3f, p)
        }

        // Subtle expansion joint line
        p.color = Color.argb(45, 18, 20, 26)
        canvas.drawRect(0f, 0f, w.toFloat(), 4f, p)

        // Outer solid bright amber/white shoulder lines
        p.color = Color.rgb(245, 186, 52)
        canvas.drawRect(10f, 0f, 20f, h.toFloat(), p)
        canvas.drawRect(w - 20f, 0f, w - 10f, h.toFloat(), p)

        // Inner lane dividers: center double amber, outer lanes crisp dashed white
        val center = w / 2f
        p.color = Color.rgb(245, 186, 52)
        canvas.drawRect(center - 6f, 0f, center - 2f, h.toFloat(), p)
        canvas.drawRect(center + 2f, 0f, center + 6f, h.toFloat(), p)

        p.color = Color.rgb(232, 238, 248)
        for (laneIdx in intArrayOf(1, 3)) {
            val x = laneIdx * (w / 4f)
            canvas.drawRect(x - 4f, 36f, x + 4f, 210f, p)
            canvas.drawRect(x - 4f, 292f, x + 4f, 466f, p)
        }

        return bmp
    }

    private fun createSidewalkBitmap(): Bitmap {
        val w = 256
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(74, 78, 88))
        val p = Paint()
        p.color = Color.rgb(58, 62, 72)
        p.strokeWidth = 3f
        for (y in 0..h step 64) {
            c.drawLine(0f, y.toFloat(), w.toFloat(), y.toFloat(), p)
        }
        for (x in 0..w step 64) {
            c.drawLine(x.toFloat(), 0f, x.toFloat(), h.toFloat(), p)
        }
        return bmp
    }

    private fun createCurbBitmap(): Bitmap {
        val w = 64
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.rgb(218, 42, 52)
        c.drawRect(0f, 0f, w.toFloat(), 128f, p)
        p.color = Color.rgb(232, 236, 242)
        c.drawRect(0f, 128f, w.toFloat(), 256f, p)
        return bmp
    }

    private fun createSkyscraperBitmap(style: Int): Bitmap {
        val w = 256
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(100 + style * 37)

        val baseColor = when (style) {
            0 -> Color.rgb(28, 38, 56) // Modern blue glass
            1 -> Color.rgb(42, 39, 52) // Warm slate tower
            else -> Color.rgb(22, 30, 44) // Sleek dark corporate glass
        }
        c.drawColor(baseColor)

        val p = Paint()
        val cols = if (style == 1) 6 else 8
        val rows = 18
        val cellW = w.toFloat() / cols
        val cellH = h.toFloat() / rows

        // Subtle reflective dusk sky band across facade
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.argb(65, 90, 145, 220),
            Color.argb(55, 255, 145, 92),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val x0 = col * cellW + 5f
                val y0 = r * cellH + 5f
                val x1 = (col + 1) * cellW - 5f
                val y1 = (r + 1) * cellH - 5f
                val litRoll = rng.nextFloat()
                p.color = when {
                    litRoll > 0.78f -> Color.rgb(255, 214, 142) // Warm lit office
                    litRoll > 0.62f -> Color.rgb(138, 206, 255) // Cool LED office
                    litRoll > 0.45f -> Color.rgb(54, 72, 102) // Twilight sky reflection
                    else -> Color.rgb(22, 28, 42) // Dark window
                }
                c.drawRect(x0, y0, x1, y1, p)
            }
        }

        // Architectural horizontal ledges / mullions
        p.color = Color.rgb(16, 20, 28)
        for (r in 0..rows) {
            val y = r * cellH
            c.drawRect(0f, y - 1.5f, w.toFloat(), y + 1.5f, p)
        }
        return bmp
    }

    private fun createBarricadeBitmap(): Bitmap {
        val w = 256
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(255, 118, 20))
        val p = Paint().apply {
            color = Color.rgb(245, 248, 252)
            strokeWidth = 30f
            isAntiAlias = true
        }
        for (x in -128..384 step 72) {
            c.drawLine(x.toFloat(), 128f, x + 96f, 0f, p)
        }
        return bmp
    }

    private fun createGantrySignBitmap(): Bitmap {
        val w = 512
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(14, 62, 56))
        val border = Paint().apply {
            color = Color.rgb(235, 245, 242)
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        c.drawRect(8f, 8f, w - 8f, h - 8f, border)

        val text = Paint().apply {
            color = Color.rgb(245, 252, 250)
            textSize = 44f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        c.drawText("APEX EXPRESS  •  DOWNTOWN", w / 2f, 62f, text)

        val sub = Paint().apply {
            color = Color.rgb(80, 232, 255)
            textSize = 28f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        c.drawText("▼    ▼    ▼    ▼", w / 2f, 102f, sub)
        return bmp
    }

    private fun createRadialGlowBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply {
            shader = RadialGradient(
                s / 2f, s / 2f, s / 2f,
                intArrayOf(
                    Color.argb(255, 255, 255, 255),
                    Color.argb(140, 255, 255, 255),
                    Color.argb(0, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        return bmp
    }

    private fun createContactShadowBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply {
            shader = RadialGradient(
                s / 2f, s / 2f, s / 2f,
                intArrayOf(
                    Color.argb(215, 0, 0, 0),
                    Color.argb(135, 0, 0, 0),
                    Color.argb(0, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        return bmp
    }
}
