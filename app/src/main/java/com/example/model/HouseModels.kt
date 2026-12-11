package com.example.model

import java.util.UUID

enum class AppLanguage { EN, HI }

enum class PlotShapeMode { RECTANGULAR, IRREGULAR }

enum class IrregularConstraintType { DIAGONAL, CORNER_ANGLE }

enum class RoofStyle { FLAT_PARAPET, GABLE_SLOPED, TERRACE_RAILING }

enum class WallMaterial { PLASTER_PAINT, BRICK_FINISH, STONE_CLADDING, MODERN_CONCRETE }

enum class FloorMaterial { CERAMIC_TILES, ITALIAN_MARBLE, POLISHED_GRANITE, HARDWOOD_OAK }

enum class CeilingStyle { PLAIN_WHITE, COFFERED_POP, WOODEN_BEAMS }

enum class DoorStyle(val defaultWidthFt: Float, val defaultHeightFt: Float) {
    MAIN_ENTRANCE(4.0f, 7.5f),
    BEDROOM(3.2f, 7.0f),
    BATHROOM(2.6f, 6.8f),
    KITCHEN(3.0f, 7.0f),
    DOUBLE_DOOR(5.5f, 7.5f),
    SLIDING_DOOR(6.0f, 7.2f)
}

enum class DoorMaterial(val leafColorHex: Long, val frameColorHex: Long) {
    WOOD(0xFF9A5B32, 0xFF5C3A21),
    GLASS(0xFF7DD3FC, 0xFF334155),
    METAL(0xFF475569, 0xFF1E293B)
}

enum class WindowStyle(
    val defaultWidthFt: Float,
    val defaultHeightFt: Float,
    val defaultSillFt: Float
) {
    SLIDING_WINDOW(5.0f, 4.2f, 3.0f),
    GLASS_WINDOW(4.5f, 4.5f, 2.8f),
    VENTILATION_WINDOW(2.5f, 1.8f, 7.0f)
}

enum class StairStyle(val defaultWidthFt: Float, val defaultLengthFt: Float) {
    STRAIGHT(3.5f, 10.0f),
    L_SHAPED(7.5f, 8.5f),
    U_SHAPED(7.5f, 9.0f),
    SPIRAL(6.0f, 6.0f)
}

enum class ComponentCategory {
    DOORS,
    WINDOWS,
    STAIRS,
    FURNITURE,
    KITCHEN_BATH,
    ELECTRICAL,
    EXTERIOR
}

