package com.example.game.engine

import android.opengl.GLES20
import android.util.Log

/**
 * Next-gen stylized toon-PBR GLSL shader:
 * Optional UV texture sampling (with scale/offset for animated caustics/energy!),
 * sunny hemisphere ambient, wrap diffuse sunlight, glossy ceramic specular,
 * crisp Fresnel rim lighting, and golden-teal atmospheric distance fog!
 */
class LitShaderProgram {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val aTexCoord: Int
    val uMvp: Int
    val uModel: Int
    val uColor: Int
    val uEmissive: Int
    val uLightDir: Int
    val uCamPos: Int
    val uRimColor: Int
    val uRimStrength: Int
    val uAlpha: Int
    val uUseTex: Int
    val uTexScale: Int
    val uTexOffset: Int
    val uTex: Int
    val uFogColor: Int
    val uFogStart: Int
    val uFogEnd: Int

    init {
        val vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uCamPos = GLES20.glGetUniformLocation(programId, "uCamPos")
        uRimColor = GLES20.glGetUniformLocation(programId, "uRimColor")
        uRimStrength = GLES20.glGetUniformLocation(programId, "uRimStrength")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
        uUseTex = GLES20.glGetUniformLocation(programId, "uUseTex")
        uTexScale = GLES20.glGetUniformLocation(programId, "uTexScale")
        uTexOffset = GLES20.glGetUniformLocation(programId, "uTexOffset")
        uTex = GLES20.glGetUniformLocation(programId, "uTex")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogStart = GLES20.glGetUniformLocation(programId, "uFogStart")
        uFogEnd = GLES20.glGetUniformLocation(programId, "uFogEnd")
    }

    fun use() {
        GLES20.glUseProgram(programId)
        GLES20.glUniform1i(uTex, 0)
        GLES20.glUniform1f(uUseTex, 0f)
        GLES20.glUniform2f(uTexScale, 1f, 1f)
        GLES20.glUniform2f(uTexOffset, 0f, 0f)
    }

    fun bindTexture(texId: Int, scaleX: Float = 1f, scaleY: Float = 1f, offX: Float = 0f, offY: Float = 0f) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1f(uUseTex, 1f)
        GLES20.glUniform2f(uTexScale, scaleX, scaleY)
        GLES20.glUniform2f(uTexOffset, offX, offY)
    }

    fun unbindTexture() {
        GLES20.glUniform1f(uUseTex, 0f)
    }

    fun drawMesh(mesh: MeshData) {
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 0, mesh.vertexBuffer)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 0, mesh.normalBuffer)
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 0, mesh.uvBuffer)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.indexCount, GLES20.GL_UNSIGNED_SHORT, mesh.indexBuffer)
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec2 uTexScale;
            uniform vec2 uTexOffset;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            void main() {
                vec4 wp = uModel * vec4(aPosition, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vUv = aTexCoord * uTexScale + uTexOffset;
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uColor;
            uniform vec3 uEmissive;
            uniform vec3 uLightDir;
            uniform vec3 uCamPos;
            uniform vec3 uRimColor;
            uniform float uRimStrength;
            uniform float uAlpha;
            uniform float uUseTex;
            uniform sampler2D uTex;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 H = normalize(L + V);

                vec3 baseCol = uColor;
                if (uUseTex > 0.5) {
                    vec3 t = texture2D(uTex, vUv).rgb;
                    baseCol = t * uColor;
                }

                // Warm sunlit sky / cool teal ground hemisphere lighting
                float hemi = N.y * 0.5 + 0.5;
                vec3 skyCol = vec3(0.54, 0.64, 0.78);
                vec3 groundCol = vec3(0.18, 0.25, 0.30);
                vec3 ambient = mix(groundCol, skyCol, hemi) * 0.90;

                // Stylized Pixar-style diffuse wrap
                float ndl = max(dot(N, L), 0.0);
                float wrapDiff = max((dot(N, L) + 0.32) / 1.32, 0.0);
                vec3 sunCol = vec3(1.0, 0.96, 0.84) * (0.42 * ndl + 0.58 * wrapDiff);

                // Dual-lobe crisp specular sheen
                float specBroad = pow(max(dot(N, H), 0.0), 14.0) * 0.16;
                float specSharp = pow(max(dot(N, H), 0.0), 42.0) * 0.36;

                // Vibrant Fresnel rim outline glow
                float rim = pow(1.0 - max(dot(N, V), 0.0), 2.8) * uRimStrength;

                vec3 lit = baseCol * (ambient + sunCol * 0.94) + vec3(specBroad + specSharp) + uRimColor * rim + uEmissive;

                // Atmospheric golden-horizon fog
                float dist = length(uCamPos - vWorldPos);
                float fogF = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 0.68);
                vec3 finalCol = mix(lit, uFogColor, fogF);

                gl_FragColor = vec4(finalCol, uAlpha);
            }
        """

        fun compile(type: Int, src: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, src)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e("WildClashShader", GLES20.glGetShaderInfoLog(shader))
            }
            return shader
        }
    }
}

class UnlitShaderProgram {
    val programId: Int
    val aPosition: Int
    val aTexCoord: Int
    val uMvp: Int
    val uColor: Int
    val uUseTex: Int
    val uTexScale: Int
    val uTexOffset: Int
    val uTex: Int

    init {
        val vs = LitShaderProgram.compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = LitShaderProgram.compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uUseTex = GLES20.glGetUniformLocation(programId, "uUseTex")
        uTexScale = GLES20.glGetUniformLocation(programId, "uTexScale")
        uTexOffset = GLES20.glGetUniformLocation(programId, "uTexOffset")
        uTex = GLES20.glGetUniformLocation(programId, "uTex")
    }

    fun use() {
        GLES20.glUseProgram(programId)
        GLES20.glUniform1i(uTex, 0)
        GLES20.glUniform1f(uUseTex, 0f)
        GLES20.glUniform2f(uTexScale, 1f, 1f)
        GLES20.glUniform2f(uTexOffset, 0f, 0f)
    }

    fun bindTexture(texId: Int, scaleX: Float = 1f, scaleY: Float = 1f, offX: Float = 0f, offY: Float = 0f) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1f(uUseTex, 1f)
        GLES20.glUniform2f(uTexScale, scaleX, scaleY)
        GLES20.glUniform2f(uTexOffset, offX, offY)
    }

    fun unbindTexture() {
        GLES20.glUniform1f(uUseTex, 0f)
    }

    fun drawMesh(mesh: MeshData) {
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 0, mesh.vertexBuffer)
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 0, mesh.uvBuffer)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.indexCount, GLES20.GL_UNSIGNED_SHORT, mesh.indexBuffer)
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform vec2 uTexScale;
            uniform vec2 uTexOffset;
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vUv;
            void main() {
                vUv = aTexCoord * uTexScale + uTexOffset;
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            uniform float uUseTex;
            uniform sampler2D uTex;
            void main() {
                vec4 col = uColor;
                if (uUseTex > 0.5) {
                    col = texture2D(uTex, vUv) * uColor;
                }
                gl_FragColor = col;
            }
        """
    }
}
