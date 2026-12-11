package com.example.geometry

import com.example.model.CatalogObjectItem
import com.example.model.CatalogObjectType
import com.example.model.ComponentCategory
import com.example.model.DoorStyle
import com.example.model.FloorPlanData
import com.example.model.OpeningItem
import com.example.model.OpeningType
import com.example.model.Point2D
import com.example.model.RoomItem
import com.example.model.RoomType
import com.example.model.SolvedPlotGeometry
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class WalkingRouteKind(val colorHex: Long) {
    MAIN_ENTRY(0xFF10B981),         // Emerald: Main Gate -> Main Entrance -> Living Hall
    TO_BEDROOMS(0xFF2563EB),        // Royal Blue: Living / Passage -> Bedrooms
    TO_KITCHEN(0xFFEA580C),         // Warm Orange: Living / Passage -> Kitchen & Dining
    TO_BATH_TOILET(0xFF0891B2)      // Cyan/Teal: Living / Passage -> Bathroom & Toilet
}

data class WalkingRoute(
    val kind: WalkingRouteKind,
    val destinationLabel: String,
    val waypoints: List<Point2D>
)

enum class ValidationSeverity { ERROR, WARNING }

data class LayoutValidationIssue(
    val code: String,
    val severity: ValidationSeverity,
    val messageEn: String,
    val messageHi: String,
    val locationFt: Point2D? = null
)

data class LayoutNavigationReport(
    val isValid: Boolean,
    val accessibleRoomsCount: Int,
    val totalCheckableRooms: Int,
    val mainGatePos: Point2D,
    val mainGateWidthFt: Float,
    val frontCompoundYFt: Float,
    val mainEntrancePos: Point2D,
    val mainEntranceDoorId: String?,
    val routes: List<WalkingRoute>,
    val issues: List<LayoutValidationIssue>
) {
    companion object {
        val EMPTY = LayoutNavigationReport(
            isValid = true,
            accessibleRoomsCount = 0,
            totalCheckableRooms = 0,
            mainGatePos = Point2D(15f, -5.5f),
            mainGateWidthFt = 10f,
            frontCompoundYFt = -5.5f,
            mainEntrancePos = Point2D(15f, 5.5f),
            mainEntranceDoorId = null,
            routes = emptyList(),
            issues = emptyList()
        )
    }
}

/**
 * Architectural circulation, door connectivity, walking route solver, and validation engine.
 * Never invents doors through solid walls — all routes pass strictly through real placed doors
 * (and open front porches / passages).
 */
object LayoutNavigationEngine {

    const val FRONT_YARD_DEPTH_FT = 5.5f
    private const val DOOR_WALL_TOLERANCE_FT = 1.25f

    private data class DoorEdge(
        val targetRoomId: String,
        val doorPoint: Point2D,
        val doorId: String
    )

