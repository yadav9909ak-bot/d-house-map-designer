package com.example.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.geometry.PlotGeometrySolver
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.FloorPlanData
import com.example.model.HouseProject
import com.example.model.OpeningType
import com.example.model.SolvedPlotGeometry
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

data class ExportResult(
    val success: Boolean,
    val fileName: String,
    val file: File? = null,
    val error: String? = null
)

object PdfPlanExporter {

    fun exportFloorPlanPdf(
        context: Context,
        project: HouseProject,
        solvedPlot: SolvedPlotGeometry,
        language: AppLanguage
    ): ExportResult {
        if (!solvedPlot.isValid || solvedPlot.vertices.size < 4) {
            return ExportResult(false, "", error = "Invalid plot measurements")
        }
        val document = PdfDocument()
        return try {
            // A4 Portrait at 72 dpi * 1.5 -> 842 x 1191 px for crisp architectural drawing
            val pageWidth = 842
            val pageHeight = 1191
            val sortedFloors = project.floors.sortedBy { it.floorIndex }

            sortedFloors.forEachIndexed { idx, floor ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
                val page = document.startPage(pageInfo)
                drawFloorSheet(page.canvas, pageWidth, pageHeight, project, solvedPlot, floor, language)
                document.finishPage(page)
            }

            val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "HousePlan" }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val fileName = "${safeName}_2D_Plan_${stamp}.pdf"

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }

