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
}

