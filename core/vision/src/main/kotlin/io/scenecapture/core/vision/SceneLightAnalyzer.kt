package io.scenecapture.core.vision

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Analizador determinista y 100 % offline del plano Y (YUV_420_888) para asistencia de escena
 * en tiempo real. Diseñado para ejecutarse en `< 1 ms` sobre frames de baja resolución (≤ 320×240).
 */
object SceneLightAnalyzer {
    private const val HIST_BINS = 32
    private const val HIGHLIGHT_CLIP_Y = 242
    private const val SHADOW_CRUSH_Y = 13
    private const val GRID_COLS = 8
    private const val GRID_ROWS = 6
    private const val MIN_DIRECTION_DELTA = 22.0
    private const val MIN_BACKLIT_DELTA = 32.0
    private const val LOW_KEY_MEAN_LUMA = 58.0

    fun analyzeYPlane(
        yPlane: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int,
        rotationCwDeg: Int = 0,
        timestampMs: Long = 0L,
    ): SceneAnalysisResult {
        require(width >= 3 && height >= 3) { "Image dimensions must be >= 3x3 (got ${width}x${height})" }
        require(rowStride >= width) { "rowStride ($rowStride) must be >= width ($width)" }
        require(yPlane.size >= (height - 1) * rowStride + width) {
            "yPlane buffer too small: ${yPlane.size} bytes for ${width}x${height} stride=$rowStride"
        }

        val normalizedRot = ((rotationCwDeg % 360) + 360) % 360
        val sampleStep = max(1, min(width, height) / 96)

        val bins = IntArray(HIST_BINS)
        val zoneSum = DoubleArray(9)
        val zoneCount = IntArray(9)
        val cellEnergy = DoubleArray(GRID_COLS * GRID_ROWS)
        val cellCount = IntArray(GRID_COLS * GRID_ROWS)

        var totalSamples = 0
        var clipCount = 0
        var crushCount = 0
        var sumY = 0.0
        var sumYSq = 0.0

        val uprightW = if (normalizedRot == 90 || normalizedRot == 270) height else width
        val uprightH = if (normalizedRot == 90 || normalizedRot == 270) width else height

        var y = 0
        while (y < height) {
            val rowOffset = y * rowStride
            val rowNextOffset = min(height - 1, y + sampleStep) * rowStride
            var x = 0
            while (x < width) {
                val luma = yPlane[rowOffset + x].toInt() and 0xFF
                bins[(luma * HIST_BINS) / 256]++
                totalSamples++
                sumY += luma
                sumYSq += luma.toDouble() * luma.toDouble()
                if (luma >= HIGHLIGHT_CLIP_Y) clipCount++
                if (luma <= SHADOW_CRUSH_Y) crushCount++

                val xNext = min(width - 1, x + sampleStep)
                val gx = abs((yPlane[rowOffset + xNext].toInt() and 0xFF) - luma)
                val gy = abs((yPlane[rowNextOffset + x].toInt() and 0xFF) - luma)
                val grad = (gx + gy).toDouble()

                val ux: Int
                val uy: Int
                when (normalizedRot) {
                    90 -> {
                        ux = height - 1 - y
                        uy = x
                    }
                    180 -> {
                        ux = width - 1 - x
                        uy = height - 1 - y
                    }
                    270 -> {
                        ux = y
                        uy = width - 1 - x
                    }
                    else -> {
                        ux = x
                        uy = y
                    }
                }

                val zx = ((ux * 3) / uprightW).coerceIn(0, 2)
                val zy = ((uy * 3) / uprightH).coerceIn(0, 2)
                val zIdx = zy * 3 + zx
                zoneSum[zIdx] += luma
                zoneCount[zIdx]++

                val cx = ((ux * GRID_COLS) / uprightW).coerceIn(0, GRID_COLS - 1)
                val cy = ((uy * GRID_ROWS) / uprightH).coerceIn(0, GRID_ROWS - 1)
                val cIdx = cy * GRID_COLS + cx
                cellEnergy[cIdx] += grad
                cellCount[cIdx]++

                x += sampleStep
            }
            y += sampleStep
        }

        val maxBin = bins.maxOrNull()?.coerceAtLeast(1) ?: 1
        val normalizedHist = IntArray(HIST_BINS) { i ->
            ((bins[i] * 100.0) / maxBin).toInt().coerceIn(0, 100)
        }

        val mean = sumY / totalSamples.coerceAtLeast(1)
        val variance = (sumYSq / totalSamples.coerceAtLeast(1) - mean * mean).coerceAtLeast(0.0)
        val stdDev = sqrt(variance)
        val clipPct = (clipCount * 100.0) / totalSamples.coerceAtLeast(1)
        val crushPct = (crushCount * 100.0) / totalSamples.coerceAtLeast(1)

        val zoneMean = DoubleArray(9) { i ->
            if (zoneCount[i] > 0) zoneSum[i] / zoneCount[i] else mean
        }
        val leftMean = (zoneMean[0] + zoneMean[3] + zoneMean[6]) / 3.0
        val rightMean = (zoneMean[2] + zoneMean[5] + zoneMean[8]) / 3.0
        val topMean = (zoneMean[0] + zoneMean[1] + zoneMean[2]) / 3.0
        val bottomMean = (zoneMean[6] + zoneMean[7] + zoneMean[8]) / 3.0
        val centerMean = zoneMean[4]
        val outerMean = (
            zoneMean[0] + zoneMean[1] + zoneMean[2] +
                zoneMean[3] + zoneMean[5] +
                zoneMean[6] + zoneMean[7] + zoneMean[8]
            ) / 8.0

        val direction = when {
            outerMean - centerMean >= MIN_BACKLIT_DELTA && centerMean < 145.0 -> LightingDirection.BACKLIT
            mean < LOW_KEY_MEAN_LUMA -> LightingDirection.LOW_KEY
            leftMean - rightMean >= MIN_DIRECTION_DELTA -> LightingDirection.LEFT_SIDE
            rightMean - leftMean >= MIN_DIRECTION_DELTA -> LightingDirection.RIGHT_SIDE
            topMean - bottomMean >= MIN_DIRECTION_DELTA -> LightingDirection.TOP_DOWN
            else -> LightingDirection.FRONT_EVEN
        }

        val quality = when {
            clipPct >= 8.0 -> LightingQuality.CLIPPED_HIGHLIGHTS
            crushPct >= 28.0 || mean < 52.0 -> LightingQuality.UNDEREXPOSED
            stdDev >= 64.0 -> LightingQuality.HARD_HIGH_CONTRAST
            stdDev <= 30.0 -> LightingQuality.SOFT_EVEN
            else -> LightingQuality.BALANCED
        }

        val cellAvg = DoubleArray(cellEnergy.size) { i ->
            if (cellCount[i] > 0) cellEnergy[i] / cellCount[i] else 0.0
        }
        val meanEnergy = cellAvg.average()
        val maxEnergy = cellAvg.maxOrNull() ?: 0.0
        val (roi, balance) = computeRoiAndBalance(cellAvg, meanEnergy, maxEnergy)

        return SceneAnalysisResult(
            histogram32 = normalizedHist,
            meanLuma = mean.toFloat(),
            stdDevLuma = stdDev.toFloat(),
            highlightClipPct = clipPct.toFloat(),
            shadowCrushPct = crushPct.toFloat(),
            lightingDirection = direction,
            lightingQuality = quality,
            framingBalance = balance,
            subjectRoi = roi,
            timestampMs = timestampMs,
        )
    }

