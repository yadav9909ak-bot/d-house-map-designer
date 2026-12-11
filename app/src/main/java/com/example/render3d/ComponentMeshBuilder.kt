package com.example.render3d

import com.example.model.BuildingStyle
import com.example.model.CatalogObjectItem
import com.example.model.CatalogObjectType
import com.example.model.DoorStyle
import com.example.model.OpeningItem
import com.example.model.OpeningType
import com.example.model.StairItem
import com.example.model.StairStyle
import com.example.model.WindowStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal class FloatListBuilder(initialCapacity: Int) {
    private var data = FloatArray(initialCapacity)
    private var size = 0

    private fun ensureCapacity(extra: Int) {
        if (size + extra > data.size) {
            data = data.copyOf(max(data.size * 2, size + extra + 1024))
        }
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        ensureCapacity(10)
        data[size++] = x; data[size++] = y; data[size++] = z
        data[size++] = nx; data[size++] = ny; data[size++] = nz
        data[size++] = r; data[size++] = g; data[size++] = b; data[size++] = a
    }

    fun addLineVertex(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
        ensureCapacity(7)
        data[size++] = x; data[size++] = y; data[size++] = z
        data[size++] = r; data[size++] = g; data[size++] = b; data[size++] = a
    }

    fun toFloatArray(): FloatArray = data.copyOf(size)
}

internal object MeshPrimitives {
    fun addBox(
        tri: FloatListBuilder,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        colorHex: Long
    ) {
        if (maxX <= minX || maxY <= minY || maxZ <= minZ) return
        val side = darkenColor(colorHex, 0.94f)
        addColoredQuad(tri, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, minX, maxY, minZ, colorHex)
        addColoredQuad(tri, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, darkenColor(colorHex, 0.75f))
        addColoredQuad(tri, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, side)
        addColoredQuad(tri, maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, side)
        addColoredQuad(tri, maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, side)
        addColoredQuad(tri, minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, side)
    }

    /**
     * Adds an oriented 3D box positioned in local coordinates around pivot (originX, originY, originZ)
     * rotated by yawDeg around the Y axis.
     */
    fun addRotatedBox(
        tri: FloatListBuilder,
        originX: Float,
        originY: Float,
        originZ: Float,
        yawDeg: Float,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        colorHex: Long
    ) {
        if (maxX <= minX || maxY <= minY || maxZ <= minZ) return
        val rad = yawDeg * PI.toFloat() / 180f
        val c = cos(rad)
        val s = sin(rad)
        fun tx(lx: Float, lz: Float) = originX + lx * c - lz * s
        fun tz(lx: Float, lz: Float) = originZ + lx * s + lz * c

        val y0 = originY + minY
        val y1 = originY + maxY

        val x00 = tx(minX, minZ); val z00 = tz(minX, minZ)
        val x10 = tx(maxX, minZ); val z10 = tz(maxX, minZ)
        val x11 = tx(maxX, maxZ); val z11 = tz(maxX, maxZ)
        val x01 = tx(minX, maxZ); val z01 = tz(minX, maxZ)

        val side = darkenColor(colorHex, 0.93f)
        // Top
        addColoredQuad(tri, x01, y1, z01, x11, y1, z11, x10, y1, z10, x00, y1, z00, colorHex)
        // Bottom
        addColoredQuad(tri, x00, y0, z00, x10, y0, z10, x11, y0, z11, x01, y0, z01, darkenColor(colorHex, 0.74f))
        // Front (+local Z)
        addColoredQuad(tri, x01, y0, z01, x11, y0, z11, x11, y1, z11, x01, y1, z01, side)
        // Back (-local Z)
        addColoredQuad(tri, x10, y0, z10, x00, y0, z00, x00, y1, z00, x10, y1, z10, side)
        // Right (+local X)
        addColoredQuad(tri, x11, y0, z11, x10, y0, z10, x10, y1, z10, x11, y1, z11, darkenColor(colorHex, 0.88f))
        // Left (-local X)
        addColoredQuad(tri, x00, y0, z00, x01, y0, z01, x01, y1, z01, x00, y1, z00, darkenColor(colorHex, 0.88f))
    }

    fun addColoredQuad(
        tri: FloatListBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        colorHex: Long
    ) {
        addColoredTriangle(tri, x0, y0, z0, x1, y1, z1, x2, y2, z2, colorHex)
        addColoredTriangle(tri, x0, y0, z0, x2, y2, z2, x3, y3, z3, colorHex)
    }

