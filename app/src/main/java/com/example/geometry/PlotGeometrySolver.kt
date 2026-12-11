package com.example.geometry

import com.example.model.IrregularConstraintType
import com.example.model.PlotShapeMode
import com.example.model.PlotSpec
import com.example.model.PlotValidationError
import com.example.model.Point2D
import com.example.model.SolvedPlotGeometry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Reliable quadrilateral plot geometry solver.
 *
 * Coordinate system (feet):
 * - P0 = (0, 0)         -> Front-Left corner
 * - P1 = (front, 0)     -> Front-Right corner
 * - P2 = (x2, y2)       -> Back-Right corner (y > 0)
 * - P3 = (x3, y3)       -> Back-Left corner  (y > 0)
 *
 * Sides:
 * - front = |P0 - P1|
 * - right = |P1 - P2|
 * - back  = |P2 - P3|
 * - left  = |P3 - P0|
 * - diagonalAC = |P0 - P2|
 */
object PlotGeometrySolver {

    const val MIN_SIDE_FT = 8f
    const val MAX_SIDE_FT = 300f
    const val MIN_ANGLE_DEG = 25f
    const val MAX_ANGLE_DEG = 155f

    fun solve(rawSpec: PlotSpec): SolvedPlotGeometry {
        val spec = if (rawSpec.shapeMode == PlotShapeMode.RECTANGULAR) {
            rawSpec.copy(
                backFt = rawSpec.frontFt,
                rightFt = rawSpec.leftFt,
                diagonalAcFt = hypot(rawSpec.frontFt.toDouble(), rawSpec.leftFt.toDouble()).toFloat(),
                cornerAngleADeg = 90f
            )
        } else {
            rawSpec
        }

        val errors = mutableListOf<PlotValidationError>()

        fun checkSide(value: Float, nameEn: String, nameHi: String, code: String) {
            if (!value.isFinite() || value < MIN_SIDE_FT || value > MAX_SIDE_FT) {
                errors.add(
                    PlotValidationError(
                        code = code,
                        messageEn = "$nameEn side must be between ${MIN_SIDE_FT.toInt()} ft and ${MAX_SIDE_FT.toInt()} ft.",
                        messageHi = "$nameHi भुजा ${MIN_SIDE_FT.toInt()} फीट से ${MAX_SIDE_FT.toInt()} फीट के बीच होनी चाहिए।"
                    )
                )
            }
        }

        checkSide(spec.frontFt, "Front", "सामने की", "INVALID_FRONT")
        checkSide(spec.backFt, "Back", "पीछे की", "INVALID_BACK")
        checkSide(spec.leftFt, "Left", "बाएँ की", "INVALID_LEFT")
        checkSide(spec.rightFt, "Right", "दाएँ की", "INVALID_RIGHT")

        if (errors.isNotEmpty()) {
            return invalidResult(errors, null)
        }

        val a = spec.frontFt.toDouble() // P0-P1
        val b = spec.rightFt.toDouble() // P1-P2
        val c = spec.backFt.toDouble()  // P2-P3
        val d = spec.leftFt.toDouble()  // P3-P0

        // Valid range for diagonal AC = |P0 - P2|
        val minDiag = max(abs(a - b), abs(c - d)) + 0.5
        val maxDiag = min(a + b, c + d) - 0.5

        if (minDiag >= maxDiag) {
            errors.add(
                PlotValidationError(
                    code = "IMPOSSIBLE_SIDES",
                    messageEn = "These 4 side lengths cannot form a closed quadrilateral. One side is too long compared to the other three.",
                    messageHi = "ये चारों भुजाएँ मिलकर बंद प्लॉट नहीं बना सकतीं। एक भुजा बाकी तीन की तुलना में बहुत लंबी है।"
                )
            )
            return invalidResult(errors, null)
        }

        val validRange = minDiag.toFloat()..maxDiag.toFloat()

        return if (spec.shapeMode == PlotShapeMode.RECTANGULAR) {
            val p0 = Point2D(0f, 0f)
            val p1 = Point2D(a.toFloat(), 0f)
            val p2 = Point2D(a.toFloat(), d.toFloat())
            val p3 = Point2D(0f, d.toFloat())
            buildValidGeometry(listOf(p0, p1, p2, p3), validRange)
        } else if (spec.constraintType == IrregularConstraintType.DIAGONAL) {
            solveFromDiagonal(a, b, c, d, spec.diagonalAcFt.toDouble(), validRange)
        } else {
            solveFromCornerAngleA(a, b, c, d, spec.cornerAngleADeg.toDouble(), validRange)
        }
    }