    private fun computeRoiAndBalance(
        cellAvg: DoubleArray,
        meanEnergy: Double,
        maxEnergy: Double,
    ): Pair<SubjectRoi?, FramingBalance> {
        // Escena casi plana (sin gradientes claros): encuadre uniforme sin caja de sujeto.
        if (maxEnergy < 10.0 || maxEnergy < meanEnergy * 1.45) {
            return null to FramingBalance.UNIFORM
        }

        val threshold = max(meanEnergy * 1.35, maxEnergy * 0.45)
        var minCol = GRID_COLS
        var maxCol = -1
        var minRow = GRID_ROWS
        var maxRow = -1
        var weightedX = 0.0
        var weightedY = 0.0
        var totalWeight = 0.0

        for (r in 0 until GRID_ROWS) {
            for (c in 0 until GRID_COLS) {
                val e = cellAvg[r * GRID_COLS + c]
                if (e >= threshold) {
                    if (c < minCol) minCol = c
                    if (c > maxCol) maxCol = c
                    if (r < minRow) minRow = r
                    if (r > maxRow) maxRow = r
                    weightedX += (c + 0.5) * e
                    weightedY += (r + 0.5) * e
                    totalWeight += e
                }
            }
        }

        if (maxCol < minCol || totalWeight <= 0.0) {
            return null to FramingBalance.UNIFORM
        }

        val normCx = (weightedX / totalWeight) / GRID_COLS
        val normCy = (weightedY / totalWeight) / GRID_ROWS
        val balance = when {
            normCx < 0.40 -> FramingBalance.RULE_OF_THIRDS_LEFT
            normCx > 0.60 -> FramingBalance.RULE_OF_THIRDS_RIGHT
            normCy < 0.38 -> FramingBalance.TOP_HEAVY
            normCy > 0.64 -> FramingBalance.BOTTOM_HEAVY
            else -> FramingBalance.CENTERED
        }

        val confidence = ((maxEnergy - meanEnergy) / max(maxEnergy, 1.0)).toFloat().coerceIn(0.25f, 1.0f)
        val roi = SubjectRoi(
            left = (minCol.toFloat() / GRID_COLS).coerceIn(0f, 1f),
            top = (minRow.toFloat() / GRID_ROWS).coerceIn(0f, 1f),
            right = ((maxCol + 1).toFloat() / GRID_COLS).coerceIn(0f, 1f),
            bottom = ((maxRow + 1).toFloat() / GRID_ROWS).coerceIn(0f, 1f),
            confidence = confidence,
        )
        return roi to balance
    }
}
