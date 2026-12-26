package io.scenecapture.core.vision

/** Dirección dominante de la luz inferida sobre la imagen ya orientada (upright). */
enum class LightingDirection {
    FRONT_EVEN,
    LEFT_SIDE,
    RIGHT_SIDE,
    TOP_DOWN,
    BACKLIT,
    LOW_KEY,
}

/** Calidad tonal y contraste global de la escena. */
enum class LightingQuality {
    SOFT_EVEN,
    BALANCED,
    HARD_HIGH_CONTRAST,
    CLIPPED_HIGHLIGHTS,
    UNDEREXPOSED,
}

/** Equilibrio espacial del sujeto principal respecto a la regla de tercios. */
enum class FramingBalance {
    CENTERED,
    RULE_OF_THIRDS_LEFT,
    RULE_OF_THIRDS_RIGHT,
    TOP_HEAVY,
    BOTTOM_HEAVY,
    UNIFORM,
}

/** Caja normalizada (`0..1` en espacio upright) del área de mayor saliencia. */
data class SubjectRoi(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float,
)

/** Resumen ligero del análisis local de luminancia, iluminación y encuadre. */
data class SceneAnalysisResult(
    val histogram32: IntArray,
    val meanLuma: Float,
    val stdDevLuma: Float,
    val highlightClipPct: Float,
    val shadowCrushPct: Float,
    val lightingDirection: LightingDirection,
    val lightingQuality: LightingQuality,
    val framingBalance: FramingBalance,
    val subjectRoi: SubjectRoi?,
    val timestampMs: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SceneAnalysisResult) return false
        return histogram32.contentEquals(other.histogram32) &&
            meanLuma == other.meanLuma &&
            stdDevLuma == other.stdDevLuma &&
            highlightClipPct == other.highlightClipPct &&
            shadowCrushPct == other.shadowCrushPct &&
            lightingDirection == other.lightingDirection &&
            lightingQuality == other.lightingQuality &&
            framingBalance == other.framingBalance &&
            subjectRoi == other.subjectRoi &&
            timestampMs == other.timestampMs
    }

    override fun hashCode(): Int {
        var result = histogram32.contentHashCode()
        result = 31 * result + meanLuma.hashCode()
        result = 31 * result + stdDevLuma.hashCode()
        result = 31 * result + highlightClipPct.hashCode()
        result = 31 * result + shadowCrushPct.hashCode()
        result = 31 * result + lightingDirection.hashCode()
        result = 31 * result + lightingQuality.hashCode()
        result = 31 * result + framingBalance.hashCode()
        result = 31 * result + (subjectRoi?.hashCode() ?: 0)
        result = 31 * result + timestampMs.hashCode()
        return result
    }
}