    fun analyze(
        floor: FloorPlanData,
        solvedPlot: SolvedPlotGeometry
    ): LayoutNavigationReport {
        val doors = floor.openings.filter { it.type == OpeningType.DOOR }
        val rooms = floor.rooms
        val checkableRooms = rooms.filter { it.type != RoomType.BALCONY && it.type != RoomType.PASSAGE }

        val frontCompoundY = solvedPlot.minY - FRONT_YARD_DEPTH_FT
        val placedGate = floor.objects.firstOrNull { it.type == CatalogObjectType.MAIN_GATE }

        // 1. Identify real Main Entrance door (explicit MAIN_ENTRANCE style or front-most door)
        val mainDoor = doors.firstOrNull { it.doorStyle == DoorStyle.MAIN_ENTRANCE }
            ?: doors.minByOrNull { it.yFt }

        val mainEntrancePos = if (mainDoor != null) {
            Point2D(mainDoor.xFt, mainDoor.yFt)
        } else {
            val living = rooms.firstOrNull { it.type == RoomType.LIVING_ROOM } ?: rooms.firstOrNull()
            if (living != null) Point2D(living.xFt + living.widthFt * 0.5f, living.yFt)
            else Point2D(solvedPlot.centerX, solvedPlot.minY + 4.5f)
        }

        val mainGatePos = if (placedGate != null) {
            Point2D(placedGate.xFt, placedGate.yFt)
        } else {
            Point2D(mainEntrancePos.x.coerceIn(solvedPlot.minX + 5f, solvedPlot.maxX - 5f), frontCompoundY)
        }
        val mainGateWidth = (placedGate?.widthFt ?: 10f).coerceIn(6f, (solvedPlot.widthSpanFt * 0.45f).coerceAtLeast(6f))

        // 2. Map every real door to the rooms whose perimeter walls it actually touches
        val roomDoorsMap = mutableMapOf<String, MutableList<OpeningItem>>()
        rooms.forEach { roomDoorsMap[it.id] = mutableListOf() }

        val adjacency = mutableMapOf<String, MutableList<DoorEdge>>()
        rooms.forEach { adjacency[it.id] = mutableListOf() }

        for (door in doors) {
            val touchingRooms = rooms.filter { room -> doorTouchesRoomWall(door, room) }
            for (r in touchingRooms) {
                roomDoorsMap[r.id]?.add(door)
            }
            for (i in touchingRooms.indices) {
                for (j in i + 1 until touchingRooms.size) {
                    val a = touchingRooms[i]
                    val b = touchingRooms[j]
                    val pt = Point2D(door.xFt, door.yFt)
                    adjacency[a.id]?.add(DoorEdge(b.id, pt, door.id))
                    adjacency[b.id]?.add(DoorEdge(a.id, pt, door.id))
                }
            }
        }

        // 3. Identify entry room (Living Room or whichever room touches the Main Entrance door)
        val entryRoom: RoomItem? = if (mainDoor != null) {
            rooms.filter { it.type != RoomType.BALCONY && doorTouchesRoomWall(mainDoor, it) }
                .minByOrNull { if (it.type == RoomType.LIVING_ROOM) 0 else 1 }
                ?: rooms.firstOrNull { it.type == RoomType.LIVING_ROOM }
                ?: checkableRooms.firstOrNull()
        } else {
            rooms.firstOrNull { it.type == RoomType.LIVING_ROOM } ?: checkableRooms.firstOrNull()
        }

        val issues = mutableListOf<LayoutValidationIssue>()
        if (mainDoor == null && floor.floorIndex == 0) {
            issues.add(
                LayoutValidationIssue(
                    code = "MISSING_MAIN_ENTRANCE",
                    severity = ValidationSeverity.ERROR,
                    messageEn = "No Main Entrance door found. Add a Main Entrance Door.",
                    messageHi = "मुख्य प्रवेश द्वार नहीं मिला। कृपया Main Entrance Door जोड़ें।",
                    locationFt = mainEntrancePos
                )
            )
        }

        // 4. Validate every checkable room has at least one usable door on its walls
        for (room in checkableRooms) {
            val attachedDoors = roomDoorsMap[room.id].orEmpty()
            if (attachedDoors.isEmpty()) {
                val rName = room.customName.ifBlank { room.type.name }
                issues.add(
                    LayoutValidationIssue(
                        code = "ROOM_NO_DOOR_${room.id}",
                        severity = ValidationSeverity.ERROR,
                        messageEn = "$rName has no door entrance on its walls.",
                        messageHi = "$rName में प्रवेश के लिए कोई दरवाज़ा नहीं है।",
                        locationFt = roomCenter(room)
                    )
                )
            }
        }

        // 5. BFS traversal from Entry Room across real doors only (never through walls)
        val roomById = rooms.associateBy { it.id }
        val prevRoom = mutableMapOf<String, Pair<String, Point2D>>() // roomId -> (parentRoomId, doorPoint)
        val reachableIds = mutableSetOf<String>()
        if (entryRoom != null) {
            val queue = ArrayDeque<String>()
            queue.add(entryRoom.id)
            reachableIds.add(entryRoom.id)
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                val curRoom = roomById[cur]
                // Prioritize non-bedroom transitions first so paths avoid walking through bedrooms when a passage exists
                val edges = adjacency[cur].orEmpty().sortedBy { e ->
                    val target = roomById[e.targetRoomId]
                    when (target?.type) {
                        RoomType.PASSAGE -> 0
                        RoomType.LIVING_ROOM -> 1
                        RoomType.DINING_ROOM -> 2
                        RoomType.BATHROOM, RoomType.TOILET, RoomType.KITCHEN, RoomType.UTILITY, RoomType.STORAGE -> 3
                        RoomType.BEDROOM -> 4
                        else -> 5
                    }
                }
                for (edge in edges) {
                    val target = roomById[edge.targetRoomId] ?: continue
                    if (target.type == RoomType.BALCONY) continue
                    // Do not route through a bedroom if the current room itself is a bedroom, unless no other path exists
                    if (curRoom?.type == RoomType.BEDROOM && target.type != RoomType.PASSAGE && target.type != RoomType.LIVING_ROOM) {
                        continue
                    }
                    if (edge.targetRoomId !in reachableIds) {
                        reachableIds.add(edge.targetRoomId)
                        prevRoom[edge.targetRoomId] = cur to edge.doorPoint
                        queue.add(edge.targetRoomId)
                    }
                }
            }

            // Second BFS pass allowing bedroom traversal ONLY to detect if Bath/Toilet is trapped behind a bedroom
            val reachableViaBedroom = reachableIds.toMutableSet()
            val queue2 = ArrayDeque<String>()
            reachableIds.forEach { queue2.add(it) }
            while (queue2.isNotEmpty()) {
                val cur = queue2.removeFirst()
                for (edge in adjacency[cur].orEmpty()) {
                    val target = roomById[edge.targetRoomId] ?: continue
                    if (target.type == RoomType.BALCONY) continue
                    if (edge.targetRoomId !in reachableViaBedroom) {
                        reachableViaBedroom.add(edge.targetRoomId)
                        queue2.add(edge.targetRoomId)
                    }
                }
            }

            for (room in checkableRooms) {
                val rName = room.customName.ifBlank { room.type.name }
                if (room.id !in reachableIds) {
                    if ((room.type == RoomType.BATHROOM || room.type == RoomType.TOILET) && room.id in reachableViaBedroom) {
                        issues.add(
                            LayoutValidationIssue(
                                code = "BATH_VIA_BEDROOM_${room.id}",
                                severity = ValidationSeverity.ERROR,
                                messageEn = "$rName is only reachable through a bedroom. Connect it to a passage.",
                                messageHi = "$rName तक केवल बेडरूम से होकर जाना पड़ता है। इसे पैसेज से जोड़ें।",
                                locationFt = roomCenter(room)
                            )
                        )
                    } else if (roomDoorsMap[room.id].orEmpty().isNotEmpty()) {
                        issues.add(
                            LayoutValidationIssue(
                                code = "ROOM_UNREACHABLE_${room.id}",
                                severity = ValidationSeverity.WARNING,
                                messageEn = "$rName is disconnected from the Main Entrance route.",
                                messageHi = "$rName मुख्य प्रवेश मार्ग से जुड़ा नहीं है।",
                                locationFt = roomCenter(room)
                            )
                        )
                    }
                }
            }
        }

