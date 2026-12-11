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
        val w = snapHalf(bounds.width).coerceAtLeast(12f)
        val h = snapHalf(bounds.height).coerceAtLeast(14f)

        val rooms = mutableListOf<RoomItem>()
        val openings = mutableListOf<OpeningItem>()
        val stairs = mutableListOf<StairItem>()
        val objects = mutableListOf<CatalogObjectItem>()

        val balconyDepth = if (floorIndex > 0) snapHalf((h * 0.14f).coerceIn(4f, 6f)) else snapHalf((h * 0.12f).coerceIn(4f, 5.5f))
        val mainY = y0 + balconyDepth
        val mainH = (h - balconyDepth).coerceAtLeast(10f)

        val leftW = snapHalf(w * 0.48f).coerceAtLeast(6f)
        val rightW = snapHalf(w - leftW).coerceAtLeast(6f)

        val frontH = snapHalf(mainH * 0.44f).coerceAtLeast(6f)
        val midH = snapHalf(mainH * 0.22f).coerceAtLeast(4.5f)
        val backH = snapHalf((mainH - frontH - midH).coerceAtLeast(6f))

        if (floorIndex == 0) {
            rooms.add(RoomItem(type = RoomType.BALCONY, customName = "Front Porch", xFt = x0, yFt = y0, widthFt = leftW, lengthFt = balconyDepth))
            rooms.add(RoomItem(type = RoomType.LIVING_ROOM, customName = "Living Hall", xFt = x0, yFt = mainY, widthFt = leftW, lengthFt = frontH))
            rooms.add(RoomItem(type = RoomType.DINING_ROOM, customName = "Dining Area", xFt = x0 + leftW, yFt = mainY, widthFt = rightW, lengthFt = frontH))
            rooms.add(RoomItem(type = RoomType.KITCHEN, customName = "Kitchen", xFt = x0 + leftW, yFt = mainY + frontH, widthFt = rightW, lengthFt = midH))

            val bathW = snapHalf(leftW * 0.55f).coerceAtLeast(4f)
            val toiletW = snapHalf((leftW - bathW).coerceAtLeast(3.5f))
            rooms.add(RoomItem(type = RoomType.BATHROOM, customName = "Bathroom", xFt = x0, yFt = mainY + frontH, widthFt = bathW, lengthFt = midH))
            rooms.add(RoomItem(type = RoomType.TOILET, customName = "WC / Toilet", xFt = x0 + bathW, yFt = mainY + frontH, widthFt = toiletW, lengthFt = midH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Bedroom", xFt = x0, yFt = mainY + frontH + midH, widthFt = leftW, lengthFt = backH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Bedroom 2", xFt = x0 + leftW, yFt = mainY + frontH + midH, widthFt = rightW, lengthFt = backH))

            // Populate Ground Floor with realistic 3D Construction Library Objects!
            // Living Room: Sofa, TV Unit, Ceiling Fan, AC
            objects.add(CatalogObjectItem(type = CatalogObjectType.SOFA, xFt = snapHalf(x0 + leftW * 0.5f), yFt = snapHalf(mainY + frontH - 2.2f), rotationDeg = 0))
            objects.add(CatalogObjectItem(type = CatalogObjectType.TV_UNIT, xFt = snapHalf(x0 + leftW * 0.5f), yFt = snapHalf(mainY + 1.2f), rotationDeg = 180))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CEILING_FAN, xFt = snapHalf(x0 + leftW * 0.5f), yFt = snapHalf(mainY + frontH * 0.5f)))
            // Dining Room: Dining Table
            objects.add(CatalogObjectItem(type = CatalogObjectType.DINING_TABLE, xFt = snapHalf(x0 + leftW + rightW * 0.42f), yFt = snapHalf(mainY + frontH * 0.55f)))
            // Kitchen: Platform, Chimney, Sink, Refrigerator
            objects.add(CatalogObjectItem(type = CatalogObjectType.KITCHEN_PLATFORM, xFt = snapHalf(x0 + leftW + rightW * 0.5f), yFt = snapHalf(mainY + frontH + midH - 1.4f), widthFt = (rightW - 2f).coerceIn(4f, 8f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CHIMNEY, xFt = snapHalf(x0 + leftW + rightW * 0.5f), yFt = snapHalf(mainY + frontH + midH - 1.1f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.REFRIGERATOR, xFt = snapHalf(x0 + leftW + 1.6f), yFt = snapHalf(mainY + frontH + 1.6f)))
            // Bathroom & Toilet: Shower, Washbasin, Toilet
            objects.add(CatalogObjectItem(type = CatalogObjectType.WASHBASIN, xFt = snapHalf(x0 + bathW * 0.5f), yFt = snapHalf(mainY + frontH + midH - 1.2f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.TOILET, xFt = snapHalf(x0 + bathW + toiletW * 0.5f), yFt = snapHalf(mainY + frontH + midH - 1.6f)))
            // Master & Guest Bedrooms: Beds, Wardrobe, AC, Ceiling Fan
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + leftW * 0.5f), yFt = snapHalf(mainY + frontH + midH + backH * 0.55f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.AIR_CONDITIONER, xFt = snapHalf(x0 + leftW * 0.5f), yFt = snapHalf(mainY + frontH + midH + backH - 0.7f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + leftW + rightW * 0.5f), yFt = snapHalf(mainY + frontH + midH + backH * 0.55f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.WARDROBE, xFt = snapHalf(x0 + leftW + rightW - 1.4f), yFt = snapHalf(mainY + frontH + midH + 2.8f), rotationDeg = 270))
        } else {
            rooms.add(RoomItem(type = RoomType.BALCONY, customName = "Front Balcony", xFt = x0, yFt = y0, widthFt = w, lengthFt = balconyDepth))
            rooms.add(RoomItem(type = RoomType.LIVING_ROOM, customName = "Family Lounge", xFt = x0, yFt = mainY, widthFt = leftW, lengthFt = frontH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Front Bedroom", xFt = x0 + leftW, yFt = mainY, widthFt = rightW, lengthFt = frontH))
            val bathW = snapHalf(leftW * 0.55f).coerceAtLeast(4f)
            rooms.add(RoomItem(type = RoomType.BATHROOM, customName = "Bathroom", xFt = x0, yFt = mainY + frontH, widthFt = bathW, lengthFt = midH))
            rooms.add(RoomItem(type = RoomType.TOILET, customName = "Toilet", xFt = x0 + bathW, yFt = mainY + frontH, widthFt = snapHalf(w - bathW).coerceAtLeast(4f), lengthFt = midH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Master Suite", xFt = x0, yFt = mainY + frontH + midH, widthFt = leftW, lengthFt = backH))
            rooms.add(RoomItem(type = RoomType.BEDROOM, customName = "Kids Bedroom", xFt = x0 + leftW, yFt = mainY + frontH + midH, widthFt = rightW, lengthFt = backH))

            objects.add(CatalogObjectItem(type = CatalogObjectType.SOFA, xFt = snapHalf(x0 + leftW * 0.5f), yFt = snapHalf(mainY + frontH * 0.55f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + leftW * 0.5f), yFt = snapHalf(mainY + frontH + midH + backH * 0.55f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BED, xFt = snapHalf(x0 + leftW + rightW * 0.5f), yFt = snapHalf(mainY + frontH + midH + backH * 0.55f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.BATHTUB, xFt = snapHalf(x0 + bathW * 0.5f), yFt = snapHalf(mainY + frontH + midH * 0.5f), widthFt = (bathW - 1.2f).coerceIn(3.5f, 5.5f)))
            objects.add(CatalogObjectItem(type = CatalogObjectType.CEILING_FAN, xFt = snapHalf(x0 + leftW * 0.5f), yFt = snapHalf(mainY + frontH + midH + backH * 0.5f)))
        }

        // Doors with specific architectural types
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = snapHalf(x0 + leftW * 0.5f),
                yFt = mainY,
                widthFt = 4.2f,
                heightFt = 7.5f,
                rotationDeg = 0,
                doorStyle = if (floorIndex == 0) DoorStyle.MAIN_ENTRANCE else DoorStyle.SLIDING_DOOR,
                doorMaterial = if (floorIndex == 0) DoorMaterial.WOOD else DoorMaterial.GLASS
            )
        )
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = snapHalf(x0 + leftW * 0.5f),
                yFt = mainY + frontH + midH,
                widthFt = 3.2f,
                heightFt = 7.0f,
                rotationDeg = 0,
                doorStyle = DoorStyle.BEDROOM,
                doorMaterial = DoorMaterial.WOOD
            )
        )
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = snapHalf(x0 + leftW + rightW * 0.5f),
                yFt = mainY + frontH + midH,
                widthFt = 3.2f,
                heightFt = 7.0f,
                rotationDeg = 0,
                doorStyle = DoorStyle.BEDROOM,
                doorMaterial = DoorMaterial.WOOD
            )
        )
        openings.add(
            OpeningItem(
                type = OpeningType.DOOR,
                xFt = x0 + leftW,
                yFt = snapHalf(mainY + frontH * 0.5f),
                widthFt = 3.5f,
                heightFt = 7.0f,
                rotationDeg = 90,
                doorStyle = DoorStyle.KITCHEN,
                doorMaterial = DoorMaterial.WOOD
            )
        )

        // Windows (Sliding, Glass, Ventilation)
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = snapHalf(x0 + leftW + rightW * 0.5f),
                yFt = y0,
                widthFt = 5.0f,
                heightFt = 4.5f,
                sillHeightFt = 2.8f,
                rotationDeg = 0,
                windowStyle = WindowStyle.GLASS_WINDOW
            )
        )
        openings.add(
            OpeningItem(
                type = OpeningType.WINDOW,
                xFt = snapHalf(x0 + leftW * 0.5f),
                yFt = mainY + frontH + midH + backH,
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
                xFt = snapHalf(x0 + leftW + rightW * 0.5f),
                yFt = mainY + frontH + midH + backH,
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
                xFt = x0,
                yFt = snapHalf(mainY + frontH + midH * 0.5f),
                widthFt = 2.5f,
                heightFt = 1.8f,
                sillHeightFt = 7.0f,
                rotationDeg = 90,
                windowStyle = WindowStyle.VENTILATION_WINDOW
            )
        )

        val stairW = 3.5f
        val stairL = snapHalf((frontH * 0.72f).coerceIn(7f, 11f))
        stairs.add(
            StairItem(
                xFt = snapHalf(x0 + w - stairW - 0.5f),
                yFt = snapHalf(mainY + 1f),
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
