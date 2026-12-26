package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.hypot

data class StrokePoint(val x: Float, val y: Float)

data class HanziStrokeData(
    val char: String,
    val strokePaths: List<String>,
    val medians: List<List<StrokePoint>>,
    val radicalStrokeIndices: Set<Int>
) {
    val strokeCount: Int get() = strokePaths.size.coerceAtMost(medians.size)

    fun isRadicalStroke(index: Int): Boolean = index in radicalStrokeIndices
}

/**
 * Loads bundled Make Me A Hanzi / hanzi-writer-data stroke order geometry
 * from assets/hanzi_strokes.json for 100% offline animated stroke order diagrams.
 */
class HanziStrokeRepository(private val context: Context) {

    @Volatile
    private var cachedMap: Map<String, HanziStrokeData>? = null

    suspend fun loadAll(): Map<String, HanziStrokeData> = withContext(Dispatchers.IO) {
        cachedMap?.let { return@withContext it }
        val rawJson = context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        parseStrokeJson(rawJson).also { cachedMap = it }
    }

    companion object {
        const val ASSET_NAME = "hanzi_strokes.json"

        fun parseStrokeJson(rawJson: String): Map<String, HanziStrokeData> {
            val root = JSONObject(rawJson)
            val result = LinkedHashMap<String, HanziStrokeData>(root.length())
            val keys = root.keys()
            while (keys.hasNext()) {
                val ch = keys.next()
                val obj = root.optJSONObject(ch) ?: continue

                val strokesJson = obj.optJSONArray("strokes") ?: continue
                val strokePaths = buildList(strokesJson.length()) {
                    for (i in 0 until strokesJson.length()) {
                        val path = strokesJson.optString(i)
                        if (path.isNotBlank()) add(path)
                    }
                }

                val mediansJson = obj.optJSONArray("medians") ?: continue
                val medians = buildList(mediansJson.length()) {
                    for (i in 0 until mediansJson.length()) {
                        val ptsArray = mediansJson.optJSONArray(i) ?: continue
                        val pts = buildList(ptsArray.length()) {
                            for (j in 0 until ptsArray.length()) {
                                val pair = ptsArray.optJSONArray(j) ?: continue
                                if (pair.length() >= 2) {
                                    add(
                                        StrokePoint(
                                            x = pair.optDouble(0, 0.0).toFloat(),
                                            y = pair.optDouble(1, 0.0).toFloat()
                                        )
                                    )
                                }
                            }
                        }
                        if (pts.isNotEmpty()) add(pts)
                    }
                }

                val radJson = obj.optJSONArray("radStrokes")
                val radIndices = buildSet {
                    if (radJson != null) {
                        for (i in 0 until radJson.length()) {
                            add(radJson.optInt(i))
                        }
                    }
                }

                if (strokePaths.isNotEmpty() && medians.isNotEmpty()) {
                    result[ch] = HanziStrokeData(
                        char = ch,
                        strokePaths = strokePaths,
                        medians = medians,
                        radicalStrokeIndices = radIndices
                    )
                }
            }
            return result
        }

        /**
         * Returns the polyline points truncated smoothly at [progress] in [0f, 1f]
         * based on cumulative arc length along [points].
         */
        fun sliceMedian(points: List<StrokePoint>, progress: Float): List<StrokePoint> {
            if (points.isEmpty()) return emptyList()
            val clamped = progress.coerceIn(0f, 1f)
            if (points.size == 1 || clamped >= 1f) return points
            if (clamped <= 0f) return listOf(points.first())

            var totalLength = 0f
            val segLengths = FloatArray(points.size - 1)
            for (i in 0 until points.size - 1) {
                val len = hypot(points[i + 1].x - points[i].x, points[i + 1].y - points[i].y)
                segLengths[i] = len
                totalLength += len
            }
            if (totalLength <= 0.001f) return listOf(points.first())

            val target = totalLength * clamped
            var walked = 0f
            val out = ArrayList<StrokePoint>(points.size + 1)
            out.add(points.first())
            for (i in segLengths.indices) {
                val seg = segLengths[i]
                if (walked + seg >= target) {
                    val t = if (seg > 0.001f) (target - walked) / seg else 0f
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    out.add(
                        StrokePoint(
                            x = p0.x + (p1.x - p0.x) * t,
                            y = p0.y + (p1.y - p0.y) * t
                        )
                    )
                    break
                } else {
                    walked += seg
                    out.add(points[i + 1])
                }
            }
            return out
        }

        /**
         * Maps Make Me A Hanzi coordinate space (1024x1024, y-up shifted by 900)
         * into square canvas coordinates with centered padding.
         */
        fun toCanvasPoint(
            pt: StrokePoint,
            canvasSidePx: Float,
            paddingFraction: Float = 0.88f
        ): Pair<Float, Float> {
            val scaledSide = canvasSidePx * paddingFraction
            val margin = (canvasSidePx - scaledSide) * 0.5f
            val dx = margin + (pt.x / 1024f) * scaledSide
            val dy = margin + ((900f - pt.y) / 1024f) * scaledSide
            return dx to dy
        }
    }
}
