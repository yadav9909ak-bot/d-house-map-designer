package com.example.geometry

import com.example.model.FloorPlanData
import com.example.model.Point2D
import com.example.model.SolvedPlotGeometry
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

data class SnapResult(
    val xFt: Float,
    val yFt: Float,
    val rotationDeg: Int,
    val snapped: Boolean
)

object WallSnapper {

    private data class WallSeg(val a: Point2D, val b: Point2D)

    fun snapToNearestWall(
        xFt: Float,
        yFt: Float,
        currentRotationDeg: Int,
        solvedPlot: SolvedPlotGeometry,
        floor: FloorPlanData,
        thresholdFt: Float = 2.4f,
        inwardOffsetFt: Float = 0f
    ): SnapResult {
        val segments = mutableListOf<WallSeg>()
        if (solvedPlot.isValid && solvedPlot.vertices.size == 4) {
            val v = solvedPlot.vertices
            for (i in 0 until 4) {
                segments.add(WallSeg(v[i], v[(i + 1) % 4]))
            }
        }
        for (r in floor.rooms) {
            val p0 = Point2D(r.xFt, r.yFt)
            val p1 = Point2D(r.xFt + r.widthFt, r.yFt)
            val p2 = Point2D(r.xFt + r.widthFt, r.yFt + r.lengthFt)
            val p3 = Point2D(r.xFt, r.yFt + r.lengthFt)
            segments.add(WallSeg(p0, p1))
            segments.add(WallSeg(p1, p2))
            segments.add(WallSeg(p2, p3))
            segments.add(WallSeg(p3, p0))
        }

        var bestDist = thresholdFt
        var bestX = xFt
        var bestY = yFt
        var bestRot = currentRotationDeg
        var found = false

        for (seg in segments) {
            val dx = seg.b.x - seg.a.x
            val dy = seg.b.y - seg.a.y
            val lenSq = dx * dx + dy * dy
            if (lenSq < 0.25f) continue

            val t = (((xFt - seg.a.x) * dx + (yFt - seg.a.y) * dy) / lenSq).coerceIn(0.06f, 0.94f)
            val projX = seg.a.x + t * dx
            val projY = seg.a.y + t * dy
            val dist = hypot((xFt - projX).toDouble(), (yFt - projY).toDouble()).toFloat()

            if (dist < bestDist) {
                bestDist = dist
                found = true

                // Compute nearest 90-degree aligned rotation matching the wall segment
                val angleDeg = (atan2(-dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
                val snapped90 = (((angleDeg / 90f).roundToInt() * 90) % 360 + 360) % 360
                bestRot = snapped90

                if (inwardOffsetFt > 0.01f && dist > 0.05f) {
                    val nx = (xFt - projX) / dist
                    val ny = (yFt - projY) / dist
                    bestX = projX + nx * inwardOffsetFt
                    bestY = projY + ny * inwardOffsetFt
                } else {
                    bestX = projX
                    bestY = projY
                }
            }
        }

        return SnapResult(
            xFt = bestX,
            yFt = bestY,
            rotationDeg = bestRot,
            snapped = found
        )
    }
}
