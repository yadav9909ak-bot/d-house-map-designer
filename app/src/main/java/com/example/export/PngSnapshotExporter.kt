package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.HouseProject
import com.example.model.SolvedPlotGeometry
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PngSnapshotExporter {

    fun saveAndPreparePng(
        context: Context,
        rawBitmap: Bitmap,
        project: HouseProject,
        solvedPlot: SolvedPlotGeometry
    ): ExportResult {
        return try {
            val outBmp = Bitmap.createBitmap(rawBitmap.width, rawBitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)
            canvas.drawBitmap(rawBitmap, 0f, 0f, null)

            // Composite crisp architectural info ribbon at bottom of PNG
            val barH = (rawBitmap.height * 0.085f).coerceIn(58f, 110f)
            val barPaint = Paint().apply { color = Color.argb(215, 16, 42, 67) }
            canvas.drawRect(0f, rawBitmap.height - barH, rawBitmap.width.toFloat(), rawBitmap.height.toFloat(), barPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (barH * 0.34f).coerceIn(18f, 34f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FDE68A")
                textSize = (barH * 0.25f).coerceIn(14f, 24f)
            }
            val pad = 24f
            canvas.drawText(project.name, pad, rawBitmap.height - barH * 0.52f, titlePaint)
            val subtitle = "3D House Map Designer  •  ${"%.0f".format(solvedPlot.areaSqFt)} sq.ft  •  ${project.floors.size} Floor(s)"
            canvas.drawText(subtitle, pad, rawBitmap.height - barH * 0.18f, subPaint)

            val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "House3D" }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "${safeName}_3D_${stamp}.png"

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            FileOutputStream(outFile).use { fos ->
                outBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }

            // Also save into MediaStore Pictures (Android 10+, zero permissions required)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/3DHouseMapDesigner")
                    }
                    context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)?.let { uri ->
                        context.contentResolver.openOutputStream(uri)?.use { os ->
                            outBmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                        }
                    }
                }
            }

            outBmp.recycle()
            ExportResult(true, fileName, outFile)
        } catch (e: Exception) {
            ExportResult(false, "", error = e.message ?: "PNG export failed")
        }
    }
}
