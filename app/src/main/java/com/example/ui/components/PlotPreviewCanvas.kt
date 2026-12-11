package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.geometry.PlotGeometrySolver
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.SolvedPlotGeometry
import com.example.ui.theme.BlueprintCobalt
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.WarmAmber
import kotlin.math.min

@Composable
fun PlotPreviewCanvas(
    solvedPlot: SolvedPlotGeometry,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0F253D))
            .border(1.5.dp, Color(0xFF284B70), RoundedCornerShape(18.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Blueprint drafting grid
            val gridStep = 24.dp.toPx()
            var gx = 0f
            while (gx < size.width) {
                drawLine(Color(0xFF1A3A5C), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += gridStep
            }
            var gy = 0f
            while (gy < size.height) {
                drawLine(Color(0xFF1A3A5C), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += gridStep
            }

            if (!solvedPlot.isValid || solvedPlot.vertices.size < 4) return@Canvas

            val pad = 44.dp.toPx()
            val availW = (size.width - pad * 2f).coerceAtLeast(10f)
            val availH = (size.height - pad * 2f).coerceAtLeast(10f)
            val scale = min(availW / solvedPlot.widthSpanFt, availH / solvedPlot.depthSpanFt)

            val ox = (size.width - solvedPlot.widthSpanFt * scale) * 0.5f - solvedPlot.minX * scale
            val oy = size.height - (size.height - solvedPlot.depthSpanFt * scale) * 0.5f + solvedPlot.minY * scale

            fun toScreen(xFt: Float, yFt: Float) = Offset(ox + xFt * scale, oy - yFt * scale)

            val pts = solvedPlot.vertices.map { toScreen(it.x, it.y) }

            val poly = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                lineTo(pts[1].x, pts[1].y)
                lineTo(pts[2].x, pts[2].y)
                lineTo(pts[3].x, pts[3].y)
                close()
            }

            drawPath(poly, color = Color(0x4438BDF8))
            drawPath(poly, color = Color(0xFF60A5FA), style = Stroke(width = 3.5.dp.toPx()))

            // Dashed diagonal AC
            drawLine(
                color = WarmAmber,
                start = pts[0],
                end = pts[2],
                strokeWidth = 1.8.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )

            // Corner dots & angle labels
            val cornerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#FDE68A")
                textSize = 10.5.dp.toPx()
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sideTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 11.5.dp.toPx()
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val diagTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#FBBF24")
                textSize = 10.dp.toPx()
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            pts.forEachIndexed { idx, p ->
                drawCircle(Color.White, radius = 4.5.dp.toPx(), center = p)
                drawCircle(BlueprintCobalt, radius = 2.5.dp.toPx(), center = p)
                val angle = solvedPlot.anglesDeg.getOrNull(idx) ?: 90f
                val dx = if (idx == 0 || idx == 3) -22.dp.toPx() else 8.dp.toPx()
                val dy = if (idx == 0 || idx == 1) 15.dp.toPx() else -8.dp.toPx()
                drawContext.canvas.nativeCanvas.drawText("${"%.0f".format(angle)}°", p.x + dx, p.y + dy, cornerTextPaint)
            }

            val edgeLabels = listOf(
                AppStrings.tr(language, "Front", "सामने"),
                AppStrings.tr(language, "Right", "दायाँ"),
                AppStrings.tr(language, "Back", "पीछे"),
                AppStrings.tr(language, "Left", "बायाँ")
            )
            for (i in 0 until 4) {
                val pA = pts[i]
                val pB = pts[(i + 1) % 4]
                val len = PlotGeometrySolver.dist(solvedPlot.vertices[i], solvedPlot.vertices[(i + 1) % 4])
                val mx = (pA.x + pB.x) * 0.5f
                val my = (pA.y + pB.y) * 0.5f
                val nx = when (i) {
                    1 -> 26.dp.toPx()
                    3 -> -26.dp.toPx()
                    else -> 0f
                }
                val ny = when (i) {
                    0 -> 20.dp.toPx()
                    2 -> -10.dp.toPx()
                    else -> 0f
                }
                drawContext.canvas.nativeCanvas.drawText(
                    "${edgeLabels[i]} ${"%.1f".format(len)}'",
                    mx + nx,
                    my + ny,
                    sideTextPaint
                )
            }

            // Diagonal value label near center
            val dmx = (pts[0].x + pts[2].x) * 0.5f
            val dmy = (pts[0].y + pts[2].y) * 0.5f - 6.dp.toPx()
            drawContext.canvas.nativeCanvas.drawText(
                "D: ${"%.1f".format(solvedPlot.diagonalAcFt)}'",
                dmx,
                dmy,
                diagTextPaint
            )
        }

        // Top-right North Compass chip
        Surface(
            color = BlueprintNavy.copy(alpha = 0.85f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Text(
                text = "N ▲",
                color = Color(0xFFFBBF24),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Bottom-left Area badge
        if (solvedPlot.isValid) {
            Surface(
                color = Color(0xFF047857),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "${"%.0f".format(solvedPlot.areaSqFt)} sq.ft",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