    private fun solveFromDiagonal(
        a: Double,
        b: Double,
        c: Double,
        d: Double,
        diagAc: Double,
        validRange: ClosedFloatingPointRange<Float>
    ): SolvedPlotGeometry {
        val errors = mutableListOf<PlotValidationError>()
        if (!diagAc.isFinite() || diagAc < validRange.start || diagAc > validRange.endInclusive) {
            val minStr = "%.1f".format(validRange.start)
            val maxStr = "%.1f".format(validRange.endInclusive)
            errors.add(
                PlotValidationError(
                    code = "INVALID_DIAGONAL",
                    messageEn = "Diagonal must be between $minStr ft and $maxStr ft for these side lengths.",
                    messageHi = "इन भुजाओं के लिए विकर्ण (Diagonal) $minStr फीट से $maxStr फीट के बीच होना चाहिए।"
                )
            )
            return invalidResult(errors, validRange)
        }

        // Triangle 1: P0(0,0), P1(a,0), P2(x2, y2) with |P0-P2| = diagAc, |P1-P2| = b
        val x2 = (a * a + diagAc * diagAc - b * b) / (2.0 * a)
        val y2Sq = diagAc * diagAc - x2 * x2
        if (y2Sq <= 1e-4) {
            errors.add(
                PlotValidationError(
                    code = "DEGENERATE_TRIANGLE_1",
                    messageEn = "Front, Right, and Diagonal form a flat/degenerate shape.",
                    messageHi = "सामने, दाएँ और विकर्ण से सही आकार नहीं बन रहा है।"
                )
            )
            return invalidResult(errors, validRange)
        }
        val y2 = sqrt(y2Sq)

        // Triangle 2: P0(0,0), P2(x2, y2), P3(x3, y3) on the LEFT (+CCW) side of vector P0->P2
        // |P0-P3| = d, |P2-P3| = c
        val uX = x2 / diagAc
        val uY = y2 / diagAc
        val perpX = -uY // CCW normal of P0->P2
        val perpY = uX

        val along = (diagAc * diagAc + d * d - c * c) / (2.0 * diagAc)
        val heightSq = d * d - along * along
        if (heightSq <= 1e-4) {
            errors.add(
                PlotValidationError(
                    code = "DEGENERATE_TRIANGLE_2",
                    messageEn = "Left, Back, and Diagonal form a flat/degenerate shape.",
                    messageHi = "बाएँ, पीछे और विकर्ण से सही आकार नहीं बन रहा है।"
                )
            )
            return invalidResult(errors, validRange)
        }
        val height = sqrt(heightSq)
        val x3 = along * uX + height * perpX
        val y3 = along * uY + height * perpY

        val pts = listOf(
            Point2D(0f, 0f),
            Point2D(a.toFloat(), 0f),
            Point2D(x2.toFloat(), y2.toFloat()),
            Point2D(x3.toFloat(), y3.toFloat())
        )
        return validatePolygon(pts, validRange)
    }

