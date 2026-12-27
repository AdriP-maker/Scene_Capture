package io.scenecapture.render.gl

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Renderer OpenGL ES 3.0 que recibe frames de Camera2 mediante `SurfaceTexture` OES y ejecuta
 * Focus Peaking (Sobel), Zebras (≥ 95 % IRE) o False Color broadcast en GPU.
 */
class CameraGlRenderer(
    private val onSurfaceReady: (Surface, SurfaceTexture) -> Unit,
    private val onFrameAvailable: () -> Unit,
) : GLSurfaceView.Renderer {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var shaderMode: ViewfinderShaderMode = ViewfinderShaderMode.OFF

    @Volatile
    var peakingThreshold: Float = 0.22f

    @Volatile
    var zebraThreshold: Float = 0.95f

    @Volatile
    private var bokehStrength: Float = 0f

    @Volatile
    private var anamorphicScaleX: Float = 1f

    @Volatile
    private var focusCenterX: Float = 0.5f

    @Volatile
    private var focusCenterY: Float = 0.5f

    @Volatile
    private var focusRadiusX: Float = 0.25f

    @Volatile
    private var focusRadiusY: Float = 0.25f

    @Volatile
    private var texWidth: Int = 1280

    @Volatile
    private var texHeight: Int = 720

    @Volatile
    private var cropScaleX: Float = 1f

    @Volatile
    private var cropScaleY: Float = 1f

    private val texMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private var programId = 0
    private var oesTextureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var cameraSurface: Surface? = null

    private var uTexMatrixLoc = -1
    private var uCropScaleLoc = -1
    private var uModeLoc = -1
    private var uTexSizeLoc = -1
    private var uPeakingLoc = -1
    private var uZebraLoc = -1
    private var uTextureLoc = -1
    private var uBokehStrengthLoc = -1
    private var uAnamorphicScaleXLoc = -1
    private var uFocusCenterLoc = -1
    private var uFocusRadiiLoc = -1

    private val quadVertices: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_COORDS.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(QUAD_COORDS)
        .apply { position(0) }

    private val quadTexCoords: FloatBuffer = ByteBuffer
        .allocateDirect(TEX_COORDS.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(TEX_COORDS)
        .apply { position(0) }

    fun updateBufferSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        texWidth = width
        texHeight = height
        surfaceTexture?.setDefaultBufferSize(width, height)
    }

    fun setViewportCrop(scaleX: Float, scaleY: Float) {
        cropScaleX = scaleX.coerceIn(0.2f, 1f)
        cropScaleY = scaleY.coerceIn(0.2f, 1f)
    }

    fun setBokehParams(
        blurStrength: Float,
        anamorphicScaleX: Float,
        focusCenterX: Float,
        focusCenterY: Float,
        focusRadiusX: Float,
        focusRadiusY: Float,
    ) {
        this.bokehStrength = blurStrength.coerceIn(0f, 1f)
        this.anamorphicScaleX = anamorphicScaleX.coerceIn(0.5f, 1f)
        this.focusCenterX = focusCenterX.coerceIn(0f, 1f)
        this.focusCenterY = focusCenterY.coerceIn(0f, 1f)
        this.focusRadiusX = focusRadiusX.coerceIn(0.05f, 0.9f)
        this.focusRadiusY = focusRadiusY.coerceIn(0.05f, 0.9f)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.04f, 0.05f, 0.06f, 1.0f)

        val vert = compileShader(GLES30.GL_VERTEX_SHADER, ViewfinderShaderSources.VERTEX_SHADER)
        val frag = compileShader(GLES30.GL_FRAGMENT_SHADER, ViewfinderShaderSources.FRAGMENT_SHADER)
        programId = linkProgram(vert, frag)
        GLES30.glDeleteShader(vert)
        GLES30.glDeleteShader(frag)

        uTexMatrixLoc = GLES30.glGetUniformLocation(programId, "uTexMatrix")
        uCropScaleLoc = GLES30.glGetUniformLocation(programId, "uCropScale")
        uModeLoc = GLES30.glGetUniformLocation(programId, "uMode")
        uTexSizeLoc = GLES30.glGetUniformLocation(programId, "uTexSize")
        uPeakingLoc = GLES30.glGetUniformLocation(programId, "uPeakingThreshold")
        uZebraLoc = GLES30.glGetUniformLocation(programId, "uZebraThreshold")
        uTextureLoc = GLES30.glGetUniformLocation(programId, "uTexture")
        uBokehStrengthLoc = GLES30.glGetUniformLocation(programId, "uBokehStrength")
        uAnamorphicScaleXLoc = GLES30.glGetUniformLocation(programId, "uAnamorphicScaleX")
        uFocusCenterLoc = GLES30.glGetUniformLocation(programId, "uFocusCenter")
        uFocusRadiiLoc = GLES30.glGetUniformLocation(programId, "uFocusRadii")

        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        oesTextureId = texIds[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        val st = SurfaceTexture(oesTextureId).apply {
            setDefaultBufferSize(texWidth, texHeight)
            setOnFrameAvailableListener { onFrameAvailable() }
        }
        val surface = Surface(st)
        surfaceTexture = st
        cameraSurface = surface

        mainHandler.post { onSurfaceReady(surface, st) }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val st = surfaceTexture ?: return
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        st.updateTexImage()
        st.getTransformMatrix(texMatrix)

        GLES30.glUseProgram(programId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES30.glUniform1i(uTextureLoc, 0)
        GLES30.glUniformMatrix4fv(uTexMatrixLoc, 1, false, texMatrix, 0)
        GLES30.glUniform2f(uCropScaleLoc, cropScaleX, cropScaleY)
        GLES30.glUniform1i(uModeLoc, shaderMode.shaderId)
        GLES30.glUniform2f(uTexSizeLoc, texWidth.toFloat(), texHeight.toFloat())
        GLES30.glUniform1f(uPeakingLoc, peakingThreshold)
        GLES30.glUniform1f(uZebraLoc, zebraThreshold)
        GLES30.glUniform1f(uBokehStrengthLoc, bokehStrength)
        GLES30.glUniform1f(uAnamorphicScaleXLoc, anamorphicScaleX)
        GLES30.glUniform2f(uFocusCenterLoc, focusCenterX, focusCenterY)
        GLES30.glUniform2f(uFocusRadiiLoc, focusRadiusX, focusRadiusY)

        quadVertices.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, quadVertices)

        quadTexCoords.position(0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 0, quadTexCoords)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    fun release() {
        cameraSurface?.release()
        cameraSurface = null
        surfaceTexture?.setOnFrameAvailableListener(null)
        surfaceTexture?.release()
        surfaceTexture = null
        if (programId != 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
        if (oesTextureId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
            oesTextureId = 0
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val info = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            error("GLSL compile error: $info")
        }
        return shader
    }

    private fun linkProgram(vert: Int, frag: Int): Int {
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vert)
        GLES30.glAttachShader(prog, frag)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val info = GLES30.glGetProgramInfoLog(prog)
            GLES30.glDeleteProgram(prog)
            error("GLSL link error: $info")
        }
        return prog
    }

    private companion object {
        val QUAD_COORDS = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f,
        )
        val TEX_COORDS = floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f,
        )
    }
}
