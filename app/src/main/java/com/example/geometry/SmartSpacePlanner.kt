package com.example.geometry

import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.CatalogObjectItem
import com.example.model.CatalogObjectType
import com.example.model.DoorMaterial
import com.example.model.DoorStyle
import com.example.model.FloorPlanData
import com.example.model.OpeningItem
import com.example.model.OpeningType
import com.example.model.PlotSpec
import com.example.model.RoomItem
import com.example.model.RoomType
import com.example.model.SolvedPlotGeometry
import com.example.model.StairItem
import com.example.model.StairStyle
import com.example.model.WindowStyle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.round

data class PlannedRoomSummary(
    val name: String,
    val type: RoomType,
    val widthFt: Float,
    val lengthFt: Float,
    val areaSqFt: Float
)

data class SpacePlanReport(
    val totalPlotAreaSqFt: Float,
    val buildableWidthFt: Float,
    val buildableDepthFt: Float,
    val frontSetbackFt: Float,
    val rearSetbackFt: Float,
    val sideSetbackFt: Float,
    val wallThicknessInches: Float,
    val wallAllowanceSqFt: Float,
    val builtUpAreaSqFt: Float,
    val netCarpetAreaSqFt: Float,
    val remainingOpenAreaSqFt: Float,
    val bedroomCount: Int,
    val hasSeparateDining: Boolean,
    val hasUtilityArea: Boolean,
    val hasStorageRoom: Boolean,
    val planBadgeEn: String,
    val planBadgeHi: String,
    val capacityExplanationEn: String,
    val capacityExplanationHi: String,
    val roomBreakdown: List<PlannedRoomSummary>
) {
    companion object {
        val EMPTY = SpacePlanReport(
            totalPlotAreaSqFt = 1200f,
            buildableWidthFt = 28f,
            buildableDepthFt = 37.5f,
            frontSetbackFt = 1f,
            rearSetbackFt = 1.5f,
            sideSetbackFt = 1f,
            wallThicknessInches = 9f,
            wallAllowanceSqFt = 135f,
            builtUpAreaSqFt = 1050f,
            netCarpetAreaSqFt = 915f,
            remainingOpenAreaSqFt = 150f,
            bedroomCount = 2,
            hasSeparateDining = true,
            hasUtilityArea = true,
            hasStorageRoom = true,
            planBadgeEn = "2 BHK + Dining + Utility + Store",
            planBadgeHi = "2 BHK + डाइनिंग + यूटिलिटी + स्टोर",
            capacityExplanationEn = "",
            capacityExplanationHi = "",
            roomBreakdown = emptyList()
        )
    }
}

data class GeneratedSpacePlan(
    val floor: FloorPlanData,
    val report: SpacePlanReport
)

/**
 * Intelligent Automatic House Space Planning Engine.
 *
 * Given ONLY the plot measurements (and wall thickness), calculates applicable setbacks,
 * wall thickness deductions, practical minimum room dimensions, and the maximum feasible
 * number of comfortable bedrooms (1 BHK – 5 BHK) alongside Living Room, Separate Dining Room
 * (with dining table & chairs), Kitchen, Utility & Wash area, Separate Bathroom, Separate Toilet,
 * Corridors/Passages, Front Entrance Porch, and Storage Space whenever feasible.
 */
object SmartSpacePlanner {

    private fun snapHalf(v: Float): Float = round(v * 2f) / 2f

    private data class Setbacks(
        val frontFt: Float,
        val rearFt: Float,
        val sideFt: Float
    )

    private fun computeSetbacks(areaSqFt: Float, widthSpan: Float, depthSpan: Float): Setbacks {
        return when {
            areaSqFt <= 750f || widthSpan < 22f || depthSpan < 30f ->
                Setbacks(frontFt = 1.0f, rearFt = 1.0f, sideFt = 1.0f)
            areaSqFt <= 1450f ->
                Setbacks(frontFt = 1.0f, rearFt = 1.5f, sideFt = 1.0f)
            areaSqFt <= 2600f ->
                Setbacks(frontFt = 2.5f, rearFt = 2.0f, sideFt = 1.5f)
            else ->
                Setbacks(frontFt = 3.5f, rearFt = 2.5f, sideFt = 2.0f)
        }
    }

    /**
     * Generates a complete, architecturally walkable floor plan + detailed SpacePlanReport.
     */
    fun planFloor(
        floorIndex: Int,
        plot: PlotSpec,
        solved: SolvedPlotGeometry = PlotGeometrySolver.solve(plot),
        wallThicknessInches: Float = 9f,
        mirrorHorizontal: Boolean = false
    ): GeneratedSpacePlan {
        val totalArea = solved.areaSqFt.coerceAtLeast(100f)
        val sb = computeSetbacks(totalArea, solved.widthSpanFt, solved.depthSpanFt)

        val safeInner = PlotGeometrySolver.innerSafeBounds(solved, marginFt = sb.sideFt)
        val x0 = snapHalf(safeInner.minX)
        val y0 = snapHalf((safeInner.minY + (sb.frontFt - sb.sideFt).coerceAtLeast(0f)).coerceAtMost(safeInner.maxY - 16f))
        val rawW = (safeInner.maxX - x0).coerceAtLeast(15f)
        val rawH = (safeInner.maxY - y0 - (sb.rearFt - sb.sideFt).coerceAtLeast(0f)).coerceAtLeast(18f)
        val w = snapHalf(rawW).coerceAtLeast(15f)
        val h = snapHalf(rawH).coerceAtLeast(18f)

        val buildableArea = w * h

        // Determine maximum FEASIBLE practical bedroom count without ever creating cramped rooms!
        val useWideShallow3Bhk = w >= 34f && h in 27f..43.5f && buildableArea >= 1020f
        val bedroomTier = when {
            w >= 42f && h >= 58f && buildableArea >= 2450f -> 5
            w >= 32f && h >= 48f && buildableArea >= 1600f -> 4
            (w >= 26f && h >= 44f && buildableArea >= 1200f) || useWideShallow3Bhk -> 3
            w >= 19.5f && h >= 28f && buildableArea >= 580f -> 2
            else -> 1
        }

        val rooms = mutableListOf<RoomItem>()
        val openings = mutableListOf<OpeningItem>()
        val stairs = mutableListOf<StairItem>()
        val objects = mutableListOf<CatalogObjectItem>()

        if (floorIndex == 0) {
            buildGroundFloor(
                x0 = x0,
                y0 = y0,
                w = w,
                h = h,
                solved = solved,
                bedroomTier = bedroomTier,
                useWideShallow3Bhk = useWideShallow3Bhk,
                rooms = rooms,
                openings = openings,
                stairs = stairs,
                objects = objects
            )
        } else {
            buildUpperFloor(
                x0 = x0,
                y0 = y0,
                w = w,
                h = h,
                bedroomTier = bedroomTier,
                rooms = rooms,
                openings = openings,
                stairs = stairs,
                objects = objects
            )
        }

        val finalFloor = if (mirrorHorizontal) {
            mirrorFloorHorizontally(
                FloorPlanData(floorIndex, rooms, openings, stairs, objects),
                axisCenterX = x0 + w * 0.5f
            )
        } else {
            FloorPlanData(floorIndex, rooms, openings, stairs, objects)
        }

        val report = computeReportFromFloor(
            floor = finalFloor,
            solved = solved,
            wallThicknessInches = wallThicknessInches,
            setbacks = sb,
            buildableW = w,
            buildableH = h
        )
        return GeneratedSpacePlan(finalFloor, report)
    }

