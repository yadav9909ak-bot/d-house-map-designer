package com.example

import com.example.data.ProjectJsonCodec
import com.example.geometry.PlotGeometrySolver
import com.example.geometry.SmartLayoutGenerator
import com.example.model.BuildingStyle
import com.example.model.CameraPreset
import com.example.model.HouseProject
import com.example.model.IrregularConstraintType
import com.example.model.PlotShapeMode
import com.example.model.PlotSpec
import com.example.model.RoofStyle
import com.example.model.Viewer3DSettings
import com.example.render3d.CameraController
import com.example.render3d.HouseMeshBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HouseDesignerTests {

    @Test
    fun rectangularPlotComputesExactAreaAndPerimeter() {
        val spec = PlotSpec(
            shapeMode = PlotShapeMode.RECTANGULAR,
            frontFt = 30f,
            backFt = 30f,
            leftFt = 40f,
            rightFt = 40f
        )
        val solved = PlotGeometrySolver.solve(spec)
        assertTrue(solved.isValid)
        assertEquals(1200f, solved.areaSqFt, 0.2f)
        assertEquals(140f, solved.perimeterFt, 0.2f)
        assertEquals(50f, solved.diagonalAcFt, 0.2f)
        assertEquals(4, solved.vertices.size)
        solved.anglesDeg.forEach { angle ->
            assertEquals(90f, angle, 0.5f)
        }
    }

    @Test
    fun irregularQuadrilateralByDiagonalComputesValidGeometry() {
        val spec = PlotSpec(
            shapeMode = PlotShapeMode.IRREGULAR,
            frontFt = 32f,
            backFt = 26f,
            leftFt = 42f,
            rightFt = 38f,
            constraintType = IrregularConstraintType.DIAGONAL,
            diagonalAcFt = 48f
        )
        val solved = PlotGeometrySolver.solve(spec)
        assertTrue(solved.isValid)
        assertTrue(solved.areaSqFt > 900f && solved.areaSqFt < 1300f)
        assertEquals(138f, solved.perimeterFt, 0.5f)
        assertEquals(48f, solved.diagonalAcFt, 0.5f)
    }

    @Test
    fun irregularQuadrilateralByCornerAngleComputesValidGeometry() {
        val spec = PlotSpec(
            shapeMode = PlotShapeMode.IRREGULAR,
            frontFt = 35f,
            backFt = 30f,
            leftFt = 40f,
            rightFt = 42f,
            constraintType = IrregularConstraintType.CORNER_ANGLE,
            cornerAngleADeg = 82f
        )
        val solved = PlotGeometrySolver.solve(spec)
        assertTrue(solved.isValid)
        assertEquals(82f, solved.anglesDeg[0], 1.0f)
        assertTrue(solved.areaSqFt > 1000f)
    }

    @Test
    fun invalidMeasurementsReturnValidationErrors() {
        // Impossible diagonal exceeding triangle inequality
        val badDiag = PlotSpec(
            shapeMode = PlotShapeMode.IRREGULAR,
            frontFt = 30f,
            backFt = 30f,
            leftFt = 40f,
            rightFt = 40f,
            constraintType = IrregularConstraintType.DIAGONAL,
            diagonalAcFt = 95f
        )
        val solvedBad = PlotGeometrySolver.solve(badDiag)
        assertFalse(solvedBad.isValid)
        assertTrue(solvedBad.errors.isNotEmpty())

        // Negative / too small side
        val tooSmall = PlotSpec(frontFt = 2f, leftFt = 40f)
        val solvedSmall = PlotGeometrySolver.solve(tooSmall)
        assertFalse(solvedSmall.isValid)
        assertTrue(solvedSmall.errors.any { it.code == "INVALID_FRONT" })
    }

    @Test
    fun meshBuilderGenerates3DGeometryAndRespectsRoofToggle() {
        val plot = PlotSpec(PlotShapeMode.RECTANGULAR, 30f, 30f, 40f, 40f)
        val solved = PlotGeometrySolver.solve(plot)
        val project = HouseProject(
            name = "Test Villa",
            plot = plot,
            style = BuildingStyle(wallHeightFt = 10f, wallThicknessInches = 9f, roofStyle = RoofStyle.GABLE_SLOPED),
            floors = listOf(
                SmartLayoutGenerator.generateDefaultFloor(0, plot, solved),
                SmartLayoutGenerator.generateDefaultFloor(1, plot, solved)
            )
        )
        val withRoof = HouseMeshBuilder.build(project, solved, Viewer3DSettings(showRoof = true), 0)
        val withoutRoof = HouseMeshBuilder.build(project, solved, Viewer3DSettings(showRoof = false), 0)

        assertTrue(withRoof.triangleVertexCount > 500)
        assertTrue(withRoof.triangleVertexCount > withoutRoof.triangleVertexCount)
        assertTrue(withRoof.totalHeightFt > withoutRoof.totalHeightFt)
    }

    @Test
    fun cameraControllerSupportsOrbitZoomVerticalAndFirstPerson() {
        val cam = CameraController()
        cam.updateModelBounds(40f, 22f)

        val initialYaw = cam.yawDeg
        cam.onDragRotate(deltaX = 50f, deltaY = 10f)
        assertTrue(cam.yawDeg != initialYaw)

        val distBefore = cam.distanceFt
        cam.zoomByStep(zoomIn = true)
        assertTrue(cam.distanceFt < distBefore)

        val yBefore = cam.targetY
        cam.moveVertical(3f)
        assertEquals(yBefore + 3f, cam.targetY, 0.01f)

        cam.applyPreset(CameraPreset.FIRST_PERSON, activeFloorBaseY = 1.8f, interiorStartX = 0f, interiorStartZ = 0f)
        assertTrue(cam.isFirstPerson)
        val fpZBefore = cam.fpZ
        cam.walkFirstPerson(forward = 4f, strafe = 0f)
        assertTrue(cam.fpZ != fpZBefore)
    }

    @Test
    fun projectJsonCodecRoundTripsAllFields() {
        val plot = PlotSpec(PlotShapeMode.IRREGULAR, 32f, 28f, 40f, 38f, IrregularConstraintType.DIAGONAL, 47.5f, 85f)
        val floor0 = SmartLayoutGenerator.generateDefaultFloor(0, plot)
        val floor1 = SmartLayoutGenerator.generateDefaultFloor(1, plot)
        val original = HouseProject(
            id = 42L,
            name = "Shree Ram Niwas",
            plot = plot,
            style = BuildingStyle(wallHeightFt = 11f, wallThicknessInches = 12f, roofStyle = RoofStyle.TERRACE_RAILING),
            floors = listOf(floor0, floor1)
        )

        val encoded = ProjectJsonCodec.encode(original)
        val decoded = ProjectJsonCodec.decode(42L, encoded)

        assertEquals(original.name, decoded.name)
        assertEquals(original.plot.frontFt, decoded.plot.frontFt, 0.01f)
        assertEquals(original.plot.diagonalAcFt, decoded.plot.diagonalAcFt, 0.01f)
        assertEquals(original.style.wallHeightFt, decoded.style.wallHeightFt, 0.01f)
        assertEquals(original.style.roofStyle, decoded.style.roofStyle)
        assertEquals(2, decoded.floors.size)
        assertEquals(floor0.rooms.size, decoded.floors[0].rooms.size)
        assertEquals(floor0.openings.size, decoded.floors[0].openings.size)
        assertEquals(floor0.stairs.size, decoded.floors[0].stairs.size)
    }

    @Test
    fun irregularAnglesSumTo360AndSuggestedDiagonalIsValid() {
        val suggested = PlotGeometrySolver.suggestedDiagonalFt(36f, 24f, 44f, 38f)
        val spec = PlotSpec(
            shapeMode = PlotShapeMode.IRREGULAR,
            frontFt = 36f,
            backFt = 24f,
            leftFt = 44f,
            rightFt = 38f,
            constraintType = IrregularConstraintType.DIAGONAL,
            diagonalAcFt = suggested
        )
        val solved = PlotGeometrySolver.solve(spec)
        assertTrue(solved.isValid)
        val angleSum = solved.anglesDeg.sum()
        assertEquals(360f, angleSum, 0.8f)

        val plot3D = HouseMeshBuilder.buildPlotOnly3D(HouseProject(plot = spec), solved)
        assertTrue(plot3D.triangleVertexCount > 100)
        assertTrue(plot3D.lineVertexCount > 20)
    }

    @Test
    fun editingBackSideOrDiagonalAutomaticallySwitchesToIrregularAndUpdates3D() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.ui.viewmodel.HouseDesignerViewModel(app)

        vm.updatePlotSides(frontFt = 35f, leftFt = 45f)
        assertEquals(PlotShapeMode.RECTANGULAR, vm.uiState.value.project.plot.shapeMode)
        assertEquals(1575f, vm.uiState.value.solvedPlot.areaSqFt, 0.5f)

        // Directly edit Back side to differ from Front -> auto-switches to IRREGULAR with valid diagonal
        vm.updatePlotSides(backFt = 28f)
        val afterBack = vm.uiState.value
        assertEquals(PlotShapeMode.IRREGULAR, afterBack.project.plot.shapeMode)
        assertTrue(afterBack.solvedPlot.isValid)
        assertEquals(28f, afterBack.project.plot.backFt, 0.01f)
        assertTrue(afterBack.plotPreviewMeshData.triangleVertexCount > 100)

        // Generate 3D House switches to 3D View with fitted rooms & updated 3D mesh
        vm.generate3DHouse()
        assertEquals(com.example.ui.viewmodel.AppTab.VIEW_3D, vm.uiState.value.activeTab)
        assertTrue(vm.uiState.value.meshData.triangleVertexCount > 500)
    }

    @Test
    fun allConstructionComponentsGenerateReal3DGeometry() {
        val plot = PlotSpec(PlotShapeMode.RECTANGULAR, 40f, 40f, 50f, 50f)
        val solved = PlotGeometrySolver.solve(plot)

        val doorsAndWindows = mutableListOf<com.example.model.OpeningItem>()
        com.example.model.DoorStyle.entries.forEachIndexed { idx, style ->
            val mat = com.example.model.DoorMaterial.entries[idx % com.example.model.DoorMaterial.entries.size]
            doorsAndWindows += com.example.model.OpeningItem(
                id = "d_$idx",
                type = com.example.model.OpeningType.DOOR,
                xFt = 5f + idx * 5f,
                yFt = 0f,
                widthFt = style.defaultWidthFt,
                heightFt = style.defaultHeightFt,
                rotationDeg = 0,
                doorStyle = style,
                doorMaterial = mat
            )
        }
        com.example.model.WindowStyle.entries.forEachIndexed { idx, wStyle ->
            doorsAndWindows += com.example.model.OpeningItem(
                id = "w_$idx",
                type = com.example.model.OpeningType.WINDOW,
                xFt = 6f + idx * 9f,
                yFt = 50f,
                widthFt = wStyle.defaultWidthFt,
                heightFt = wStyle.defaultHeightFt,
                sillHeightFt = wStyle.defaultSillFt,
                rotationDeg = 0,
                windowStyle = wStyle
            )
        }

        val stairs = com.example.model.StairStyle.entries.mapIndexed { idx, sStyle ->
            com.example.model.StairItem(
                id = "s_$idx",
                xFt = 4f + idx * 8f,
                yFt = 10f,
                widthFt = sStyle.defaultWidthFt,
                lengthFt = sStyle.defaultLengthFt,
                style = sStyle,
                hasHandrails = true
            )
        }

        val allObjects = com.example.model.CatalogObjectType.entries.mapIndexed { idx, objType ->
            val col = idx % 6
            val row = idx / 6
            com.example.model.CatalogObjectItem(
                id = "obj_$idx",
                type = objType,
                xFt = 4f + col * 6f,
                yFt = 14f + row * 6f,
                widthFt = objType.defaultWidthFt,
                depthFt = objType.defaultDepthFt,
                heightFt = objType.defaultHeightFt,
                elevationFt = objType.defaultElevationFt,
                rotationDeg = (idx * 90) % 360
            )
        }

        val floor = com.example.model.FloorPlanData(
            floorIndex = 0,
            rooms = SmartLayoutGenerator.generateDefaultFloor(0, plot, solved).rooms,
            openings = doorsAndWindows,
            stairs = stairs,
            objects = allObjects
        )

        val project = HouseProject(
            name = "Full Library Mansion",
            plot = plot,
            style = BuildingStyle(
                wallMaterial = com.example.model.WallMaterial.BRICK_FINISH,
                floorMaterial = com.example.model.FloorMaterial.ITALIAN_MARBLE,
                ceilingStyle = com.example.model.CeilingStyle.COFFERED_POP
            ),
            floors = listOf(floor)
        )

        val closedMesh = HouseMeshBuilder.build(project, solved, Viewer3DSettings(), 0, doorOpenAnimProgress = 0f)
        val openMesh = HouseMeshBuilder.build(project, solved, Viewer3DSettings(), 0, doorOpenAnimProgress = 1f)

        assertTrue("Full library mesh should contain rich 3D geometry", closedMesh.triangleVertexCount > 4000)
        assertEquals(closedMesh.triangleVertexCount, openMesh.triangleVertexCount)
        assertFalse(
            "Door open/close animation must displace 3D door leaf vertices",
            closedMesh.triangleVertices.contentEquals(openMesh.triangleVertices)
        )
    }

    @Test
    fun wallSnapperSnapsNearWallComponentsAndAlignsRotation() {
        val plot = PlotSpec(PlotShapeMode.RECTANGULAR, 30f, 30f, 40f, 40f)
        val solved = PlotGeometrySolver.solve(plot)
        val floor = SmartLayoutGenerator.generateDefaultFloor(0, plot, solved)

        // Place a door 0.35ft away from the front plot wall (y = 0)
        val snappedExterior = com.example.geometry.WallSnapper.snapToNearestWall(
            xFt = 12f,
            yFt = 0.35f,
            currentRotationDeg = 90,
            solvedPlot = solved,
            floor = floor,
            thresholdFt = 2.0f,
            inwardOffsetFt = 0f
        )
        assertTrue(snappedExterior.snapped)
        assertEquals(0f, snappedExterior.yFt, 0.05f)
        assertEquals(0, snappedExterior.rotationDeg)

        // Place a door 0.3ft away from the interior porch wall (y = 1.0)
        val snappedRoom = com.example.geometry.WallSnapper.snapToNearestWall(
            xFt = 8f,
            yFt = 1.3f,
            currentRotationDeg = 90,
            solvedPlot = solved,
            floor = floor,
            thresholdFt = 2.0f,
            inwardOffsetFt = 0f
        )
        assertTrue(snappedRoom.snapped)
        assertEquals(1.0f, snappedRoom.yFt, 0.05f)
        assertEquals(0, snappedRoom.rotationDeg)
    }

    @Test
    fun codecRoundTripsConstructionLibraryAndMaterials() {
        val plot = PlotSpec(PlotShapeMode.RECTANGULAR, 30f, 30f, 40f, 40f)
        val floor = com.example.model.FloorPlanData(
            floorIndex = 0,
            rooms = SmartLayoutGenerator.generateDefaultFloor(0, plot).rooms,
            openings = listOf(
                com.example.model.OpeningItem(
                    id = "d_main",
                    type = com.example.model.OpeningType.DOOR,
                    xFt = 15f,
                    yFt = 0f,
                    widthFt = 5.5f,
                    heightFt = 8f,
                    doorStyle = com.example.model.DoorStyle.DOUBLE_DOOR,
                    doorMaterial = com.example.model.DoorMaterial.GLASS,
                    isOpen = true
                ),
                com.example.model.OpeningItem(
                    id = "w_vent",
                    type = com.example.model.OpeningType.WINDOW,
                    xFt = 0f,
                    yFt = 12f,
                    widthFt = 2.5f,
                    heightFt = 1.5f,
                    sillHeightFt = 6.5f,
                    rotationDeg = 90,
                    windowStyle = com.example.model.WindowStyle.VENTILATION_WINDOW
                )
            ),
            stairs = listOf(
                com.example.model.StairItem(
                    id = "st_spiral",
                    xFt = 12f,
                    yFt = 12f,
                    widthFt = 5.5f,
                    lengthFt = 5.5f,
                    style = com.example.model.StairStyle.SPIRAL,
                    hasHandrails = true
                )
            ),
            objects = listOf(
                com.example.model.CatalogObjectItem(
                    id = "obj_bed",
                    type = com.example.model.CatalogObjectType.BED,
                    xFt = 8f,
                    yFt = 25f,
                    widthFt = 6.5f,
                    depthFt = 7f,
                    heightFt = 3.2f,
                    rotationDeg = 90
                ),
                com.example.model.CatalogObjectItem(
                    id = "obj_ac",
                    type = com.example.model.CatalogObjectType.AIR_CONDITIONER,
                    xFt = 15f,
                    yFt = 2f,
                    elevationFt = 7.6f
                )
            )
        )

        val original = HouseProject(
            id = 99L,
            name = "Modern Duplex",
            plot = plot,
            style = BuildingStyle(
                wallMaterial = com.example.model.WallMaterial.STONE_CLADDING,
                floorMaterial = com.example.model.FloorMaterial.HARDWOOD_OAK,
                ceilingStyle = com.example.model.CeilingStyle.WOODEN_BEAMS
            ),
            floors = listOf(floor)
        )

        val decoded = ProjectJsonCodec.decode(99L, ProjectJsonCodec.encode(original))
        assertEquals(com.example.model.WallMaterial.STONE_CLADDING, decoded.style.wallMaterial)
        assertEquals(com.example.model.FloorMaterial.HARDWOOD_OAK, decoded.style.floorMaterial)
        assertEquals(com.example.model.CeilingStyle.WOODEN_BEAMS, decoded.style.ceilingStyle)

        val dFloor = decoded.floors.first()
        assertEquals(com.example.model.DoorStyle.DOUBLE_DOOR, dFloor.openings[0].doorStyle)
        assertEquals(com.example.model.DoorMaterial.GLASS, dFloor.openings[0].doorMaterial)
        assertTrue(dFloor.openings[0].isOpen)
        assertEquals(com.example.model.WindowStyle.VENTILATION_WINDOW, dFloor.openings[1].windowStyle)
        assertEquals(com.example.model.StairStyle.SPIRAL, dFloor.stairs[0].style)
        assertEquals(2, dFloor.objects.size)
        assertEquals(com.example.model.CatalogObjectType.BED, dFloor.objects[0].type)
        assertEquals(90, dFloor.objects[0].rotationDeg)
        assertEquals(7.6f, dFloor.objects[1].elevationFt, 0.01f)
    }

    @Test
    fun viewModelComponentLibraryCrudUpdatesStateAnd3D() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.ui.viewmodel.HouseDesignerViewModel(app)

        val initialObjCount = vm.uiState.value.activeFloor.objects.size
        vm.addCatalogObject(com.example.model.CatalogObjectType.SOFA)
        assertEquals(initialObjCount + 1, vm.uiState.value.activeFloor.objects.size)

        val addedObj = vm.uiState.value.activeFloor.objects.last()
        vm.rotateCatalogObject(addedObj.id)
        assertEquals(90, vm.uiState.value.activeFloor.objects.last().rotationDeg)

        vm.resizeCatalogObject(addedObj.id, widthFt = 8f, depthFt = 3.5f, heightFt = 3.2f)
        val resized = vm.uiState.value.activeFloor.objects.last()
        assertEquals(8f, resized.widthFt, 0.01f)
        assertEquals(3.5f, resized.depthFt, 0.01f)

        vm.deleteCatalogObject(addedObj.id)
        assertEquals(initialObjCount, vm.uiState.value.activeFloor.objects.size)

        val initialOpenings = vm.uiState.value.activeFloor.openings.size
        vm.addDoor(com.example.model.DoorStyle.SLIDING_DOOR, com.example.model.DoorMaterial.METAL)
        vm.addWindow(com.example.model.WindowStyle.SLIDING_WINDOW)
        assertEquals(initialOpenings + 2, vm.uiState.value.activeFloor.openings.size)

        val initialStairs = vm.uiState.value.activeFloor.stairs.size
        vm.addStair(com.example.model.StairStyle.L_SHAPED)
        assertEquals(initialStairs + 1, vm.uiState.value.activeFloor.stairs.size)

        vm.updateWallMaterial(com.example.model.WallMaterial.BRICK_FINISH)
        vm.updateFloorMaterial(com.example.model.FloorMaterial.POLISHED_GRANITE)
        vm.updateCeilingStyle(com.example.model.CeilingStyle.COFFERED_POP)
        assertEquals(com.example.model.WallMaterial.BRICK_FINISH, vm.uiState.value.project.style.wallMaterial)
        assertEquals(com.example.model.FloorMaterial.POLISHED_GRANITE, vm.uiState.value.project.style.floorMaterial)
        assertEquals(com.example.model.CeilingStyle.COFFERED_POP, vm.uiState.value.project.style.ceilingStyle)
    }

    @Test
    fun defaultWalkableLayoutsPassAllNavigationAndAccessibilityChecks() {
        val plot = PlotSpec(PlotShapeMode.RECTANGULAR, 30f, 30f, 40f, 40f)
        val solved = PlotGeometrySolver.solve(plot)

        // Ground floor: Main Gate -> Main Entrance -> Living Hall -> Passage -> Bedrooms, Kitchen, Bathroom, Toilet
        val groundFloor = SmartLayoutGenerator.generateDefaultFloor(0, plot, solved)
        val groundReport = com.example.geometry.LayoutNavigationEngine.analyze(groundFloor, solved)
        assertTrue("Ground floor should pass navigation validation: ${groundReport.issues}", groundReport.isValid)
        assertTrue("Ground floor should have zero validation issues: ${groundReport.issues}", groundReport.issues.isEmpty())
        assertEquals(groundReport.totalCheckableRooms, groundReport.accessibleRoomsCount)
        assertTrue(groundReport.routes.any { it.kind == com.example.geometry.WalkingRouteKind.MAIN_ENTRY })
        assertTrue(groundReport.routes.any { it.kind == com.example.geometry.WalkingRouteKind.TO_BEDROOMS })
        assertTrue(groundReport.routes.any { it.kind == com.example.geometry.WalkingRouteKind.TO_KITCHEN })
        assertTrue(groundReport.routes.any { it.kind == com.example.geometry.WalkingRouteKind.TO_BATH_TOILET })
        assertTrue(groundFloor.rooms.any { it.type == com.example.model.RoomType.BATHROOM })
        assertTrue(groundFloor.rooms.any { it.type == com.example.model.RoomType.TOILET })

        // First floor also passes validation with zero issues
        val firstFloor = SmartLayoutGenerator.generateDefaultFloor(1, plot, solved)
        val firstReport = com.example.geometry.LayoutNavigationEngine.analyze(firstFloor, solved)
        assertTrue("First floor should pass navigation validation: ${firstReport.issues}", firstReport.isValid)
        assertTrue("First floor should have zero validation issues: ${firstReport.issues}", firstReport.issues.isEmpty())
    }

    @Test
    fun navigationEngineDetectsDoorlessRoomsBathroomViaBedroomAndBlockedDoorways() {
        val plot = PlotSpec(PlotShapeMode.RECTANGULAR, 30f, 30f, 40f, 40f)
        val solved = PlotGeometrySolver.solve(plot)

        val living = com.example.model.RoomItem(
            id = "r_living", type = com.example.model.RoomType.LIVING_ROOM, customName = "Living",
            xFt = 2f, yFt = 2f, widthFt = 14f, lengthFt = 14f
        )
        val bedroom = com.example.model.RoomItem(
            id = "r_bed", type = com.example.model.RoomType.BEDROOM, customName = "Bedroom 1",
            xFt = 2f, yFt = 16f, widthFt = 14f, lengthFt = 14f
        )
        val trappedToilet = com.example.model.RoomItem(
            id = "r_toilet", type = com.example.model.RoomType.TOILET, customName = "Toilet",
            xFt = 16f, yFt = 16f, widthFt = 8f, lengthFt = 8f
        )
        val doorlessKitchen = com.example.model.RoomItem(
            id = "r_kitchen", type = com.example.model.RoomType.KITCHEN, customName = "Kitchen",
            xFt = 16f, yFt = 2f, widthFt = 10f, lengthFt = 10f
        )

        val mainDoor = com.example.model.OpeningItem(
            id = "d_main", type = com.example.model.OpeningType.DOOR,
            xFt = 9f, yFt = 2f, widthFt = 4f, heightFt = 7.5f, rotationDeg = 0,
            doorStyle = com.example.model.DoorStyle.MAIN_ENTRANCE
        )
        val bedDoor = com.example.model.OpeningItem(
            id = "d_bed", type = com.example.model.OpeningType.DOOR,
            xFt = 9f, yFt = 16f, widthFt = 3.2f, heightFt = 7f, rotationDeg = 0,
            doorStyle = com.example.model.DoorStyle.BEDROOM
        )
        // Toilet door opens ONLY into Bedroom (no passage!)
        val toiletDoor = com.example.model.OpeningItem(
            id = "d_toilet", type = com.example.model.OpeningType.DOOR,
            xFt = 16f, yFt = 20f, widthFt = 2.6f, heightFt = 7f, rotationDeg = 90,
            doorStyle = com.example.model.DoorStyle.BATHROOM
        )
        // Sofa placed right on top of the Bedroom doorway!
        val blockingSofa = com.example.model.CatalogObjectItem(
            id = "obj_block", type = com.example.model.CatalogObjectType.SOFA,
            xFt = 9f, yFt = 16.2f, widthFt = 6f, depthFt = 3f, heightFt = 3f
        )

        val brokenFloor = com.example.model.FloorPlanData(
            floorIndex = 0,
            rooms = listOf(living, bedroom, trappedToilet, doorlessKitchen),
            openings = listOf(mainDoor, bedDoor, toiletDoor),
            objects = listOf(blockingSofa)
        )

        val report = com.example.geometry.LayoutNavigationEngine.analyze(brokenFloor, solved)
        assertFalse(report.isValid)
        assertTrue("Must flag doorless kitchen", report.issues.any { it.code == "ROOM_NO_DOOR_r_kitchen" })
        assertTrue("Must flag toilet reachable only via bedroom", report.issues.any { it.code == "BATH_VIA_BEDROOM_r_toilet" })
        assertTrue("Must flag furniture blocking bedroom doorway", report.issues.any { it.code == "DOOR_BLOCKED_d_bed" })
    }

    @Test
    fun meshBuilderSupportsCutawayTransparentWallsAndWalkingRoutes() {
        val plot = PlotSpec(PlotShapeMode.RECTANGULAR, 30f, 30f, 40f, 40f)
        val solved = PlotGeometrySolver.solve(plot)
        val project = HouseProject(
            name = "Walkable Duplex",
            plot = plot,
            floors = listOf(SmartLayoutGenerator.generateDefaultFloor(0, plot, solved))
        )

        val normalMesh = HouseMeshBuilder.build(
            project, solved,
            Viewer3DSettings(showRoof = true, showWalkingRoutes = true, cutawayMode = false, transparentWalls = false),
            0
        )
        val cutawayMesh = HouseMeshBuilder.build(
            project, solved,
            Viewer3DSettings(showRoof = true, showWalkingRoutes = true, highlightRoutes = true, cutawayMode = true),
            0
        )
        val transparentMesh = HouseMeshBuilder.build(
            project, solved,
            Viewer3DSettings(showRoof = true, showWalkingRoutes = true, transparentWalls = true),
            0
        )

        assertTrue(normalMesh.triangleVertexCount > 800)
        assertTrue(cutawayMesh.triangleVertexCount > 800)
        assertTrue(transparentMesh.triangleVertexCount > 800)
        assertFalse(normalMesh.triangleVertices.contentEquals(cutawayMesh.triangleVertices))
        assertFalse(normalMesh.triangleVertices.contentEquals(transparentMesh.triangleVertices))
    }

    @Test
    fun smartSpacePlannerScalesBedroomsAcrossPlotSizesAndPassesAllNavigationChecks() {
        val cases = listOf(
            // (PlotSpec, expectedBedrooms, requireStore)
            Triple(PlotSpec(PlotShapeMode.RECTANGULAR, 20f, 20f, 30f, 30f, diagonalAcFt = 36.1f), 1, false),
            Triple(PlotSpec(PlotShapeMode.RECTANGULAR, 30f, 30f, 40f, 40f, diagonalAcFt = 50f), 2, true),
            Triple(PlotSpec(PlotShapeMode.RECTANGULAR, 35f, 35f, 50f, 50f, diagonalAcFt = 61f), 3, true),
            Triple(PlotSpec(PlotShapeMode.RECTANGULAR, 48f, 48f, 32f, 32f, diagonalAcFt = 57.7f), 3, false),
            Triple(PlotSpec(PlotShapeMode.RECTANGULAR, 40f, 40f, 60f, 60f, diagonalAcFt = 72.1f), 4, true),
            Triple(PlotSpec(PlotShapeMode.RECTANGULAR, 50f, 50f, 70f, 70f, diagonalAcFt = 86f), 5, true),
            Triple(
                PlotSpec(
                    shapeMode = PlotShapeMode.IRREGULAR,
                    frontFt = 32f, backFt = 26f, leftFt = 42f, rightFt = 38f,
                    constraintType = IrregularConstraintType.DIAGONAL, diagonalAcFt = 47f
                ),
                2,
                false
            )
        )

        cases.forEach { (plot, expectedBeds, requireStore) ->
            val solved = PlotGeometrySolver.solve(plot)
            assertTrue("Plot should be valid: $plot", solved.isValid)

            val plan = com.example.geometry.SmartSpacePlanner.planFloor(
                floorIndex = 0,
                plot = plot,
                solved = solved,
                wallThicknessInches = 9f
            )
            val floor = plan.floor
            val report = plan.report

            assertEquals("Expected $expectedBeds BHK for ${plot.frontFt}x${plot.leftFt}", expectedBeds, report.bedroomCount)
            assertTrue("Must have Living Room", floor.rooms.any { it.type == com.example.model.RoomType.LIVING_ROOM })
            assertTrue("Must have Separate Dining Room", floor.rooms.any { it.type == com.example.model.RoomType.DINING_ROOM })
            assertTrue("Must have Kitchen", floor.rooms.any { it.type == com.example.model.RoomType.KITCHEN })
            assertTrue("Must have Bathroom", floor.rooms.any { it.type == com.example.model.RoomType.BATHROOM })
            assertTrue("Must have Separate Toilet", floor.rooms.any { it.type == com.example.model.RoomType.TOILET })
            assertTrue("Must have Utility & Wash", floor.rooms.any { it.type == com.example.model.RoomType.UTILITY })
            assertTrue("Must have Walking Passage", floor.rooms.any { it.type == com.example.model.RoomType.PASSAGE })
            assertTrue("Must have Front Porch", floor.rooms.any { it.type == com.example.model.RoomType.BALCONY })
            if (requireStore) {
                assertTrue("Should include Store Room for ${plot.frontFt}x${plot.leftFt}", report.hasStorageRoom)
            }
            assertTrue("Dining room must have Dining Table", floor.objects.any { it.type == com.example.model.CatalogObjectType.DINING_TABLE })
            assertTrue("Dining room must have Chairs", floor.objects.any { it.type == com.example.model.CatalogObjectType.CHAIR })

            // Never create impossibly small bedrooms
            floor.rooms.filter { it.type == com.example.model.RoomType.BEDROOM }.forEach { bed ->
                assertTrue("Bedroom width too small (${bed.widthFt}ft) in ${plot.frontFt}x${plot.leftFt}", bed.widthFt >= 8.5f)
                assertTrue("Bedroom length too small (${bed.lengthFt}ft) in ${plot.frontFt}x${plot.leftFt}", bed.lengthFt >= 8.5f)
                assertTrue("Bedroom area too small (${bed.areaSqFt} sq.ft)", bed.areaSqFt >= 85f)
            }

            // Area calculator math checks
            assertEquals(report.totalPlotAreaSqFt, report.builtUpAreaSqFt + report.remainingOpenAreaSqFt, 1.0f)
            assertTrue(report.wallAllowanceSqFt > 20f)
            assertTrue(report.netCarpetAreaSqFt > 0f && report.netCarpetAreaSqFt < report.builtUpAreaSqFt)
            assertTrue(report.capacityExplanationEn.isNotBlank())
            assertTrue(report.capacityExplanationHi.isNotBlank())

            // Navigation & doorway clearance check: ZERO issues!
            val nav = com.example.geometry.LayoutNavigationEngine.analyze(floor, solved)
            assertTrue(
                "Plot ${plot.frontFt}x${plot.leftFt} failed navigation validation: ${nav.issues}",
                nav.isValid && nav.issues.isEmpty()
            )
        }
    }

    @Test
    fun viewModelAutoPlansOnPlotResizeAndSupportsRegenerateAndMirror() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.ui.viewmodel.HouseDesignerViewModel(app)

        // Default 30x40 -> 2 BHK
        vm.updatePlotSides(frontFt = 30f, leftFt = 40f)
        assertEquals(2, vm.uiState.value.spacePlanReport.bedroomCount)
        assertTrue(vm.uiState.value.navigationReport.isValid)

        // Resize to 40x60 -> automatically upgrades to 4 BHK without asking user for room count!
        vm.updatePlotSides(frontFt = 40f, leftFt = 60f)
        val largeState = vm.uiState.value
        assertEquals(4, largeState.spacePlanReport.bedroomCount)
        assertTrue(largeState.spacePlanReport.hasStorageRoom)
        assertTrue(largeState.spacePlanReport.hasUtilityArea)
        assertTrue(largeState.navigationReport.isValid)
        assertTrue(largeState.meshData.triangleVertexCount > 1000)

        // Flip orientation keeps plan valid and mirrored
        vm.regenerateSmartSpacePlan(flipOrientation = true)
        assertTrue(vm.uiState.value.layoutMirrored)
        assertTrue(vm.uiState.value.navigationReport.isValid)
    }
}



