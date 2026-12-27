package com.example.gl

import android.opengl.GLES20
import android.util.Log

object GlShaderUtil {
    fun compileProgram(vertSrc: String, fragSrc: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        val status = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("GlShaderUtil", "Program link failed: ${GLES20.glGetProgramInfoLog(p)}")
        }
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val status = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("GlShaderUtil", "Shader compile failed: ${GLES20.glGetShaderInfoLog(s)}")
        }
        return s
    }
}

/**
 * Glossy metallic car paint shader:
 * - Blinn-Phong specular highlight from warm dusk sun
 * - Crisp Fresnel clearcoat rim reflection
 * - Dual-tone horizon/sky pseudo-environment reflection
 * - Atmospheric horizon fog blend
 */
class CarPaintShader {
    val program = GlShaderUtil.compileProgram(VERT, FRAG)
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uModel = GLES20.glGetUniformLocation(program, "uModel")
    val uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
    val uSunDir = GLES20.glGetUniformLocation(program, "uSunDir")
    val uBaseColor = GLES20.glGetUniformLocation(program, "uBaseColor")
    val uParams = GLES20.glGetUniformLocation(program, "uParams") // x=shininess, y=reflectivity, z=emissive, w=alpha
    val uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aNormal = GLES20.glGetAttribLocation(program, "aNormal")

    companion object {
        private const val VERT = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """
        private const val FRAG = """
            precision mediump float;
            uniform vec3 uCameraPos;
            uniform vec3 uSunDir;
            uniform vec3 uBaseColor;
            uniform vec4 uParams;
            uniform vec3 uFogColor;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 L = normalize(uSunDir);
                vec3 H = normalize(L + V);

                float diff = max(dot(N, L), 0.0);
                float backFill = max(dot(N, normalize(vec3(-0.6, 0.3, -0.7))), 0.0) * 0.38;
                float spec = pow(max(dot(N, H), 0.0), uParams.x);
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);

                // Dual-tone environment reflection (warm golden horizon + deep twilight zenith + asphalt bounce)
                vec3 R = reflect(-V, N);
                vec3 skyLow = vec3(0.98, 0.56, 0.34);
                vec3 skyHigh = vec3(0.18, 0.32, 0.62);
                vec3 groundCol = vec3(0.08, 0.10, 0.16);
                vec3 envCol = R.y >= 0.0
                    ? mix(skyLow, skyHigh, smoothstep(0.0, 0.65, R.y))
                    : mix(vec3(0.28, 0.24, 0.30), groundCol, smoothstep(0.0, -0.45, R.y));

                vec3 ambient = uBaseColor * mix(vec3(0.32, 0.34, 0.44), vec3(0.55, 0.52, 0.58), clamp(N.y * 0.5 + 0.5, 0.0, 1.0));
                vec3 lit = ambient
                    + uBaseColor * vec3(1.0, 0.88, 0.72) * diff * 0.85
                    + uBaseColor * vec3(0.45, 0.65, 1.0) * backFill
                    + vec3(1.0, 0.94, 0.85) * spec * (0.65 + uParams.y * 0.65);

                float refAmt = clamp(fresnel * (0.35 + uParams.y * 0.95), 0.0, 0.92);
                vec3 color = mix(lit, envCol, refAmt) + uBaseColor * uParams.z;

                float dist = length(vWorldPos - uCameraPos);
                float fog = clamp(1.0 - exp(-pow(dist * 0.0054, 1.85)), 0.0, 1.0);
                color = mix(color, uFogColor, fog * (1.0 - min(uParams.z, 0.85)));