    /**
     * Recomputes an up-to-date SpacePlanReport from ANY user-edited floor plan so
     * dimensions, built-up area, open area, wall allowance, and room explanations stay live!
     */
    fun analyzeExistingFloor(
        floor: FloorPlanData,
        solved: SolvedPlotGeometry,
        wallThicknessInches: Float
    ): SpacePlanReport {
        val sb = computeSetbacks(solved.areaSqFt, solved.widthSpanFt, solved.depthSpanFt)
        val safeInner = PlotGeometrySolver.innerSafeBounds(solved, marginFt = sb.sideFt)
        val w = snapHalf(safeInner.width).coerceAtLeast(15f)
        val h = snapHalf((safeInner.height - (sb.frontFt - sb.sideFt).coerceAtLeast(0f) - (sb.rearFt - sb.sideFt).coerceAtLeast(0f))).coerceAtLeast(18f)
        return computeReportFromFloor(floor, solved, wallThicknessInches, sb, w, h)
    }

    private fun buildGroundFloor(
        x0: Float,
        y0: Float,
        w: Float,
        h: Float,
        solved: SolvedPlotGeometry,
        bedroomTier: Int,
        useWideShallow3Bhk: Boolean,
        rooms: MutableList<RoomItem>,
        openings: MutableList<OpeningItem>,
        stairs: MutableList<StairItem>,
        objects: MutableList<CatalogObjectItem>
    ) {
        val porchD = snapHalf((h * 0.095f).coerceIn(3.0f, 5.0f))
        val mainY = y0 + porchD
        val mainH = (h - porchD).coerceAtLeast(15f)

        // Central walking spine wide enough for clear doors to both rear bedrooms (5.0–7.5 ft)
        val passageW = snapHalf(
            if (bedroomTier == 1) (w * 0.24f).coerceIn(4.5f, 6.0f)
            else (w * 0.22f).coerceIn(6.0f, 7.5f)
        )
        val leftW = snapHalf((w - passageW) * 0.48f).coerceAtLeast(5.0f)
        val rightW = snapHalf(w - passageW - leftW).coerceAtLeast(5.5f)
        val passX = x0 + leftW
        val passCenterX = passX + passageW * 0.5f

        val frontH: Float
        val serviceH: Float
        val midBed1H: Float
        val midBed2H: Float
        val backH: Float

        when {
            bedroomTier == 5 -> {
                frontH = snapHalf((mainH * 0.22f).coerceIn(11.5f, 14.0f))
                serviceH = snapHalf((mainH * 0.21f).coerceIn(11.5f, 13.0f))
                midBed1H = snapHalf((mainH * 0.19f).coerceIn(10.5f, 12.5f))
                midBed2H = snapHalf((mainH * 0.18f).coerceIn(10.5f, 12.0f))
                backH = snapHalf((mainH - frontH - serviceH - midBed1H - midBed2H).coerceAtLeast(10.5f))
            }
            bedroomTier == 4 -> {
                frontH = snapHalf((mainH * 0.26f).coerceIn(11.0f, 13.5f))
                serviceH = snapHalf((mainH * 0.25f).coerceIn(11.5f, 13.0f))
                midBed1H = snapHalf((mainH * 0.24f).coerceIn(10.5f, 12.5f))
                midBed2H = 0f
                backH = snapHalf((mainH - frontH - serviceH - midBed1H).coerceAtLeast(10.5f))
            }
            bedroomTier == 3 && !useWideShallow3Bhk -> {
                frontH = snapHalf((mainH * 0.26f).coerceIn(10.5f, 13.0f))
                serviceH = snapHalf((mainH * 0.24f).coerceIn(9.5f, 11.5f))
                midBed1H = snapHalf((mainH * 0.24f).coerceIn(10.0f, 12.0f))
                midBed2H = 0f
                backH = snapHalf((mainH - frontH - serviceH - midBed1H).coerceAtLeast(10.0f))
            }
            bedroomTier == 1 -> {
                frontH = snapHalf((mainH * 0.30f).coerceIn(7.5f, 10.5f))
                serviceH = snapHalf((mainH * 0.34f).coerceIn(8.5f, 11.5f))
                midBed1H = 0f
                midBed2H = 0f
                backH = snapHalf((mainH - frontH - serviceH).coerceAtLeast(9.0f))
            }
            else -> {
                // Standard 2 BHK or Wide-Shallow 3 BHK
                frontH = snapHalf((mainH * 0.31f).coerceIn(9.5f, 12.0f))
                serviceH = snapHalf((mainH * 0.36f).coerceIn(9.5f, 12.5f))
                midBed1H = 0f
                midBed2H = 0f
                backH = snapHalf((mainH - frontH - serviceH).coerceAtLeast(9.5f))
            }
        }

        val midY = mainY + frontH
        val midBed1Y = midY + serviceH
        val midBed2Y = midBed1Y + midBed1H
        val backY = midBed2Y + midBed2H
        val totalPassageH = serviceH + midBed1H + midBed2H

        // ---- 1. FRONT PORCH + PUBLIC BAND (LIVING + SEPARATE DINING [+ WIDE-SHALLOW BEDROOM 3]) ----
        val frontBedW = if (useWideShallow3Bhk) snapHalf((leftW * 0.85f).coerceIn(10.0f, 12.5f)) else 0f
        val livingX = x0 + frontBedW
        val livingW = snapHalf(leftW + passageW - frontBedW)

        rooms.add(RoomItem(type = RoomType.BALCONY, customName = "Front Porch", xFt = livingX, yFt = y0, widthFt = livingW, lengthFt = porchD))
        rooms.add(RoomItem(type = RoomType.LIVING_ROOM, customName = "Living Room", xFt = livingX, yFt = mainY, widthFt = livingW, lengthFt = frontH))
        rooms.add(RoomItem(type = RoomType.DINING_ROOM, customName = "Dining Room", xFt = passX + passageW, yFt = mainY, widthFt = rightW, lengthFt = frontH))

        if (useWideShallow3Bhk && frontBedW >= 9.5f) {
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Bedroom 3", xFt = x0, yFt = mainY, widthFt = frontBedW, lengthFt = frontH))
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = livingX,
                    yFt = snapHalf(mainY + 2.5f),
                    widthFt = 3.0f,
                    heightFt = 7.0f,
                    rotationDeg = 90,
                    doorStyle = DoorStyle.BEDROOM,
                    doorMaterial = DoorMaterial.WOOD
                )
            )
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 3.8f), yFt = snapHalf(mainY + frontH - 3.6f)))
            openings.add(
                OpeningItem(
                    type = OpeningType.WINDOW,
                    xFt = snapHalf(x0 + frontBedW * 0.5f),
                    yFt = mainY,
                    widthFt = 4.2f,
                    heightFt = 4.2f,
                    sillHeightFt = 2.8f,
                    rotationDeg = 0,
                    windowStyle = WindowStyle.SLIDING_WINDOW
                )
            )
        }

        // Main Entrance Door (aligned straight with Central Passage & Main Gate!)
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = snapHalf(passCenterX),
                yFt = mainY,
                widthFt = 4.0f,
                heightFt = 7.5f,
                rotationDeg = 0,
                doorStyle = DoorStyle.MAIN_ENTRANCE,
                doorMaterial = DoorMaterial.WOOD
            )
        )
        // Wide Open Entryway from Living Room -> Central Passage
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = snapHalf(passCenterX),
                yFt = midY,
                widthFt = (passageW - 1.5f).coerceIn(3.2f, 5.2f),
                heightFt = 7.5f,
                rotationDeg = 0,
                doorStyle = DoorStyle.DOUBLE_DOOR,
                doorMaterial = DoorMaterial.WOOD,
                isOpen = true
            )
        )
        // Living Room <-> Separate Dining Room Door
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = passX + passageW,
                yFt = snapHalf(mainY + frontH * 0.52f),
                widthFt = 3.6f,
                heightFt = 7.2f,
                rotationDeg = 90,
                doorStyle = DoorStyle.DOUBLE_DOOR,
                doorMaterial = DoorMaterial.WOOD,
                isOpen = true
            )
        )

        // ---- 2. CONTINUOUS CENTRAL PASSAGE / CORRIDOR ----
        rooms.add(
            RoomItem(
                type = RoomType.PASSAGE,
                customName = "Passage",
                xFt = passX,
                yFt = midY,
                widthFt = passageW,
                lengthFt = totalPassageH
            )
        )

        // ---- 3. SERVICE BAND: BATHROOM, SEPARATE TOILET, KITCHEN, UTILITY & WASH, OPTIONAL STORE ----
        val includeStoreInServiceLeft = (bedroomTier == 2 || bedroomTier == 4 || useWideShallow3Bhk) && serviceH >= 12.0f
        if (includeStoreInServiceLeft) {
            val bathH = snapHalf(serviceH * 0.36f).coerceAtLeast(4.5f)
            val toiletH = snapHalf(serviceH * 0.32f).coerceAtLeast(3.5f)
            val storeH = snapHalf((serviceH - bathH - toiletH).coerceAtLeast(3.5f))
            rooms.add(RoomItem(type = RoomType.BATHROOM, customName = "BATHROOM", xFt = x0, yFt = midY, widthFt = leftW, lengthFt = bathH))
            rooms.add(RoomItem(type = RoomType.TOILET, customName = "TOILET", xFt = x0, yFt = midY + bathH, widthFt = leftW, lengthFt = toiletH))
            rooms.add(RoomItem(type = RoomType.STORAGE, customName = "Store Room", xFt = x0, yFt = midY + bathH + toiletH, widthFt = leftW, lengthFt = storeH))

            addServiceBathToiletDoorsAndFixtures(x0, leftW, passX, midY, bathH, toiletH, openings, objects)
            // Store Room Door + Storage Cabinet
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = passX,
                    yFt = snapHalf(midY + bathH + toiletH + storeH * 0.5f),
                    widthFt = 2.6f,
                    heightFt = 6.8f,
                    rotationDeg = 90,
                    doorStyle = DoorStyle.BEDROOM,
                    doorMaterial = DoorMaterial.WOOD
                )
            )
            objects.add(
                CatalogObjectItem(
                    type = CatalogObjectType.KITCHEN_CABINET,
                    xFt = snapHalf(x0 + 1.4f),
                    yFt = snapHalf(midY + bathH + toiletH + storeH * 0.5f),
                    widthFt = (storeH - 1.0f).coerceIn(2.4f, 4.5f),
                    depthFt = 1.6f,
                    rotationDeg = 90
                )
            )
        } else {
            val bathH = snapHalf(serviceH * 0.53f).coerceAtLeast(4.5f)
            val toiletH = snapHalf((serviceH - bathH).coerceAtLeast(3.5f))
            rooms.add(RoomItem(type = RoomType.BATHROOM, customName = "BATHROOM", xFt = x0, yFt = midY, widthFt = leftW, lengthFt = bathH))
            rooms.add(RoomItem(type = RoomType.TOILET, customName = "TOILET", xFt = x0, yFt = midY + bathH, widthFt = leftW, lengthFt = toiletH))
            addServiceBathToiletDoorsAndFixtures(x0, leftW, passX, midY, bathH, toiletH, openings, objects)
        }

        // Right Service Column: Kitchen + Separate Utility & Wash Area
        val utilityInMidBand = (bedroomTier == 3 && !useWideShallow3Bhk)
        val kitchenH = if (utilityInMidBand) serviceH else snapHalf(serviceH * 0.64f).coerceAtLeast(5.0f)
        val utilityH = if (utilityInMidBand) 0f else snapHalf((serviceH - kitchenH).coerceAtLeast(3.5f))

        rooms.add(RoomItem(type = RoomType.KITCHEN, customName = "Kitchen", xFt = passX + passageW, yFt = midY, widthFt = rightW, lengthFt = kitchenH))
        // Direct Kitchen door to Central Passage
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = passX + passageW,
                yFt = snapHalf(midY + kitchenH * 0.5f),
                widthFt = 3.0f,
                heightFt = 7.0f,
                rotationDeg = 90,
                doorStyle = DoorStyle.KITCHEN,
                doorMaterial = DoorMaterial.WOOD
            )
        )
        // Direct Service Door connecting Separate Dining Room <-> Kitchen!
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = snapHalf(passX + passageW + rightW * 0.42f),
                yFt = midY,
                widthFt = 3.0f,
                heightFt = 7.0f,
                rotationDeg = 0,
                doorStyle = DoorStyle.KITCHEN,
                doorMaterial = DoorMaterial.WOOD
            )
        )
        // Kitchen Fixtures against far-right outer wall (clear of both Passage and Dining doors!)
        objects.add(
            CatalogObjectItem(
                type = CatalogObjectType.KITCHEN_PLATFORM,
                xFt = snapHalf(x0 + w - 1.3f),
                yFt = snapHalf(midY + kitchenH * 0.55f),
                widthFt = (kitchenH - 2.2f).coerceIn(3.2f, 7.0f),
                rotationDeg = 270
            )
        )
        objects.add(
            CatalogObjectItem(
                type = CatalogObjectType.CHIMNEY,
                xFt = snapHalf(x0 + w - 1.2f),
                yFt = snapHalf(midY + kitchenH * 0.55f),
                rotationDeg = 270
            )
        )
        if (rightW >= 8.0f && kitchenH >= 6.5f) {
            objects.add(
                CatalogObjectItem(
                    type = CatalogObjectType.REFRIGERATOR,
                    xFt = snapHalf(x0 + w - 1.6f),
                    yFt = snapHalf(midY + kitchenH - 1.6f)
                )
            )
        }
        // Kitchen Window on Right Outer Wall
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = x0 + w,
                yFt = snapHalf(midY + kitchenH * 0.55f),
                widthFt = (kitchenH - 2.0f).coerceIn(2.6f, 4.2f),
                heightFt = 3.8f,
                sillHeightFt = 3.6f,
                rotationDeg = 90,
                windowStyle = WindowStyle.SLIDING_WINDOW
            )
        )

        if (!utilityInMidBand && utilityH >= 3.5f) {
            val utilY = midY + kitchenH
            rooms.add(RoomItem(type = RoomType.UTILITY, customName = "Utility & Wash", xFt = passX + passageW, yFt = utilY, widthFt = rightW, lengthFt = utilityH))
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = passX + passageW,
                    yFt = snapHalf(utilY + utilityH * 0.5f),
                    widthFt = 2.6f,
                    heightFt = 6.8f,
                    rotationDeg = 90,
                    doorStyle = DoorStyle.BATHROOM,
                    doorMaterial = DoorMaterial.WOOD
                )
            )
            addUtilityFixtures(x0 + w, utilY, utilityH, openings, objects)
        }

        // ---- 4. OPTIONAL MID-REAR BEDROOM BANDS (FOR 3 BHK / 4 BHK / 5 BHK) ----
        if (bedroomTier == 3 && !useWideShallow3Bhk) {
            // Left = Bedroom 3; Right = Utility & Wash (lower) + Store Room (upper)
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Bedroom 3", xFt = x0, yFt = midBed1Y, widthFt = leftW, lengthFt = midBed1H))
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = passX,
                    yFt = snapHalf(midBed1Y + midBed1H * 0.5f),
                    widthFt = 3.0f,
                    heightFt = 7.0f,
                    rotationDeg = 90,
                    doorStyle = DoorStyle.BEDROOM,
                    doorMaterial = DoorMaterial.WOOD
                )
            )
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 3.6f), yFt = snapHalf(midBed1Y + midBed1H * 0.5f), rotationDeg = 90))
            openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = x0, yFt = snapHalf(midBed1Y + midBed1H * 0.5f), widthFt = 4.2f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 90, windowStyle = WindowStyle.SLIDING_WINDOW))

            val utilH3 = snapHalf(midBed1H * 0.52f).coerceAtLeast(4.5f)
            val storeH3 = snapHalf((midBed1H - utilH3).coerceAtLeast(4.5f))
            rooms.add(RoomItem(type = RoomType.UTILITY, customName = "Utility & Wash", xFt = passX + passageW, yFt = midBed1Y, widthFt = rightW, lengthFt = utilH3))
            rooms.add(RoomItem(type = RoomType.STORAGE, customName = "Store Room", xFt = passX + passageW, yFt = midBed1Y + utilH3, widthFt = rightW, lengthFt = storeH3))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX + passageW, yFt = snapHalf(midBed1Y + utilH3 * 0.5f), widthFt = 2.6f, heightFt = 6.8f, rotationDeg = 90, doorStyle = DoorStyle.BATHROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX + passageW, yFt = snapHalf(midBed1Y + utilH3 + storeH3 * 0.5f), widthFt = 2.6f, heightFt = 6.8f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            addUtilityFixtures(x0 + w, midBed1Y, utilH3, openings, objects)
            objects.add(CatalogObjectItem(type = CatalogObjectType.KITCHEN_CABINET, xFt = snapHalf(x0 + w - 1.4f), yFt = snapHalf(midBed1Y + utilH3 + storeH3 * 0.5f), widthFt = (storeH3 - 1.2f).coerceIn(2.6f, 4.8f), depthFt = 1.6f, rotationDeg = 270))
        } else if (bedroomTier >= 4) {
            // Mid Band 1: Bedroom 3 (Left) + Bedroom 4 (Right)
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Bedroom 3", xFt = x0, yFt = midBed1Y, widthFt = leftW, lengthFt = midBed1H))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Bedroom 4", xFt = passX + passageW, yFt = midBed1Y, widthFt = rightW, lengthFt = midBed1H))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX, yFt = snapHalf(midBed1Y + midBed1H * 0.5f), widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX + passageW, yFt = snapHalf(midBed1Y + midBed1H * 0.5f), widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 3.6f), yFt = snapHalf(midBed1Y + midBed1H * 0.5f), rotationDeg = 90))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + w - 3.6f), yFt = snapHalf(midBed1Y + midBed1H * 0.5f), rotationDeg = 270))
            openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = x0, yFt = snapHalf(midBed1Y + midBed1H * 0.5f), widthFt = 4.5f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 90, windowStyle = WindowStyle.SLIDING_WINDOW))
            openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = x0 + w, yFt = snapHalf(midBed1Y + midBed1H * 0.5f), widthFt = 4.5f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 90, windowStyle = WindowStyle.SLIDING_WINDOW))

            if (bedroomTier == 5 && midBed2H >= 9.5f) {
                // Mid Band 2: Bedroom 5 (Left) + Walk-in Store Room (Right)
                rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Bedroom 5", xFt = x0, yFt = midBed2Y, widthFt = leftW, lengthFt = midBed2H))
                rooms.add(RoomItem(type = RoomType.STORAGE, customName = "Store Room", xFt = passX + passageW, yFt = midBed2Y, widthFt = rightW, lengthFt = midBed2H))
                openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX, yFt = snapHalf(midBed2Y + midBed2H * 0.5f), widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
                openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX + passageW, yFt = snapHalf(midBed2Y + midBed2H * 0.5f), widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
                objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 3.6f), yFt = snapHalf(midBed2Y + midBed2H * 0.5f), rotationDeg = 90))
                objects.add(CatalogObjectItem(type = CatalogObjectType.KITCHEN_CABINET, xFt = snapHalf(x0 + w - 1.4f), yFt = snapHalf(midBed2Y + midBed2H * 0.5f), widthFt = 5.5f, depthFt = 1.8f, rotationDeg = 270))
                openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = x0, yFt = snapHalf(midBed2Y + midBed2H * 0.5f), widthFt = 4.5f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 90, windowStyle = WindowStyle.SLIDING_WINDOW))
            }
        }

        // ---- 5. REAR BEDROOM BAND ----
        if (bedroomTier == 1) {
            val masterWithStoreW = snapHalf(leftW + passageW * 0.55f)
            if (w >= 20.0f && masterWithStoreW >= 9.5f && (w - masterWithStoreW) >= 5.5f) {
                val storeW = snapHalf(w - masterWithStoreW)
                rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Bedroom", xFt = x0, yFt = backY, widthFt = masterWithStoreW, lengthFt = backH))
                rooms.add(RoomItem(type = RoomType.STORAGE, customName = "Store Room", xFt = x0 + masterWithStoreW, yFt = backY, widthFt = storeW, lengthFt = backH))
                openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passX + passageW * 0.25f), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
                openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passX + passageW * 0.80f), yFt = backY, widthFt = 2.6f, heightFt = 6.8f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
                objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 3.6f), yFt = snapHalf(backY + backH - 3.5f)))
                objects.add(CatalogObjectItem(type = CatalogObjectType.KITCHEN_CABINET, xFt = snapHalf(x0 + w - 1.4f), yFt = snapHalf(backY + backH * 0.55f), widthFt = 3.5f, depthFt = 1.6f, rotationDeg = 270))
                openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(x0 + masterWithStoreW * 0.5f), yFt = backY + backH, widthFt = 4.5f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 0, windowStyle = WindowStyle.SLIDING_WINDOW))
            } else {
                rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Bedroom", xFt = x0, yFt = backY, widthFt = w, lengthFt = backH))
                openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passCenterX), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
                objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 3.8f), yFt = snapHalf(backY + backH - 3.5f)))
                openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(x0 + w * 0.5f), yFt = backY + backH, widthFt = 4.5f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 0, windowStyle = WindowStyle.SLIDING_WINDOW))
            }
        } else {
            val backLeftW = snapHalf(leftW + passageW * 0.5f)
            val backRightW = snapHalf(w - backLeftW)
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Bedroom", xFt = x0, yFt = backY, widthFt = backLeftW, lengthFt = backH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Bedroom 2", xFt = x0 + backLeftW, yFt = backY, widthFt = backRightW, lengthFt = backH))

            // Both rear bedrooms open cleanly onto the end of Central Passage!
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passX + passageW * 0.25f), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passX + passageW * 0.75f), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))

            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 4.0f), yFt = snapHalf(backY + backH - 3.6f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.AIR_CONDITIONER, xFt = snapHalf(x0 + backLeftW * 0.45f), yFt = snapHalf(backY + backH - 0.7f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + w - 4.0f), yFt = snapHalf(backY + backH - 3.6f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.WARDROBE, xFt = snapHalf(x0 + w - 1.3f), yFt = snapHalf(backY + 2.6f), widthFt = 4.0f, rotationDeg = 270))

            openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(x0 + backLeftW * 0.5f), yFt = backY + backH, widthFt = 4.8f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 0, windowStyle = WindowStyle.SLIDING_WINDOW))
            openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(x0 + backLeftW + backRightW * 0.5f), yFt = backY + backH, widthFt = 4.8f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 0, windowStyle = WindowStyle.SLIDING_WINDOW))
        }

        // ---- 6. FRONT LIVING / DINING FURNITURE (WITH DINING TABLE + CHAIRS!) & WINDOWS ----
        // Compound MAIN GATE aligned with Main Entrance
        objects.add(
            CatalogObjectItem(
                type = CatalogObjectType.MAIN_GATE,
                xFt = snapHalf(passCenterX.coerceIn(solved.minX + 5.0f, solved.maxX - 5.0f)),
                yFt = snapHalf(solved.minY - LayoutNavigationEngine.FRONT_YARD_DEPTH_FT),
                widthFt = (w * 0.30f).coerceIn(7.5f, 11.0f),
                depthFt = 1.2f,
                heightFt = 6.2f,
                rotationDeg = 0
            )
        )

        // Living Room Furniture (outer wall, 100% clear of Main Entrance, Passage & Bedroom 3 doors!)
        if (useWideShallow3Bhk) {
            objects.add(
                CatalogObjectItem(
                    type = CatalogObjectType.SOFA,
                    xFt = snapHalf(livingX + 3.5f),
                    yFt = snapHalf(midY - 2.0f),
                    widthFt = 4.5f,
                    rotationDeg = 0
                )
            )
        } else {
            objects.add(
                CatalogObjectItem(
                    type = CatalogObjectType.SOFA,
                    xFt = snapHalf(livingX + 2.0f),
                    yFt = snapHalf(mainY + frontH * 0.52f),
                    widthFt = (frontH - 3.0f).coerceIn(4.5f, 6.5f),
                    rotationDeg = 90
                )
            )
        }
        val tvX = if (useWideShallow3Bhk) {
            snapHalf(livingX + 4.0f)
        } else {
            snapHalf(livingX + (livingW - passageW) * 0.45f).coerceAtLeast(livingX + 3.0f)
        }
        val tvW = if (useWideShallow3Bhk) 3.8f else 4.5f
        objects.add(CatalogObjectItem(type = CatalogObjectType.TV_UNIT, xFt = tvX, yFt = snapHalf(mainY + 1.0f), widthFt = tvW, rotationDeg = 180))
        objects.add(CatalogObjectItem(type = CatalogObjectType.CEILING_FAN, xFt = snapHalf(livingX + livingW * 0.5f), yFt = snapHalf(mainY + frontH * 0.5f)))

        // Separate Dining Room: Dining Table + Chairs placed cleanly clear of Living/Kitchen doorways & stairs!
        val diningLeft = passX + passageW
        val diningCenterX = snapHalf((diningLeft + rightW * 0.44f).coerceAtLeast(diningLeft + 3.6f))
        val diningCenterY = snapHalf(mainY + frontH * 0.46f)
        val tableW = snapHalf((rightW * 0.36f).coerceIn(3.0f, 5.0f))
        val tableD = snapHalf((frontH * 0.26f).coerceIn(2.4f, 3.2f))
        objects.add(CatalogObjectItem(type = CatalogObjectType.DINING_TABLE, xFt = diningCenterX, yFt = diningCenterY, widthFt = tableW, depthFt = tableD))
        // Dining Chairs around table, strictly keeping >= 2.2ft clearance from Living & Kitchen doorways!
        val chairOffsetY = tableD * 0.5f + 0.9f
        val leftChairX = snapHalf(diningCenterX - tableW * 0.25f)
        val rightChairX = snapHalf(diningCenterX + tableW * 0.25f)
        if (leftChairX >= diningLeft + 2.1f && diningCenterY - chairOffsetY >= mainY + 1.4f && diningCenterY + chairOffsetY <= midY - 2.3f) {
            objects.add(CatalogObjectItem(type = CatalogObjectType.CHAIR, xFt = leftChairX, yFt = snapHalf(diningCenterY - chairOffsetY), widthFt = 1.5f, depthFt = 1.5f, rotationDeg = 0))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CHAIR, xFt = rightChairX, yFt = snapHalf(diningCenterY - chairOffsetY), widthFt = 1.5f, depthFt = 1.5f, rotationDeg = 0))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CHAIR, xFt = leftChairX, yFt = snapHalf(diningCenterY + chairOffsetY), widthFt = 1.5f, depthFt = 1.5f, rotationDeg = 180))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CHAIR, xFt = rightChairX, yFt = snapHalf(diningCenterY + chairOffsetY), widthFt = 1.5f, depthFt = 1.5f, rotationDeg = 180))
        } else if (diningCenterY - chairOffsetY >= mainY + 1.2f && diningCenterX >= diningLeft + 2.5f) {
            // Compact plot: place 2 dining chairs on front side of table clear of kitchen door
            objects.add(CatalogObjectItem(type = CatalogObjectType.CHAIR, xFt = snapHalf(diningCenterX - 0.8f), yFt = snapHalf(diningCenterY - chairOffsetY), widthFt = 1.5f, depthFt = 1.5f, rotationDeg = 0))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CHAIR, xFt = snapHalf(diningCenterX + 0.8f), yFt = snapHalf(diningCenterY - chairOffsetY), widthFt = 1.5f, depthFt = 1.5f, rotationDeg = 0))
        }

        // Front Windows (Living + Dining)
        openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(livingX + (livingW - passageW) * 0.5f).coerceAtLeast(livingX + 2.8f), yFt = mainY, widthFt = 4.2f, heightFt = 4.4f, sillHeightFt = 2.8f, rotationDeg = 0, windowStyle = WindowStyle.GLASS_WINDOW))
        openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(passX + passageW + rightW * 0.5f), yFt = mainY, widthFt = 4.0f, heightFt = 4.4f, sillHeightFt = 2.8f, rotationDeg = 0, windowStyle = WindowStyle.GLASS_WINDOW))

        // Stairs tucked neatly along far-right Dining edge clear of doors
        val stairW = 3.0f
        val stairL = snapHalf((frontH * 0.62f).coerceIn(5.5f, 9.0f))
        stairs.add(
            StairItem(
                xFt = snapHalf(x0 + w - stairW - 0.3f),
                yFt = snapHalf(mainY + 1.0f),
                widthFt = stairW,
                lengthFt = stairL,
                rotationDeg = 0,
                style = StairStyle.STRAIGHT,
                hasHandrails = true
            )
        )
    }

    private fun buildUpperFloor(
        x0: Float,
        y0: Float,
        w: Float,
        h: Float,
        bedroomTier: Int,
        rooms: MutableList<RoomItem>,
        openings: MutableList<OpeningItem>,
        stairs: MutableList<StairItem>,
        objects: MutableList<CatalogObjectItem>
    ) {
        val porchD = snapHalf((h * 0.10f).coerceIn(3.5f, 5.0f))
        val mainY = y0 + porchD
        val mainH = (h - porchD).coerceAtLeast(15f)

        val passageW = snapHalf((w * 0.22f).coerceIn(5.5f, 7.5f))
        val leftW = snapHalf((w - passageW) * 0.48f).coerceAtLeast(5.0f)
        val rightW = snapHalf(w - passageW - leftW).coerceAtLeast(5.5f)
        val passX = x0 + leftW
        val passCenterX = passX + passageW * 0.5f

        val frontH = snapHalf(mainH * 0.34f).coerceAtLeast(8.0f)
        val midH = snapHalf(mainH * 0.32f).coerceAtLeast(8.5f)
        val backH = snapHalf((mainH - frontH - midH).coerceAtLeast(9.0f))
        val midY = mainY + frontH
        val backY = midY + midH
        val bathH = snapHalf(midH * 0.52f).coerceAtLeast(4.5f)
        val toiletH = snapHalf((midH - bathH).coerceAtLeast(3.5f))

        rooms.add(RoomItem(type = RoomType.BALCONY, customName = "Front Balcony", xFt = x0, yFt = y0, widthFt = w, lengthFt = porchD))
        rooms.add(RoomItem(type = RoomType.LIVING_ROOM, customName = "Family Lounge", xFt = x0, yFt = mainY, widthFt = leftW + passageW, lengthFt = frontH))
        rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Front Bedroom", xFt = passX + passageW, yFt = mainY, widthFt = rightW, lengthFt = frontH))

        rooms.add(RoomItem(type = RoomType.BATHROOM, customName = "BATHROOM", xFt = x0, yFt = midY, widthFt = leftW, lengthFt = bathH))
        rooms.add(RoomItem(type = RoomType.TOILET, customName = "TOILET", xFt = x0, yFt = midY + bathH, widthFt = leftW, lengthFt = toiletH))
        rooms.add(RoomItem(type = RoomType.PASSAGE, customName = "Passage", xFt = passX, yFt = midY, widthFt = passageW, lengthFt = midH))
        rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Study / Guest", xFt = passX + passageW, yFt = midY, widthFt = rightW, lengthFt = midH))

        val backLeftW = snapHalf(leftW + passageW * 0.5f)
        val backRightW = snapHalf(w - backLeftW)
        if (bedroomTier == 1) {
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Suite", xFt = x0, yFt = backY, widthFt = w, lengthFt = backH))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passCenterX), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 4.0f), yFt = snapHalf(backY + backH - 3.6f)))
        } else {
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Suite", xFt = x0, yFt = backY, widthFt = backLeftW, lengthFt = backH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Kids Bedroom", xFt = x0 + backLeftW, yFt = backY, widthFt = backRightW, lengthFt = backH))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passX + passageW * 0.25f), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passX + passageW * 0.75f), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 4.0f), yFt = snapHalf(backY + backH - 3.6f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + w - 4.0f), yFt = snapHalf(backY + backH - 3.6f)))
        }

        openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passCenterX), yFt = mainY, widthFt = 4.5f, heightFt = 7.2f, rotationDeg = 0, doorStyle = DoorStyle.SLIDING_DOOR, doorMaterial = DoorMaterial.GLASS))
        openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passCenterX), yFt = midY, widthFt = (passageW - 1.5f).coerceIn(3.2f, 5.2f), heightFt = 7.5f, rotationDeg = 0, doorStyle = DoorStyle.DOUBLE_DOOR, doorMaterial = DoorMaterial.WOOD, isOpen = true))
        openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX + passageW, yFt = snapHalf(mainY + frontH * 0.55f), widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
        openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX + passageW, yFt = snapHalf(midY + midH * 0.5f), widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
        addServiceBathToiletDoorsAndFixtures(x0, leftW, passX, midY, bathH, toiletH, openings, objects)

        objects.add(CatalogObjectItem(type = CatalogObjectType.SOFA, xFt = snapHalf(x0 + 2.0f), yFt = snapHalf(mainY + frontH * 0.55f), widthFt = (frontH - 3.0f).coerceIn(4.5f, 6.5f), rotationDeg = 90))
        objects.add(CatalogObjectItem(type = CatalogObjectType.CEILING_FAN, xFt = snapHalf(x0 + backLeftW * 0.5f), yFt = snapHalf(backY + backH * 0.5f)))

        openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(x0 + leftW * 0.5f), yFt = mainY, widthFt = 4.2f, heightFt = 4.4f, sillHeightFt = 2.8f, rotationDeg = 0, windowStyle = WindowStyle.GLASS_WINDOW))
        openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(x0 + backLeftW * 0.5f), yFt = backY + backH, widthFt = 4.8f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 0, windowStyle = WindowStyle.SLIDING_WINDOW))
        openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = snapHalf(x0 + backLeftW + backRightW * 0.5f), yFt = backY + backH, widthFt = 4.8f, heightFt = 4.2f, sillHeightFt = 3.0f, rotationDeg = 0, windowStyle = WindowStyle.SLIDING_WINDOW))

        val stairW = 3.0f
        val stairL = snapHalf((frontH * 0.62f).coerceIn(5.5f, 9.0f))
        stairs.add(StairItem(xFt = snapHalf(x0 + w - stairW - 0.3f), yFt = snapHalf(mainY + 1.0f), widthFt = stairW, lengthFt = stairL, rotationDeg = 0, style = StairStyle.STRAIGHT, hasHandrails = true))
    }

    private fun addServiceBathToiletDoorsAndFixtures(
        x0: Float,
        leftW: Float,
        passX: Float,
        midY: Float,
        bathH: Float,
        toiletH: Float,
        openings: MutableList<OpeningItem>,
        objects: MutableList<CatalogObjectItem>
    ) {
        // Independent BATHROOM door onto Central Passage
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = passX,
                yFt = snapHalf(midY + bathH * 0.5f),
                widthFt = 2.6f,
                heightFt = 6.8f,
                rotationDeg = 90,
                doorStyle = DoorStyle.BATHROOM,
                doorMaterial = DoorMaterial.WOOD
            )
        )
        // Independent TOILET door onto Central Passage
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = passX,
                yFt = snapHalf(midY + bathH + toiletH * 0.5f),
                widthFt = 2.6f,
                heightFt = 6.8f,
                rotationDeg = 90,
                doorStyle = DoorStyle.BATHROOM,
                doorMaterial = DoorMaterial.WOOD
            )
        )
        // Bathroom & Toilet Fixtures against far-left outer wall (clear of doors on right wall!)
        objects.add(CatalogObjectItem(type = CatalogObjectType.SHOWER, xFt = snapHalf(x0 + 1.8f), yFt = snapHalf(midY + bathH * 0.5f), widthFt = 2.4f, depthFt = 2.4f))
        if (leftW >= 7.5f) {
            objects.add(CatalogObjectItem(type = CatalogObjectType.WASHBASIN, xFt = snapHalf(x0 + leftW * 0.52f), yFt = snapHalf(midY + 1.0f)))
        }
        objects.add(CatalogObjectItem(type = CatalogObjectType.TOILET, xFt = snapHalf(x0 + 1.6f), yFt = snapHalf(midY + bathH + toiletH * 0.5f), rotationDeg = 90))

        // Ventilation Windows on Left Outer Wall
        openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = x0, yFt = snapHalf(midY + bathH * 0.5f), widthFt = 2.0f, heightFt = 1.8f, sillHeightFt = 6.8f, rotationDeg = 90, windowStyle = WindowStyle.VENTILATION_WINDOW))
        openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = x0, yFt = snapHalf(midY + bathH + toiletH * 0.5f), widthFt = 2.0f, heightFt = 1.8f, sillHeightFt = 6.8f, rotationDeg = 90, windowStyle = WindowStyle.VENTILATION_WINDOW))
    }

    private fun addUtilityFixtures(
        rightEdgeX: Float,
        utilY: Float,
        utilH: Float,
        openings: MutableList<OpeningItem>,
        objects: MutableList<CatalogObjectItem>
    ) {
        objects.add(CatalogObjectItem(type = CatalogObjectType.SINK, xFt = snapHalf(rightEdgeX - 1.4f), yFt = snapHalf(utilY + utilH * 0.5f), widthFt = 2.4f, depthFt = 1.8f, rotationDeg = 270))
        objects.add(CatalogObjectItem(type = CatalogObjectType.WATER_TAP, xFt = snapHalf(rightEdgeX - 0.8f), yFt = snapHalf(utilY + utilH * 0.5f), rotationDeg = 270))
        objects.add(CatalogObjectItem(type = CatalogObjectType.EXHAUST_FAN, xFt = snapHalf(rightEdgeX - 0.6f), yFt = snapHalf(utilY + utilH * 0.5f), rotationDeg = 270))
        openings.add(OpeningItem(type = OpeningType.WINDOW, xFt = rightEdgeX, yFt = snapHalf(utilY + utilH * 0.5f), widthFt = 2.0f, heightFt = 1.8f, sillHeightFt = 6.8f, rotationDeg = 90, windowStyle = WindowStyle.VENTILATION_WINDOW))
    }

    private fun mirrorFloorHorizontally(floor: FloorPlanData, axisCenterX: Float): FloorPlanData {
        fun mx(x: Float): Float = snapHalf(2f * axisCenterX - x)
        return floor.copy(
            rooms = floor.rooms.map { r -> r.copy(xFt = mx(r.xFt + r.widthFt)) },
            openings = floor.openings.map { o -> o.copy(xFt = mx(o.xFt)) },
            stairs = floor.stairs.map { s -> s.copy(xFt = mx(s.xFt + s.widthFt)) },
            objects = floor.objects.map { obj ->
                val newRot = when (obj.rotationDeg % 360) {
                    90 -> 270
                    270 -> 90
                    else -> obj.rotationDeg
                }
                obj.copy(xFt = mx(obj.xFt), rotationDeg = newRot)
            }
        )
    }

    private fun computeReportFromFloor(
        floor: FloorPlanData,
        solved: SolvedPlotGeometry,
        wallThicknessInches: Float,
        setbacks: Setbacks,
        buildableW: Float,
        buildableH: Float
    ): SpacePlanReport {
        val totalPlot = solved.areaSqFt.coerceAtLeast(1f)
        val builtUpRaw = floor.rooms.sumOf { it.areaSqFt.toDouble() }.toFloat()
        val builtUp = builtUpRaw.coerceAtMost(totalPlot)
        val remainingOpen = (totalPlot - builtUp).coerceAtLeast(0f)

        // Realistic masonry wall thickness area: outer perimeter * wallFt + interior room partitions * 0.375ft (4.5")
        val outerWallFt = (wallThicknessInches / 12f).coerceIn(0.375f, 1.5f)
        val outerPerimeterFt = 2f * (buildableW + buildableH)
        val interiorPartitionFt = (floor.rooms.sumOf { (it.widthFt + it.lengthFt).toDouble() }.toFloat() - outerPerimeterFt * 0.5f).coerceAtLeast(20f)
        val wallArea = (outerPerimeterFt * outerWallFt + interiorPartitionFt * 0.375f).coerceIn(20f, builtUp * 0.28f)
        val netCarpet = (builtUp - wallArea).coerceAtLeast(0f)

        val bedrooms = floor.rooms.count { it.type == RoomType.BEDROOM }
        val hasDining = floor.rooms.any { it.type == RoomType.DINING_ROOM }
        val hasUtility = floor.rooms.any { it.type == RoomType.UTILITY }
        val hasStorage = floor.rooms.any { it.type == RoomType.STORAGE }

        val extrasEn = buildList {
            if (hasDining) add("Dining")
            if (hasUtility) add("Utility")
            if (hasStorage) add("Store")
        }.joinToString(" + ")
        val extrasHi = buildList {
            if (hasDining) add("डाइनिंग")
            if (hasUtility) add("यूटिलिटी")
            if (hasStorage) add("स्टोर")
        }.joinToString(" + ")

        val badgeEn = "${bedrooms} BHK" + if (extrasEn.isNotEmpty()) " + $extrasEn" else ""
        val badgeHi = "${bedrooms} BHK" + if (extrasHi.isNotEmpty()) " + $extrasHi" else ""

        val nextTargetArea = when (bedrooms) {
            0, 1 -> 620f
            2 -> 1200f
            3 -> 1650f
            4 -> 2500f
            else -> 3200f
        }
        val currentBuildable = buildableW * buildableH
        val deficitSqFt = (nextTargetArea - currentBuildable).coerceAtLeast(0f)

        val explanationEn = when {
            bedrooms >= 5 ->
                "Maximum practical 5-bedroom estate layout fitted inside ${"%.0f".format(currentBuildable)} sq.ft buildable area (after setbacks & ${"%.1f".format(wallThicknessInches)}\" walls). All living, dining, kitchen, utility, bath, toilet & store rooms exceed practical minimums."
            deficitSqFt > 10f ->
                "Optimal ${bedrooms} BHK layout automatically planned for ${"%.0f".format(totalPlot)} sq.ft plot (${"%.0f".format(netCarpet)} sq.ft net carpet after setbacks & ${"%.1f".format(wallThicknessInches)}\" walls). Cannot fit Bedroom ${bedrooms + 1}: needs ~${"%.0f".format(deficitSqFt)} sq.ft more buildable area so bedrooms stay ≥ 9×10 ft without cramping Kitchen, Dining, Bathroom, or Toilet."
            else ->
                "Optimal ${bedrooms} BHK layout automatically planned for ${"%.0f".format(totalPlot)} sq.ft plot. Plot proportions (${"%.0f".format(buildableW)}' × ${"%.0f".format(buildableH)}' buildable) limit adding Bedroom ${bedrooms + 1} without narrowing passages or shrinking bedrooms below 9×10 ft."
        }

        val explanationHi = when {
            bedrooms >= 5 ->
                "${"%.0f".format(currentBuildable)} वर्ग फीट निर्माण क्षेत्र (सेटबैक व ${"%.1f".format(wallThicknessInches)}\" दीवार के बाद) में अधिकतम 5 बेडरूम प्लान तैयार किया गया है। सभी कमरे आरामदायक माप में हैं।"
            deficitSqFt > 10f ->
                "${"%.0f".format(totalPlot)} वर्ग फीट प्लॉट के लिए सर्वोत्तम ${bedrooms} BHK प्लान (सेटबैक व ${"%.1f".format(wallThicknessInches)}\" दीवार के बाद ${"%.0f".format(netCarpet)} वर्ग फीट नेट कारपेट)। बेडरूम ${bedrooms + 1} फिट नहीं हो सकता: इसके लिए ~${"%.0f".format(deficitSqFt)} वर्ग फीट अधिक क्षेत्र चाहिए ताकि किचन, डाइनिंग, बाथरूम और टॉयलेट तंग न हों।"
            else ->
                "${"%.0f".format(totalPlot)} वर्ग फीट प्लॉट के लिए सर्वोत्तम ${bedrooms} BHK प्लान तैयार है। प्लॉट के अनुपात (${"%.0f".format(buildableW)}' × ${"%.0f".format(buildableH)}') के कारण बेडरूम ${bedrooms + 1} जोड़ने पर कमरे 9×10 फीट से छोटे हो जाएंगे।"
        }

        val breakdown = floor.rooms.map { r ->
            PlannedRoomSummary(
                name = r.customName.ifBlank { AppStrings.roomTypeName(AppLanguage.EN, r.type) },
                type = r.type,
                widthFt = r.widthFt,
                lengthFt = r.lengthFt,
                areaSqFt = r.areaSqFt
            )
        }

        return SpacePlanReport(
            totalPlotAreaSqFt = totalPlot,
            buildableWidthFt = buildableW,
            buildableDepthFt = buildableH,
            frontSetbackFt = setbacks.frontFt,
            rearSetbackFt = setbacks.rearFt,
            sideSetbackFt = setbacks.sideFt,
            wallThicknessInches = wallThicknessInches,
            wallAllowanceSqFt = wallArea,
            builtUpAreaSqFt = builtUp,
            netCarpetAreaSqFt = netCarpet,
            remainingOpenAreaSqFt = remainingOpen,
            bedroomCount = bedrooms,
            hasSeparateDining = hasDining,
            hasUtilityArea = hasUtility,
            hasStorageRoom = hasStorage,
            planBadgeEn = badgeEn,
            planBadgeHi = badgeHi,
            capacityExplanationEn = explanationEn,
            capacityExplanationHi = explanationHi,
            roomBreakdown = breakdown
        )
    }
}
