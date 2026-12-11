package com.example.render3d

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10

/**
 * Resilient EGLConfigChooser for OpenGL ES 2.0 that works reliably across physical Android
 * devices, SwiftShader emulators, and cloud streaming preview containers without throwing
 * "IllegalArgumentException: No config chosen".
 */
class SafeEGLConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val eglOpenglEs2Bit = 4
        val candidateSpecs = arrayOf(
            // Preferred: RGBA8888 + 24-bit depth
            intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 24,
                EGL10.EGL_RENDERABLE_TYPE, eglOpenglEs2Bit,
                EGL10.EGL_NONE
            ),
            // Fallback 1: RGBA8888 + 16-bit depth
            intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, eglOpenglEs2Bit,
                EGL10.EGL_NONE
            ),
            // Fallback 2: RGB888 + 16-bit depth (no alpha channel required)
            intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, eglOpenglEs2Bit,
                EGL10.EGL_NONE
            ),
            // Fallback 3: RGB565 + 16-bit depth
            intArrayOf(
                EGL10.EGL_RED_SIZE, 5,
                EGL10.EGL_GREEN_SIZE, 6,
                EGL10.EGL_BLUE_SIZE, 5,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, eglOpenglEs2Bit,
                EGL10.EGL_NONE
            ),
            // Fallback 4: Any GLES2 config
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, eglOpenglEs2Bit,
                EGL10.EGL_NONE
            ),
            // Fallback 5: Any valid EGL config
            intArrayOf(EGL10.EGL_NONE)
        )

        val numConfig = IntArray(1)
        val configs = arrayOfNulls<EGLConfig>(1)
        for (spec in candidateSpecs) {
            if (egl.eglChooseConfig(display, spec, configs, 1, numConfig) &&
                numConfig[0] > 0 &&
                configs[0] != null
            ) {
                return configs[0]!!
            }
        }
        throw IllegalStateException("No compatible OpenGL ES 2.0 EGLConfig available on this device.")
    }
}

