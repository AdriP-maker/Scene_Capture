package io.scenecapture.render.gl

/** Modos de shader GPU (OpenGL ES 3.0) acelerados en tiempo real sobre el stream de cámara. */
enum class ViewfinderShaderMode(val shaderId: Int) {
    OFF(0),
    FOCUS_PEAKING(1),
    ZEBRAS(2),
    FALSE_COLOR(3),
    BOKEH_PREVIEW(4),
}

/**
 * Shaders ESSL 3.00 para muestreo directo `GL_TEXTURE_EXTERNAL_OES`:
 * - `0` (`OFF`): passthrough
 * - `1` (`FOCUS_PEAKING`): filtro Sobel 3×3 sobre luminancia con realce verde brillante
 * - `2` (`ZEBRAS`): tramado diagonal en altas luces ≥ `uZebraThreshold` (95 % IRE)
 * - `3` (`FALSE_COLOR`): bandas broadcast de exposición IRE (sombras → piel → altas luces)
 * - `4` (`BOKEH_PREVIEW`): disco de desenfoque Vogel spiral de 16 muestras ponderado por altas luces
 */
object ViewfinderShaderSources {
    val VERTEX_SHADER: String = """
        #version 300 es
        layout(location = 0) in vec2 aPosition;
        layout(location = 1) in vec2 aTexCoord;
        uniform mat4 uTexMatrix;
        uniform vec2 uCropScale;
        out vec2 vTexCoord;
        out vec2 vScreenCoord;
        void main() {
            gl_Position = vec4(aPosition, 0.0, 1.0);
            vec2 croppedUv = (aTexCoord - vec2(0.5)) * uCropScale + vec2(0.5);
            vec4 transformed = uTexMatrix * vec4(croppedUv, 0.0, 1.0);
            vTexCoord = transformed.xy;
            vScreenCoord = vec2(aTexCoord.x, 1.0 - aTexCoord.y);
        }
    """.trimIndent()

