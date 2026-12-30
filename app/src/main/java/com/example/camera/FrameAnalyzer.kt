package com.example.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy

/**
 * Throttled low-resolution luma analyzer for live histogram and simple offline scene tips.
 * Reuses a single IntArray buffer so GC pressure stays near zero on low-end phones.
 */
class FrameAnalyzer(
    private val onStats: (bins: FloatArray, sceneHint: String?) -> Unit
) : ImageAnalysis.Analyzer {

    private val rawBins = IntArray(BINS)
    private val normBins = FloatArray(BINS)
    private var lastEmitMs = 0L

    override fun analyze(image: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastEmitMs < EMIT_INTERVAL_MS) {
            image.close()
            return
        }
        lastEmitMs = now

        try {
            val plane = image.planes.firstOrNull()
            if (plane == null) {
                image.close()
                return
            }
            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val width = image.width
            val height = image.height

            rawBins.fill(0)
            var sumLuma = 0L
            var sampleCount = 0
            val step = 6

            var y = 0
            while (y < height) {
                val rowOffset = y * rowStride
                var x = 0
                while (x < width) {
                    val idx = rowOffset + x
                    if (idx < buffer.limit()) {
                        val luma = buffer.get(idx).toInt() and 0xFF
                        val bin = (luma * BINS) / 256
                        rawBins[bin.coerceIn(0, BINS - 1)]++
                        sumLuma += luma
                        sampleCount++
                    }
                    x += step
                }
                y += step
            }

            if (sampleCount > 0) {
                val maxBin = rawBins.maxOrNull()?.coerceAtLeast(1) ?: 1
                for (i in 0 until BINS) {
                    normBins[i] = rawBins[i].toFloat() / maxBin.toFloat()
                }
                val avgLuma = sumLuma / sampleCount
                val clippedHigh = rawBins[BINS - 1] + rawBins[BINS - 2]
                val clippedLow = rawBins[0] + rawBins[1]
                val hint = when {
                    avgLuma < 48 -> "Low light · Try Night"
                    clippedHigh > sampleCount * 0.22f -> "Bright highlights · Lower EV"
                    clippedLow > sampleCount * 0.30f && clippedHigh > sampleCount * 0.12f -> "High contrast scene"
                    else -> null
                }
                onStats(normBins.copyOf(), hint)
            }
        } catch (_: Exception) {
        } finally {
            image.close()
        }
    }

    companion object {
        private const val BINS = 28
        private const val EMIT_INTERVAL_MS = 140L // ~7 fps max for minimal battery usage
    }
}
