package io.scenecapture.render.gl

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.Surface

/**
 * Vista `GLSurfaceView` (OpenGL ES 3.0) en modo `RENDERMODE_WHEN_DIRTY` para renderizado eficiente
 * de Focus Peaking, Zebras y False Color sobre el stream de Camera2.
 */
class GlCameraPreviewView(
    context: Context,
    onSurfaceAvailable: (Surface) -> Unit,
) : GLSurfaceView(context) {
    private var released = false
    private val renderer: CameraGlRenderer

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        renderer = CameraGlRenderer(
            onSurfaceReady = { surface, _ ->
                if (!released) {
                    onSurfaceAvailable(surface)
                }
            },
            onFrameAvailable = {
                if (!released) {
                    requestRender()
                }
            },
        )
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun setShaderMode(mode: ViewfinderShaderMode) {
        if (renderer.shaderMode != mode) {
            renderer.shaderMode = mode
            requestRender()
        }
    }

    fun updateBufferSize(width: Int, height: Int) {
        renderer.updateBufferSize(width, height)
    }

    fun release() {
        if (released) return
        released = true
        queueEvent { renderer.release() }
        onPause()
    }
}
