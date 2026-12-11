package com.example.geometry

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
import kotlin.math.round

/**
 * Generates an architecturally walkable house layout where:
 * - Ground floor has a clear MAIN GATE + front yard pathway leading to the MAIN ENTRANCE.
 * - A central Walking Passage connects Living Hall directly to BATHROOM, TOILET, KITCHEN,
 *   MASTER BEDROOM, and BEDROOM 2 without ever walking through a bedroom to reach Bath/Toilet.
 * - Every room has a visible door on its wall with unobstructed furniture placement.
 */
object SmartLayoutGenerator {

    private fun snapHalf(v: Float): Float = round(v * 2f) / 2f

    fun generateDefaultFloor(
        floorIndex: Int,
        plot: PlotSpec,
        solved: SolvedPlotGeometry = PlotGeometrySolver.solve(plot)
    ): FloorPlanData {
        val bounds = PlotGeometrySolver.innerSafeBounds(solved, marginFt = 1.0f)
        val x0 = snapHalf(bounds.minX)
        val y0 = snapHalf(bounds.minY)
        val w = snapHalf(bounds.width).coerceAtLeast(16f)
        val h = snapHalf(bounds.height).coerceAtLeast(18f)

        val rooms = mutableListOf<RoomItem>()
        val openings = mutableListOf<OpeningItem>()
        val stairs = mutableListOf<StairItem>()
        val objects = mutableListOf<CatalogObjectItem>()

        // 3 horizontal bands: Front Porch + Main Living/Dining + Middle Bath/Passage/Kitchen + Back Bedrooms
        val porchD = snapHalf((h * 0.12f).coerceIn(4.0f, 5.5f))
        val mainY = y0 + porchD
        val mainH = (h - porchD).coerceAtLeast(14f)

        // Central walking spine wide enough (6.5–7.5 ft) so BOTH back bedrooms have full 3.0 ft doors off the passage!
        val passageW = snapHalf((w * 0.25f).coerceIn(6.5f, 7.5f))
        val leftW = snapHalf((w - passageW) * 0.50f).coerceAtLeast(5.0f)
        val rightW = snapHalf(w - passageW - leftW).coerceAtLeast(5.0f)
        val passX = x0 + leftW
        val passCenterX = passX + passageW * 0.5f

        val frontH = snapHalf(mainH * 0.38f).coerceAtLeast(6.5f)
        val midH = snapHalf(mainH * 0.30f).coerceAtLeast(7.0f)
        val backH = snapHalf((mainH - frontH - midH).coerceAtLeast(6.5f))

        val bathH = snapHalf(midH * 0.50f).coerceAtLeast(3.5f)
        val toiletH = snapHalf((midH - bathH).coerceAtLeast(3.5f))

        val midY = mainY + frontH
        val backY = midY + midH
        val backLeftW = snapHalf(leftW + passageW * 0.5f)
        val backRightW = snapHalf(w - backLeftW)

        if (floorIndex == 0) {
            // 1. Rooms with explicit Central Walking Passage & separate BATHROOM / TOILET
            rooms.add(RoomItem(type = RoomType.BALCONY, customName = "Front Porch", xFt = x0, yFt = y0, widthFt = leftW + passageW, lengthFt = porchD))
            rooms.add(RoomItem(type = RoomType.LIVING_ROOM, customName = "Living Hall", xFt = x0, yFt = mainY, widthFt = leftW + passageW, lengthFt = frontH))
            rooms.add(RoomItem(type = RoomType.DINING_ROOM, customName = "Dining Area", xFt = passX + passageW, yFt = mainY, widthFt = rightW, lengthFt = frontH))

            rooms.add(RoomItem(type = RoomType.BATHROOM, customName = "BATHROOM", xFt = x0, yFt = midY, widthFt = leftW, lengthFt = bathH))
            rooms.add(RoomItem(type = RoomType.TOILET, customName = "TOILET", xFt = x0, yFt = midY + bathH, widthFt = leftW, lengthFt = toiletH))
            rooms.add(RoomItem(type = RoomType.PASSAGE, customName = "Passage", xFt = passX, yFt = midY, widthFt = passageW, lengthFt = midH))
            rooms.add(RoomItem(type = RoomType.KITCHEN, customName = "Kitchen", xFt = passX + passageW, yFt = midY, widthFt = rightW, lengthFt = midH))

            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Bedroom", xFt = x0, yFt = backY, widthFt = backLeftW, lengthFt = backH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Bedroom 2", xFt = x0 + backLeftW, yFt = backY, widthFt = backRightW, lengthFt = backH))

