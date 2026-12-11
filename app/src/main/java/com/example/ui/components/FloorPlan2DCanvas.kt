package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.geometry.LayoutNavigationEngine
import com.example.geometry.LayoutNavigationReport
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.DoorStyle
import com.example.model.FloorPlanData
import com.example.model.OpeningType
import com.example.model.RoomType
import com.example.model.SolvedPlotGeometry
import com.example.model.StairStyle
import com.example.ui.theme.BlueprintCobalt
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.SelectedPlanElement
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun FloorPlan2DCanvas(
    solvedPlot: SolvedPlotGeometry,
    floor: FloorPlanData,
    navigationReport: LayoutNavigationReport,
    showWalkingRoutes: Boolean,
    highlightRoutes: Boolean,
    selectedElement: SelectedPlanElement?,
    language: AppLanguage,
    zoomMultiplier: Float,
    onSelectElement: (SelectedPlanElement?) -> Unit,
    onMoveRoom: (String, Float, Float) -> Unit,
    onMoveOpening: (String, Float, Float) -> Unit,
    onMoveStair: (String, Float, Float) -> Unit,
    onMoveCatalogObject: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val latestPlot by rememberUpdatedState(solvedPlot)
    val latestFloor by rememberUpdatedState(floor)
    val latestZoom by rememberUpdatedState(zoomMultiplier)
    val latestOnSelect by rememberUpdatedState(onSelectElement)
    val latestOnMoveRoom by rememberUpdatedState(onMoveRoom)
    val latestOnMoveOpening by rememberUpdatedState(onMoveOpening)
    val latestOnMoveStair by rememberUpdatedState(onMoveStair)
    val latestOnMoveObject by rememberUpdatedState(onMoveCatalogObject)

    var draggingTarget by remember { mutableStateOf<SelectedPlanElement?>(null) }
    var dragStartXFt by remember { mutableFloatStateOf(0f) }
    var dragStartYFt by remember { mutableFloatStateOf(0f) }
    var dragAccumPxX by remember { mutableFloatStateOf(0f) }
    var dragAccumPxY by remember { mutableFloatStateOf(0f) }

    fun computeTransform(sz: IntSize, plot: SolvedPlotGeometry, fl: FloorPlanData, zoom: Float): Triple<Float, Float, Float> {
        val pad = 34f
        val extraFrontFt = if (fl.floorIndex == 0) LayoutNavigationEngine.FRONT_YARD_DEPTH_FT + 3.0f else 1.5f
        val effectiveMinY = plot.minY - extraFrontFt
        val effectiveDepth = (plot.maxY - effectiveMinY).coerceAtLeast(10f)
        val availW = (sz.width - pad * 2f).coerceAtLeast(10f)
        val availH = (sz.height - pad * 2f).coerceAtLeast(10f)
        val baseScale = min(availW / (plot.widthSpanFt + 4f), availH / effectiveDepth)
        val scale = (baseScale * zoom).coerceAtLeast(2f)
        val ox = (sz.width - plot.widthSpanFt * scale) * 0.5f - plot.minX * scale
        val oy = sz.height - (sz.height - effectiveDepth * scale) * 0.5f + effectiveMinY * scale
        return Triple(scale, ox, oy)
    }

    fun screenToPlot(pos: Offset): Pair<Float, Float> {
        val (scale, ox, oy) = computeTransform(canvasSize, latestPlot, latestFloor, latestZoom)
        val xFt = (pos.x - ox) / scale
        val yFt = (oy - pos.y) / scale
        return xFt to yFt
    }

    fun hitTest(xFt: Float, yFt: Float): SelectedPlanElement? {
        latestFloor.openings.asReversed().forEach { op ->
            val halfW = (op.widthFt * 0.5f).coerceAtLeast(2.2f)
            if (abs(xFt - op.xFt) <= halfW && abs(yFt - op.yFt) <= halfW) {
                return SelectedPlanElement.Opening(op.id)
            }
        }
        latestFloor.objects.asReversed().forEach { obj ->
            val rotated90 = (obj.rotationDeg % 180) != 0
            val halfW = ((if (rotated90) obj.depthFt else obj.widthFt) * 0.5f).coerceAtLeast(1.6f)
            val halfD = ((if (rotated90) obj.widthFt else obj.depthFt) * 0.5f).coerceAtLeast(1.6f)
            if (abs(xFt - obj.xFt) <= halfW && abs(yFt - obj.yFt) <= halfD) {
                return SelectedPlanElement.CatalogObject(obj.id)
            }
        }
        latestFloor.stairs.asReversed().forEach { st ->
            if (xFt >= st.xFt && xFt <= st.xFt + st.widthFt && yFt >= st.yFt && yFt <= st.yFt + st.lengthFt) {
                return SelectedPlanElement.Stair(st.id)
            }
        }
        latestFloor.rooms.asReversed().forEach { r ->
            if (xFt >= r.xFt && xFt <= r.xFt + r.widthFt && yFt >= r.yFt && yFt <= r.yFt + r.lengthFt) {
                return SelectedPlanElement.Room(r.id)
            }
        }
        return null
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFFF8FAFC))
            .border(1.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(18.dp))
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val (xFt, yFt) = screenToPlot(pos)
                    latestOnSelect(hitTest(xFt, yFt))
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val (xFt, yFt) = screenToPlot(startOffset)
                        val hit = hitTest(xFt, yFt)
                        draggingTarget = hit
                        latestOnSelect(hit)
                        dragAccumPxX = 0f
                        dragAccumPxY = 0f
                        when (hit) {
                            is SelectedPlanElement.Room -> {
                                val r = latestFloor.rooms.firstOrNull { it.id == hit.id }
                                dragStartXFt = r?.xFt ?: 0f
                                dragStartYFt = r?.yFt ?: 0f
                            }
                            is SelectedPlanElement.Opening -> {
                                val o = latestFloor.openings.firstOrNull { it.id == hit.id }
                                dragStartXFt = o?.xFt ?: 0f
                                dragStartYFt = o?.yFt ?: 0f
                            }
                            is SelectedPlanElement.Stair -> {
                                val s = latestFloor.stairs.firstOrNull { it.id == hit.id }
                                dragStartXFt = s?.xFt ?: 0f
                                dragStartYFt = s?.yFt ?: 0f
                            }
                            is SelectedPlanElement.CatalogObject -> {
                                val obj = latestFloor.objects.firstOrNull { it.id == hit.id }
                                dragStartXFt = obj?.xFt ?: 0f
                                dragStartYFt = obj?.yFt ?: 0f
                            }
                            null -> Unit
                        }
                    },
                    onDragEnd = { draggingTarget = null },
                    onDragCancel = { draggingTarget = null },
                    onDrag = { change, dragAmount ->
                        val target = draggingTarget ?: return@detectDragGestures
                        change.consume()
                        dragAccumPxX += dragAmount.x
                        dragAccumPxY += dragAmount.y
                        val (scale, _, _) = computeTransform(canvasSize, latestPlot, latestFloor, latestZoom)
                        val newX = dragStartXFt + dragAccumPxX / scale
                        val newY = dragStartYFt - dragAccumPxY / scale
                        when (target) {
                            is SelectedPlanElement.Room -> latestOnMoveRoom(target.id, newX, newY)
                            is SelectedPlanElement.Opening -> latestOnMoveOpening(target.id, newX, newY)
                            is SelectedPlanElement.Stair -> latestOnMoveStair(target.id, newX, newY)
                            is SelectedPlanElement.CatalogObject -> latestOnMoveObject(target.id, newX, newY)
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!solvedPlot.isValid || solvedPlot.vertices.size < 4) return@Canvas

            val (scale, ox, oy) = computeTransform(
                IntSize(size.width.toInt(), size.height.toInt()),
                solvedPlot,
                floor,
                zoomMultiplier
            )
            fun sx(xFt: Float) = ox + xFt * scale
            fun sy(yFt: Float) = oy - yFt * scale

            // 1. Background 2-ft drafting grid
            val minGridX = (solvedPlot.minX.toInt() - 12)
            val maxGridX = (solvedPlot.maxX.toInt() + 12)
            val minGridY = (solvedPlot.minY.toInt() - 12)
            val maxGridY = (solvedPlot.maxY.toInt() + 12)
            for (gx in minGridX..maxGridX step 2) {
                val px = sx(gx.toFloat())
                val isMajor = gx % 10 == 0
                drawLine(
                    if (isMajor) Color(0xFFCBD5E1) else Color(0xFFE9EEF5),
                    Offset(px, 0f),
                    Offset(px, size.height),
                    strokeWidth = if (isMajor) 1.4f else 1f
                )
            }
            for (gy in minGridY..maxGridY step 2) {
                val py = sy(gy.toFloat())
                val isMajor = gy % 10 == 0
                drawLine(
                    if (isMajor) Color(0xFFCBD5E1) else Color(0xFFE9EEF5),
                    Offset(0f, py),
                    Offset(size.width, py),
                    strokeWidth = if (isMajor) 1.4f else 1f
                )
            }

            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 9.dp.toPx()
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            // 1B. Ground Floor Compound Front Boundary Wall + MAIN GATE + Approach Pathway!
            if (floor.floorIndex == 0) {
                val yardLeft = sx(solvedPlot.minX - 2.0f)
                val yardRight = sx(solvedPlot.maxX + 2.0f)
                val frontWallY = sy(navigationReport.frontCompoundYFt)
                val plotFrontY = sy(solvedPlot.minY)
                val gateCenterX = sx(navigationReport.mainGatePos.x)
                val gateHalfPx = (navigationReport.mainGateWidthFt * 0.5f * scale).coerceAtLeast(18.dp.toPx())
                val entCenterX = sx(navigationReport.mainEntrancePos.x)

                // Front yard fill
                drawRect(
                    color = Color(0xFFE7EFE3),
                    topLeft = Offset(yardLeft, plotFrontY),
                    size = Size(yardRight - yardLeft, (frontWallY - plotFrontY).coerceAtLeast(2f))
                )

                // Paved approach pathway from MAIN GATE -> MAIN ENTRANCE
                val pathW = (4.8f * scale).coerceAtLeast(16.dp.toPx())
                val pathLeft = min(gateCenterX, entCenterX) - pathW * 0.5f
                val pathRight = max(gateCenterX, entCenterX) + pathW * 0.5f
                drawRect(
                    color = Color(0xFFE2E8F0),
                    topLeft = Offset(pathLeft, plotFrontY),
                    size = Size((pathRight - pathLeft).coerceAtLeast(pathW), (frontWallY - plotFrontY).coerceAtLeast(2f))
                )
                drawRect(
                    color = Color(0xFF94A3B8),
                    topLeft = Offset(pathLeft, plotFrontY),
                    size = Size((pathRight - pathLeft).coerceAtLeast(pathW), (frontWallY - plotFrontY).coerceAtLeast(2f)),
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // Front compound wall left & right of MAIN GATE + side returns
                val wallStroke = 4.dp.toPx()
                val wallCol = Color(0xFF334155)
                if (gateCenterX - gateHalfPx > yardLeft) {
                    drawLine(wallCol, Offset(yardLeft, frontWallY), Offset(gateCenterX - gateHalfPx, frontWallY), wallStroke)
                }
                if (yardRight > gateCenterX + gateHalfPx) {
                    drawLine(wallCol, Offset(gateCenterX + gateHalfPx, frontWallY), Offset(yardRight, frontWallY), wallStroke)
                }
                drawLine(wallCol, Offset(yardLeft, plotFrontY), Offset(yardLeft, frontWallY), wallStroke)
                drawLine(wallCol, Offset(yardRight, plotFrontY), Offset(yardRight, frontWallY), wallStroke)

                // Gate Pillars + Open Swing Leaves
                val pillarSz = 5.dp.toPx()
                drawRect(Color(0xFF92400E), Offset(gateCenterX - gateHalfPx - pillarSz * 0.5f, frontWallY - pillarSz * 0.5f), Size(pillarSz, pillarSz))
                drawRect(Color(0xFF92400E), Offset(gateCenterX + gateHalfPx - pillarSz * 0.5f, frontWallY - pillarSz * 0.5f), Size(pillarSz, pillarSz))
                val leafLen = gateHalfPx * 0.85f
                drawLine(Color(0xFFD97706), Offset(gateCenterX - gateHalfPx, frontWallY), Offset(gateCenterX - gateHalfPx + leafLen * 0.3f, frontWallY - leafLen * 0.8f), 2.8.dp.toPx())
                drawLine(Color(0xFFD97706), Offset(gateCenterX + gateHalfPx, frontWallY), Offset(gateCenterX + gateHalfPx - leafLen * 0.3f, frontWallY - leafLen * 0.8f), 2.8.dp.toPx())

                // Clear MAIN GATE pill badge
                val gateBadgeW = 70.dp.toPx()
                val gateBadgeH = 16.dp.toPx()
                drawRoundRect(
                    color = Color(0xFFD97706),
                    topLeft = Offset(gateCenterX - gateBadgeW * 0.5f, frontWallY + 3.dp.toPx()),
                    size = Size(gateBadgeW, gateBadgeH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawContext.canvas.nativeCanvas.drawText(
                    AppStrings.tr(language, "MAIN GATE", "मेन गेट"),
                    gateCenterX,
                    frontWallY + 14.dp.toPx(),
                    badgeTextPaint
                )
            }

            // 2. Plot Polygon Boundary
            val plotPath = Path().apply {
                val v0 = solvedPlot.vertices[0]
                moveTo(sx(v0.x), sy(v0.y))
                for (i in 1 until solvedPlot.vertices.size) {
                    lineTo(sx(solvedPlot.vertices[i].x), sy(solvedPlot.vertices[i].y))
                }
                close()
            }
            drawPath(plotPath, color = Color.White)
            drawPath(plotPath, color = Color(0xFF0F172A), style = Stroke(width = 4.5.dp.toPx()))

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#0F172A")
                textSize = 10.dp.toPx()
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#475569")
                textSize = 8.5.dp.toPx()
                textAlign = Paint.Align.CENTER
            }
            val objLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#0F172A")
                textSize = 7.5.dp.toPx()
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            // 3. Rooms (slightly dimmed in Route Highlight Mode so colored walking arrows pop!)
            val roomAlpha = if (highlightRoutes) 0.55f else 1f
            for (room in floor.rooms) {
                val isSel = (selectedElement as? SelectedPlanElement.Room)?.id == room.id
                val left = sx(room.xFt)
                val top = sy(room.yFt + room.lengthFt)
                val rectW = room.widthFt * scale
                val rectH = room.lengthFt * scale

                drawRect(Color(room.type.colorHex).copy(alpha = roomAlpha), Offset(left, top), Size(rectW, rectH))
                drawRect(
                    color = if (isSel) BlueprintCobalt else if (room.type == RoomType.PASSAGE) Color(0xFF64748B) else Color(0xFF334155),
                    topLeft = Offset(left, top),
                    size = Size(rectW, rectH),
                    style = Stroke(width = if (isSel) 3.2.dp.toPx() else 1.8.dp.toPx())
                )
                if (isSel) {
                    val handleR = 4.5.dp.toPx()
                    listOf(
                        Offset(left, top), Offset(left + rectW, top),
                        Offset(left, top + rectH), Offset(left + rectW, top + rectH)
                    ).forEach { corner ->
                        drawCircle(BlueprintCobalt, handleR, corner)
                        drawCircle(Color.White, handleR * 0.5f, corner)
                    }
                }
                if (rectW > 22.dp.toPx() && rectH > 16.dp.toPx()) {
                    val label = room.customName.ifBlank { AppStrings.roomTypeName(language, room.type) }
                    val cx = left + rectW * 0.5f
                    val cy = top + rectH * 0.5f
                    drawContext.canvas.nativeCanvas.drawText(label.take(15), cx, cy - 1.dp.toPx(), titlePaint)
                    drawContext.canvas.nativeCanvas.drawText(
                        "${"%.0f".format(room.widthFt)}'×${"%.0f".format(room.lengthFt)}'",
                        cx, cy + 9.5.dp.toPx(), dimPaint
                    )
                }
            }

            // 4. Stairs
            for (st in floor.stairs) {
                val isSel = (selectedElement as? SelectedPlanElement.Stair)?.id == st.id
                val left = sx(st.xFt)
                val top = sy(st.yFt + st.lengthFt)
                val wPx = st.widthFt * scale
                val hPx = st.lengthFt * scale
                val strokeCol = if (isSel) WarmAmber else Color(0xFF334155)

                if (st.style == StairStyle.SPIRAL) {
                    val cx = left + wPx * 0.5f
                    val cy = top + hPx * 0.5f
                    val rad = min(wPx, hPx) * 0.48f
                    drawCircle(Color(0xFFE2E8F0), rad, Offset(cx, cy))
                    drawCircle(strokeCol, rad, Offset(cx, cy), style = Stroke(if (isSel) 3.dp.toPx() else 1.8.dp.toPx()))
                    for (k in 0 until 12) {
                        val ang = k * (2f * PI.toFloat() / 12f)
                        drawLine(Color(0xFF475569), Offset(cx, cy), Offset(cx + cos(ang) * rad, cy + sin(ang) * rad), 1.3f)
                    }
                    drawCircle(Color(0xFF334155), rad * 0.16f, Offset(cx, cy))
                } else {
                    drawRect(Color(0xFFE2E8F0), Offset(left, top), Size(wPx, hPx))
                    drawRect(strokeCol, Offset(left, top), Size(wPx, hPx), style = Stroke(if (isSel) 3.dp.toPx() else 1.6.dp.toPx()))
                    val steps = 8
                    val horiz = (st.rotationDeg % 180) != 0
                    for (i in 1 until steps) {
                        if (horiz) {
                            val x = left + wPx * i / steps
                            drawLine(Color(0xFF475569), Offset(x, top), Offset(x, top + hPx), 1.3f)
                        } else {
                            val y = top + hPx * i / steps
                            drawLine(Color(0xFF475569), Offset(left, y), Offset(left + wPx, y), 1.3f)
                        }
                    }
                    if (st.style == StairStyle.U_SHAPED) {
                        drawLine(Color(0xFF0F172A), Offset(left + wPx * 0.5f, top + hPx * 0.28f), Offset(left + wPx * 0.5f, top + hPx), 2.2f)
                    }
                    val badge = when (st.style) {
                        StairStyle.L_SHAPED -> "L-UP"
                        StairStyle.U_SHAPED -> "U-UP"
                        else -> "UP"
                    }
                    drawContext.canvas.nativeCanvas.drawText(badge, left + wPx * 0.5f, top + hPx * 0.5f + 4f, objLabelPaint)
                }
            }

            // 5. Placed 3D Objects (Furniture, Kitchen/Bath, Electrical, Exterior)
            for (obj in floor.objects) {
                val isSel = (selectedElement as? SelectedPlanElement.CatalogObject)?.id == obj.id
                val rotated90 = (obj.rotationDeg % 180) != 0
                val wFt = if (rotated90) obj.depthFt else obj.widthFt
                val dFt = if (rotated90) obj.widthFt else obj.depthFt
                val wPx = (wFt * scale).coerceAtLeast(15.dp.toPx())
                val hPx = (dFt * scale).coerceAtLeast(13.dp.toPx())
                val cx = sx(obj.xFt)
                val cy = sy(obj.yFt)
                val left = cx - wPx * 0.5f
                val top = cy - hPx * 0.5f

                drawRoundRect(
                    color = Color(obj.type.planColorHex).copy(alpha = if (highlightRoutes) 0.55f else 0.95f),
                    topLeft = Offset(left, top),
                    size = Size(wPx, hPx),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawRoundRect(
                    color = if (isSel) BlueprintCobalt else Color(0xFF475569),
                    topLeft = Offset(left, top),
                    size = Size(wPx, hPx),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = if (isSel) 2.8.dp.toPx() else 1.2.dp.toPx())
                )
                drawContext.canvas.nativeCanvas.drawText(obj.type.shortCode, cx, cy + 3.dp.toPx(), objLabelPaint)
            }

            // 6. Doors (with wall break + thick hinged leaf + 90° swing arc) & Windows
            for (op in floor.openings) {
                val isSel = (selectedElement as? SelectedPlanElement.Opening)?.id == op.id
                val cx = sx(op.xFt)
                val cy = sy(op.yFt)
                val half = op.widthFt * scale * 0.5f
                val horiz = (op.rotationDeg % 180) == 0

                if (op.type == OpeningType.DOOR) {
                    val isMain = op.doorStyle == DoorStyle.MAIN_ENTRANCE
                    val col = when {
                        isSel -> BlueprintCobalt
                        isMain -> Color(0xFF047857)
                        else -> Color(0xFFB45309)
                    }
                    // Clear white gap breaking the wall line so every doorway is unmistakably open!
                    if (horiz) {
                        drawLine(Color.White, Offset(cx - half, cy), Offset(cx + half, cy), strokeWidth = 5.dp.toPx())
                    } else {
                        drawLine(Color.White, Offset(cx, cy - half), Offset(cx, cy + half), strokeWidth = 5.dp.toPx())
                    }

                    when (op.doorStyle) {
                        DoorStyle.SLIDING_DOOR -> {
                            if (horiz) {
                                drawLine(col, Offset(cx - half, cy - 2f), Offset(cx + 4f, cy - 2f), 3.dp.toPx())
                                drawLine(col, Offset(cx - 4f, cy + 2f), Offset(cx + half, cy + 2f), 3.dp.toPx())
                            } else {
                                drawLine(col, Offset(cx - 2f, cy - half), Offset(cx - 2f, cy + 4f), 3.dp.toPx())
                                drawLine(col, Offset(cx + 2f, cy - 4f), Offset(cx + 2f, cy + half), 3.dp.toPx())
                            }
                        }
                        DoorStyle.DOUBLE_DOOR -> {
                            val q = half
                            if (horiz) {
                                drawLine(col, Offset(cx - half, cy), Offset(cx - half, cy - q), 2.5.dp.toPx())
                                drawLine(col, Offset(cx + half, cy), Offset(cx + half, cy - q), 2.5.dp.toPx())
                                drawArc(col, 0f, -90f, false, Offset(cx - half - q, cy - q), Size(q * 2f, q * 2f), style = Stroke(1.5.dp.toPx()))
                                drawArc(col, 180f, 90f, false, Offset(cx + half - q, cy - q), Size(q * 2f, q * 2f), style = Stroke(1.5.dp.toPx()))
                            } else {
                                drawLine(col, Offset(cx, cy - half), Offset(cx + q, cy - half), 2.5.dp.toPx())
                                drawLine(col, Offset(cx, cy + half), Offset(cx + q, cy + half), 2.5.dp.toPx())
                                drawArc(col, 90f, -90f, false, Offset(cx - q, cy - half - q), Size(q * 2f, q * 2f), style = Stroke(1.5.dp.toPx()))
                                drawArc(col, 270f, 90f, false, Offset(cx - q, cy + half - q), Size(q * 2f, q * 2f), style = Stroke(1.5.dp.toPx()))
                            }
                        }
                        else -> {
                            val leafLen = half * 2f
                            if (horiz) {
                                // Hinged at left (cx - half, cy), swinging inward (-Y on canvas = into house)
                                drawLine(col, Offset(cx - half, cy), Offset(cx - half, cy - leafLen), strokeWidth = 3.dp.toPx())
                                drawArc(
                                    color = col,
                                    startAngle = 0f,
                                    sweepAngle = -90f,
                                    useCenter = false,
                                    topLeft = Offset(cx - half - leafLen, cy - leafLen),
                                    size = Size(leafLen * 2f, leafLen * 2f),
                                    style = Stroke(width = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                                )
                            } else {
                                // Hinged at top (cx, cy - half), swinging toward center/right
                                drawLine(col, Offset(cx, cy - half), Offset(cx + leafLen, cy - half), strokeWidth = 3.dp.toPx())
                                drawArc(
                                    color = col,
                                    startAngle = 90f,
                                    sweepAngle = -90f,
                                    useCenter = false,
                                    topLeft = Offset(cx - leafLen, cy - half - leafLen),
                                    size = Size(leafLen * 2f, leafLen * 2f),
                                    style = Stroke(width = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                                )
                            }
                        }
                    }

                    // Prominent MAIN ENTRANCE Label + Inward Arrow on Ground Floor!
                    if (isMain && floor.floorIndex == 0) {
                        val badgeW = 84.dp.toPx()
                        val badgeH = 15.dp.toPx()
                        drawRoundRect(
                            color = Color(0xFF047857),
                            topLeft = Offset(cx - badgeW * 0.5f, cy + 5.dp.toPx()),
                            size = Size(badgeW, badgeH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            AppStrings.tr(language, "MAIN ENTRANCE", "मुख्य प्रवेश"),
                            cx,
                            cy + 15.dp.toPx(),
                            badgeTextPaint
                        )
                        // Bold inward arrow pointing into Living Hall
                        drawDirectionalArrow(
                            from = Offset(cx, cy + 4.dp.toPx()),
                            to = Offset(cx, cy - 22.dp.toPx()),
                            color = Color(0xFF059669),
                            strokeWidth = 3.2.dp.toPx(),
                            headSize = 8.dp.toPx()
                        )
                    }
                } else {
                    val col = if (isSel) BlueprintCobalt else Color(0xFF0284C7)
                    if (horiz) {
                        drawLine(Color.White, Offset(cx - half, cy), Offset(cx + half, cy), strokeWidth = 6.dp.toPx())
                        drawLine(col, Offset(cx - half, cy - 2.dp.toPx()), Offset(cx + half, cy - 2.dp.toPx()), strokeWidth = 2.dp.toPx())
                        drawLine(col, Offset(cx - half, cy + 2.dp.toPx()), Offset(cx + half, cy + 2.dp.toPx()), strokeWidth = 2.dp.toPx())
                    } else {
                        drawLine(Color.White, Offset(cx, cy - half), Offset(cx, cy + half), strokeWidth = 6.dp.toPx())
                        drawLine(col, Offset(cx - 2.dp.toPx(), cy - half), Offset(cx - 2.dp.toPx(), cy + half), strokeWidth = 2.dp.toPx())
                        drawLine(col, Offset(cx + 2.dp.toPx(), cy - half), Offset(cx + 2.dp.toPx(), cy + half), strokeWidth = 2.dp.toPx())
                    }
                }
                if (isSel) {
                    drawCircle(BlueprintCobalt.copy(alpha = 0.25f), radius = 14.dp.toPx(), center = Offset(cx, cy))
                }
            }

            // 7. Colored Walking Path Arrows (Main Gate -> Main Entrance -> Living -> Passage -> Rooms!)
            if (showWalkingRoutes) {
                val pathWidth = if (highlightRoutes) 3.8.dp.toPx() else 2.2.dp.toPx()
                val headSz = if (highlightRoutes) 9.dp.toPx() else 6.5.dp.toPx()
                val dash = if (highlightRoutes) null else PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                for (route in navigationReport.routes) {
                    val pts = route.waypoints
                    if (pts.size < 2) continue
                    val col = Color(route.kind.colorHex)
                    for (i in 0 until pts.lastIndex) {
                        val a = Offset(sx(pts[i].x), sy(pts[i].y))
                        val b = Offset(sx(pts[i + 1].x), sy(pts[i + 1].y))
                        drawLine(
                            color = col,
                            start = a,
                            end = b,
                            strokeWidth = pathWidth,
                            cap = StrokeCap.Round,
                            pathEffect = dash
                        )
                        val dist = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
                        if (dist > 14.dp.toPx()) {
                            val mid = Offset(a.x + (b.x - a.x) * 0.65f, a.y + (b.y - a.y) * 0.65f)
                            drawArrowHead(a, mid, col, headSz)
                        }
                    }
                    // Final destination arrow dot
                    val last = Offset(sx(pts.last().x), sy(pts.last().y))
                    drawCircle(col, radius = if (highlightRoutes) 4.dp.toPx() else 2.8.dp.toPx(), center = last)
                }
            }

            // 8. Validation Warning Badges on Any Doorless Room or Blocked Doorway
            for (issue in navigationReport.issues) {
                val loc = issue.locationFt ?: continue
                val wx = sx(loc.x)
                val wy = sy(loc.y)
                drawCircle(Color(0xFFDC2626), radius = 7.dp.toPx(), center = Offset(wx, wy))
                drawContext.canvas.nativeCanvas.drawText("!", wx, wy + 3.dp.toPx(), badgeTextPaint)
            }
        }
    }
}

private fun DrawScope.drawDirectionalArrow(
    from: Offset,
    to: Offset,
    color: Color,
    strokeWidth: Float,
    headSize: Float
) {
    drawLine(color = color, start = from, end = to, strokeWidth = strokeWidth, cap = StrokeCap.Round)
    drawArrowHead(from, to, color, headSize)
}

private fun DrawScope.drawArrowHead(
    from: Offset,
    tip: Offset,
    color: Color,
    headSize: Float
) {
    val angle = atan2((tip.y - from.y).toDouble(), (tip.x - from.x).toDouble())
    val spread = Math.toRadians(28.0)
    val x1 = tip.x - (headSize * cos(angle - spread)).toFloat()
    val y1 = tip.y - (headSize * sin(angle - spread)).toFloat()
    val x2 = tip.x - (headSize * cos(angle + spread)).toFloat()
    val y2 = tip.y - (headSize * sin(angle + spread)).toFloat()
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(x1, y1)
        lineTo(x2, y2)
        close()
    }
    drawPath(path, color = color)
}
