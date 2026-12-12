package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class GpuFrameStats(
    val currentFps: Float = 0f,
    val avgFps: Float = 0f,
    val minFps: Float = 0f,
    val maxFps: Float = 0f,
    val frameTimeMs: Float = 0f,
    val low1PercentFps: Float = 0f,
    val totalFrames: Int = 0
)

class GpuBenchmarkRenderer(
    private val onGpuDetected: (renderer: String, vendor: String, version: String) -> Unit,
    private val onFrameStatsUpdated: (GpuFrameStats) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile
    var isHeavyWorkload: Boolean = false
        set(value) {
            field = value
            if (value) {
                resetSessionMetrics()
            }
        }

    private var programId: Int = 0
    private var vertexBuffer: FloatBuffer? = null
    private var normalBuffer: FloatBuffer? = null
    private var indexBuffer: ShortBuffer? = null
    private var indexCount: Int = 0

    private val modelMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val projectionMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val mvMatrix = FloatArray(16)

    private var uMvpLoc = -1
    private var uMvLoc = -1
    private var uTimeLoc = -1
    private var uComplexityLoc = -1
    private var aPosLoc = -1
    private var aNormalLoc = -1

    private var startTimeNs = System.nanoTime()
    private var lastFrameNs = 0L
    private var windowStartNs = 0L
    private var windowFrameCount = 0

    private val recordedFrameTimesMs = ArrayList<Float>(4096)
    private var sessionFrames = 0
    private var sessionStartNs = 0L
    private var minFps = Float.MAX_VALUE
    private var maxFps = 0f
    private var lastReportedFps = 0f

    fun resetSessionMetrics() {
        synchronized(recordedFrameTimesMs) {
            recordedFrameTimesMs.clear()
        }
        sessionFrames = 0
        sessionStartNs = System.nanoTime()
        windowStartNs = sessionStartNs
        windowFrameCount = 0
        lastFrameNs = 0L
        minFps = Float.MAX_VALUE
        maxFps = 0f
        lastReportedFps = 0f
    }

    fun snapshotFinalStats(): GpuFrameStats {
        val snapshotTimes = synchronized(recordedFrameTimesMs) {
            recordedFrameTimesMs.toList()
        }
        val elapsedSec = ((System.nanoTime() - sessionStartNs) / 1_000_000_000.0).coerceAtLeast(0.1)
        val avgFps = (sessionFrames / elapsedSec).toFloat()
        val low1PctFps = if (snapshotTimes.isNotEmpty()) {
            val sortedSlowest = snapshotTimes.sortedDescending()
            val top1Count = (sortedSlowest.size * 0.01f).toInt().coerceAtLeast(1)
            val avgSlowestMs = sortedSlowest.take(top1Count).average().toFloat().coerceAtLeast(0.1f)
            1000f / avgSlowestMs
        } else {
            avgFps
        }
        val avgFrameMs = if (avgFps > 0f) 1000f / avgFps else 0f
        return GpuFrameStats(
            currentFps = lastReportedFps,
            avgFps = avgFps,
            minFps = if (minFps == Float.MAX_VALUE) avgFps else minFps,
            maxFps = maxFps.coerceAtLeast(avgFps),
            frameTimeMs = avgFrameMs,
            low1PercentFps = low1PctFps.coerceAtMost(avgFps.coerceAtLeast(1f)),
            totalFrames = sessionFrames
        )
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.031f, 0.047f, 0.078f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        val renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "OpenGL GPU"
        val vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown"
        val version = GLES20.glGetString(GLES20.GL_VERSION) ?: "OpenGL ES 2.0"
        onGpuDetected(renderer, vendor, version)

        buildProceduralTorusMesh(majorSegments = 72, minorSegments = 36)
        programId = createShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER)

        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uMvLoc = GLES20.glGetUniformLocation(programId, "uMvMatrix")
        uTimeLoc = GLES20.glGetUniformLocation(programId, "uTime")
        uComplexityLoc = GLES20.glGetUniformLocation(programId, "uComplexity")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormalLoc = GLES20.glGetAttribLocation(programId, "aNormal")

        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, 3.8f, 0f, 0f, 0f, 0f, 1f, 0f)
        resetSessionMetrics()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projectionMatrix, 0, 48f, ratio, 0.5f, 30f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        if (lastFrameNs != 0L && isHeavyWorkload) {
            val frameMs = (nowNs - lastFrameNs) / 1_000_000f
            synchronized(recordedFrameTimesMs) {
                if (recordedFrameTimesMs.size < 25_000) {
                    recordedFrameTimesMs.add(frameMs)
                }
            }
            sessionFrames++
            windowFrameCount++

            val windowElapsedNs = nowNs - windowStartNs
            if (windowElapsedNs >= 350_000_000L) {
                val windowFps = (windowFrameCount / (windowElapsedNs / 1_000_000_000.0)).toFloat()
                if (windowFps > 0.5f) {
                    lastReportedFps = windowFps
                    if (windowFps < minFps) minFps = windowFps
                    if (windowFps > maxFps) maxFps = windowFps
                }
                val totalSec = ((nowNs - sessionStartNs) / 1_000_000_000.0).coerceAtLeast(0.1)
                val avgFps = (sessionFrames / totalSec).toFloat()
                onFrameStatsUpdated(
                    GpuFrameStats(
                        currentFps = lastReportedFps,
                        avgFps = avgFps,
                        minFps = if (minFps == Float.MAX_VALUE) lastReportedFps else minFps,
                        maxFps = maxFps,
                        frameTimeMs = if (lastReportedFps > 0f) 1000f / lastReportedFps else frameMs,
                        low1PercentFps = minFps,
                        totalFrames = sessionFrames
                    )
                )
                windowStartNs = nowNs
                windowFrameCount = 0
            }
        }
        lastFrameNs = nowNs

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (programId == 0 || vertexBuffer == null || normalBuffer == null || indexBuffer == null) return

        GLES20.glUseProgram(programId)

        val elapsedSec = ((nowNs - startTimeNs) / 1_000_000_000f)
        GLES20.glUniform1f(uTimeLoc, elapsedSec)
        GLES20.glUniform1i(uComplexityLoc, if (isHeavyWorkload) 18 else 3)

        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        GLES20.glEnableVertexAttribArray(aNormalLoc)
        GLES20.glVertexAttribPointer(aNormalLoc, 3, GLES20.GL_FLOAT, false, 0, normalBuffer)

        val instances = if (isHeavyWorkload) 5 else 1
        for (inst in 0 until instances) {
            Matrix.setIdentityM(modelMatrix, 0)
            val scale = 1.0f - inst * 0.14f
            Matrix.translateM(modelMatrix, 0, 0f, 0f, -inst * 0.28f)
            Matrix.rotateM(modelMatrix, 0, elapsedSec * (38f + inst * 14f), 0.7f, 1.0f, 0.35f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale)

            Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, mvMatrix, 0)

            GLES20.glUniformMatrix4fv(uMvLoc, 1, false, mvMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)

            GLES20.glDrawElements(
                GLES20.GL_TRIANGLES,
                indexCount,
                GLES20.GL_UNSIGNED_SHORT,
                indexBuffer
            )
        }

        GLES20.glDisableVertexAttribArray(aPosLoc)
        GLES20.glDisableVertexAttribArray(aNormalLoc)
    }

    private fun buildProceduralTorusMesh(majorSegments: Int, minorSegments: Int) {
        val p = 2
        val q = 3
        val majorRadius = 1.05f
        val tubeRadius = 0.28f

        val vertexCount = (majorSegments + 1) * (minorSegments + 1)
        val vertices = FloatArray(vertexCount * 3)
        val normals = FloatArray(vertexCount * 3)

        var vIdx = 0
        for (i in 0..majorSegments) {
            val u = (i.toFloat() / majorSegments) * (2f * PI.toFloat())
            val cosQ = cos(q * u)
            val sinQ = sin(q * u)
            val cosP = cos(p * u)
            val sinP = sin(p * u)

            val r = majorRadius + 0.35f * cosQ
            val cx = r * cosP
            val cy = r * sinP
            val cz = 0.35f * sinQ

            // Tangent approximation
            val du = 0.01f
            val u2 = u + du
            val r2 = majorRadius + 0.35f * cos(q * u2)
            val tx = r2 * cos(p * u2) - cx
            val ty = r2 * sin(p * u2) - cy
            val tz = 0.35f * sin(q * u2) - cz
            val tLen = kotlin.math.sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
            val tnx = tx / tLen
            val tny = ty / tLen
            val tnz = tz / tLen

            // Normal and Binormal frame
            var bx = -tny
            var by = tnx
            var bz = 0f
            val bLen = kotlin.math.sqrt(bx * bx + by * by + bz * bz).coerceAtLeast(1e-5f)
            bx /= bLen
            by /= bLen

            val nx = tny * bz - tnz * by
            val ny = tnz * bx - tnx * bz
            val nz = tnx * by - tny * bx

            for (j in 0..minorSegments) {
                val v = (j.toFloat() / minorSegments) * (2f * PI.toFloat())
                val cosV = cos(v)
                val sinV = sin(v)

                val nrmX = cosV * nx + sinV * bx
                val nrmY = cosV * ny + sinV * by
                val nrmZ = cosV * nz + sinV * bz

                vertices[vIdx] = cx + tubeRadius * nrmX
                vertices[vIdx + 1] = cy + tubeRadius * nrmY
                vertices[vIdx + 2] = cz + tubeRadius * nrmZ

                normals[vIdx] = nrmX
                normals[vIdx + 1] = nrmY
                normals[vIdx + 2] = nrmZ
                vIdx += 3
            }
        }

        val indices = ShortArray(majorSegments * minorSegments * 6)
        var iIdx = 0
        for (i in 0 until majorSegments) {
            for (j in 0 until minorSegments) {
                val a = (i * (minorSegments + 1) + j).toShort()
                val b = ((i + 1) * (minorSegments + 1) + j).toShort()
                val c = ((i + 1) * (minorSegments + 1) + (j + 1)).toShort()
                val d = (i * (minorSegments + 1) + (j + 1)).toShort()

                indices[iIdx++] = a
                indices[iIdx++] = b
                indices[iIdx++] = d
                indices[iIdx++] = b
                indices[iIdx++] = c
                indices[iIdx++] = d
            }
        }
        indexCount = indices.size

        vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(vertices); position(0) }

        normalBuffer = ByteBuffer.allocateDirect(normals.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(normals); position(0) }

        indexBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply { put(indices); position(0) }
    }

    private fun createShaderProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uMvMatrix;
            attribute vec4 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying vec3 vViewPos;
            varying vec3 vLocalPos;

            void main() {
                vLocalPos = aPosition.xyz;
                vNormal = normalize(mat3(uMvMatrix) * aNormal);
                vec4 mvPos = uMvMatrix * aPosition;
                vViewPos = -mvPos.xyz;
                gl_Position = uMvpMatrix * aPosition;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision highp float;
            uniform float uTime;
            uniform int uComplexity;
            varying vec3 vNormal;
            varying vec3 vViewPos;
            varying vec3 vLocalPos;

            void main() {
                vec3 n = normalize(vNormal);
                vec3 v = normalize(vViewPos);

                vec3 light1 = normalize(vec3(sin(uTime * 1.3) * 2.0, 1.8, 2.2));
                vec3 light2 = normalize(vec3(-cos(uTime * 0.9) * 2.0, -1.5, 1.5));

                float diff1 = max(dot(n, light1), 0.0);
                float diff2 = max(dot(n, light2), 0.0);

                vec3 h1 = normalize(light1 + v);
                vec3 h2 = normalize(light2 + v);
                float spec1 = pow(max(dot(n, h1), 0.0), 42.0);
                float spec2 = pow(max(dot(n, h2), 0.0), 28.0);

                float fresnel = pow(1.0 - max(dot(n, v), 0.0), 2.5);

                // Procedural plasma & interference ALU load scaling with uComplexity
                float pattern = 0.0;
                vec3 p = vLocalPos * 3.2;
                for (int i = 0; i < 20; i++) {
                    if (i >= uComplexity) break;
                    float fi = float(i) + 1.0;
                    p += vec3(
                        sin(p.y * 1.7 + uTime * 1.4 + fi * 0.35),
                        cos(p.z * 1.9 - uTime * 1.1 + fi * 0.25),
                        sin(p.x * 1.5 + uTime * 0.8)
                    ) * 0.22;
                    pattern += abs(sin(p.x + p.y + p.z)) / fi;
                }

                vec3 cyan = vec3(0.0, 0.90, 1.0);
                vec3 orange = vec3(1.0, 0.48, 0.0);
                vec3 baseColor = mix(vec3(0.05, 0.09, 0.16), cyan, clamp(pattern * 0.65, 0.0, 1.0));
                vec3 color = baseColor * (0.28 + diff1 * 0.75)
                           + orange * diff2 * 0.55
                           + cyan * spec1 * 0.9
                           + orange * spec2 * 0.6
                           + mix(cyan, orange, sin(uTime) * 0.5 + 0.5) * fresnel * 0.65;

                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