    private fun solveFromCornerAngleA(
        a: Double,
        b: Double,
        c: Double,
        d: Double,
        angleADeg: Double,
        validRange: ClosedFloatingPointRange<Float>
    ): SolvedPlotGeometry {
        val errors = mutableListOf<PlotValidationError>()
        if (!angleADeg.isFinite() || angleADeg < MIN_ANGLE_DEG || angleADeg > MAX_ANGLE_DEG) {
            errors.add(
                PlotValidationError(
                    code = "INVALID_ANGLE",
                    messageEn = "Corner angle must be between ${MIN_ANGLE_DEG.toInt()}° and ${MAX_ANGLE_DEG.toInt()}°.",
                    messageHi = "कोने का कोण ${MIN_ANGLE_DEG.toInt()}° से ${MAX_ANGLE_DEG.toInt()}° के बीच होना चाहिए।"
                )
            )
            return invalidResult(errors, validRange)
        }

        // Place P0=(0,0), P1=(a,0), P3=(d*cos(angleA), d*sin(angleA))
        val rad = angleADeg * PI / 180.0
        val x3 = d * cos(rad)
        val y3 = d * sin(rad)

        // Diagonal BD = |P1 - P3|
        val dx = x3 - a
        val dy = y3
        val diagBd = hypot(dx, dy)

        // Triangle P1-P2-P3 has sides b = |P1-P2|, c = |P3-P2|, diagBd = |P1-P3|
        if (diagBd <= abs(b - c) + 0.25 || diagBd >= b + c - 0.25) {
            errors.add(
                PlotValidationError(
                    code = "ANGLE_CANNOT_CLOSE",
                    messageEn = "At ${"%.0f".format(angleADeg)}°, Back and Right sides cannot meet. Try adjusting the corner angle.",
                    messageHi = "${"%.0f".format(angleADeg)}° कोण पर पीछे और दाएँ भुजाएँ नहीं जुड़ सकतीं। कोण थोड़ा बदलें।"
                )
            )
            return invalidResult(errors, validRange)
        }

        // Find P2 on the outward (right of P1->P3, i.e., clockwise from P1->P3 so polygon P0-P1-P2-P3 is CCW)
        val uX = dx / diagBd
        val uY = dy / diagBd
        // Right normal of vector P1->P3 is (uY, -uX)
        val outX = uY
        val outY = -uX

        val along = (diagBd * diagBd + b * b - c * c) / (2.0 * diagBd)
        val hSq = b * b - along * along
        if (hSq <= 1e-4) {
            errors.add(
                PlotValidationError(
                    code = "DEGENERATE_ANGLE",
                    messageEn = "Selected corner angle creates a flat plot shape.",
                    messageHi = "चुना गया कोण सही प्लॉट आकार नहीं बना रहा है।"
                )
            )
            return invalidResult(errors, validRange)
        }
        val h = sqrt(hSq)
        val x2 = a + along * uX + h * outX
        val y2 = along * uY + h * outY

        val pts = listOf(
            Point2D(0f, 0f),
            Point2D(a.toFloat(), 0f),
            Point2D(x2.toFloat(), y2.toFloat()),
            Point2D(x3.toFloat(), y3.toFloat())
        )
        return validatePolygon(pts, validRange)
    }

    private fun validatePolygon(
        pts: List<Point2D>,
        validRange: ClosedFloatingPointRange<Float>
    ): SolvedPlotGeometry {
        val area = signedArea(pts)
        if (area <= 10f) {
            return invalidResult(
                listOf(
                    PlotValidationError(
                        code = "SELF_INTERSECTING",
                        messageEn = "Plot edges intersect or have near-zero area. Adjust sides or diagonal.",
                        messageHi = "प्लॉट की रेखाएँ आपस में कट रही हैं। कृपया माप या विकर्ण बदलें।"
                    )
                ),
                validRange
            )
        }

        // Check convexity / simple non-crossing edges
        if (segmentsIntersect(pts[0], pts[1], pts[2], pts[3]) ||
            segmentsIntersect(pts[1], pts[2], pts[3], pts[0])
        ) {
            return invalidResult(
                listOf(
                    PlotValidationError(
                        code = "CROSSED_EDGES",
                        messageEn = "Plot boundaries cross each other. Please check measurements.",
                        messageHi = "प्लॉट की सीमाएँ आपस में क्रॉस हो रही हैं। कृपया माप जाँचें।"
                    )
                ),
                validRange
            )
        }

        // Normalize so minX >= 0 and minY >= 0 for convenient room coordinates
        val minX = pts.minOf { it.x }
        val minY = pts.minOf { it.y }
        val shifted = pts.map { Point2D(it.x - minX, it.y - minY) }
        return buildValidGeometry(shifted, validRange)
    }