enum class CatalogObjectType(
    val category: ComponentCategory,
    val defaultWidthFt: Float,
    val defaultDepthFt: Float,
    val defaultHeightFt: Float,
    val defaultElevationFt: Float,
    val prefersWallSnap: Boolean,
    val planColorHex: Long,
    val shortCode: String
) {
    // 4. FURNITURE
    BED(ComponentCategory.FURNITURE, 6.0f, 6.5f, 2.5f, 0f, true, 0xFFBFDBFE, "BED"),
    SOFA(ComponentCategory.FURNITURE, 6.5f, 3.0f, 2.8f, 0f, true, 0xFFFDE68A, "SOFA"),
    DINING_TABLE(ComponentCategory.FURNITURE, 5.5f, 3.8f, 2.6f, 0f, false, 0xFFD1FAE5, "DINE"),
    CHAIR(ComponentCategory.FURNITURE, 2.0f, 2.0f, 3.0f, 0f, false, 0xFFE2E8F0, "CHR"),
    WARDROBE(ComponentCategory.FURNITURE, 5.0f, 2.0f, 7.0f, 0f, true, 0xFFD6B48E, "WRD"),
    TV_UNIT(ComponentCategory.FURNITURE, 5.5f, 1.5f, 5.2f, 0f, true, 0xFFCBD5E1, "TV"),
    REFRIGERATOR(ComponentCategory.FURNITURE, 2.5f, 2.5f, 6.0f, 0f, true, 0xFF94A3B8, "FRG"),
    KITCHEN_CABINET(ComponentCategory.FURNITURE, 5.0f, 2.0f, 7.2f, 0f, true, 0xFFFBCFE8, "CAB"),

    // 5. KITCHEN & BATHROOM
    KITCHEN_PLATFORM(ComponentCategory.KITCHEN_BATH, 7.0f, 2.2f, 3.0f, 0f, true, 0xFF94A3B8, "PLT"),
    CHIMNEY(ComponentCategory.KITCHEN_BATH, 3.0f, 1.8f, 3.2f, 5.5f, true, 0xFF64748B, "CHM"),
    SINK(ComponentCategory.KITCHEN_BATH, 3.0f, 2.0f, 3.0f, 0f, true, 0xFFBAE6FD, "SNK"),
    WASHBASIN(ComponentCategory.KITCHEN_BATH, 2.2f, 1.8f, 3.2f, 0f, true, 0xFFA5F3FC, "BSN"),
    TOILET(ComponentCategory.KITCHEN_BATH, 1.8f, 2.5f, 2.8f, 0f, true, 0xFFE0E7FF, "WC"),
    SHOWER(ComponentCategory.KITCHEN_BATH, 3.2f, 3.2f, 7.5f, 0f, true, 0xFF7DD3FC, "SHW"),
    WATER_TAP(ComponentCategory.KITCHEN_BATH, 1.0f, 0.8f, 1.2f, 3.0f, true, 0xFF38BDF8, "TAP"),
    BATHTUB(ComponentCategory.KITCHEN_BATH, 5.5f, 2.8f, 2.0f, 0f, true, 0xFFCFFAFE, "TUB"),

    // 6. ELECTRICAL
    CEILING_FAN(ComponentCategory.ELECTRICAL, 4.0f, 4.0f, 1.2f, 8.6f, false, 0xFFFEF08A, "FAN"),
    LIGHT_FIXTURE(ComponentCategory.ELECTRICAL, 1.6f, 1.6f, 0.4f, 9.4f, false, 0xFFFDE047, "LGT"),
    SWITCH_BOARD(ComponentCategory.ELECTRICAL, 1.0f, 0.3f, 0.8f, 4.2f, true, 0xFFE2E8F0, "SW"),
    PLUG_SOCKET(ComponentCategory.ELECTRICAL, 0.9f, 0.3f, 0.6f, 1.8f, true, 0xFFCBD5E1, "PLG"),
    AIR_CONDITIONER(ComponentCategory.ELECTRICAL, 3.5f, 1.0f, 1.1f, 7.6f, true, 0xFFBAE6FD, "AC"),
    EXHAUST_FAN(ComponentCategory.ELECTRICAL, 1.5f, 0.6f, 1.5f, 7.6f, true, 0xFFCBD5E1, "EXH"),

    // 7. EXTERIOR
    MAIN_GATE(ComponentCategory.EXTERIOR, 10.0f, 1.2f, 6.2f, 0f, true, 0xFF78350F, "GATE"),
    COMPOUND_WALL(ComponentCategory.EXTERIOR, 10.0f, 1.0f, 5.2f, 0f, true, 0xFFD6D3D1, "CWALL"),
    EXTERIOR_PILLAR(ComponentCategory.EXTERIOR, 1.6f, 1.6f, 10.0f, 0f, false, 0xFFE2E8F0, "PIL"),
    GARDEN_PATCH(ComponentCategory.EXTERIOR, 8.0f, 6.0f, 7.0f, 0f, false, 0xFF86EFAC, "GRDN"),
    PARKING_BAY(ComponentCategory.EXTERIOR, 9.0f, 15.0f, 5.0f, 0f, false, 0xFFCBD5E1, "PARK"),
    TERRACE_PERGOLA(ComponentCategory.EXTERIOR, 10.0f, 8.0f, 8.5f, 0f, false, 0xFFFED7AA, "PERG")
}

enum class RoomType(
    val colorHex: Long,
    val floor3DColorHex: Long,
    val defaultWidthFt: Float,
    val defaultLengthFt: Float
) {
    BEDROOM(0xFFDBEAFE, 0xFFD9C3A3, 12f, 12f),
    LIVING_ROOM(0xFFFEF3C7, 0xFFEDE4D5, 14f, 16f),
    KITCHEN(0xFFFCE7F3, 0xFFE2E8F0, 10f, 10f),
    BATHROOM(0xFFCFFAFE, 0xFFCBD5E1, 6f, 8f),
    TOILET(0xFFE0E7FF, 0xFFCBD5E1, 5f, 6f),
    DINING_ROOM(0xFFD1FAE5, 0xFFE6DCCB, 10f, 12f),
    BALCONY(0xFFDCFCE7, 0xFFB8A38E, 10f, 5f),
    PASSAGE(0xFFF1F5F9, 0xFFE7E0D3, 6f, 10f),
    UTILITY(0xFFE0F2FE, 0xFFCBD5E1, 6f, 5f),
    STORAGE(0xFFFEF9C3, 0xFFD6CFC4, 6f, 5f)
}

enum class OpeningType { DOOR, WINDOW }

enum class CameraPreset { ORBIT_3D, TOP, FRONT, LEFT, RIGHT, FIRST_PERSON }

data class Point2D(val x: Float, val y: Float)

data class PlotSpec(
    val shapeMode: PlotShapeMode = PlotShapeMode.RECTANGULAR,
    val frontFt: Float = 30f,
    val backFt: Float = 30f,
    val leftFt: Float = 40f,
    val rightFt: Float = 40f,
    val constraintType: IrregularConstraintType = IrregularConstraintType.DIAGONAL,
    val diagonalAcFt: Float = 50f,
    val cornerAngleADeg: Float = 90f
)