    val FRAGMENT_SHADER: String = """
        #version 300 es
        #extension GL_OES_EGL_image_external_essl3 : require
        precision mediump float;

        uniform samplerExternalOES uTexture;
        uniform int uMode;
        uniform vec2 uTexSize;
        uniform float uPeakingThreshold;
        uniform float uZebraThreshold;
        uniform float uBokehStrength;
        uniform float uAnamorphicScaleX;
        uniform vec2 uFocusCenter;
        uniform vec2 uFocusRadii;

        in vec2 vTexCoord;
        in vec2 vScreenCoord;
        out vec4 fragColor;

        float lumaOf(vec3 rgb) {
            return dot(rgb, vec3(0.2126, 0.7152, 0.0722));
        }

        void main() {
            vec3 color = texture(uTexture, vTexCoord).rgb;
            if (uMode == 0) {
                fragColor = vec4(color, 1.0);
                return;
            }

            float y = lumaOf(color);
            if (uMode == 1) {
                vec2 texel = 1.0 / max(uTexSize, vec2(1.0));
                float tl = lumaOf(texture(uTexture, vTexCoord + vec2(-texel.x, -texel.y)).rgb);
                float tc = lumaOf(texture(uTexture, vTexCoord + vec2(0.0, -texel.y)).rgb);
                float tr = lumaOf(texture(uTexture, vTexCoord + vec2(texel.x, -texel.y)).rgb);
                float ml = lumaOf(texture(uTexture, vTexCoord + vec2(-texel.x, 0.0)).rgb);
                float mr = lumaOf(texture(uTexture, vTexCoord + vec2(texel.x, 0.0)).rgb);
                float bl = lumaOf(texture(uTexture, vTexCoord + vec2(-texel.x, texel.y)).rgb);
                float bc = lumaOf(texture(uTexture, vTexCoord + vec2(0.0, texel.y)).rgb);
                float br = lumaOf(texture(uTexture, vTexCoord + vec2(texel.x, texel.y)).rgb);

                float gx = -tl - 2.0 * ml - bl + tr + 2.0 * mr + br;
                float gy = -tl - 2.0 * tc - tr + bl + 2.0 * bc + br;
                float edge = length(vec2(gx, gy));
                if (edge > uPeakingThreshold) {
                    float boost = clamp((edge - uPeakingThreshold) * 3.0, 0.0, 1.0);
                    fragColor = vec4(mix(color, vec3(0.15, 1.0, 0.35), 0.72 + 0.28 * boost), 1.0);
                } else {
                    fragColor = vec4(color * 0.85, 1.0);
                }
                return;
            }

            if (uMode == 2) {
                if (y >= uZebraThreshold) {
                    float stripe = mod(gl_FragCoord.x + gl_FragCoord.y, 12.0);
                    if (stripe < 5.0) {
                        fragColor = vec4(1.0, 0.22, 0.22, 1.0);
                    } else {
                        fragColor = vec4(color * 0.7, 1.0);
                    }
                } else {
                    fragColor = vec4(color, 1.0);
                }
                return;
            }

            if (uMode == 3) {
                // Broadcast False Color IRE bands
                vec3 fc;
                if (y < 0.05) {
                    fc = vec3(0.45, 0.0, 0.75);        // Subexpuesto extremo (<5% IRE)
                } else if (y < 0.12) {
                    fc = vec3(0.08, 0.25, 0.95);       // Sombras profundas (5-12% IRE)
                } else if (y < 0.42) {
                    fc = vec3(y);                      // Tonos medios oscuros en gris
                } else if (y < 0.50) {
                    fc = vec3(0.10, 0.82, 0.32);       // Gris medio 18% (42-50% IRE)
                } else if (y < 0.65) {
                    fc = vec3(y);                      // Tonos medios en gris
                } else if (y < 0.75) {
                    fc = vec3(1.0, 0.52, 0.75);        // Piel clara (65-75% IRE)
                } else if (y < 0.90) {
                    fc = vec3(y);                      // Altas luces en gris
                } else if (y < 0.95) {
                    fc = vec3(1.0, 0.92, 0.12);        // Cerca de recorte (90-95% IRE)
                } else {
                    fc = vec3(1.0, 0.08, 0.08);        // Recorte (>95% IRE)
                }
                fragColor = vec4(fc, 1.0);
                return;
            }

            if (uMode == 4) {
                vec2 delta = (vScreenCoord - uFocusCenter) / max(uFocusRadii, vec2(0.05));
                float dist = length(delta);
                float mask = smoothstep(0.65, 1.65, dist);
                float blurAmt = uBokehStrength * mask;
                if (blurAmt < 0.01) {
                    fragColor = vec4(color, 1.0);
                    return;
                }
                vec2 texel = 1.0 / max(uTexSize, vec2(1.0));
                float radiusPx = mix(0.0, 16.0, blurAmt);
                vec2 stepScale = texel * radiusPx * vec2(uAnamorphicScaleX, 1.0);

                float y0 = max(y, 0.0);
                float w0 = 1.0 + 2.5 * (y0 * y0 * y0);
                vec3 acc = color * w0;
                float totalW = w0;
                const float GOLDEN_ANGLE = 2.39996323;
                for (int i = 1; i <= 16; i++) {
                    float fi = float(i);
                    float r = sqrt(fi / 16.0);
                    float theta = fi * GOLDEN_ANGLE;
                    vec2 offset = vec2(cos(theta), sin(theta)) * r * stepScale;
                    vec2 sc = clamp(vTexCoord + offset, vec2(0.0), vec2(1.0));
                    vec3 s = texture(uTexture, sc).rgb;
                    float sl = max(lumaOf(s), 0.0);
                    float w = 1.0 + 2.5 * (sl * sl * sl);
                    acc += s * w;
                    totalW += w;
                }
                fragColor = vec4(acc / max(totalW, 0.001), 1.0);
                return;
            }

            fragColor = vec4(color, 1.0);
        }
    """.trimIndent()
}