            // Also save a copy into public Downloads via MediaStore on Android 10+ (zero permissions required)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/3DHouseMapDesigner")
                    }
                    context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)?.let { uri ->
                        context.contentResolver.openOutputStream(uri)?.use { os ->
                            outFile.inputStream().use { it.copyTo(os) }
                        }
                    }
                }
            }

            ExportResult(true, fileName, outFile)
        } catch (e: Exception) {
            ExportResult(false, "", error = e.message ?: "PDF export failed")
        } finally {
            runCatching { document.close() }
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private fun drawFloorSheet(
        canvas: Canvas,
        w: Int,
        h: Int,
        project: HouseProject,
        plot: SolvedPlotGeometry,
        floor: FloorPlanData,
        lang: AppLanguage
    ) {
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#102A43")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(28f, 28f, w - 28f, h - 28f, borderPaint)

        // Header Title Block
        val headerBg = Paint().apply { color = Color.parseColor("#102A43") }
        canvas.drawRect(28f, 28f, w - 28f, 120f, headerBg)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BFDBFE")
            textSize = 15f
        }
        canvas.drawText(project.name, 48f, 68f, titlePaint)
        val floorLabel = AppStrings.floorName(lang, floor.floorIndex)
        val areaStr = "Plot Area: ${"%.1f".format(plot.areaSqFt)} sq.ft  |  Walls: ${"%.1f".format(project.style.wallHeightFt)} ft H × ${"%.1f".format(project.style.wallThicknessInches)}\" T"
        canvas.drawText("$floorLabel  •  $areaStr", 48f, 100f, subPaint)

        // Drawing Area bounds
        val drawLeft = 75f
        val drawTop = 165f
        val drawRight = w - 75f
        val drawBottom = h - 220f
        val availW = drawRight - drawLeft
        val availH = drawBottom - drawTop

        val scale = min(availW / plot.widthSpanFt, availH / plot.depthSpanFt) * 0.86f
        val offsetX = drawLeft + (availW - plot.widthSpanFt * scale) * 0.5f - plot.minX * scale
        // Flip Y so Back (maxY) is at Top (North) and Front (minY) is at Bottom (South)
        val offsetY = drawBottom - (availH - plot.depthSpanFt * scale) * 0.5f + plot.minY * scale

        fun sx(xFt: Float): Float = offsetX + xFt * scale
        fun sy(yFt: Float): Float = offsetY - yFt * scale

        // Subtle grid
        val gridPaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }
        var gx = plot.minX.toInt()
        while (gx <= plot.maxX.toInt() + 1) {
            val px = sx(gx.toFloat())
            canvas.drawLine(px, drawTop, px, drawBottom, gridPaint)
            gx += 5
        }
        var gy = plot.minY.toInt()
        while (gy <= plot.maxY.toInt() + 1) {
            val py = sy(gy.toFloat())
            canvas.drawLine(drawLeft, py, drawRight, py, gridPaint)
            gy += 5
        }

        // Plot polygon fill & thick architectural outer wall
        val polyPath = Path().apply {
            val v0 = plot.vertices[0]
            moveTo(sx(v0.x), sy(v0.y))
            for (i in 1 until plot.vertices.size) {
                lineTo(sx(plot.vertices[i].x), sy(plot.vertices[i].y))
            }
            close()
        }
        val plotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val plotStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.STROKE
            strokeWidth = (project.style.wallThicknessFt * scale).coerceIn(4f, 12f)
            strokeJoin = Paint.Join.MITER
        }
        canvas.drawPath(polyPath, plotFill)
        canvas.drawPath(polyPath, plotStroke)

        // Diagonal dashed line for irregular plots
        val diagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }
        canvas.drawLine(
            sx(plot.vertices[0].x), sy(plot.vertices[0].y),
            sx(plot.vertices[2].x), sy(plot.vertices[2].y),
            diagPaint
        )

        // Rooms
        val roomFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val roomWallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }
        val roomTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 14f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val roomDimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 11.5f
            textAlign = Paint.Align.CENTER
        }

        for (room in floor.rooms) {
            val left = sx(room.xFt)
            val right = sx(room.xFt + room.widthFt)
            val bottom = sy(room.yFt)
            val top = sy(room.yFt + room.lengthFt)
            val rect = RectF(left, top, right, bottom)
            roomFillPaint.color = room.type.colorHex.toInt()
            canvas.drawRect(rect, roomFillPaint)
            canvas.drawRect(rect, roomWallPaint)

            val label = room.customName.ifBlank { AppStrings.roomTypeName(lang, room.type) }
            val cx = rect.centerX()
            val cy = rect.centerY()
            canvas.drawText(label, cx, cy - 2f, roomTitlePaint)
            canvas.drawText("${"%.1f".format(room.widthFt)}' × ${"%.1f".format(room.lengthFt)}'", cx, cy + 14f, roomDimPaint)
        }

        // Stairs
        val stairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
        }
        for (st in floor.stairs) {
            val l = sx(st.xFt)
            val r = sx(st.xFt + st.widthFt)
            val b = sy(st.yFt)
            val t = sy(st.yFt + st.lengthFt)
            canvas.drawRect(l, t, r, b, stairPaint)
            val steps = 10
            val horizontal = (st.rotationDeg % 180) != 0
            for (i in 1 until steps) {
                if (horizontal) {
                    val x = l + (r - l) * i / steps
                    canvas.drawLine(x, t, x, b, stairPaint)
                } else {
                    val y = t + (b - t) * i / steps
                    canvas.drawLine(l, y, r, y, stairPaint)
                }
            }
            canvas.drawText("UP", (l + r) * 0.5f, (t + b) * 0.5f + 4f, roomDimPaint)
        }

        // Placed Construction Components (Furniture, Kitchen/Bath, Electrical, Exterior)
        val objFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val objBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        val objCodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        for (obj in floor.objects) {
            val rotated90 = (obj.rotationDeg % 180) != 0
            val wPx = (if (rotated90) obj.depthFt else obj.widthFt) * scale
            val hPx = (if (rotated90) obj.widthFt else obj.depthFt) * scale
            val cx = sx(obj.xFt)
            val cy = sy(obj.yFt)
            val rect = RectF(cx - wPx * 0.5f, cy - hPx * 0.5f, cx + wPx * 0.5f, cy + hPx * 0.5f)
            objFillPaint.color = obj.type.planColorHex.toInt()
            canvas.drawRoundRect(rect, 4f, 4f, objFillPaint)
            canvas.drawRoundRect(rect, 4f, 4f, objBorderPaint)
            canvas.drawText(obj.type.shortCode, cx, cy + 3.5f, objCodePaint)
        }

        // Doors & Windows
        val doorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B45309")
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }
        val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0284C7")
            style = Paint.Style.STROKE
            strokeWidth = 4.2f
        }
        for (op in floor.openings) {
            val cx = sx(op.xFt)
            val cy = sy(op.yFt)
            val half = op.widthFt * scale * 0.5f
            val horiz = (op.rotationDeg % 180) == 0
            if (op.type == OpeningType.DOOR) {
                if (horiz) {
                    canvas.drawLine(cx - half, cy, cx + half, cy, doorPaint)
                    val arcRect = RectF(cx - half, cy - half * 2f, cx + half, cy)
                    canvas.drawArc(arcRect, 0f, -90f, false, doorPaint)
                } else {
                    canvas.drawLine(cx, cy - half, cx, cy + half, doorPaint)
                    val arcRect = RectF(cx, cy - half, cx + half * 2f, cy + half)
                    canvas.drawArc(arcRect, 90f, -90f, false, doorPaint)
                }
            } else {
                if (horiz) {
                    canvas.drawLine(cx - half, cy, cx + half, cy, winPaint)
                } else {
                    canvas.drawLine(cx, cy - half, cx, cy + half, winPaint)
                }
            }
        }

        // Dimension labels for all 4 plot edges
        val dimLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 15f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val edgeNames = listOf("FRONT", "RIGHT", "BACK", "LEFT")
        for (i in 0 until 4) {
            val a = plot.vertices[i]
            val b = plot.vertices[(i + 1) % 4]
            val len = PlotGeometrySolver.dist(a, b)
            val mx = (sx(a.x) + sx(b.x)) * 0.5f
            val my = (sy(a.y) + sy(b.y)) * 0.5f
            val offsetXLabel = when (i) {
                1 -> 46f
                3 -> -46f
                else -> 0f
            }
            val offsetYLabel = when (i) {
                0 -> 28f
                2 -> -18f
                else -> 0f
            }
            canvas.drawText("${edgeNames[i]}: ${"%.1f".format(len)} ft", mx + offsetXLabel, my + offsetYLabel, dimLabelPaint)
        }

        // North Compass Arrow (Top-Right)
        val nx = w - 82f
        val ny = 188f
        canvas.drawCircle(nx, ny, 24f, borderPaint)
        val northPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DC2626")
            textSize = 16f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("N ▲", nx, ny + 6f, northPaint)

        // Footer Room Schedule Summary
        val footerTop = h - 180f
        canvas.drawLine(28f, footerTop, w - 28f, footerTop, borderPaint)
        val schedTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#102A43")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val schedItem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 13f
        }
        canvas.drawText("ROOM SCHEDULE (${floor.rooms.size} Rooms) — Total Built Room Area: ${"%.0f".format(floor.rooms.sumOf { it.areaSqFt.toDouble() })} sq.ft", 48f, footerTop + 28f, schedTitle)

        floor.rooms.take(8).forEachIndexed { idx, r ->
            val col = idx % 2
            val row = idx / 2
            val rx = 48f + col * 380f
            val ry = footerTop + 54f + row * 24f
            val name = r.customName.ifBlank { AppStrings.roomTypeName(lang, r.type) }
            canvas.drawText("• $name: ${"%.1f".format(r.widthFt)} × ${"%.1f".format(r.lengthFt)} ft (${"%.0f".format(r.areaSqFt)} sq.ft)", rx, ry, schedItem)
        }

        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        canvas.drawText("Generated by 3D House Map Designer • $dateStr", 48f, h - 42f, schedItem)
    }
}