    private fun buildValidGeometry(
        pts: List<Point2D>,
        validRange: ClosedFloatingPointRange<Float>
    ): SolvedPlotGeometry {
        val area = abs(signedArea(pts))
        val perimeter = dist(pts[0], pts[1]) + dist(pts[1], pts[2]) +
            dist(pts[2], pts[3]) + dist(pts[3], pts[0])
        val diagAc = dist(pts[0], pts[2])
        val diagBd = dist(pts[1], pts[3])
        val angles = listOf(
            interiorAngleDeg(pts[3], pts[0], pts[1]),
            interiorAngleDeg(pts[0], pts[1], pts[2]),
            interiorAngleDeg(pts[1], pts[2], pts[3]),
            interiorAngleDeg(pts[2], pts[3], pts[0])
        )
        return SolvedPlotGeometry(
            isValid = true,
            vertices = pts,
            areaSqFt = area,
            perimeterFt = perimeter,
            diagonalAcFt = diagAc,
            diagonalBdFt = diagBd,
            anglesDeg = angles,
            minX = pts.minOf { it.x },
            maxX = pts.maxOf { it.x },
            minY = pts.minOf { it.y },
            maxY = pts.maxOf { it.y },
            validDiagonalRange = validRange,
            errors = emptyList()
        )
    }

    private fun invalidResult(
        errors: List<PlotValidationError>,
        validRange: ClosedFloatingPointRange<Float>?
    ): SolvedPlotGeometry = SolvedPlotGeometry(
        isValid = false,
        vertices = emptyList(),
        areaSqFt = 0f,
        perimeterFt = 0f,
        diagonalAcFt = 0f,
        diagonalBdFt = 0f,
        anglesDeg = emptyList(),
        minX = 0f,
        maxX = 0f,
        minY = 0f,
        maxY = 0f,
        validDiagonalRange = validRange,
        errors = errors
    )

