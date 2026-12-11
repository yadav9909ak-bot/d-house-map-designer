package com.example.render3d

import com.example.geometry.LayoutNavigationEngine
import com.example.geometry.LayoutNavigationReport
import com.example.geometry.PlotGeometrySolver
import com.example.geometry.WalkingRoute
import com.example.geometry.WalkingRouteKind
import com.example.model.BuildingStyle
import com.example.model.CeilingStyle
import com.example.model.FloorMaterial
import com.example.model.HouseProject
import com.example.model.OpeningItem
import com.example.model.OpeningType
import com.example.model.Point2D
import com.example.model.RoofStyle
import com.example.model.RoomItem
import com.example.model.RoomType
import com.example.model.SolvedPlotGeometry
import com.example.model.Viewer3DSettings
import com.example.model.WallMaterial
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Packed 3D geometry ready for OpenGL ES 2.0 rendering.
 * - triangleVertices: interleaved [x, y, z, nx, ny, nz, r, g, b, a] (10 floats per vertex)
 * - lineVertices: interleaved [x, y, z, r, g, b, a] (7 floats per vertex)
 */
data class HouseMeshData(
    val triangleVertices: FloatArray,
    val triangleVertexCount: Int,
    val lineVertices: FloatArray,
    val lineVertexCount: Int,
    val modelSpanFt: Float,
    val totalHeightFt: Float,
    val centerX: Float,
    val centerY: Float
) {
    companion object {
        val EMPTY = HouseMeshData(
            triangleVertices = FloatArray(0),
            triangleVertexCount = 0,
            lineVertices = FloatArray(0),
            lineVertexCount = 0,
            modelSpanFt = 40f,
            totalHeightFt = 12f,
            centerX = 15f,
            centerY = 20f
        )
    }
}

object HouseMeshBuilder {

    const val PLINTH_HEIGHT_FT = 1.2f
    const val SLAB_THICKNESS_FT = 0.6f

    /**
     * Builds a dedicated real-time 3D Plot Model (land base, raised exact-shape plot slab,
     * corner survey pillars, boundary walls, and diagonal line) that updates live as plot sides change.
     */
    fun buildPlotOnly3D(
        project: HouseProject,
        solvedPlot: SolvedPlotGeometry
    ): HouseMeshData {
        val geom = if (solvedPlot.isValid && solvedPlot.vertices.size == 4) {
            solvedPlot
        } else {
            PlotGeometrySolver.solve(project.plot.copy(frontFt = 30f, backFt = 30f, leftFt = 40f, rightFt = 40f))
        }

        val tri = FloatListBuilder(6000)
        val lines = FloatListBuilder(2500)

        val cx = geom.centerX
        val cy = geom.centerY
        val span = max(geom.widthSpanFt, geom.depthSpanFt)
        val style = project.style
        val wallT = style.wallThicknessFt.coerceIn(0.45f, 1.5f)

        fun to3DX(px: Float): Float = px - cx
        fun to3DZ(py: Float): Float = -(py - cy)

        val quad3D = geom.vertices.map { Point2D(to3DX(it.x), to3DZ(it.y)) }

        val groundHalf = span * 1.05f + 16f
        MeshPrimitives.addBox(tri, -groundHalf, -0.35f, -groundHalf, groundHalf, 0f, groundHalf, 0xFFD9E3D4)
        val gridLimit = ((span * 0.8f + 10f) / 5f).toInt() * 5
        for (g in -gridLimit..gridLimit step 5) {
            val gf = g.toFloat()
            val c = if (g == 0) 0xFF64748B else 0xFFB2C0AE
            MeshPrimitives.addLine(lines, gf, 0.02f, -gridLimit.toFloat(), gf, 0.02f, gridLimit.toFloat(), c)
            MeshPrimitives.addLine(lines, -gridLimit.toFloat(), 0.02f, gf, gridLimit.toFloat(), 0.02f, gf, c)
        }

        addQuadPrism(tri, quad3D, 0.05f, PLINTH_HEIGHT_FT, 0xFF64748B, darkenSideFactor = 0.84f)
        val slabTop = PLINTH_HEIGHT_FT + SLAB_THICKNESS_FT
        addQuadPrism(tri, quad3D, PLINTH_HEIGHT_FT, slabTop, 0xFFE2E8F0, darkenSideFactor = 0.88f)

        val boundaryH = 3.2f
        for (i in 0 until 4) {
            val a = quad3D[i]
            val b = quad3D[(i + 1) % 4]
            val wallColor = if (i == 0) 0xFF1E4E8C else style.exteriorWallColor
            addWallSegment(tri, a.x, a.y, b.x, b.y, slabTop, slabTop + boundaryH, wallT, wallColor)
            MeshPrimitives.addBox(tri, a.x - 0.65f, 0.05f, a.y - 0.65f, a.x + 0.65f, slabTop + boundaryH + 1.1f, a.y + 0.65f, 0xFFD97706)
        }

        val frontMidX = (quad3D[0].x + quad3D[1].x) * 0.5f
        val frontMidZ = (quad3D[0].y + quad3D[1].y) * 0.5f
        MeshPrimitives.addBox(tri, frontMidX - 4.0f, 0.04f, frontMidZ + 0.6f, frontMidX + 4.0f, 0.22f, frontMidZ + 4.8f, 0xFF94A3B8)

        MeshPrimitives.addLine(lines, quad3D[0].x, slabTop + 0.08f, quad3D[0].y, quad3D[2].x, slabTop + 0.08f, quad3D[2].y, 0xFFD97706)

        val triArr = tri.toFloatArray()
        val lineArr = lines.toFloatArray()
        return HouseMeshData(
            triangleVertices = triArr,
            triangleVertexCount = triArr.size / 10,
            lineVertices = lineArr,
            lineVertexCount = lineArr.size / 7,
            modelSpanFt = span,
            totalHeightFt = slabTop + boundaryH + 2f,
            centerX = cx,
            centerY = cy
        )
    }