class HouseGLRenderer(
    val camera: CameraController,
    private val onFirstFrameRendered: () -> Unit = {},
    private val onRenderError: (String) -> Unit = {}
) : GLSurfaceView.Renderer {

    private var meshProgram = 0
    private var lineProgram = 0

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewportWidth = 1
    private var viewportHeight = 1

    @Volatile private var pendingMesh: HouseMeshData? = null
    @Volatile private var lastMesh: HouseMeshData? = null
    private var triBuffer: FloatBuffer? = null
    private var triCount = 0
    private var lineBuffer: FloatBuffer? = null
    private var lineCount = 0

    @Volatile private var firstFrameNotified = false
    @Volatile private var pendingSnapshotCallback: ((Bitmap) -> Unit)? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun updateMesh(mesh: HouseMeshData) {
        lastMesh = mesh
        pendingMesh = mesh
        camera.updateModelBounds(mesh.modelSpanFt, mesh.totalHeightFt)
    }

    fun requestSnapshot(onCaptured: (Bitmap) -> Unit) {
        pendingSnapshotCallback = onCaptured
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            // Clear architectural daylight sky tint
            GLES20.glClearColor(0.84f, 0.91f, 0.97f, 1.0f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glDepthFunc(GLES20.GL_LEQUAL)
            GLES20.glDisable(GLES20.GL_CULL_FACE) // Render both sides cleanly for cutaway / interior walkthrough
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

            meshProgram = createProgram(MESH_VERTEX_SHADER, MESH_FRAGMENT_SHADER)
            lineProgram = createProgram(LINE_VERTEX_SHADER, LINE_FRAGMENT_SHADER)

            if (meshProgram == 0 || lineProgram == 0) {
                notifyError("Failed to compile OpenGL ES 2.0 shaders")
                return
            }

            // Re-queue lastMesh after surface recreation / pause-resume so canvas never stays blank
            if (pendingMesh == null && lastMesh != null) {
                pendingMesh = lastMesh
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onSurfaceCreated failed", t)
            notifyError(t.message ?: "3D graphics initialization error")
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        Matrix.perspectiveM(projectionMatrix, 0, 48f, aspect, 0.4f, 500f)
    }

    override fun onDrawFrame(gl: GL10?) {
        try {
            uploadPendingMeshIfNeeded()
            camera.stepAnimation()

            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            val cam = camera.computeCameraVectors()
            Matrix.setLookAtM(
                viewMatrix, 0,
                cam.eyeX, cam.eyeY, cam.eyeZ,
                cam.lookX, cam.lookY, cam.lookZ,
                0f, 1f, 0f
            )
            Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

            drawLines()
            drawTriangles()

            if (!firstFrameNotified && (triCount > 0 || lineCount > 0)) {
                firstFrameNotified = true
                mainHandler.post { onFirstFrameRendered() }
            }

            val captureCb = pendingSnapshotCallback
            if (captureCb != null) {
                pendingSnapshotCallback = null
                val bmp = captureCurrentFramebuffer(viewportWidth, viewportHeight)
                if (bmp != null) {
                    mainHandler.post { captureCb(bmp) }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onDrawFrame failed", t)
            notifyError(t.message ?: "3D frame render error")
        }
    }

    private fun uploadPendingMeshIfNeeded() {
        val mesh = pendingMesh ?: return
        pendingMesh = null

        triCount = mesh.triangleVertexCount
        triBuffer = if (mesh.triangleVertices.isNotEmpty() && triCount > 0) {
            ByteBuffer.allocateDirect(mesh.triangleVertices.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(mesh.triangleVertices)
                    position(0)
                }
        } else null

        lineCount = mesh.lineVertexCount
        lineBuffer = if (mesh.lineVertices.isNotEmpty() && lineCount > 0) {
            ByteBuffer.allocateDirect(mesh.lineVertices.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(mesh.lineVertices)
                    position(0)
                }
        } else null
    }

    private fun drawTriangles() {
        val buf = triBuffer ?: return
        if (triCount <= 0 || meshProgram == 0) return

        GLES20.glUseProgram(meshProgram)
        val uMvp = GLES20.glGetUniformLocation(meshProgram, "uMVPMatrix")
        val uSunDir = GLES20.glGetUniformLocation(meshProgram, "uSunDir")
        if (uMvp >= 0) GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        if (uSunDir >= 0) GLES20.glUniform3f(uSunDir, 0.55f, 0.78f, 0.30f)

        val stride = 10 * 4
        val aPos = GLES20.glGetAttribLocation(meshProgram, "aPosition")
        val aNorm = GLES20.glGetAttribLocation(meshProgram, "aNormal")
        val aColor = GLES20.glGetAttribLocation(meshProgram, "aColor")
        if (aPos < 0 || aNorm < 0 || aColor < 0) return

        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, triCount)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNorm)
        GLES20.glDisableVertexAttribArray(aColor)
    }

    private fun drawLines() {
        val buf = lineBuffer ?: return
        if (lineCount <= 0 || lineProgram == 0) return

        GLES20.glUseProgram(lineProgram)
        val uMvp = GLES20.glGetUniformLocation(lineProgram, "uMVPMatrix")
        if (uMvp >= 0) GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glLineWidth(1.5f)

        val stride = 7 * 4
        val aPos = GLES20.glGetAttribLocation(lineProgram, "aPosition")
        val aColor = GLES20.glGetAttribLocation(lineProgram, "aColor")
        if (aPos < 0 || aColor < 0) return

        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_LINES, 0, lineCount)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aColor)
    }

    private fun captureCurrentFramebuffer(w: Int, h: Int): Bitmap? {
        return try {
            if (w <= 0 || h <= 0) return null
            val pixelBuffer = IntBuffer.allocate(w * h)
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuffer)
            val raw = pixelBuffer.array()
            val flipped = IntArray(w * h)
            for (y in 0 until h) {
                val srcRow = y * w
                val dstRow = (h - 1 - y) * w
                for (x in 0 until w) {
                    val rgba = raw[srcRow + x]
                    val r = rgba and 0xFF
                    val g = (rgba shr 8) and 0xFF
                    val b = (rgba shr 16) and 0xFF
                    val a = (rgba shr 24) and 0xFF
                    flipped[dstRow + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            Bitmap.createBitmap(flipped, w, h, Bitmap.Config.ARGB_8888)
        } catch (t: Throwable) {
            Log.e(TAG, "Framebuffer snapshot capture failed", t)
            null
        }
    }

    private fun notifyError(msg: String) {
        mainHandler.post { onRenderError(msg) }
    }

    private fun createProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        if (vs == 0 || fs == 0) return 0
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            Log.e(TAG, "Program link failed: $log")
            GLES20.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            Log.e(TAG, "Shader compile failed: $log")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val TAG = "HouseGLRenderer"

        private const val MESH_VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vWorldY;
            void main() {
                float nLen = length(aNormal);
                vNormal = nLen > 0.0001 ? (aNormal / nLen) : vec3(0.0, 1.0, 0.0);
                vColor = aColor;
                vWorldY = aPosition.y;
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val MESH_FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uSunDir;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vWorldY;
            void main() {
                float nLen = length(vNormal);
                vec3 n = nLen > 0.0001 ? (vNormal / nLen) : vec3(0.0, 1.0, 0.0);
                if (!gl_FrontFacing) {
                    n = -n;
                }
                vec3 sun = normalize(uSunDir);
                float sunDiff = max(dot(n, sun), 0.0);
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 ambient = mix(vec3(0.46, 0.44, 0.42), vec3(0.62, 0.68, 0.76), hemi);
                float ao = clamp(0.88 + vWorldY * 0.012, 0.86, 1.04);
                vec3 lit = vColor.rgb * (ambient * 0.72 + vec3(1.0, 0.96, 0.90) * sunDiff * 0.62) * ao;
                gl_FragColor = vec4(clamp(lit, 0.0, 1.0), vColor.a);
            }
        """

        private const val LINE_VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            attribute vec3 aPosition;
            attribute vec4 aColor;
            varying vec4 vColor;
            void main() {
                vColor = aColor;
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val LINE_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec4 vColor;
            void main() {
                gl_FragColor = vColor;
            }
        """
    }
}