    fun signedArea(pts: List<Point2D>): Float {
        var sum = 0.0
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            sum += (a.x.toDouble() * b.y.toDouble()) - (b.x.toDouble() * a.y.toDouble())
        }
        return (sum * 0.5).toFloat()
    }

    fun dist(a: Point2D, b: Point2D): Float =
        hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()

    fun suggestedDiagonalFt(frontFt: Float, backFt: Float, leftFt: Float, rightFt: Float): Float {
        val a = frontFt.toDouble()
        val b = rightFt.toDouble()
        val c = backFt.toDouble()
        val d = leftFt.toDouble()
        val minDiag = max(abs(a - b), abs(c - d)) + 0.6
        val maxDiag = min(a + b, c + d) - 0.6
        if (minDiag >= maxDiag) return hypot(a, b).toFloat()
        // For a rectangle/trapezoid-like plot, geometric mean of diagonals is sqrt(a*c + b*d) or hypot(avgWidth, avgDepth)
        val ideal = sqrt((a * a + b * b + c * c + d * d) * 0.5)
        val clamped = ideal.coerceIn(minDiag + 0.4, maxDiag - 0.4)
        return (kotlin.math.round(clamped * 10.0) / 10.0).toFloat()
    }

    private fun interiorAngleDeg(prev: Point2D, curr: Point2D, next: Point2D): Float {
        val v1x = (prev.x - curr.x).toDouble()
        val v1y = (prev.y - curr.y).toDouble()
        val v2x = (next.x - curr.x).toDouble()
        val v2y = (next.y - curr.y).toDouble()
        val len1 = hypot(v1x, v1y)
        val len2 = hypot(v2x, v2y)
        if (len1 < 1e-6 || len2 < 1e-6) return 0f
        val cosVal = ((v1x * v2x + v1y * v2y) / (len1 * len2)).coerceIn(-1.0, 1.0)
        val baseAngle = acos(cosVal) * 180.0 / PI
        // For CCW polygon order (prev -> curr -> next), interior is on the left:
        // cross(curr->next, curr->prev) = v2 x v1 > 0 for convex corner (< 180°), < 0 for reflex corner (> 180°)
        val cross = v2x * v1y - v2y * v1x
        val interior = if (cross >= -1e-6) baseAngle else 360.0 - baseAngle
        return interior.toFloat()
    }

    private fun segmentsIntersect(p1: Point2D, p2: Point2D, p3: Point2D, p4: Point2D): Boolean {
        fun orient(a: Point2D, b: Point2D, c: Point2D): Float =
            (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
        val d1 = orient(p3, p4, p1)
        val d2 = orient(p3, p4, p2)
        val d3 = orient(p1, p2, p3)
        val d4 = orient(p1, p2, p4)
        return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) &&
            ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
    }

    fun isPointInsidePolygon(px: Float, py: Float, poly: List<Point2D>): Boolean {
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersect = ((yi > py) != (yj > py)) &&
                (px < (xj - xi) * (py - yi) / ((yj - yi).takeIf { abs(it) > 1e-6f } ?: 1e-6f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * Returns an axis-aligned inner buildable rectangle inscribed cleanly inside the quadrilateral plot
     * so auto-generated rooms always fit neatly even on irregular plots.
     */
    fun innerSafeBounds(geom: SolvedPlotGeometry, marginFt: Float = 1.0f): QuadBounds {
        if (!geom.isValid || geom.vertices.size < 4) {
            return QuadBounds(1f, 1f, 29f, 39f)
        }
        val poly = geom.vertices
        // Sample horizontal slices and pick a well-centered inscribed rectangle
        val yLow = geom.minY + geom.depthSpanFt * 0.14f
        val yHigh = geom.maxY - geom.depthSpanFt * 0.14f
        var leftBound = geom.minX + marginFt
        var rightBound = geom.maxX - marginFt

        // Intersect horizontal lines at yLow, midY, yHigh with polygon edges
        val sampleYs = listOf(yLow, (yLow + yHigh) * 0.5f, yHigh)
        for (sy in sampleYs) {
            val xs = mutableListOf<Float>()
            for (i in poly.indices) {
                val a = poly[i]
                val b = poly[(i + 1) % poly.size]
                if ((a.y <= sy && b.y > sy) || (b.y <= sy && a.y > sy)) {
                    val t = (sy - a.y) / (b.y - a.y)
                    xs.add(a.x + t * (b.x - a.x))
                }
            }
            if (xs.size >= 2) {
                xs.sort()
                leftBound = max(leftBound, xs.first() + marginFt)
                rightBound = min(rightBound, xs.last() - marginFt)
            }
        }
        if (rightBound - leftBound < 8f) {
            leftBound = geom.minX + marginFt
            rightBound = geom.maxX - marginFt
        }
        return QuadBounds(
            minX = leftBound,
            minY = geom.minY + marginFt,
            maxX = rightBound,
            maxY = geom.maxY - marginFt
        )
    }

    data class QuadBounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
        val width: Float get() = (maxX - minX).coerceAtLeast(4f)
        val height: Float get() = (maxY - minY).coerceAtLeast(4f)
    }
}