        // 6. Validate Furniture / Object Clearance at Every Doorway (no blocked doorways!)
        val floorBlockingObjects = floor.objects.filter { obj ->
            obj.type.category != ComponentCategory.EXTERIOR &&
                obj.type != CatalogObjectType.CEILING_FAN &&
                obj.type != CatalogObjectType.LIGHT_FIXTURE &&
                obj.type != CatalogObjectType.AIR_CONDITIONER &&
                obj.type != CatalogObjectType.SWITCH_BOARD &&
                obj.type != CatalogObjectType.PLUG_SOCKET &&
                obj.type != CatalogObjectType.EXHAUST_FAN &&
                obj.type != CatalogObjectType.CHIMNEY &&
                obj.type != CatalogObjectType.WATER_TAP
        }
        for (door in doors) {
            val blocker = floorBlockingObjects.firstOrNull { obj -> objectBlocksPoint(obj, door.xFt, door.yFt, clearanceFt = 1.15f) }
            if (blocker != null) {
                issues.add(
                    LayoutValidationIssue(
                        code = "DOOR_BLOCKED_${door.id}",
                        severity = ValidationSeverity.WARNING,
                        messageEn = "${blocker.type.shortCode} is blocking a doorway.",
                        messageHi = "${blocker.type.shortCode} एक दरवाज़े का रास्ता रोक रहा है।",
                        locationFt = Point2D(door.xFt, door.yFt)
                    )
                )
            }
        }

        // 7. Build Colored Walking Routes strictly through real doorways
        val routes = mutableListOf<WalkingRoute>()
        if (floor.floorIndex == 0 && entryRoom != null) {
            val entryCenter = roomCenter(entryRoom)
            val porchPoint = Point2D(mainEntrancePos.x, solvedPlot.minY + 1.5f)
            val entryWaypoints = mutableListOf<Point2D>()
            entryWaypoints.add(Point2D(mainGatePos.x, mainGatePos.y - 1.2f))
            entryWaypoints.add(mainGatePos)
            if (abs(mainGatePos.x - porchPoint.x) > 0.6f) {
                entryWaypoints.add(Point2D(mainGatePos.x, (mainGatePos.y + porchPoint.y) * 0.5f))
                entryWaypoints.add(Point2D(porchPoint.x, (mainGatePos.y + porchPoint.y) * 0.5f))
            }
            entryWaypoints.add(porchPoint)
            entryWaypoints.add(mainEntrancePos)
            entryWaypoints.add(entryCenter)

            routes.add(
                WalkingRoute(
                    kind = WalkingRouteKind.MAIN_ENTRY,
                    destinationLabel = "MAIN ENTRANCE → ${entryRoom.customName.ifBlank { "Living Room" }}",
                    waypoints = entryWaypoints
                )
            )
        }

