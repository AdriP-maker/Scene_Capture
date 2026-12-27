package io.scenecapture.render.gl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShaderSourceValidationTest {
    @Test
    fun vertexAndFragmentUseEssl300AndOesExtension() {
        assertTrue(ViewfinderShaderSources.VERTEX_SHADER.startsWith("#version 300 es"))
        assertTrue(ViewfinderShaderSources.FRAGMENT_SHADER.startsWith("#version 300 es"))
        assertTrue(ViewfinderShaderSources.FRAGMENT_SHADER.contains("GL_OES_EGL_image_external_essl3"))
        assertTrue(ViewfinderShaderSources.FRAGMENT_SHADER.contains("samplerExternalOES"))
    }

    @Test
    fun shadersExposeRequiredUniforms() {
        assertTrue(ViewfinderShaderSources.VERTEX_SHADER.contains("uniform mat4 uTexMatrix;"))
        assertTrue(ViewfinderShaderSources.VERTEX_SHADER.contains("out vec2 vScreenCoord;"))
        val frag = ViewfinderShaderSources.FRAGMENT_SHADER
        assertTrue(frag.contains("uniform int uMode;"))
        assertTrue(frag.contains("uniform vec2 uTexSize;"))
        assertTrue(frag.contains("uniform float uPeakingThreshold;"))
        assertTrue(frag.contains("uniform float uZebraThreshold;"))
        assertTrue(frag.contains("uniform float uBokehStrength;"))
        assertTrue(frag.contains("uniform float uAnamorphicScaleX;"))
        assertTrue(frag.contains("uniform vec2 uFocusCenter;"))
        assertTrue(frag.contains("uniform vec2 uFocusRadii;"))
        assertTrue(frag.contains("in vec2 vScreenCoord;"))
    }

    @Test
    fun shaderModeIdsMatchFragmentBranches() {
        assertEquals(0, ViewfinderShaderMode.OFF.shaderId)
        assertEquals(1, ViewfinderShaderMode.FOCUS_PEAKING.shaderId)
        assertEquals(2, ViewfinderShaderMode.ZEBRAS.shaderId)
        assertEquals(3, ViewfinderShaderMode.FALSE_COLOR.shaderId)
        assertEquals(4, ViewfinderShaderMode.BOKEH_PREVIEW.shaderId)

        val frag = ViewfinderShaderSources.FRAGMENT_SHADER
        assertTrue(frag.contains("uMode == 0"))
        assertTrue(frag.contains("uMode == 1"))
        assertTrue(frag.contains("uMode == 2"))
        assertTrue(frag.contains("uMode == 3"))
        assertTrue(frag.contains("uMode == 4"))
    }
}