                gl_FragColor = vec4(color, uParams.w);
            }
        """
    }
}

/**
 * Textured lit shader for asphalt highway, curbs, sidewalks, skyscrapers, and gantries.
 */
class TexturedLitShader {
    val program = GlShaderUtil.compileProgram(VERT, FRAG)
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uModel = GLES20.glGetUniformLocation(program, "uModel")
    val uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
    val uSunDir = GLES20.glGetUniformLocation(program, "uSunDir")
    val uTint = GLES20.glGetUniformLocation(program, "uTint")
    val uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
    val uUvOffset = GLES20.glGetUniformLocation(program, "uUvOffset")
    val uEmissiveBoost = GLES20.glGetUniformLocation(program, "uEmissiveBoost")
    val uTex = GLES20.glGetUniformLocation(program, "uTex")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aNormal = GLES20.glGetAttribLocation(program, "aNormal")
    val aUv = GLES20.glGetAttribLocation(program, "aUv")

    companion object {
        private const val VERT = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec2 uUvOffset;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vUv = aUv + uUvOffset;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """
        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec3 uCameraPos;
            uniform vec3 uSunDir;
            uniform vec3 uTint;
            uniform vec3 uFogColor;
            uniform float uEmissiveBoost;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            void main() {
                vec4 tex = texture2D(uTex, vUv);
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                float diff = max(dot(N, L), 0.0);
                float skyFill = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 hemi = mix(vec3(0.28, 0.30, 0.42), vec3(0.72, 0.62, 0.62), skyFill);
                vec3 sun = vec3(1.0, 0.80, 0.58) * diff * 0.65;

                // Subtle specular sheen on glossy dusk asphalt
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 22.0) * max(N.y, 0.0) * 0.25;

                vec3 base = tex.rgb * uTint;
                vec3 color = base * (hemi + sun) + base * uEmissiveBoost + vec3(1.0, 0.78, 0.56) * spec;

                float dist = length(vWorldPos - uCameraPos);
                float fog = clamp(1.0 - exp(-pow(dist * 0.0053, 1.85)), 0.0, 1.0);
                color = mix(color, uFogColor, fog);

                gl_FragColor = vec4(color, tex.a);
            }
        """
    }
}

/**
 * Emissive textured sprite shader (glowing contact shadows, headlight cones, streetlamp pools, particles).
 */
class SpriteShader {
    val program = GlShaderUtil.compileProgram(VERT, FRAG)
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uColor = GLES20.glGetUniformLocation(program, "uColor")
    val uTex = GLES20.glGetUniformLocation(program, "uTex")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aUv = GLES20.glGetAttribLocation(program, "aUv")

    companion object {
        private const val VERT = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """
        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec4 uColor;
            varying vec2 vUv;
            void main() {
                vec4 t = texture2D(uTex, vUv);
                gl_FragColor = vec4(t.rgb * uColor.rgb, t.a * uColor.a);
            }
        """
    }
}

/**
 * Atmospheric sunset/golden-dusk metropolitan sky dome with sun disc & horizon haze.
 */
class SkyDomeShader {
    val program = GlShaderUtil.compileProgram(VERT, FRAG)
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val uTime = GLES20.glGetUniformLocation(program, "uTime")
    val uAspect = GLES20.glGetUniformLocation(program, "uAspect")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            varying vec2 vScreen;
            void main() {
                vScreen = aPos.xy;
                gl_Position = vec4(aPos.xy, 0.9999, 1.0);
            }
        """
        private const val FRAG = """
            precision mediump float;
            varying vec2 vScreen;
            uniform float uTime;
            uniform float uAspect;
            void main() {
                float y = clamp(vScreen.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 zenith = vec3(0.055, 0.095, 0.235);
                vec3 midSky = vec3(0.24, 0.21, 0.46);
                vec3 horizonWarm = vec3(0.95, 0.46, 0.28);
                vec3 horizonGold = vec3(1.0, 0.72, 0.42);
                vec3 below = vec3(0.11, 0.12, 0.20);

                vec3 col;
                if (y < 0.48) {
                    col = mix(below, horizonWarm, smoothstep(0.32, 0.48, y));
                } else if (y < 0.62) {
                    col = mix(horizonGold, horizonWarm, smoothstep(0.48, 0.55, y));
                    col = mix(col, midSky, smoothstep(0.54, 0.66, y));
                } else {
                    col = mix(midSky, zenith, smoothstep(0.62, 0.98, y));
                }

                // Glowing low dusk sun centered right above the highway vanishing point
                vec2 p = vec2(vScreen.x * uAspect, vScreen.y - 0.14);
                float d = length(p);
                float sunDisc = smoothstep(0.14, 0.105, d);
                float sunHalo = exp(-d * 3.8) * 0.65;
                float wideGlow = exp(-d * 1.65) * 0.32;
                col += vec3(1.0, 0.85, 0.58) * sunDisc;
                col += vec3(1.0, 0.52, 0.26) * (sunHalo + wideGlow);

                // Subtle layered dusk clouds drifting gently
                float cloudBand = smoothstep(0.49, 0.62, y) * (1.0 - smoothstep(0.72, 0.88, y));
                float wave = sin(vScreen.x * 5.2 + uTime * 0.04) * cos(vScreen.y * 18.0 - 0.8);
                float cloud = smoothstep(0.15, 0.75, wave) * cloudBand * 0.16;
                col = mix(col, vec3(1.0, 0.64, 0.42), cloud);

                // Faint upper twilight stars
                float starZone = smoothstep(0.76, 0.95, y);
                float starHash = fract(sin(dot(floor(vScreen * 95.0), vec2(12.9898, 78.233))) * 43758.5453);
                float star = step(0.9965, starHash) * starZone * 0.65;
                col += vec3(0.85, 0.92, 1.0) * star;

                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