    fun build(
        project: HouseProject,
        solvedPlot: SolvedPlotGeometry,
        viewerSettings: Viewer3DSettings,
        activeFloorIndex: Int,
        doorOpenAnimProgress: Float = if (viewerSettings.doorsOpenAnimTarget) 1f else 0f,
        navigationReport: LayoutNavigationReport? = null
    ): HouseMeshData {
        val geom = if (solvedPlot.isValid && solvedPlot.vertices.size == 4) {
            solvedPlot
        } else {
            PlotGeometrySolver.solve(project.plot.copy(frontFt = 30f, backFt = 30f, leftFt = 40f, rightFt = 40f))
        }

        val tri = FloatListBuilder(42000)
        val lines = FloatListBuilder(7000)

        val cx = geom.centerX
        val cy = geom.centerY
        val span = max(geom.widthSpanFt, geom.depthSpanFt)
        val style = project.style
        val wallH = style.wallHeightFt.coerceIn(7f, 18f)
        val wallT = style.wallThicknessFt.coerceIn(0.35f, 1.8f)

        val isCutaway = viewerSettings.cutawayMode
        val isTransparentWalls = viewerSettings.transparentWalls && !isCutaway
        val effectiveShowRoof = viewerSettings.showRoof && !isCutaway && !isTransparentWalls
        val cutWallH = 4.2f

        fun to3DX(px: Float): Float = px - cx
        fun to3DZ(py: Float): Float = -(py - cy)

        val quad3D = geom.vertices.map { Point2D(to3DX(it.x), to3DZ(it.y)) }
        val sortedFloors = project.floors.sortedBy { it.floorIndex }
        val groundFloor = sortedFloors.firstOrNull { it.floorIndex == 0 } ?: sortedFloors.firstOrNull()
        val navGround = if (groundFloor != null) {
            if (navigationReport != null && activeFloorIndex == 0) navigationReport
            else LayoutNavigationEngine.analyze(groundFloor, geom)
        } else LayoutNavigationReport.EMPTY

        // 1. Ground Site Landscape + Grid + Front Compound Yard Apron
        val groundHalf = span * 1.25f + 26f
        MeshPrimitives.addBox(tri, -groundHalf, -0.35f, -groundHalf, groundHalf, 0f, groundHalf, 0xFFDDE5D7)
        val gridLimit = ((span * 0.90f + 16f) / 5f).toInt() * 5
        for (g in -gridLimit..gridLimit step 5) {
            val gf = g.toFloat()
            val c = if (g == 0) 0xFF94A3B8 else 0xFFB8C5B4
            MeshPrimitives.addLine(lines, gf, 0.02f, -gridLimit.toFloat(), gf, 0.02f, gridLimit.toFloat(), c)
            MeshPrimitives.addLine(lines, -gridLimit.toFloat(), 0.02f, gf, gridLimit.toFloat(), 0.02f, gf, c)
        }

        val compoundZ = to3DZ(navGround.frontCompoundYFt)
        val yardMinX = to3DX(geom.minX) - 2.5f
        val yardMaxX = to3DX(geom.maxX) + 2.5f
        val yardBackZ = to3DZ(geom.maxY) - 2.5f
        // Paved compound yard & approach apron extending out to the front boundary wall + road strip
        MeshPrimitives.addBox(tri, yardMinX, 0.01f, yardBackZ, yardMaxX, 0.14f, compoundZ + 1.5f, 0xFFCFC8BC)
        // Front approach road strip outside the Main Gate
        MeshPrimitives.addBox(tri, yardMinX - 6f, 0.01f, compoundZ + 1.5f, yardMaxX + 6f, 0.10f, compoundZ + 7.5f, 0xFF64748B)
        MeshPrimitives.addBox(tri, yardMinX - 5f, 0.11f, compoundZ + 4.3f, yardMaxX + 5f, 0.13f, compoundZ + 4.65f, 0xFFF8FAFC)

        // 1B. Front Compound Boundary Wall + MAIN GATE + Paved Pathway to Main Entrance
        val gateX = to3DX(navGround.mainGatePos.x)
        val gateHalfW = (navGround.mainGateWidthFt * 0.5f).coerceIn(3.2f, 6.5f)
        val compoundWallH = if (isCutaway) 3.0f else 4.6f
        val compoundColor = 0xFFE2DDD3L
        val pillarColor = 0xFF475569L
        // Left front compound wall segment (yardMinX -> gate left pillar)
        if (gateX - gateHalfW > yardMinX + 0.8f) {
            addWallSegment(tri, yardMinX, compoundZ, gateX - gateHalfW, compoundZ, 0.14f, 0.14f + compoundWallH, 0.75f, compoundColor)
            addWallSegment(tri, yardMinX, compoundZ, gateX - gateHalfW, compoundZ, 0.14f + compoundWallH, 0.14f + compoundWallH + 0.25f, 0.95f, pillarColor)
        }
        // Right front compound wall segment (gate right pillar -> yardMaxX)
        if (yardMaxX > gateX + gateHalfW + 0.8f) {
            addWallSegment(tri, gateX + gateHalfW, compoundZ, yardMaxX, compoundZ, 0.14f, 0.14f + compoundWallH, 0.75f, compoundColor)
            addWallSegment(tri, gateX + gateHalfW, compoundZ, yardMaxX, compoundZ, 0.14f + compoundWallH, 0.14f + compoundWallH + 0.25f, 0.95f, pillarColor)
        }
        // Left & right front yard return boundary walls
        addWallSegment(tri, yardMinX, to3DZ(geom.minY), yardMinX, compoundZ, 0.14f, 0.14f + compoundWallH, 0.7f, compoundColor)
        addWallSegment(tri, yardMaxX, to3DZ(geom.minY), yardMaxX, compoundZ, 0.14f, 0.14f + compoundWallH, 0.7f, compoundColor)
        // Corner & Main Gate Pillars with golden cap lamps
        listOf(yardMinX, gateX - gateHalfW, gateX + gateHalfW, yardMaxX).forEach { px ->
            val isGatePillar = abs(px - (gateX - gateHalfW)) < 0.1f || abs(px - (gateX + gateHalfW)) < 0.1f
            val ph = if (isGatePillar) compoundWallH + 1.4f else compoundWallH + 0.5f
            MeshPrimitives.addBox(tri, px - 0.65f, 0.14f, compoundZ - 0.65f, px + 0.65f, 0.14f + ph, compoundZ + 0.65f, 0xFF334155)
            MeshPrimitives.addBox(tri, px - 0.75f, 0.14f + ph, compoundZ - 0.75f, px + 0.75f, 0.14f + ph + 0.28f, compoundZ + 0.75f, 0xFFD97706)
            if (isGatePillar) {
                // Warm gate pillar lamp
                MeshPrimitives.addBox(tri, px - 0.32f, 0.14f + ph + 0.28f, compoundZ - 0.32f, px + 0.32f, 0.14f + ph + 0.95f, compoundZ + 0.32f, 0xFFFEF08A)
            }
        }
        // If no explicit MAIN_GATE catalog object exists on ground floor, render default architectural open iron/wood gate leaves
        val hasExplicitGate = groundFloor?.objects?.any { it.type == com.example.model.CatalogObjectType.MAIN_GATE } == true
        if (!hasExplicitGate) {
            val leafW = gateHalfW * 0.85f
            val leafH = compoundWallH * 0.92f
            // Open dual iron/wood gate leaves swung inward so entry is unmistakable
            MeshPrimitives.addBox(tri, gateX - gateHalfW + 0.15f, 0.35f, compoundZ - leafW, gateX - gateHalfW + 0.45f, 0.35f + leafH, compoundZ - 0.1f, 0xFF78350F)
            MeshPrimitives.addBox(tri, gateX + gateHalfW - 0.45f, 0.35f, compoundZ - leafW, gateX + gateHalfW - 0.15f, 0.35f + leafH, compoundZ - 0.1f, 0xFF78350F)
        }
        // Paved Stone Approach Pathway from MAIN GATE -> Front Steps -> MAIN ENTRANCE!
        val entX = to3DX(navGround.mainEntrancePos.x)
        val frontPlotZ = to3DZ(geom.minY)
        val pathHalfW = 2.6f
        MeshPrimitives.addBox(tri, min(gateX, entX) - pathHalfW, 0.14f, frontPlotZ, max(gateX, entX) + pathHalfW, 0.22f, compoundZ + 1.4f, 0xFFE2E8F0)
        // Stepping stone accents along the pathway
        var stepZ = frontPlotZ + 0.9f
        while (stepZ < compoundZ + 0.5f) {
            MeshPrimitives.addBox(tri, entX - 2.1f, 0.22f, stepZ, entX + 2.1f, 0.26f, stepZ + 0.9f, 0xFFCBD5E1)
            stepZ += 1.4f
        }

        // 2. Plinth / Foundation Matching Exact Plot Quadrilateral + Front Entrance Steps aligned with Main Entrance!
        addQuadPrism(tri, quad3D, 0.14f, PLINTH_HEIGHT_FT, 0xFF6B7280, darkenSideFactor = 0.86f)
        val stepCenterX = entX.coerceIn(to3DX(geom.minX) + 3.5f, to3DX(geom.maxX) - 3.5f)
        val stepFrontZ = (quad3D[0].y + quad3D[1].y) * 0.5f
        for (s in 0 until 3) {
            val sh0 = 0.14f + s * ((PLINTH_HEIGHT_FT - 0.14f) / 3f)
            val sh1 = 0.14f + (s + 1) * ((PLINTH_HEIGHT_FT - 0.14f) / 3f)
            val depthOut = (3 - s) * 0.95f
            MeshPrimitives.addBox(tri, stepCenterX - 3.0f, sh0, stepFrontZ, stepCenterX + 3.0f, sh1, stepFrontZ + depthOut, 0xFF9CA3AF)
        }

        val visibleFloors = if (viewerSettings.showAllFloors && !isCutaway) {
            sortedFloors
        } else {
            listOfNotNull(sortedFloors.firstOrNull { it.floorIndex == activeFloorIndex } ?: sortedFloors.firstOrNull())
        }

        val storyHeight = wallH + SLAB_THICKNESS_FT
        var highestY = PLINTH_HEIGHT_FT

        val effectiveExtWallColor = applyWallMaterialColor(style.exteriorWallColor, style.wallMaterial)
        val transparentWallBuilder = if (isTransparentWalls) FloatListBuilder(16000) else null

        for (floor in visibleFloors) {
            val baseY = PLINTH_HEIGHT_FT + floor.floorIndex * storyHeight
            val slabTopY = baseY + SLAB_THICKNESS_FT
            val effectiveWallH = when {
                isCutaway -> cutWallH
                viewerSettings.showExteriorWalls -> wallH
                else -> 1.15f
            }
            val wallTopY = slabTopY + effectiveWallH
            highestY = max(highestY, wallTopY)

            // 3. Floor Concrete Slab + Material Finish
            addQuadPrism(tri, quad3D, baseY, slabTopY, floorSlabMaterialColor(style.floorMaterial, style.floorSlabColor), darkenSideFactor = 0.84f)
            if (floor.floorIndex > 0) {
                addQuadPerimeterBand(tri, quad3D, baseY - 0.05f, slabTopY + 0.05f, 0.18f, style.trimColor)
            }

            // 4. Room Floor Tiles + Ceiling Details (opaque first!)
            val partitionT = (wallT * 0.56f).coerceIn(0.32f, 0.72f)
            val interiorH = when {
                isCutaway -> cutWallH
                viewerSettings.showExteriorWalls -> wallH - 0.06f
                else -> wallH * 0.42f
            }
            for (room in floor.rooms) {
                addRoomFloorAndCeiling(
                    tri = tri,
                    lines = lines,
                    room = room,
                    cx = cx,
                    cy = cy,
                    slabTopY = slabTopY,
                    wallH = interiorH,
                    style = style,
                    showCeilingDetail = effectiveShowRoof || (floor.floorIndex < sortedFloors.lastIndex && !isCutaway && !isTransparentWalls)
                )
            }

            // 5. Doors & Windows — ALWAYS visible (in normal, transparent, cutaway, and walls-off modes!)
            val openingMaxH = if (isCutaway) cutWallH else wallH
            for (opening in floor.openings) {
                val effectiveOpening = if (isCutaway && opening.type == OpeningType.DOOR) {
                    opening.copy(heightFt = min(opening.heightFt, cutWallH - 0.1f))
                } else if (isCutaway && opening.type == OpeningType.WINDOW) {
                    val adjSill = min(opening.sillHeightFt, 2.2f)
                    opening.copy(sillHeightFt = adjSill, heightFt = (cutWallH - adjSill - 0.15f).coerceAtLeast(1.0f))
                } else opening
                ComponentMeshBuilder.addOpening3D(
                    tri = tri,
                    opening = effectiveOpening,
                    cx = cx,
                    cy = cy,
                    slabTopY = slabTopY,
                    wallH = openingMaxH,
                    wallT = wallT,
                    style = style,
                    globalDoorOpenFactor = doorOpenAnimProgress
                )
            }

            // 6. 3D Staircases
            for (stair in floor.stairs) {
                ComponentMeshBuilder.addStair3D(
                    tri = tri,
                    stair = stair,
                    cx = cx,
                    cy = cy,
                    slabTopY = slabTopY,
                    riseTotal = if (isCutaway) min(storyHeight, cutWallH + 1.2f) else storyHeight,
                    trimColor = style.trimColor
                )
            }

            // 7. Placed 3D Objects (Furniture, Kitchen/Bath, Electrical, Exterior)
            for (obj in floor.objects) {
                if (isCutaway && obj.elevationFt > cutWallH) continue
                val objBaseY = if (obj.type.category == com.example.model.ComponentCategory.EXTERIOR && floor.floorIndex == 0) {
                    0.14f
                } else {
                    slabTopY
                }
                ComponentMeshBuilder.addCatalogObject3D(
                    tri = tri,
                    item = obj,
                    cx = cx,
                    cy = cy,
                    slabTopY = objBaseY,
                    wallH = wallH
                )
            }

            // 8. 3D Colored Walking Paths + Entrance Arrow (synchronized with 2D & Validation Engine!)
            if (viewerSettings.showWalkingRoutes && (floor.floorIndex == activeFloorIndex || visibleFloors.size == 1)) {
                val floorNav = if (floor.floorIndex == activeFloorIndex && navigationReport != null) {
                    navigationReport
                } else {
                    LayoutNavigationEngine.analyze(floor, geom)
                }
                addWalkingRoutes3D(
                    tri = tri,
                    nav = floorNav,
                    cx = cx,
                    cy = cy,
                    slabTopY = slabTopY,
                    isGroundFloor = floor.floorIndex == 0,
                    highlight = viewerSettings.highlightRoutes
                )
            }

            // 9. Exterior Perimeter Walls & Interior Partition Walls (opaque OR buffered into transparentWallBuilder)
            val wallTargetTri = transparentWallBuilder ?: tri
            val extColorWithAlpha = if (isTransparentWalls) withAlpha(effectiveExtWallColor, 0x48) else effectiveExtWallColor
            val intColorWithAlpha = if (isTransparentWalls) withAlpha(style.interiorWallColor, 0x48) else style.interiorWallColor

            // Identify front porch span so the front exterior wall stays OPEN for the porch & Main Entrance!
            val frontPorch = floor.rooms.firstOrNull { it.type == RoomType.BALCONY && it.yFt <= geom.minY + 2.5f }
            val porchGapOpening = if (frontPorch != null) {
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = frontPorch.xFt + frontPorch.widthFt * 0.5f,
                    yFt = geom.minY,
                    widthFt = (frontPorch.widthFt - 1.2f).coerceAtLeast(4.0f),
                    heightFt = (wallH - 1.0f).coerceAtLeast(7.5f),
                    rotationDeg = 0
                )
            } else null
            val frontWallOpenings = if (porchGapOpening != null) floor.openings + porchGapOpening else floor.openings

            for (i in 0 until 4) {
                val pA = quad3D[i]
                val pB = quad3D[(i + 1) % 4]
                val opsForEdge = if (i == 0) frontWallOpenings else floor.openings
                if (viewerSettings.showExteriorWalls || isCutaway) {
                    addWallSegmentWithOpenings(
                        tri = wallTargetTri,
                        ax = pA.x, az = pA.y,
                        bx = pB.x, bz = pB.y,
                        slabTopY = slabTopY,
                        wallH = effectiveWallH,
                        thickness = wallT,
                        colorHex = extColorWithAlpha,
                        wallMaterial = if (isTransparentWalls) WallMaterial.PLASTER_PAINT else style.wallMaterial,
                        openings = opsForEdge,
                        cx = cx, cy = cy,
                        addCutawayCap = isCutaway
                    )
                } else {
                    addWallSegment(wallTargetTri, pA.x, pA.y, pB.x, pB.y, slabTopY, slabTopY + effectiveWallH, wallT, extColorWithAlpha)
                }
            }

            // Room interior partition walls
            for (room in floor.rooms) {
                addRoomPartitionWalls(
                    tri = wallTargetTri,
                    room = room,
                    cx = cx,
                    cy = cy,
                    slabTopY = slabTopY,
                    wallH = interiorH,
                    partitionT = partitionT,
                    wallColorHex = intColorWithAlpha,
                    style = style,
                    openings = floor.openings,
                    isCutaway = isCutaway
                )
            }
        }