            // 2. Doors — EVERY room has a real, visible door opening onto the Living Hall or Central Passage!
            // Main Entrance Door (centered with Central Passage & Main Gate for clear straight-in entry!)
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
            // Wide Open Entryway from Living Hall -> Central Walking Passage
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = snapHalf(passCenterX),
                    yFt = midY,
                    widthFt = (passageW - 1.5f).coerceIn(3.5f, 5.5f),
                    heightFt = 7.5f,
                    rotationDeg = 0,
                    doorStyle = DoorStyle.DOUBLE_DOOR,
                    doorMaterial = DoorMaterial.WOOD,
                    isOpen = true
                )
            )
            // Living Hall <-> Dining Area Door
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = passX + passageW,
                    yFt = snapHalf(mainY + frontH * 0.55f),
                    widthFt = 3.8f,
                    heightFt = 7.2f,
                    rotationDeg = 90,
                    doorStyle = DoorStyle.DOUBLE_DOOR,
                    doorMaterial = DoorMaterial.WOOD,
                    isOpen = true
                )
            )
            // Central Passage -> BATHROOM Door (independent — never through bedroom!)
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
            // Central Passage -> TOILET Door (independent — never through bedroom!)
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
            // Central Passage -> KITCHEN Door
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = passX + passageW,
                    yFt = snapHalf(midY + midH * 0.5f),
                    widthFt = 3.0f,
                    heightFt = 7.0f,
                    rotationDeg = 90,
                    doorStyle = DoorStyle.KITCHEN,
                    doorMaterial = DoorMaterial.WOOD
                )
            )
            // Central Passage -> Master Bedroom Door
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = snapHalf(passX + passageW * 0.25f),
                    yFt = backY,
                    widthFt = 3.0f,
                    heightFt = 7.0f,
                    rotationDeg = 0,
                    doorStyle = DoorStyle.BEDROOM,
                    doorMaterial = DoorMaterial.WOOD
                )
            )
            // Central Passage -> Bedroom 2 Door
            openings.add(
                OpeningItem(
                    type = OpeningType.DOOR,
                    xFt = snapHalf(passX + passageW * 0.75f),
                    yFt = backY,
                    widthFt = 3.0f,
                    heightFt = 7.0f,
                    rotationDeg = 0,
                    doorStyle = DoorStyle.BEDROOM,
                    doorMaterial = DoorMaterial.WOOD
                )
            )

            // 3. Compound MAIN GATE on the front boundary wall aligned with Main Entrance!
            objects.add(
                CatalogObjectItem(
                    type = CatalogObjectType.MAIN_GATE,
                    xFt = snapHalf(passCenterX.coerceIn(solved.minX + 5.5f, solved.maxX - 5.5f)),
                    yFt = snapHalf(solved.minY - LayoutNavigationEngine.FRONT_YARD_DEPTH_FT),
                    widthFt = 9.0f,
                    depthFt = 1.2f,
                    heightFt = 6.2f,
                    rotationDeg = 0
                )
            )

            // 4. Furniture & Fixtures placed along outer walls — 100% clear of doorways & walking routes!
            // Living Hall: Sofa on far-left wall, TV unit on front-left wall, Ceiling Fan centered overhead
            objects.add(CatalogObjectItem(type = CatalogObjectType.SOFA, xFt = snapHalf(x0 + 2.2f), yFt = snapHalf(mainY + frontH * 0.55f), rotationDeg = 90))
            objects.add(CatalogObjectItem(type = CatalogObjectType.TV_UNIT, xFt = snapHalf(x0 + leftW * 0.45f), yFt = snapHalf(mainY + 1.1f), rotationDeg = 180))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CEILING_FAN, xFt = snapHalf(x0 + (leftW + passageW) * 0.5f), yFt = snapHalf(mainY + frontH * 0.5f)))
            // Dining Area: Dining Table clear of doorway and stairs
            objects.add(CatalogObjectItem(type = CatalogObjectType.DINING_TABLE, xFt = snapHalf(passX + passageW + rightW * 0.36f), yFt = snapHalf(mainY + frontH * 0.52f), widthFt = 4.5f, depthFt = 3.2f))
            // Kitchen: Platform & Chimney on far-right outer wall, Fridge on back corner (clear of Kitchen door on left wall!)
            objects.add(CatalogObjectItem(type = CatalogObjectType.KITCHEN_PLATFORM, xFt = snapHalf(x0 + w - 1.4f), yFt = snapHalf(midY + midH * 0.5f), widthFt = (midH - 2.2f).coerceIn(4f, 7.5f), rotationDeg = 270))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CHIMNEY, xFt = snapHalf(x0 + w - 1.2f), yFt = snapHalf(midY + midH * 0.5f), rotationDeg = 270))
            objects.add(CatalogObjectItem(type = CatalogObjectType.REFRIGERATOR, xFt = snapHalf(passX + passageW + 2.8f), yFt = snapHalf(midY + midH - 1.5f)))
            // BATHROOM: Shower & Washbasin against left outer wall (clear of door on right wall!)
            objects.add(CatalogObjectItem(type = CatalogObjectType.SHOWER, xFt = snapHalf(x0 + 2.0f), yFt = snapHalf(midY + bathH * 0.5f), widthFt = 2.6f, depthFt = 2.6f))
            objects.add(CatalogObjectItem(type = CatalogObjectType.WASHBASIN, xFt = snapHalf(x0 + leftW * 0.52f), yFt = snapHalf(midY + 1.1f)))
            // TOILET: WC against far-left outer wall (clear of door on right wall!)
            objects.add(CatalogObjectItem(type = CatalogObjectType.TOILET, xFt = snapHalf(x0 + 1.8f), yFt = snapHalf(midY + bathH + toiletH * 0.5f), rotationDeg = 90))
            // Master Bedroom: Bed on far-left/back wall, AC overhead (clear of front-right door!)
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 4.2f), yFt = snapHalf(backY + backH - 3.6f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.AIR_CONDITIONER, xFt = snapHalf(x0 + backLeftW * 0.45f), yFt = snapHalf(backY + backH - 0.7f)))
            // Bedroom 2: Bed on far-right/back wall, Wardrobe on right outer wall (clear of front-left door!)
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + w - 4.2f), yFt = snapHalf(backY + backH - 3.6f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.WARDROBE, xFt = snapHalf(x0 + w - 1.3f), yFt = snapHalf(backY + 2.6f), widthFt = 4.0f, rotationDeg = 270))
        } else {
            // Upper floors mirror the clean central passage circulation
            rooms.add(RoomItem(type = RoomType.BALCONY, customName = "Front Balcony", xFt = x0, yFt = y0, widthFt = w, lengthFt = porchD))
            rooms.add(RoomItem(type = RoomType.LIVING_ROOM, customName = "Family Lounge", xFt = x0, yFt = mainY, widthFt = leftW + passageW, lengthFt = frontH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Front Bedroom", xFt = passX + passageW, yFt = mainY, widthFt = rightW, lengthFt = frontH))

            rooms.add(RoomItem(type = RoomType.BATHROOM, customName = "BATHROOM", xFt = x0, yFt = midY, widthFt = leftW, lengthFt = bathH))
            rooms.add(RoomItem(type = RoomType.TOILET, customName = "TOILET", xFt = x0, yFt = midY + bathH, widthFt = leftW, lengthFt = toiletH))
            rooms.add(RoomItem(type = RoomType.PASSAGE, customName = "Passage", xFt = passX, yFt = midY, widthFt = passageW, lengthFt = midH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Study / Guest", xFt = passX + passageW, yFt = midY, widthFt = rightW, lengthFt = midH))

            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Suite", xFt = x0, yFt = backY, widthFt = backLeftW, lengthFt = backH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Kids Bedroom", xFt = x0 + backLeftW, yFt = backY, widthFt = backRightW, lengthFt = backH))

            // Doors for every upper-floor room
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passCenterX), yFt = mainY, widthFt = 4.5f, heightFt = 7.2f, rotationDeg = 0, doorStyle = DoorStyle.SLIDING_DOOR, doorMaterial = DoorMaterial.GLASS))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passCenterX), yFt = midY, widthFt = (passageW - 1.5f).coerceIn(3.5f, 5.5f), heightFt = 7.5f, rotationDeg = 0, doorStyle = DoorStyle.DOUBLE_DOOR, doorMaterial = DoorMaterial.WOOD, isOpen = true))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX + passageW, yFt = snapHalf(mainY + frontH * 0.55f), widthFt = 3.2f, heightFt = 7.0f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX, yFt = snapHalf(midY + bathH * 0.5f), widthFt = 2.6f, heightFt = 6.8f, rotationDeg = 90, doorStyle = DoorStyle.BATHROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX, yFt = snapHalf(midY + bathH + toiletH * 0.5f), widthFt = 2.6f, heightFt = 6.8f, rotationDeg = 90, doorStyle = DoorStyle.BATHROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = passX + passageW, yFt = snapHalf(midY + midH * 0.5f), widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 90, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passX + passageW * 0.25f), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))
            openings.add(OpeningItem(type = OpeningType.DOOR, xFt = snapHalf(passX + passageW * 0.75f), yFt = backY, widthFt = 3.0f, heightFt = 7.0f, rotationDeg = 0, doorStyle = DoorStyle.BEDROOM, doorMaterial = DoorMaterial.WOOD))

            objects.add(CatalogObjectItem(type = CatalogObjectType.SOFA, xFt = snapHalf(x0 + 2.2f), yFt = snapHalf(mainY + frontH * 0.55f), rotationDeg = 90))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + 4.2f), yFt = snapHalf(backY + backH - 3.6f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + w - 4.2f), yFt = snapHalf(backY + backH - 3.6f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BATHTUB, xFt = snapHalf(x0 + 3.0f), yFt = snapHalf(midY + bathH * 0.5f), widthFt = (leftW - 4f).coerceIn(3.5f, 5.0f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.TOILET, xFt = snapHalf(x0 + 1.8f), yFt = snapHalf(midY + bathH + toiletH * 0.5f), rotationDeg = 90))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CEILING_FAN, xFt = snapHalf(x0 + backLeftW * 0.5f), yFt = snapHalf(backY + backH * 0.5f)))
        }

        // Windows placed cleanly on outer perimeter walls
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = snapHalf(x0 + leftW * 0.5f),
                yFt = mainY,
                widthFt = 4.5f,
                heightFt = 4.5f,
                sillHeightFt = 2.8f,
                rotationDeg = 0,
                windowStyle = WindowStyle.GLASS_WINDOW
            )
        )
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = snapHalf(passX + passageW + rightW * 0.5f),
                yFt = y0,
                widthFt = 4.5f,
                heightFt = 4.5f,
                sillHeightFt = 2.8f,
                rotationDeg = 0,
                windowStyle = WindowStyle.GLASS_WINDOW
            )
        )
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = snapHalf(x0 + backLeftW * 0.5f),
                yFt = backY + backH,
                widthFt = 5.0f,
                heightFt = 4.2f,
                sillHeightFt = 3.0f,
                rotationDeg = 0,
                windowStyle = WindowStyle.SLIDING_WINDOW
            )
        )
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = snapHalf(x0 + backLeftW + backRightW * 0.5f),
                yFt = backY + backH,
                widthFt = 5.0f,
                heightFt = 4.2f,
                sillHeightFt = 3.0f,
                rotationDeg = 0,
                windowStyle = WindowStyle.SLIDING_WINDOW
            )
        )
        // Bathroom & Toilet Ventilation Windows on Left Outer Wall
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = x0,
                yFt = snapHalf(midY + bathH * 0.5f),
                widthFt = 2.2f,
                heightFt = 1.8f,
                sillHeightFt = 6.8f,
                rotationDeg = 90,
                windowStyle = WindowStyle.VENTILATION_WINDOW
            )
        )
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = x0,
                yFt = snapHalf(midY + bathH + toiletH * 0.5f),
                widthFt = 2.2f,
                heightFt = 1.8f,
                sillHeightFt = 6.8f,
                rotationDeg = 90,
                windowStyle = WindowStyle.VENTILATION_WINDOW
            )
        )
        // Kitchen Window on Right Outer Wall
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = x0 + w,
                yFt = snapHalf(midY + midH * 0.5f),
                widthFt = 4.0f,
                heightFt = 3.8f,
                sillHeightFt = 3.6f,
                rotationDeg = 90,
                windowStyle = WindowStyle.SLIDING_WINDOW
            )
        )

        val stairW = 3.2f
        val stairL = snapHalf((frontH * 0.65f).coerceIn(6.5f, 9.5f))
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

        return FloorPlanData(
            floorIndex = floorIndex,
            rooms = rooms,
            openings = openings,
            stairs = stairs,
            objects = objects
        )
    }
}