data class PlotValidationError(
    val code: String,
    val messageEn: String,
    val messageHi: String
)

data class SolvedPlotGeometry(
    val isValid: Boolean,
    val vertices: List<Point2D>,
    val areaSqFt: Float,
    val perimeterFt: Float,
    val diagonalAcFt: Float,
    val diagonalBdFt: Float,
    val anglesDeg: List<Float>,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val validDiagonalRange: ClosedFloatingPointRange<Float>?,
    val errors: List<PlotValidationError>
) {
    val widthSpanFt: Float get() = (maxX - minX).coerceAtLeast(1f)
    val depthSpanFt: Float get() = (maxY - minY).coerceAtLeast(1f)
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
}

data class BuildingStyle(
    val wallHeightFt: Float = 10f,
    val wallThicknessInches: Float = 9f,
    val exteriorWallColor: Long = 0xFFF2ECE1,
    val interiorWallColor: Long = 0xFFFAF8F5,
    val roofColor: Long = 0xFF8C4A32,
    val floorSlabColor: Long = 0xFFD6CFC4,
    val trimColor: Long = 0xFF5C4033,
    val roofStyle: RoofStyle = RoofStyle.FLAT_PARAPET,
    val wallMaterial: WallMaterial = WallMaterial.PLASTER_PAINT,
    val floorMaterial: FloorMaterial = FloorMaterial.ITALIAN_MARBLE,
    val ceilingStyle: CeilingStyle = CeilingStyle.COFFERED_POP
) {
    val wallThicknessFt: Float get() = (wallThicknessInches / 12f).coerceIn(0.3f, 2f)
}

data class RoomItem(
    val id: String = UUID.randomUUID().toString(),
    val type: RoomType,
    val customName: String = "",
    val xFt: Float,
    val yFt: Float,
    val widthFt: Float,
    val lengthFt: Float
) {
    val areaSqFt: Float get() = widthFt * lengthFt
}

data class OpeningItem(
    val id: String = UUID.randomUUID().toString(),
    val type: OpeningType,
    val xFt: Float,
    val yFt: Float,
    val widthFt: Float = if (type == OpeningType.DOOR) 3.5f else 4.5f,
    val heightFt: Float = if (type == OpeningType.DOOR) 7.0f else 4.2f,
    val sillHeightFt: Float = if (type == OpeningType.DOOR) 0f else 3.0f,
    val rotationDeg: Int = 0,
    val doorStyle: DoorStyle = DoorStyle.BEDROOM,
    val doorMaterial: DoorMaterial = DoorMaterial.WOOD,
    val windowStyle: WindowStyle = WindowStyle.SLIDING_WINDOW,
    val isOpen: Boolean = false
)

data class StairItem(
    val id: String = UUID.randomUUID().toString(),
    val xFt: Float,
    val yFt: Float,
    val widthFt: Float = 3.5f,
    val lengthFt: Float = 10f,
    val rotationDeg: Int = 0,
    val style: StairStyle = StairStyle.STRAIGHT,
    val hasHandrails: Boolean = true
)

data class CatalogObjectItem(
    val id: String = UUID.randomUUID().toString(),
    val type: CatalogObjectType,
    val xFt: Float,
    val yFt: Float,
    val widthFt: Float = type.defaultWidthFt,
    val depthFt: Float = type.defaultDepthFt,
    val heightFt: Float = type.defaultHeightFt,
    val elevationFt: Float = type.defaultElevationFt,
    val rotationDeg: Int = 0
)

data class FloorPlanData(
    val floorIndex: Int,
    val rooms: List<RoomItem> = emptyList(),
    val openings: List<OpeningItem> = emptyList(),
    val stairs: List<StairItem> = emptyList(),
    val objects: List<CatalogObjectItem> = emptyList()
)

data class HouseProject(
    val id: Long = 0L,
    val name: String = "Modern Family Villa",
    val plot: PlotSpec = PlotSpec(),
    val style: BuildingStyle = BuildingStyle(),
    val floors: List<FloorPlanData> = listOf(FloorPlanData(0)),
    val updatedAt: Long = System.currentTimeMillis()
)

data class Viewer3DSettings(
    val showRoof: Boolean = true,
    val showExteriorWalls: Boolean = true,
    val transparentWalls: Boolean = false,
    val cutawayMode: Boolean = false,
    val showRoomLabels: Boolean = true,
    val showWalkingRoutes: Boolean = true,
    val highlightRoutes: Boolean = false,
    val showAllFloors: Boolean = true,
    val activePreset: CameraPreset = CameraPreset.ORBIT_3D,
    val isFullScreen: Boolean = false,
    val doorsOpenAnimTarget: Boolean = false
)