        // 10. Roof Structure (hidden automatically in Cutaway & Transparent Walls modes)
        if (effectiveShowRoof && visibleFloors.isNotEmpty()) {
            val roofBaseY = highestY
            when (style.roofStyle) {
                RoofStyle.FLAT_PARAPET -> {
                    val overhangQuad = expandQuad(quad3D, 0.75f)
                    addQuadPrism(tri, overhangQuad, roofBaseY, roofBaseY + 0.75f, style.roofColor, 0.82f)
                    val parapetH = 2.8f
                    for (i in 0 until 4) {
                        val a = quad3D[i]
                        val b = quad3D[(i + 1) % 4]
                        addWallSegment(tri, a.x, a.y, b.x, b.y, roofBaseY + 0.75f, roofBaseY + 0.75f + parapetH, 0.55f, effectiveExtWallColor)
                        addWallSegment(tri, a.x, a.y, b.x, b.y, roofBaseY + 0.75f + parapetH, roofBaseY + 0.75f + parapetH + 0.25f, 0.72f, style.roofColor)
                    }
                    highestY = roofBaseY + 0.75f + parapetH + 0.3f
                }

                RoofStyle.GABLE_SLOPED -> {
                    val eaveQuad = expandQuad(quad3D, 1.35f)
                    addQuadPrism(tri, eaveQuad, roofBaseY, roofBaseY + 0.55f, style.trimColor, 0.85f)
                    val peakH = (span * 0.18f).coerceIn(4.5f, 9.5f)
                    val ridgeY = roofBaseY + 0.55f + peakH
                    val midLeftX = (eaveQuad[0].x + eaveQuad[3].x) * 0.5f
                    val midLeftZ = (eaveQuad[0].y + eaveQuad[3].y) * 0.5f
                    val midRightX = (eaveQuad[1].x + eaveQuad[2].x) * 0.5f
                    val midRightZ = (eaveQuad[1].y + eaveQuad[2].y) * 0.5f
                    val ridgeA = Point2D(midLeftX + (midRightX - midLeftX) * 0.22f, midLeftZ + (midRightZ - midLeftZ) * 0.22f)
                    val ridgeB = Point2D(midLeftX + (midRightX - midLeftX) * 0.78f, midLeftZ + (midRightZ - midLeftZ) * 0.78f)
                    val yBase = roofBaseY + 0.55f
                    MeshPrimitives.addColoredQuad(tri, eaveQuad[0].x, yBase, eaveQuad[0].y, eaveQuad[1].x, yBase, eaveQuad[1].y, ridgeB.x, ridgeY, ridgeB.y, ridgeA.x, ridgeY, ridgeA.y, style.roofColor)
                    MeshPrimitives.addColoredQuad(tri, eaveQuad[2].x, yBase, eaveQuad[2].y, eaveQuad[3].x, yBase, eaveQuad[3].y, ridgeA.x, ridgeY, ridgeA.y, ridgeB.x, ridgeY, ridgeB.y, MeshPrimitives.darkenColor(style.roofColor, 0.92f))
                    MeshPrimitives.addColoredTriangle(tri, eaveQuad[3].x, yBase, eaveQuad[3].y, eaveQuad[0].x, yBase, eaveQuad[0].y, ridgeA.x, ridgeY, ridgeA.y, MeshPrimitives.darkenColor(style.roofColor, 0.86f))
                    MeshPrimitives.addColoredTriangle(tri, eaveQuad[1].x, yBase, eaveQuad[1].y, eaveQuad[2].x, yBase, eaveQuad[2].y, ridgeB.x, ridgeY, ridgeB.y, MeshPrimitives.darkenColor(style.roofColor, 0.88f))
                    highestY = ridgeY + 0.5f
                }

                RoofStyle.TERRACE_RAILING -> {
                    val overhangQuad = expandQuad(quad3D, 0.6f)
                    addQuadPrism(tri, overhangQuad, roofBaseY, roofBaseY + 0.65f, style.floorSlabColor, 0.85f)
                    val railBase = roofBaseY + 0.65f
                    for (i in 0 until 4) {
                        val a = quad3D[i]
                        val b = quad3D[(i + 1) % 4]
                        addWallSegment(tri, a.x, a.y, b.x, b.y, railBase, railBase + 0.65f, 0.45f, effectiveExtWallColor)
                        addWallSegment(tri, a.x, a.y, b.x, b.y, railBase + 3.0f, railBase + 3.22f, 0.22f, style.trimColor)
                        addWallSegment(tri, a.x, a.y, b.x, b.y, railBase + 1.8f, railBase + 1.92f, 0.14f, style.trimColor)
                        val edgeLen = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
                        val posts = max(2, (edgeLen / 4.5f).toInt())
                        for (p in 0..posts) {
                            val t = p.toFloat() / posts.toFloat()
                            val px = a.x + (b.x - a.x) * t
                            val pz = a.y + (b.y - a.y) * t
                            MeshPrimitives.addBox(tri, px - 0.1f, railBase + 0.65f, pz - 0.1f, px + 0.1f, railBase + 3.05f, pz + 0.1f, style.trimColor)
                        }
                    }
                    highestY = railBase + 3.4f
                }
            }
        }