    fun addColoredTriangle(
        tri: FloatListBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        colorHex: Long
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = kotlin.math.sqrt((nx * nx + ny * ny + nz * nz).toDouble()).toFloat()
        if (len > 1e-6f) {
            nx /= len; ny /= len; nz /= len
        } else {
            nx = 0f; ny = 1f; nz = 0f
        }
        val a = ((colorHex ushr 24) and 0xFF) / 255f
        val r = ((colorHex ushr 16) and 0xFF) / 255f
        val g = ((colorHex ushr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f

        tri.addVertex(x0, y0, z0, nx, ny, nz, r, g, b, a)
        tri.addVertex(x1, y1, z1, nx, ny, nz, r, g, b, a)
        tri.addVertex(x2, y2, z2, nx, ny, nz, r, g, b, a)
    }

    fun addLine(
        lines: FloatListBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        colorHex: Long
    ) {
        val a = ((colorHex ushr 24) and 0xFF) / 255f
        val r = ((colorHex ushr 16) and 0xFF) / 255f
        val g = ((colorHex ushr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        lines.addLineVertex(x0, y0, z0, r, g, b, a)
        lines.addLineVertex(x1, y1, z1, r, g, b, a)
    }

    fun darkenColor(hex: Long, factor: Float): Long {
        val a = (hex ushr 24) and 0xFF
        val r = (((hex ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((hex ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((hex and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (a shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }
}

internal object ComponentMeshBuilder {

    // ==================== 1. DOORS & 2. WINDOWS ====================

    fun addOpening3D(
        tri: FloatListBuilder,
        opening: OpeningItem,
        cx: Float,
        cy: Float,
        slabTopY: Float,
        wallH: Float,
        wallT: Float,
        style: BuildingStyle,
        globalDoorOpenFactor: Float
    ) {
        val ox = opening.xFt - cx
        val oz = -(opening.yFt - cy)
        val yaw = opening.rotationDeg.toFloat()
        val w = opening.widthFt.coerceIn(2.0f, 10.0f)
        val frameDepth = wallT + 0.24f

        if (opening.type == OpeningType.DOOR) {
            val h = min(opening.heightFt.coerceIn(5.8f, 9.2f), wallH - 0.35f)
            val jambT = 0.24f
            val frameCol = opening.doorMaterial.frameColorHex
            val leafCol = opening.doorMaterial.leafColorHex
            val openFactor = if (opening.isOpen) 1f else globalDoorOpenFactor

            // Left jamb, Right jamb, Top lintel frame
            MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f, 0f, -frameDepth * 0.5f, -w * 0.5f + jambT, h, frameDepth * 0.5f, frameCol)
            MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, w * 0.5f - jambT, 0f, -frameDepth * 0.5f, w * 0.5f, h, frameDepth * 0.5f, frameCol)
            MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f, h - jambT, -frameDepth * 0.5f, w * 0.5f, h, frameDepth * 0.5f, frameCol)

            val clearW = (w - jambT * 2f).coerceAtLeast(1.2f)
            val clearH = (h - jambT - 0.05f).coerceAtLeast(4.0f)

            when (opening.doorStyle) {
                DoorStyle.SLIDING_DOOR -> {
                    // Bottom & top slider track
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f, 0f, -frameDepth * 0.45f, w * 0.5f, 0.12f, frameDepth * 0.45f, 0xFF334155)
                    val panelW = clearW * 0.54f
                    val slideShift = openFactor * (clearW * 0.44f)
                    // Fixed panel (left)
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -clearW * 0.5f, 0.12f, -0.14f, -clearW * 0.5f + panelW, clearH, -0.02f, leafCol)
                    // Sliding panel (right -> slides left when open)
                    val rx0 = clearW * 0.5f - panelW - slideShift
                    val rx1 = clearW * 0.5f - slideShift
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, rx0, 0.12f, 0.02f, rx1, clearH, 0.14f, leafCol)
                    // Vertical chrome pull handle
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, rx0 + 0.18f, clearH * 0.4f, 0.14f, rx0 + 0.28f, clearH * 0.62f, 0.24f, 0xFFF59E0B)
                }

                DoorStyle.DOUBLE_DOOR -> {
                    val leafW = clearW * 0.495f
                    val swingDeg = openFactor * 76f
                    val radBase = yaw * PI.toFloat() / 180f
                    val cosB = cos(radBase); val sinB = sin(radBase)
                    // Left hinge pivot
                    val lhX = ox + (-clearW * 0.5f) * cosB
                    val lhZ = oz + (-clearW * 0.5f) * sinB
                    MeshPrimitives.addRotatedBox(tri, lhX, slabTopY, lhZ, yaw - swingDeg, 0f, 0.05f, -0.09f, leafW, clearH, 0.09f, leafCol)
                    MeshPrimitives.addRotatedBox(tri, lhX, slabTopY, lhZ, yaw - swingDeg, leafW - 0.35f, clearH * 0.45f, -0.22f, leafW - 0.18f, clearH * 0.52f, 0.22f, 0xFFF59E0B)
                    // Right hinge pivot
                    val rhX = ox + (clearW * 0.5f) * cosB
                    val rhZ = oz + (clearW * 0.5f) * sinB
                    MeshPrimitives.addRotatedBox(tri, rhX, slabTopY, rhZ, yaw + swingDeg, -leafW, 0.05f, -0.09f, 0f, clearH, 0.09f, leafCol)
                    MeshPrimitives.addRotatedBox(tri, rhX, slabTopY, rhZ, yaw + swingDeg, -leafW + 0.18f, clearH * 0.45f, -0.22f, -leafW + 0.35f, clearH * 0.52f, 0.22f, 0xFFF59E0B)
                }

                else -> {
                    // Single hinged leaf (Main Entrance, Bedroom, Bathroom, Kitchen)
                    val swingDeg = openFactor * 78f
                    val radBase = yaw * PI.toFloat() / 180f
                    val hingeX = ox + (-clearW * 0.5f) * cos(radBase)
                    val hingeZ = oz + (-clearW * 0.5f) * sin(radBase)
                    val leafYaw = yaw - swingDeg

                    // Decorative wider architrave for Main Entrance Door
                    if (opening.doorStyle == DoorStyle.MAIN_ENTRANCE) {
                        MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f - 0.25f, h, -frameDepth * 0.6f, w * 0.5f + 0.25f, h + 0.35f, frameDepth * 0.6f, style.trimColor)
                    }

                    MeshPrimitives.addRotatedBox(tri, hingeX, slabTopY, hingeZ, leafYaw, 0f, 0.05f, -0.09f, clearW, clearH, 0.09f, leafCol)

                    // Kitchen door upper vision glass panel
                    if (opening.doorStyle == DoorStyle.KITCHEN) {
                        MeshPrimitives.addRotatedBox(tri, hingeX, slabTopY, hingeZ, leafYaw, clearW * 0.18f, clearH * 0.52f, -0.11f, clearW * 0.82f, clearH * 0.86f, 0.11f, 0xFF93C5FD)
                    }
                    // Bathroom door lower ventilation louver trim
                    if (opening.doorStyle == DoorStyle.BATHROOM) {
                        MeshPrimitives.addRotatedBox(tri, hingeX, slabTopY, hingeZ, leafYaw, clearW * 0.18f, 0.45f, -0.11f, clearW * 0.82f, 1.35f, 0.11f, 0xFFCBD5E1)
                    }

                    // Brass door handle
                    MeshPrimitives.addRotatedBox(tri, hingeX, slabTopY, hingeZ, leafYaw, clearW - 0.42f, clearH * 0.45f, -0.22f, clearW - 0.20f, clearH * 0.51f, 0.22f, 0xFFF59E0B)
                }
            }
        } else {
            // WINDOWS (Sliding, Glass, Ventilation)
            val sill = opening.sillHeightFt.coerceIn(1.2f, wallH - 1.8f)
            val winH = min(opening.heightFt.coerceIn(1.2f, 6.5f), wallH - sill - 0.3f)
            val frameCol = 0xFF334155L
            val glassCol = 0xCC60A5FAL
            val sillCol = 0xFFE2E8F0L
            val fT = 0.2f

            // Projecting stone sill
            MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f - 0.18f, sill - 0.2f, -frameDepth * 0.62f, w * 0.5f + 0.18f, sill, frameDepth * 0.62f, sillCol)
            // Outer perimeter frame
            MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f, sill, -frameDepth * 0.5f, -w * 0.5f + fT, sill + winH, frameDepth * 0.5f, frameCol)
            MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, w * 0.5f - fT, sill, -frameDepth * 0.5f, w * 0.5f, sill + winH, frameDepth * 0.5f, frameCol)
            MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f, sill + winH - fT, -frameDepth * 0.5f, w * 0.5f, sill + winH, frameDepth * 0.5f, frameCol)
            MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f, sill, -frameDepth * 0.5f, w * 0.5f, sill + fT, frameDepth * 0.5f, frameCol)

            when (opening.windowStyle) {
                WindowStyle.SLIDING_WINDOW -> {
                    // Twin offset sliding sashes + glass panes
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f + fT, sill + fT, -0.14f, 0.12f, sill + winH - fT, -0.02f, glassCol)
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -0.12f, sill + fT, 0.02f, w * 0.5f - fT, sill + winH - fT, 0.14f, 0xCC93C5FD)
                    // Center interlock stile
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -0.09f, sill + fT, -0.18f, 0.09f, sill + winH - fT, 0.18f, frameCol)
                }

                WindowStyle.GLASS_WINDOW -> {
                    // Full architectural glass with cross mullions
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f + fT, sill + fT, -0.07f, w * 0.5f - fT, sill + winH - fT, 0.07f, glassCol)
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -0.07f, sill + fT, -0.16f, 0.07f, sill + winH - fT, 0.16f, frameCol)
                    MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f + fT, sill + winH * 0.5f - 0.06f, -0.16f, w * 0.5f - fT, sill + winH * 0.5f + 0.06f, 0.16f, frameCol)
                }

                WindowStyle.VENTILATION_WINDOW -> {
                    // Horizontal angled ventilation louvers
                    val blades = 5
                    val stepY = (winH - fT * 2f) / blades
                    for (b in 0 until blades) {
                        val by = sill + fT + b * stepY + stepY * 0.35f
                        MeshPrimitives.addRotatedBox(tri, ox, slabTopY, oz, yaw, -w * 0.5f + fT, by, -0.18f, w * 0.5f - fT, by + 0.1f, 0.18f, 0xFF94A3B8)
                    }
                }
            }
        }
    }

    // ==================== 3. STAIRS (STRAIGHT, L-SHAPED, U-SHAPED, SPIRAL) ====================

    fun addStair3D(
        tri: FloatListBuilder,
        stair: StairItem,
        cx: Float,
        cy: Float,
        slabTopY: Float,
        riseTotal: Float,
        trimColor: Long
    ) {
        val x0 = stair.xFt - cx
        val x1 = (stair.xFt + stair.widthFt) - cx
        val zFront = -(stair.yFt - cy)
        val zBack = -((stair.yFt + stair.lengthFt) - cy)
        val zMin = min(zFront, zBack)
        val zMax = max(zFront, zBack)
        val midX = (x0 + x1) * 0.5f
        val midZ = (zMin + zMax) * 0.5f
        val w = stair.widthFt.coerceAtLeast(3f)
        val l = stair.lengthFt.coerceAtLeast(4f)
        val yaw = stair.rotationDeg.toFloat()

        val treadCol = 0xFFC2AE96L
        val riserCol = 0xFF78716CL

        when (stair.style) {
            StairStyle.STRAIGHT -> {
                val steps = 13
                val stepRise = riseTotal / steps
                val stepRun = l / steps
                for (i in 0 until steps) {
                    val lz0 = l * 0.5f - (i + 1) * stepRun
                    val lz1 = l * 0.5f - i * stepRun
                    val sy0 = max(0f, (i - 1) * stepRise)
                    val sy1 = (i + 1) * stepRise
                    MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, -w * 0.5f, sy0, lz0, w * 0.5f, sy1, lz1, if (i % 2 == 0) treadCol else riserCol)
                    if (stair.hasHandrails && (i % 3 == 0 || i == steps - 1)) {
                        val pz = (lz0 + lz1) * 0.5f
                        MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, -w * 0.5f + 0.08f, sy1, pz - 0.08f, -w * 0.5f + 0.22f, sy1 + 2.8f, pz + 0.08f, trimColor)
                        MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, w * 0.5f - 0.22f, sy1, pz - 0.08f, w * 0.5f - 0.08f, sy1 + 2.8f, pz + 0.08f, trimColor)
                    }
                }
            }

            StairStyle.L_SHAPED -> {
                val flightW = min(w * 0.45f, 3.6f)
                val landingY = riseTotal * 0.5f
                val lowerSteps = 6
                val upperSteps = 7
                val lowerRunLen = (l - flightW).coerceAtLeast(3f)
                val upperRunLen = (w - flightW).coerceAtLeast(3f)
                // Flight 1 going North (-Z) along Left side
                for (i in 0 until lowerSteps) {
                    val stepRun = lowerRunLen / lowerSteps
                    val lz0 = l * 0.5f - (i + 1) * stepRun
                    val lz1 = l * 0.5f - i * stepRun
                    val sy1 = (i + 1) * (landingY / lowerSteps)
                    MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, -w * 0.5f, max(0f, sy1 - 1.2f), lz0, -w * 0.5f + flightW, sy1, lz1, if (i % 2 == 0) treadCol else riserCol)
                    if (stair.hasHandrails && i % 2 == 0) {
                        MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, -w * 0.5f + flightW - 0.18f, sy1, (lz0 + lz1) * 0.5f - 0.07f, -w * 0.5f + flightW, sy1 + 2.7f, (lz0 + lz1) * 0.5f + 0.07f, trimColor)
                    }
                }
                // Corner Square Landing Platform (Back-Left)
                MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, -w * 0.5f, landingY - 0.6f, -l * 0.5f, -w * 0.5f + flightW, landingY, -l * 0.5f + flightW, 0xFF94A3B8)
                // Flight 2 turning 90° East (+X) along Back side
                for (i in 0 until upperSteps) {
                    val stepRun = upperRunLen / upperSteps
                    val lx0 = -w * 0.5f + flightW + i * stepRun
                    val lx1 = lx0 + stepRun
                    val sy1 = landingY + (i + 1) * ((riseTotal - landingY) / upperSteps)
                    MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, lx0, max(0f, sy1 - 1.2f), -l * 0.5f, lx1, sy1, -l * 0.5f + flightW, if (i % 2 == 0) treadCol else riserCol)
                    if (stair.hasHandrails && i % 2 == 0) {
                        MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, (lx0 + lx1) * 0.5f - 0.07f, sy1, -l * 0.5f + flightW - 0.18f, (lx0 + lx1) * 0.5f + 0.07f, sy1 + 2.7f, -l * 0.5f + flightW, trimColor)
                    }
                }
            }

            StairStyle.U_SHAPED -> {
                val flightW = (w * 0.46f).coerceAtLeast(2.4f)
                val landingDepth = min(l * 0.30f, 3.2f)
                val runLen = (l - landingDepth).coerceAtLeast(3f)
                val landingY = riseTotal * 0.5f
                val halfSteps = 6
                // Up-flight on left side going North (-Z)
                for (i in 0 until halfSteps) {
                    val sr = runLen / halfSteps
                    val lz0 = l * 0.5f - (i + 1) * sr
                    val lz1 = l * 0.5f - i * sr
                    val sy1 = (i + 1) * (landingY / halfSteps)
                    MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, -w * 0.5f, max(0f, sy1 - 1.2f), lz0, -w * 0.5f + flightW, sy1, lz1, if (i % 2 == 0) treadCol else riserCol)
                }
                // Full-width mid landing at Back (-Z)
                MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, -w * 0.5f, landingY - 0.6f, -l * 0.5f, w * 0.5f, landingY, -l * 0.5f + landingDepth, 0xFF94A3B8)
                // Return-flight on right side going South (+Z)
                for (i in 0 until halfSteps) {
                    val sr = runLen / halfSteps
                    val lz0 = -l * 0.5f + landingDepth + i * sr
                    val lz1 = lz0 + sr
                    val sy1 = landingY + (i + 1) * ((riseTotal - landingY) / halfSteps)
                    MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, w * 0.5f - flightW, max(0f, sy1 - 1.2f), lz0, w * 0.5f, sy1, lz1, if (i % 2 == 0) treadCol else riserCol)
                    if (stair.hasHandrails && i % 2 == 0) {
                        MeshPrimitives.addRotatedBox(tri, midX, slabTopY, midZ, yaw, w * 0.5f - flightW, sy1, (lz0 + lz1) * 0.5f - 0.07f, w * 0.5f - flightW + 0.16f, sy1 + 2.7f, (lz0 + lz1) * 0.5f + 0.07f, trimColor)
                    }
                }
            }

            StairStyle.SPIRAL -> {
                val radius = min(w, l) * 0.48f
                val steps = 15
                val stepRise = riseTotal / steps
                // Central heavy steel pole
                MeshPrimitives.addBox(tri, midX - 0.35f, slabTopY, midZ - 0.35f, midX + 0.35f, slabTopY + riseTotal + 2.5f, midZ + 0.35f, 0xFF334155)
                for (i in 0 until steps) {
                    val angleDeg = yaw + i * (300f / steps)
                    val sy = slabTopY + (i + 1) * stepRise
                    MeshPrimitives.addRotatedBox(
                        tri, midX, sy - 0.25f, midZ, angleDeg,
                        0.25f, 0f, -0.52f,
                        radius, 0.25f, 0.52f,
                        if (i % 2 == 0) treadCol else riserCol
                    )
                    if (stair.hasHandrails) {
                        MeshPrimitives.addRotatedBox(
                            tri, midX, sy, midZ, angleDeg,
                            radius - 0.2f, 0f, -0.08f,
                            radius - 0.04f, 2.8f, 0.08f,
                            trimColor
                        )
                    }
                }
            }
        }
    }

    // ==================== 4–7. FURNITURE, KITCHEN/BATH, ELECTRICAL, EXTERIOR ====================

    fun addCatalogObject3D(
        tri: FloatListBuilder,
        item: CatalogObjectItem,
        cx: Float,
        cy: Float,
        slabTopY: Float,
        wallH: Float
    ) {
        val ox = item.xFt - cx
        val oz = -(item.yFt - cy)
        val yaw = item.rotationDeg.toFloat()
        val w = item.widthFt.coerceAtLeast(0.5f)
        val d = item.depthFt.coerceAtLeast(0.5f)
        val h = item.heightFt.coerceAtLeast(0.3f)

        // Ceiling-hung electrical items automatically attach neatly to actual wall height
        val baseY = when (item.type) {
            CatalogObjectType.CEILING_FAN -> slabTopY + (wallH - h - 0.1f).coerceAtLeast(6.5f)
            CatalogObjectType.LIGHT_FIXTURE -> slabTopY + (wallH - h - 0.05f).coerceAtLeast(7.0f)
            else -> slabTopY + item.elevationFt.coerceIn(0f, (wallH - 0.6f).coerceAtLeast(0f))
        }

        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, col: Long) {
            MeshPrimitives.addRotatedBox(tri, ox, baseY, oz, yaw, x0, y0, z0, x1, y1, z1, col)
        }

        when (item.type) {
            // ---------- 4. FURNITURE ----------
            CatalogObjectType.BED -> {
                // Wooden platform frame + headboard
                box(-w * 0.5f, 0.25f, -d * 0.5f, w * 0.5f, 1.15f, d * 0.5f, 0xFF78350F)
                box(-w * 0.5f, 0.25f, -d * 0.5f, w * 0.5f, h + 1.2f, -d * 0.5f + 0.35f, 0xFF5C2D0C)
                // Mattress
                box(-w * 0.46f, 1.15f, -d * 0.44f, w * 0.46f, 1.85f, d * 0.46f, 0xFFF8FAFC)
                // Blanket fold
                box(-w * 0.47f, 1.85f, -d * 0.05f, w * 0.47f, 2.02f, d * 0.47f, 0xFF3B82F6)
                // Twin pillows
                box(-w * 0.40f, 1.85f, -d * 0.40f, -w * 0.05f, 2.25f, -d * 0.16f, 0xFFDBEAFE)
                box(w * 0.05f, 1.85f, -d * 0.40f, w * 0.40f, 2.25f, -d * 0.16f, 0xFFDBEAFE)
            }

            CatalogObjectType.SOFA -> {
                // Base + seat cushions
                box(-w * 0.5f, 0.3f, -d * 0.5f, w * 0.5f, 1.35f, d * 0.5f, 0xFF334155)
                box(-w * 0.42f, 1.35f, -d * 0.30f, w * 0.42f, 1.68f, d * 0.48f, 0xFF475569)
                // Backrest
                box(-w * 0.5f, 1.35f, -d * 0.5f, w * 0.5f, h, -d * 0.22f, 0xFF1E293B)
                // Left & Right Armrests
                box(-w * 0.5f, 1.35f, -d * 0.5f, -w * 0.40f, 2.15f, d * 0.46f, 0xFF1E293B)
                box(w * 0.40f, 1.35f, -d * 0.5f, w * 0.5f, 2.15f, d * 0.46f, 0xFF1E293B)
            }

            CatalogObjectType.DINING_TABLE -> {
                // Tabletop + 4 legs
                box(-w * 0.5f, h - 0.24f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFF92400E)
                val lx = w * 0.42f; val lz = d * 0.40f
                box(-lx, 0f, -lz, -lx + 0.25f, h - 0.24f, -lz + 0.25f, 0xFF5C2D0C)
                box(lx - 0.25f, 0f, -lz, lx, h - 0.24f, -lz + 0.25f, 0xFF5C2D0C)
                box(-lx, 0f, lz - 0.25f, -lx + 0.25f, h - 0.24f, lz, 0xFF5C2D0C)
                box(lx - 0.25f, 0f, lz - 0.25f, lx, h - 0.24f, lz, 0xFF5C2D0C)
                // 4 surrounding chairs
                listOf(-w * 0.24f, w * 0.24f).forEach { cxPos ->
                    box(cxPos - 0.65f, 1.35f, -d * 0.5f - 0.9f, cxPos + 0.65f, 1.55f, -d * 0.5f + 0.1f, 0xFFD97706)
                    box(cxPos - 0.65f, 1.55f, -d * 0.5f - 0.9f, cxPos + 0.65f, 2.85f, -d * 0.5f - 0.7f, 0xFF78350F)
                    box(cxPos - 0.65f, 1.35f, d * 0.5f - 0.1f, cxPos + 0.65f, 1.55f, d * 0.5f + 0.9f, 0xFFD97706)
                    box(cxPos - 0.65f, 1.55f, d * 0.5f + 0.7f, cxPos + 0.65f, 2.85f, d * 0.5f + 0.9f, 0xFF78350F)
                }
            }

            CatalogObjectType.CHAIR -> {
                box(-w * 0.45f, 1.35f, -d * 0.45f, w * 0.45f, 1.58f, d * 0.45f, 0xFFB45309)
                box(-w * 0.45f, 1.58f, -d * 0.45f, w * 0.45f, h, -d * 0.30f, 0xFF78350F)
                val lPos = w * 0.38f; val dPos = d * 0.38f
                box(-lPos, 0f, -dPos, -lPos + 0.18f, 1.35f, -dPos + 0.18f, 0xFF451A03)
                box(lPos - 0.18f, 0f, -dPos, lPos, 1.35f, -dPos + 0.18f, 0xFF451A03)
                box(-lPos, 0f, dPos - 0.18f, -lPos + 0.18f, 1.35f, dPos, 0xFF451A03)
                box(lPos - 0.18f, 0f, dPos - 0.18f, lPos, 1.35f, dPos, 0xFF451A03)
            }

            CatalogObjectType.WARDROBE -> {
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFF8B5E3C)
                // Door seam & chrome handles
                box(-0.04f, 0.2f, d * 0.5f, 0.04f, h - 0.2f, d * 0.5f + 0.04f, 0xFF451A03)
                box(-0.35f, h * 0.44f, d * 0.5f, -0.22f, h * 0.58f, d * 0.5f + 0.12f, 0xFFE2E8F0)
                box(0.22f, h * 0.44f, d * 0.5f, 0.35f, h * 0.58f, d * 0.5f + 0.12f, 0xFFE2E8F0)
            }

            CatalogObjectType.TV_UNIT -> {
                // Low media console
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, 1.8f, d * 0.5f, 0xFF5C4033)
                box(-w * 0.42f, 0.25f, d * 0.5f, w * 0.42f, 1.55f, d * 0.5f + 0.06f, 0xFFD6B48E)
                // Flat-screen Smart LED TV
                box(-w * 0.42f, 2.35f, -d * 0.15f, w * 0.42f, h, d * 0.08f, 0xFF0F172A)
                box(-w * 0.38f, 2.48f, d * 0.08f, w * 0.38f, h - 0.12f, d * 0.12f, 0xFF1E3A5F)
                // TV Stand neck
                box(-0.35f, 1.8f, -0.15f, 0.35f, 2.35f, 0.15f, 0xFF334155)
            }

            CatalogObjectType.REFRIGERATOR -> {
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFFCBD5E1)
                // Freezer division seam & vertical metallic handles
                box(-w * 0.5f, h * 0.68f, d * 0.5f, w * 0.5f, h * 0.70f, d * 0.5f + 0.05f, 0xFF475569)
                box(w * 0.28f, h * 0.74f, d * 0.5f, w * 0.38f, h * 0.92f, d * 0.5f + 0.16f, 0xFF64748B)
                box(w * 0.28f, h * 0.38f, d * 0.5f, w * 0.38f, h * 0.62f, d * 0.5f + 0.16f, 0xFF64748B)
            }

            CatalogObjectType.KITCHEN_CABINET -> {
                // Lower cabinets + countertop
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, 2.75f, d * 0.5f, 0xFFE2E8F0)
                box(-w * 0.5f, 2.75f, -d * 0.5f, w * 0.5f, 2.95f, d * 0.54f, 0xFF1E293B)
                // Upper overhead wall cabinets & shelf
                box(-w * 0.5f, 4.9f, -d * 0.5f, w * 0.5f, h, d * 0.15f, 0xFFD97706)
                box(-w * 0.48f, 4.1f, -d * 0.5f, w * 0.48f, 4.25f, d * 0.05f, 0xFF92400E)
            }

            // ---------- 5. KITCHEN & BATHROOM ----------
            CatalogObjectType.KITCHEN_PLATFORM -> {
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h - 0.22f, d * 0.46f, 0xFFCBD5E1)
                // Polished black granite slab
                box(-w * 0.5f, h - 0.22f, -d * 0.5f, w * 0.5f, h, d * 0.52f, 0xFF1E293B)
                // Backsplash + cooktop burners
                box(-w * 0.5f, h, -d * 0.5f, w * 0.5f, h + 1.4f, -d * 0.42f, 0xFFE2E8F0)
                box(-w * 0.22f, h, -d * 0.25f, w * 0.22f, h + 0.12f, d * 0.28f, 0xFF0F172A)
            }

            CatalogObjectType.CHIMNEY -> {
                // Hood canopy + vertical steel exhaust duct
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, 0.75f, d * 0.5f, 0xFF475569)
                box(-w * 0.28f, 0.75f, -d * 0.5f, w * 0.28f, h, d * 0.05f, 0xFF94A3B8)
            }

            CatalogObjectType.SINK -> {
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h - 0.2f, d * 0.5f, 0xFFE2E8F0)
                box(-w * 0.5f, h - 0.2f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFF334155)
                // Stainless sink basin
                box(-w * 0.36f, h - 0.12f, -d * 0.32f, w * 0.36f, h + 0.03f, d * 0.36f, 0xFF94A3B8)
                // Goose-neck chrome faucet
                box(-0.08f, h, -d * 0.38f, 0.08f, h + 0.9f, -d * 0.24f, 0xFFCBD5E1)
                box(-0.08f, h + 0.78f, -d * 0.32f, 0.08f, h + 0.92f, 0.05f, 0xFFCBD5E1)
            }

            CatalogObjectType.WASHBASIN -> {
                // Ceramic pedestal + basin + mirror
                box(-w * 0.24f, 0f, -d * 0.28f, w * 0.24f, h - 0.55f, d * 0.20f, 0xFFF8FAFC)
                box(-w * 0.5f, h - 0.55f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFFFFFFFF)
                box(-w * 0.36f, h - 0.2f, -d * 0.25f, w * 0.36f, h + 0.02f, d * 0.32f, 0xFFBAE6FD)
                // Wall mirror above basin
                box(-w * 0.45f, h + 0.7f, -d * 0.5f, w * 0.45f, h + 3.0f, -d * 0.40f, 0xFF7DD3FC)
            }

            CatalogObjectType.TOILET -> {
                // Back cistern tank
                box(-w * 0.45f, 1.25f, -d * 0.5f, w * 0.45f, h, -d * 0.14f, 0xFFF8FAFC)
                // Pedestal & bowl
                box(-w * 0.32f, 0f, -d * 0.25f, w * 0.32f, 1.35f, d * 0.32f, 0xFFE2E8F0)
                box(-w * 0.44f, 1.25f, -d * 0.15f, w * 0.44f, 1.55f, d * 0.48f, 0xFFFFFFFF)
            }

            CatalogObjectType.SHOWER -> {
                // Non-slip base tray
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, 0.25f, d * 0.5f, 0xFFE2E8F0)
                // Glass shower enclosure screens (two sides)
                box(-w * 0.5f, 0.25f, d * 0.44f, w * 0.5f, h - 0.6f, d * 0.5f, 0x997DD3FC)
                box(w * 0.44f, 0.25f, -d * 0.5f, w * 0.5f, h - 0.6f, d * 0.5f, 0x997DD3FC)
                // Vertical riser & overhead rain-shower head
                box(-0.08f, 2.5f, -d * 0.46f, 0.08f, h, -d * 0.34f, 0xFF94A3B8)
                box(-0.45f, h - 0.15f, -d * 0.36f, 0.45f, h, d * 0.15f, 0xFFCBD5E1)
            }

            CatalogObjectType.WATER_TAP -> {
                box(-0.22f, 0f, -d * 0.5f, 0.22f, 0.45f, -d * 0.2f, 0xFF94A3B8)
                box(-0.09f, 0.15f, -d * 0.2f, 0.09f, 0.33f, d * 0.5f, 0xFFCBD5E1)
                box(-0.24f, 0.33f, -0.08f, 0.24f, 0.50f, 0.08f, 0xFF38BDF8)
            }

            CatalogObjectType.BATHTUB -> {
                // Outer acrylic tub body + recessed water interior + faucet
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFFF8FAFC)
                box(-w * 0.42f, h - 0.18f, -d * 0.38f, w * 0.42f, h + 0.02f, d * 0.38f, 0xFF7DD3FC)
                box(-w * 0.48f, h, -0.15f, -w * 0.26f, h + 0.55f, 0.15f, 0xFF94A3B8)
            }

            // ---------- 6. ELECTRICAL ----------
            CatalogObjectType.CEILING_FAN -> {
                // Downrod + motor hub + 3 wide blades
                box(-0.08f, 0.35f, -0.08f, 0.08f, h, 0.08f, 0xFF475569)
                box(-0.42f, 0.05f, -0.42f, 0.42f, 0.40f, 0.42f, 0xFFF59E0B)
                for (b in 0 until 3) {
                    MeshPrimitives.addRotatedBox(
                        tri, ox, baseY + 0.16f, oz, yaw + b * 120f,
                        0.32f, 0f, -0.22f,
                        w * 0.5f, 0.08f, 0.22f,
                        0xFFF8FAFC
                    )
                }
            }

            CatalogObjectType.LIGHT_FIXTURE -> {
                box(-w * 0.5f, 0.15f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFF334155)
                box(-w * 0.42f, 0f, -d * 0.42f, w * 0.42f, 0.18f, d * 0.42f, 0xFFFEF08A)
            }

            CatalogObjectType.SWITCH_BOARD -> {
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFFF8FAFC)
                box(-w * 0.35f, h * 0.25f, d * 0.5f, w * 0.35f, h * 0.75f, d * 0.5f + 0.08f, 0xFF334155)
            }

            CatalogObjectType.PLUG_SOCKET -> {
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFFF1F5F9)
                box(-w * 0.24f, h * 0.25f, d * 0.5f, w * 0.24f, h * 0.72f, d * 0.5f + 0.08f, 0xFF1E293B)
            }

            CatalogObjectType.AIR_CONDITIONER -> {
                // Indoor white split AC body + cool airflow louver
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFFF8FAFC)
                box(-w * 0.44f, 0.12f, d * 0.5f, w * 0.44f, 0.34f, d * 0.5f + 0.06f, 0xFF0284C7)
            }

            CatalogObjectType.EXHAUST_FAN -> {
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h, d * 0.5f, 0xFF475569)
                box(-w * 0.36f, h * 0.15f, -d * 0.52f, w * 0.36f, h * 0.85f, d * 0.52f, 0xFFCBD5E1)
            }

            // ---------- 7. EXTERIOR ----------
            CatalogObjectType.MAIN_GATE -> {
                // Left & right masonry gate pillars + caps
                box(-w * 0.5f, 0f, -0.7f, -w * 0.5f + 1.2f, h + 0.8f, 0.7f, 0xFFD6D3D1)
                box(w * 0.5f - 1.2f, 0f, -0.7f, w * 0.5f, h + 0.8f, 0.7f, 0xFFD6D3D1)
                box(-w * 0.5f - 0.15f, h + 0.8f, -0.85f, -w * 0.5f + 1.35f, h + 1.15f, 0.85f, 0xFF78350F)
                box(w * 0.5f - 1.35f, h + 0.8f, -0.85f, w * 0.5f + 0.15f, h + 1.15f, 0.85f, 0xFF78350F)
                // Wrought iron gate frame & vertical bars
                box(-w * 0.5f + 1.2f, 0.4f, -0.15f, w * 0.5f - 1.2f, 0.8f, 0.15f, 0xFF1E293B)
                box(-w * 0.5f + 1.2f, h - 0.5f, -0.15f, w * 0.5f - 1.2f, h, 0.15f, 0xFF1E293B)
                val barCount = 8
                val span = w - 2.4f
                for (i in 0..barCount) {
                    val bx = -w * 0.5f + 1.2f + span * i / barCount
                    box(bx - 0.08f, 0.4f, -0.1f, bx + 0.08f, h, 0.1f, 0xFF334155)
                }
            }

            CatalogObjectType.COMPOUND_WALL -> {
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, h - 0.35f, d * 0.5f, 0xFFE5DFD3)
                box(-w * 0.5f, h - 0.35f, -d * 0.62f, w * 0.5f, h, d * 0.62f, 0xFF8C4A32)
            }

            CatalogObjectType.EXTERIOR_PILLAR -> {
                // Base plinth + tall shaft + architectural capital
                box(-w * 0.55f, 0f, -d * 0.55f, w * 0.55f, 1.0f, d * 0.55f, 0xFF94A3B8)
                box(-w * 0.42f, 1.0f, -d * 0.42f, w * 0.42f, h - 0.9f, d * 0.42f, 0xFFF8FAFC)
                box(-w * 0.58f, h - 0.9f, -d * 0.58f, w * 0.58f, h, d * 0.58f, 0xFFCBD5E1)
            }

            CatalogObjectType.GARDEN_PATCH -> {
                // Raised planter stone curb + lush green turf
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, 0.45f, d * 0.5f, 0xFF78716C)
                box(-w * 0.46f, 0.45f, -d * 0.46f, w * 0.46f, 0.65f, d * 0.46f, 0xFF22C55E)
                // 3D Tree trunk + layered foliage canopy
                box(-0.35f, 0.65f, -0.35f, 0.35f, h * 0.58f, 0.35f, 0xFF78350F)
                box(-2.1f, h * 0.48f, -2.1f, 2.1f, h * 0.80f, 2.1f, 0xFF15803D)
                box(-1.45f, h * 0.78f, -1.45f, 1.45f, h, 1.45f, 0xFF16A34A)
                // Ornamental corner bushes
                box(-w * 0.38f, 0.65f, -d * 0.38f, -w * 0.14f, 2.1f, -d * 0.14f, 0xFF16A34A)
                box(w * 0.14f, 0.65f, d * 0.14f, w * 0.38f, 1.9f, d * 0.38f, 0xFF15803D)
            }

            CatalogObjectType.PARKING_BAY -> {
                // Concrete bay pad + yellow wheel stop
                box(-w * 0.5f, 0f, -d * 0.5f, w * 0.5f, 0.22f, d * 0.5f, 0xFF94A3B8)
                box(-w * 0.38f, 0.22f, -d * 0.42f, w * 0.38f, 0.55f, -d * 0.34f, 0xFFFACC15)
                // Stylized 3D modern car parked in bay
                val cw = min(w * 0.68f, 6.0f)
                val cl = min(d * 0.78f, 12.5f)
                box(-cw * 0.5f, 0.85f, -cl * 0.5f, cw * 0.5f, 2.4f, cl * 0.5f, 0xFF1D4ED8)
                box(-cw * 0.42f, 2.4f, -cl * 0.26f, cw * 0.42f, 4.1f, cl * 0.22f, 0xFF93C5FD)
                // 4 wheels
                val wx = cw * 0.46f; val wz = cl * 0.32f
                box(-wx - 0.3f, 0.22f, -wz - 0.8f, -wx + 0.3f, 1.45f, -wz + 0.8f, 0xFF0F172A)
                box(wx - 0.3f, 0.22f, -wz - 0.8f, wx + 0.3f, 1.45f, -wz + 0.8f, 0xFF0F172A)
                box(-wx - 0.3f, 0.22f, wz - 0.8f, -wx + 0.3f, 1.45f, wz + 0.8f, 0xFF0F172A)
                box(wx - 0.3f, 0.22f, wz - 0.8f, wx + 0.3f, 1.45f, wz + 0.8f, 0xFF0F172A)
            }

            CatalogObjectType.TERRACE_PERGOLA -> {
                // 4 corner posts + perimeter beams + overhead shade rafters
                val px = w * 0.46f; val pz = d * 0.46f
                box(-px - 0.22f, 0f, -pz - 0.22f, -px + 0.22f, h, -pz + 0.22f, 0xFF5C4033)
                box(px - 0.22f, 0f, -pz - 0.22f, px + 0.22f, h, -pz + 0.22f, 0xFF5C4033)
                box(-px - 0.22f, 0f, pz - 0.22f, -px + 0.22f, h, pz + 0.22f, 0xFF5C4033)
                box(px - 0.22f, 0f, pz - 0.22f, px + 0.22f, h, pz + 0.22f, 0xFF5C4033)
                box(-w * 0.5f, h - 0.4f, -pz - 0.2f, w * 0.5f, h, -pz + 0.2f, 0xFF78350F)
                box(-w * 0.5f, h - 0.4f, pz - 0.2f, w * 0.5f, h, pz + 0.2f, 0xFF78350F)
                val slats = 7
                for (i in 0..slats) {
                    val sx = -w * 0.48f + (w * 0.96f) * i / slats
                    box(sx - 0.14f, h, -d * 0.5f, sx + 0.14f, h + 0.35f, d * 0.5f, 0xFF92400E)
                }
            }
        }
    }
}