        if (entryRoom != null) {
            val destinations = checkableRooms.filter { it.id != entryRoom.id && it.id in reachableIds }
            for (dest in destinations) {
                val pts = buildRoomPathPoints(dest.id, entryRoom.id, prevRoom, roomById)
                if (pts.size >= 2) {
                    val kind = when (dest.type) {
                        RoomType.BEDROOM -> WalkingRouteKind.TO_BEDROOMS
                        RoomType.KITCHEN, RoomType.DINING_ROOM, RoomType.UTILITY -> WalkingRouteKind.TO_KITCHEN
                        RoomType.BATHROOM, RoomType.TOILET -> WalkingRouteKind.TO_BATH_TOILET
                        else -> WalkingRouteKind.MAIN_ENTRY
                    }
                    routes.add(
                        WalkingRoute(
                            kind = kind,
                            destinationLabel = dest.customName.ifBlank { dest.type.name },
                            waypoints = pts
                        )
                    )
                }
            }
        }

        val accessibleCount = checkableRooms.count { it.id in reachableIds }
        val hasErrors = issues.any { it.severity == ValidationSeverity.ERROR }

        return LayoutNavigationReport(
            isValid = !hasErrors && accessibleCount == checkableRooms.size,
            accessibleRoomsCount = accessibleCount,
            totalCheckableRooms = checkableRooms.size,
            mainGatePos = mainGatePos,
            mainGateWidthFt = mainGateWidth,
            frontCompoundYFt = frontCompoundY,
            mainEntrancePos = mainEntrancePos,
            mainEntranceDoorId = mainDoor?.id,
            routes = routes,
            issues = issues
        )
    }

    private fun buildRoomPathPoints(
        targetId: String,
        rootId: String,
        prevRoom: Map<String, Pair<String, Point2D>>,
        roomById: Map<String, RoomItem>
    ): List<Point2D> {
        val reversed = mutableListOf<Point2D>()
        var curId = targetId
        val targetRoom = roomById[curId] ?: return emptyList()
        reversed.add(roomCenter(targetRoom))

        var safety = 0
        while (curId != rootId && safety < 16) {
            safety++
            val parentPair = prevRoom[curId] ?: break
            val (parentId, doorPt) = parentPair
            reversed.add(doorPt)
            val parentRoom = roomById[parentId] ?: break
            // For a passage, route cleanly along its central spine aligned with the door!
            if (parentRoom.type == RoomType.PASSAGE) {
                val spineX = parentRoom.xFt + parentRoom.widthFt * 0.5f
                val clampedY = doorPt.y.coerceIn(parentRoom.yFt + 1.0f, parentRoom.yFt + parentRoom.lengthFt - 1.0f)
                reversed.add(Point2D(spineX, clampedY))
            } else {
                reversed.add(roomCenter(parentRoom))
            }
            curId = parentId
        }
        return reversed.asReversed().distinctConsecutive()
    }

    private fun List<Point2D>.distinctConsecutive(): List<Point2D> {
        if (isEmpty()) return emptyList()
        val out = mutableListOf(first())
        for (i in 1 until size) {
            val prev = out.last()
            val cur = this[i]
            if (hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()) > 0.35) {
                out.add(cur)
            }
        }
        return out
    }

    fun roomCenter(room: RoomItem): Point2D =
        Point2D(room.xFt + room.widthFt * 0.5f, room.yFt + room.lengthFt * 0.5f)

    fun doorTouchesRoomWall(door: OpeningItem, room: RoomItem): Boolean {
        val horiz = (door.rotationDeg % 180) == 0
        val minX = room.xFt
        val maxX = room.xFt + room.widthFt
        val minY = room.yFt
        val maxY = room.yFt + room.lengthFt
        val halfSpan = (door.widthFt * 0.35f).coerceAtLeast(0.5f)

        return if (horiz) {
            val nearFrontOrBack = abs(door.yFt - minY) <= DOOR_WALL_TOLERANCE_FT ||
                abs(door.yFt - maxY) <= DOOR_WALL_TOLERANCE_FT
            val overlapsX = (door.xFt + halfSpan) >= (minX - 0.3f) &&
                (door.xFt - halfSpan) <= (maxX + 0.3f)
            nearFrontOrBack && overlapsX
        } else {
            val nearLeftOrRight = abs(door.xFt - minX) <= DOOR_WALL_TOLERANCE_FT ||
                abs(door.xFt - maxX) <= DOOR_WALL_TOLERANCE_FT
            val overlapsY = (door.yFt + halfSpan) >= (minY - 0.3f) &&
                (door.yFt - halfSpan) <= (maxY + 0.3f)
            nearLeftOrRight && overlapsY
        }
    }

    private fun objectBlocksPoint(obj: CatalogObjectItem, px: Float, py: Float, clearanceFt: Float): Boolean {
        val rotated90 = (obj.rotationDeg % 180) != 0
        val halfW = (if (rotated90) obj.depthFt else obj.widthFt) * 0.5f + clearanceFt
        val halfD = (if (rotated90) obj.widthFt else obj.depthFt) * 0.5f + clearanceFt
        return abs(px - obj.xFt) < halfW && abs(py - obj.yFt) < halfD
    }
}