        // Append translucent walls LAST so alpha blending cleanly reveals interior rooms, doors & walking routes!
        val triArr = if (transparentWallBuilder != null) {
            val opaque = tri.toFloatArray()
            val trans = transparentWallBuilder.toFloatArray()
            FloatArray(opaque.size + trans.size).also { out ->
                opaque.copyInto(out, 0)
                trans.copyInto(out, opaque.size)
            }
        } else {
            tri.toFloatArray()
        }
        val lineArr = lines.toFloatArray()
        return HouseMeshData(
            triangleVertices = triArr,
            triangleVertexCount = triArr.size / 10,
            lineVertices = lineArr,
            lineVertexCount = lineArr.size / 7,
            modelSpanFt = span + 8f,
            totalHeightFt = highestY,
            centerX = cx,
            centerY = cy
        )
    }

    private fun withAlpha(colorHex: Long, alphaByte: Int): Long =
        ((alphaByte.toLong() and 0xFFL) shl 24) or (colorHex and 0x00FFFFFFL)

    /**
     * Renders colored 3D walking route ribbons and directional arrowheads from Main Gate ->
     * Main Entrance -> Living Hall -> Passage -> Bedrooms, Kitchen, Bathroom, and Toilet.
     */
    private fun addWalkingRoutes3D(
        tri: FloatListBuilder,
        nav: LayoutNavigationReport,
        cx: Float,
        cy: Float,
        slabTopY: Float,
        isGroundFloor: Boolean,
        highlight: Boolean
    ) {
        val ribbonW = if (highlight) 0.78f else 0.44f
        val ribbonH = if (highlight) 0.22f else 0.12f
        val arrowLen = if (highlight) 1.55f else 1.05f
        val arrowHalfW = if (highlight) 0.92f else 0.62f

        for (route in nav.routes) {
            val pts = route.waypoints
            if (pts.size < 2) continue
            val col = route.kind.colorHex
            for (i in 0 until pts.lastIndex) {
                val a = pts[i]
                val b = pts[i + 1]
                val ax = a.x - cx; val az = -(a.y - cy)
                val bx = b.x - cx; val bz = -(b.y - cy)
                val segY = if (isGroundFloor && (a.y < 0.2f || b.y < 0.2f)) 0.28f else slabTopY + 0.14f
                addWallSegment(tri, ax, az, bx, bz, segY, segY + ribbonH, ribbonW, col)

                val dx = bx - ax
                val dz = bz - az
                val len = hypot(dx.toDouble(), dz.toDouble()).toFloat()
                if (len >= 1.8f) {
                    val ux = dx / len; val uz = dz / len
                    val px = -uz; val pz = ux
                    val tipX = ax + dx * 0.62f; val tipZ = az + dz * 0.62f
                    val baseX = tipX - ux * arrowLen; val baseZ = tipZ - uz * arrowLen
                    val ay = segY + ribbonH + 0.04f
                    MeshPrimitives.addColoredTriangle(
                        tri,
                        tipX, ay, tipZ,
                        baseX + px * arrowHalfW, ay, baseZ + pz * arrowHalfW,
                        baseX - px * arrowHalfW, ay, baseZ - pz * arrowHalfW,
                        col
                    )
                }
            }
        }

        // Bold glowing MAIN ENTRANCE inward arrow on Ground Floor threshold
        if (isGroundFloor) {
            val ex = nav.mainEntrancePos.x - cx
            val ez = -(nav.mainEntrancePos.y - cy)
            val ay = slabTopY + 0.24f
            val arrowCol = 0xFF059669L
            // Arrow shaft pointing -Z (inside house)
            MeshPrimitives.addBox(tri, ex - 0.35f, ay - 0.08f, ez - 0.8f, ex + 0.35f, ay, ez + 1.8f, arrowCol)
            // Arrowhead pointing inside Living Hall
            MeshPrimitives.addColoredTriangle(
                tri,
                ex, ay + 0.03f, ez - 2.2f,
                ex + 1.05f, ay + 0.03f, ez - 0.6f,
                ex - 1.05f, ay + 0.03f, ez - 0.6f,
                0xFF10B981L
            )
        }
    }

    private fun applyWallMaterialColor(baseHex: Long, material: WallMaterial): Long = when (material) {
        WallMaterial.PLASTER_PAINT -> baseHex
        WallMaterial.BRICK_FINISH -> 0xFFB85D43L
        WallMaterial.STONE_CLADDING -> 0xFF94A3B8L
        WallMaterial.MODERN_CONCRETE -> 0xFFCBD5E1L
    }

    private fun floorSlabMaterialColor(mat: FloorMaterial, fallback: Long): Long = when (mat) {
        FloorMaterial.CERAMIC_TILES -> 0xFFE2E8F0L
        FloorMaterial.ITALIAN_MARBLE -> 0xFFF5F1EBL
        FloorMaterial.POLISHED_GRANITE -> 0xFF64748BL
        FloorMaterial.HARDWOOD_OAK -> 0xFFC8A27AL
    }.takeIf { it != 0L } ?: fallback

    private data class CutInterval(val tStart: Float, val tEnd: Float, val sillY: Float, val topY: Float)

    /**
     * Splits a wall segment cleanly around every Door or Window aligned with that wall,
     * generating real pass-through doorways and glazed window apertures!
     */
    private fun addWallSegmentWithOpenings(
        tri: FloatListBuilder,
        ax: Float, az: Float,
        bx: Float, bz: Float,
        slabTopY: Float,
        wallH: Float,
        thickness: Float,
        colorHex: Long,
        wallMaterial: WallMaterial,
        openings: List<OpeningItem>,
        cx: Float, cy: Float,
        addCutawayCap: Boolean = false
    ) {
        val dx = bx - ax
        val dz = bz - az
        val segLen = hypot(dx.toDouble(), dz.toDouble()).toFloat()
        if (segLen < 0.2f) return
        val ux = dx / segLen
        val uz = dz / segLen
        val wallIsHoriz = abs(dx) >= abs(dz)

        val cuts = mutableListOf<CutInterval>()
        for (op in openings) {
            val opHoriz = (op.rotationDeg % 180) == 0
            val isAxisAligned = abs(dx) < 0.25f || abs(dz) < 0.25f
            if (isAxisAligned && (opHoriz != wallIsHoriz)) continue

            val ox = op.xFt - cx
            val oz = -(op.yFt - cy)
            val relX = ox - ax
            val relZ = oz - az
            val proj = relX * ux + relZ * uz
            val perpDist = abs(relX * (-uz) + relZ * ux)

            if (perpDist <= max(1.15f, thickness * 1.4f) && proj >= -0.5f && proj <= segLen + 0.5f) {
                val halfW = op.widthFt * 0.5f
                val s = (proj - halfW).coerceIn(0.1f, segLen - 0.1f)
                val e = (proj + halfW).coerceIn(0.1f, segLen - 0.1f)
                if (e - s > 0.3f) {
                    val sillY = if (op.type == OpeningType.DOOR) 0f else op.sillHeightFt.coerceIn(1.0f, (wallH - 0.8f).coerceAtLeast(1.0f))
                    val topY = if (op.type == OpeningType.DOOR) {
                        min(op.heightFt.coerceIn(3.6f, 9.2f), if (addCutawayCap) wallH else wallH - 0.3f)
                    } else {
                        min(sillY + op.heightFt.coerceIn(1.0f, 6.5f), if (addCutawayCap) wallH else wallH - 0.3f)
                    }
                    cuts.add(CutInterval(s, e, sillY, topY))
                }
            }
        }

        val capColor = 0xFF1E293BL
        fun emitSegment(sx: Float, sz: Float, ex: Float, ez: Float) {
            addMaterialWallSegment(tri, sx, sz, ex, ez, slabTopY, slabTopY + wallH, thickness, colorHex, wallMaterial)
            if (addCutawayCap) {
                addWallSegment(tri, sx, sz, ex, ez, slabTopY + wallH, slabTopY + wallH + 0.14f, thickness + 0.04f, capColor)
            }
        }

        if (cuts.isEmpty()) {
            emitSegment(ax, az, bx, bz)
            return
        }

        cuts.sortBy { it.tStart }
        var cursor = 0f
        for (cut in cuts) {
            if (cut.tStart > cursor + 0.05f) {
                val p0x = ax + ux * cursor; val p0z = az + uz * cursor
                val p1x = ax + ux * cut.tStart; val p1z = az + uz * cut.tStart
                emitSegment(p0x, p0z, p1x, p1z)
            }
            val c0x = ax + ux * cut.tStart; val c0z = az + uz * cut.tStart
            val c1x = ax + ux * cut.tEnd; val c1z = az + uz * cut.tEnd
            // Apron wall below window
            if (cut.sillY > 0.15f) {
                addWallSegment(tri, c0x, c0z, c1x, c1z, slabTopY, slabTopY + cut.sillY, thickness, colorHex)
            }
            // Lintel header wall above door/window (skip in cutaway mode so doors read cleanly from above!)
            if (!addCutawayCap && wallH - cut.topY > 0.15f) {
                addWallSegment(tri, c0x, c0z, c1x, c1z, slabTopY + cut.topY, slabTopY + wallH, thickness, colorHex)
            }
            cursor = max(cursor, cut.tEnd)
        }
        if (cursor < segLen - 0.05f) {
            val p0x = ax + ux * cursor; val p0z = az + uz * cursor
            emitSegment(p0x, p0z, bx, bz)
        }
    }

    private fun addMaterialWallSegment(
        tri: FloatListBuilder,
        ax: Float, az: Float,
        bx: Float, bz: Float,
        y0: Float, y1: Float,
        thickness: Float,
        colorHex: Long,
        material: WallMaterial
    ) {
        addWallSegment(tri, ax, az, bx, bz, y0, y1, thickness, colorHex)
        // Architectural material horizontal accent bands for Brick / Stone / Concrete
        when (material) {
            WallMaterial.BRICK_FINISH -> {
                var by = y0 + 2.2f
                while (by < y1 - 0.6f) {
                    addWallSegment(tri, ax, az, bx, bz, by, by + 0.16f, thickness + 0.04f, 0xFF9A3412)
                    by += 2.4f
                }
            }
            WallMaterial.STONE_CLADDING -> {
                addWallSegment(tri, ax, az, bx, bz, y0, min(y0 + 2.5f, y1), thickness + 0.08f, 0xFF64748B)
            }
            WallMaterial.MODERN_CONCRETE -> {
                addWallSegment(tri, ax, az, bx, bz, (y0 + y1) * 0.5f, (y0 + y1) * 0.5f + 0.18f, thickness + 0.05f, 0xFF64748B)
            }
            WallMaterial.PLASTER_PAINT -> Unit
        }
    }

    private fun addRoomFloorAndCeiling(
        tri: FloatListBuilder,
        lines: FloatListBuilder,
        room: RoomItem,
        cx: Float,
        cy: Float,
        slabTopY: Float,
        wallH: Float,
        style: BuildingStyle,
        showCeilingDetail: Boolean
    ) {
        val x0 = room.xFt - cx
        val x1 = (room.xFt + room.widthFt) - cx
        val zFront = -(room.yFt - cy)
        val zBack = -((room.yFt + room.lengthFt) - cy)
        val zMin = minOf(zFront, zBack)
        val zMax = maxOf(zFront, zBack)

        val tileColor = when (style.floorMaterial) {
            FloorMaterial.HARDWOOD_OAK -> if (room.type == RoomType.BATHROOM || room.type == RoomType.TOILET) 0xFFCBD5E1 else if (room.type == RoomType.PASSAGE) 0xFFE2D8C8 else 0xFFD2AE84
            FloorMaterial.POLISHED_GRANITE -> if (room.type == RoomType.BALCONY) 0xFF94A3B8 else 0xFF6B7280
            FloorMaterial.CERAMIC_TILES -> room.type.floor3DColorHex
            FloorMaterial.ITALIAN_MARBLE -> if (room.type == RoomType.BALCONY) 0xFFC8B8A6 else if (room.type == RoomType.PASSAGE) 0xFFE8E2D8 else 0xFFF5EFE6
        }
        MeshPrimitives.addBox(tri, x0 + 0.06f, slabTopY, zMin + 0.06f, x1 - 0.06f, slabTopY + 0.08f, zMax - 0.06f, tileColor)

        val tileStep = if (style.floorMaterial == FloorMaterial.HARDWOOD_OAK) 1.5f else 2.5f
        var tx = x0 + tileStep
        while (tx < x1 - 0.2f) {
            MeshPrimitives.addLine(lines, tx, slabTopY + 0.09f, zMin + 0.1f, tx, slabTopY + 0.09f, zMax - 0.1f, 0x44334155)
            tx += tileStep
        }
        if (style.floorMaterial != FloorMaterial.HARDWOOD_OAK) {
            var tz = zMin + tileStep
            while (tz < zMax - 0.2f) {
                MeshPrimitives.addLine(lines, x0 + 0.1f, slabTopY + 0.09f, tz, x1 - 0.1f, slabTopY + 0.09f, tz, 0x44334155)
                tz += tileStep
            }
        }

        if (room.type == RoomType.BALCONY) {
            val railY = slabTopY + 3.1f
            // Leave center opening for front porch steps / Main Gate entry!
            val midX = (x0 + x1) * 0.5f
            val gapHalf = 2.6f
            if (midX - gapHalf > x0 + 0.4f) {
                addWallSegment(tri, x0, zMax, midX - gapHalf, zMax, slabTopY, slabTopY + 1.0f, 0.38f, style.exteriorWallColor)
                addWallSegment(tri, x0, zMax, midX - gapHalf, zMax, railY - 0.18f, railY, 0.22f, style.trimColor)
            }
            if (x1 > midX + gapHalf + 0.4f) {
                addWallSegment(tri, midX + gapHalf, zMax, x1, zMax, slabTopY, slabTopY + 1.0f, 0.38f, style.exteriorWallColor)
                addWallSegment(tri, midX + gapHalf, zMax, x1, zMax, railY - 0.18f, railY, 0.22f, style.trimColor)
            }
            MeshPrimitives.addBox(tri, x0 - 0.2f, slabTopY, zMax - 0.2f, x0 + 0.2f, slabTopY + wallH, zMax + 0.2f, style.exteriorWallColor)
            MeshPrimitives.addBox(tri, x1 - 0.2f, slabTopY, zMax - 0.2f, x1 + 0.2f, slabTopY + wallH, zMax + 0.2f, style.exteriorWallColor)
            return
        }

        if (showCeilingDetail && room.type != RoomType.PASSAGE) {
            val ceilY = slabTopY + wallH
            when (style.ceilingStyle) {
                CeilingStyle.COFFERED_POP -> {
                    val trayW = min(1.4f, (x1 - x0) * 0.18f)
                    val trayD = min(1.4f, (zMax - zMin) * 0.18f)
                    MeshPrimitives.addBox(tri, x0 + 0.2f, ceilY - 0.45f, zMin + 0.2f, x1 - 0.2f, ceilY - 0.05f, zMin + trayD, 0xFFF8FAFC)
                    MeshPrimitives.addBox(tri, x0 + 0.2f, ceilY - 0.45f, zMax - trayD, x1 - 0.2f, ceilY - 0.05f, zMax - 0.2f, 0xFFF8FAFC)
                    MeshPrimitives.addBox(tri, x0 + 0.2f, ceilY - 0.45f, zMin + trayD, x0 + trayW, ceilY - 0.05f, zMax - trayD, 0xFFF8FAFC)
                    MeshPrimitives.addBox(tri, x1 - trayW, ceilY - 0.45f, zMin + trayD, x1 - 0.2f, ceilY - 0.05f, zMax - trayD, 0xFFF8FAFC)
                    MeshPrimitives.addBox(tri, x0 + trayW, ceilY - 0.35f, zMin + trayD, x1 - trayW, ceilY - 0.25f, zMin + trayD + 0.12f, 0xFFFEF08A)
                }
                CeilingStyle.WOODEN_BEAMS -> {
                    var bx = x0 + 2.5f
                    while (bx < x1 - 1.5f) {
                        MeshPrimitives.addBox(tri, bx - 0.2f, ceilY - 0.55f, zMin + 0.2f, bx + 0.2f, ceilY - 0.05f, zMax - 0.2f, 0xFF78350F)
                        bx += 3.2f
                    }
                }
                CeilingStyle.PLAIN_WHITE -> Unit
            }
        }
    }

    private fun addRoomPartitionWalls(
        tri: FloatListBuilder,
        room: RoomItem,
        cx: Float,
        cy: Float,
        slabTopY: Float,
        wallH: Float,
        partitionT: Float,
        wallColorHex: Long,
        style: BuildingStyle,
        openings: List<OpeningItem>,
        isCutaway: Boolean
    ) {
        if (room.type == RoomType.BALCONY) return
        val x0 = room.xFt - cx
        val x1 = (room.xFt + room.widthFt) - cx
        val zFront = -(room.yFt - cy)
        val zBack = -((room.yFt + room.lengthFt) - cy)
        val zMin = minOf(zFront, zBack)
        val zMax = maxOf(zFront, zBack)

        addWallSegmentWithOpenings(tri, x0, zMin, x1, zMin, slabTopY, wallH, partitionT, wallColorHex, WallMaterial.PLASTER_PAINT, openings, cx, cy, addCutawayCap = isCutaway)
        addWallSegmentWithOpenings(tri, x0, zMax, x1, zMax, slabTopY, wallH, partitionT, wallColorHex, WallMaterial.PLASTER_PAINT, openings, cx, cy, addCutawayCap = isCutaway)
        addWallSegmentWithOpenings(tri, x0, zMin, x0, zMax, slabTopY, wallH, partitionT, wallColorHex, WallMaterial.PLASTER_PAINT, openings, cx, cy, addCutawayCap = isCutaway)
        addWallSegmentWithOpenings(tri, x1, zMin, x1, zMax, slabTopY, wallH, partitionT, wallColorHex, WallMaterial.PLASTER_PAINT, openings, cx, cy, addCutawayCap = isCutaway)
    }

    private fun expandQuad(quad: List<Point2D>, amount: Float): List<Point2D> {
        val avgX = quad.map { it.x }.average().toFloat()
        val avgZ = quad.map { it.y }.average().toFloat()
        return quad.map { p ->
            val dx = p.x - avgX
            val dz = p.y - avgZ
            val len = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(1f)
            Point2D(p.x + (dx / len) * amount, p.y + (dz / len) * amount)
        }
    }

    private fun addQuadPerimeterBand(
        tri: FloatListBuilder,
        quad: List<Point2D>,
        y0: Float,
        y1: Float,
        thickness: Float,
        colorHex: Long
    ) {
        for (i in 0 until 4) {
            val a = quad[i]
            val b = quad[(i + 1) % 4]
            addWallSegment(tri, a.x, a.y, b.x, b.y, y0, y1, thickness, colorHex)
        }
    }

    private fun addQuadPrism(
        tri: FloatListBuilder,
        quad: List<Point2D>,
        y0: Float,
        y1: Float,
        colorHex: Long,
        darkenSideFactor: Float
    ) {
        val sideColor = MeshPrimitives.darkenColor(colorHex, darkenSideFactor)
        MeshPrimitives.addColoredQuad(tri, quad[0].x, y1, quad[0].y, quad[1].x, y1, quad[1].y, quad[2].x, y1, quad[2].y, quad[3].x, y1, quad[3].y, colorHex)
        MeshPrimitives.addColoredQuad(tri, quad[3].x, y0, quad[3].y, quad[2].x, y0, quad[2].y, quad[1].x, y0, quad[1].y, quad[0].x, y0, quad[0].y, MeshPrimitives.darkenColor(colorHex, 0.72f))
        for (i in 0 until 4) {
            val a = quad[i]
            val b = quad[(i + 1) % 4]
            MeshPrimitives.addColoredQuad(tri, a.x, y0, a.y, b.x, y0, b.y, b.x, y1, b.y, a.x, y1, a.y, sideColor)
        }
    }

    private fun addWallSegment(
        tri: FloatListBuilder,
        ax: Float, az: Float,
        bx: Float, bz: Float,
        y0: Float, y1: Float,
        thickness: Float,
        colorHex: Long
    ) {
        val dx = bx - ax
        val dz = bz - az
        val len = hypot(dx.toDouble(), dz.toDouble()).toFloat()
        if (len < 0.05f || y1 <= y0) return

        val nx = -dz / len * (thickness * 0.5f)
        val nz = dx / len * (thickness * 0.5f)
        val ex = (dx / len) * (thickness * 0.25f)
        val ez = (dz / len) * (thickness * 0.25f)

        val p0x = ax - ex + nx; val p0z = az - ez + nz
        val p1x = bx + ex + nx; val p1z = bz + ez + nz
        val p2x = bx + ex - nx; val p2z = bz + ez - nz
        val p3x = ax - ex - nx; val p3z = az - ez - nz

        val topColor = MeshPrimitives.darkenColor(colorHex, 0.94f)
        MeshPrimitives.addColoredQuad(tri, p0x, y1, p0z, p1x, y1, p1z, p2x, y1, p2z, p3x, y1, p3z, topColor)
        MeshPrimitives.addColoredQuad(tri, p0x, y0, p0z, p1x, y0, p1z, p1x, y1, p1z, p0x, y1, p0z, colorHex)
        MeshPrimitives.addColoredQuad(tri, p1x, y0, p1z, p2x, y0, p2z, p2x, y1, p2z, p1x, y1, p1z, MeshPrimitives.darkenColor(colorHex, 0.92f))
        MeshPrimitives.addColoredQuad(tri, p2x, y0, p2z, p3x, y0, p3z, p3x, y1, p3z, p2x, y1, p2z, colorHex)
        MeshPrimitives.addColoredQuad(tri, p3x, y0, p3z, p0x, y0, p0z, p0x, y1, p0z, p3x, y1, p3z, MeshPrimitives.darkenColor(colorHex, 0.92f))
    }
}
