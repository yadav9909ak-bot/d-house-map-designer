package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HouseDatabase
import com.example.data.HouseProjectRepository
import com.example.geometry.LayoutNavigationEngine
import com.example.geometry.LayoutNavigationReport
import com.example.geometry.PlotGeometrySolver
import com.example.geometry.SmartLayoutGenerator
import com.example.geometry.SmartSpacePlanner
import com.example.geometry.SpacePlanReport
import com.example.geometry.WallSnapper
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.BuildingStyle
import com.example.model.CameraPreset
import com.example.model.CatalogObjectItem
import com.example.model.CatalogObjectType
import com.example.model.CeilingStyle
import com.example.model.ComponentCategory
import com.example.model.DoorMaterial
import com.example.model.DoorStyle
import com.example.model.FloorMaterial
import com.example.model.FloorPlanData
import com.example.model.HouseProject
import com.example.model.IrregularConstraintType
import com.example.model.OpeningItem
import com.example.model.OpeningType
import com.example.model.PlotShapeMode
import com.example.model.PlotSpec
import com.example.model.RoofStyle
import com.example.model.RoomItem
import com.example.model.RoomType
import com.example.model.SolvedPlotGeometry
import com.example.model.StairItem
import com.example.model.StairStyle
import com.example.model.Viewer3DSettings
import com.example.model.WallMaterial
import com.example.model.WindowStyle
import com.example.render3d.CameraController
import com.example.render3d.HouseMeshBuilder
import com.example.render3d.HouseMeshData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.round

enum class AppTab { PLOT, PLAN_2D, VIEW_3D, PROJECTS }

sealed class SelectedPlanElement {
    data class Room(val id: String) : SelectedPlanElement()
    data class Opening(val id: String) : SelectedPlanElement()
    data class Stair(val id: String) : SelectedPlanElement()
    data class CatalogObject(val id: String) : SelectedPlanElement()
}

data class HouseDesignerUiState(
    val activeTab: AppTab = AppTab.PLOT,
    val language: AppLanguage = AppLanguage.EN,
    val project: HouseProject = HouseProject(),
    val solvedPlot: SolvedPlotGeometry = PlotGeometrySolver.solve(PlotSpec()),
    val meshData: HouseMeshData = HouseMeshData.EMPTY,
    val plotPreviewMeshData: HouseMeshData = HouseMeshData.EMPTY,
    val navigationReport: LayoutNavigationReport = LayoutNavigationReport.EMPTY,
    val spacePlanReport: SpacePlanReport = SpacePlanReport.EMPTY,
    val layoutMirrored: Boolean = false,
    val is3DReady: Boolean = false,
    val activeFloorIndex: Int = 0,
    val selectedElement: SelectedPlanElement? = null,
    val snapToWallsEnabled: Boolean = true,
    val doorAnimProgress: Float = 0f,
    val viewerSettings: Viewer3DSettings = Viewer3DSettings(),
    val snackbarMessage: String? = null,
    val isLoadingInitial: Boolean = true,
    val errorMessage: String? = null,
    val fatalError: String? = null
) {
    val activeFloor: FloorPlanData
        get() = project.floors.firstOrNull { it.floorIndex == activeFloorIndex }
            ?: project.floors.firstOrNull()
            ?: FloorPlanData(0)
}

class HouseDesignerViewModel(application: Application) : AndroidViewModel(application) {

    private var storageInitError: String? = null
    private val repository: HouseProjectRepository? = try {
        HouseProjectRepository(HouseDatabase.getInstance(application).projectDao())
    } catch (t: Throwable) {
        storageInitError = t.message ?: "Local project database unavailable"
        null
    }

    val cameraController = CameraController()
    val plotPreviewCamera = CameraController().apply {
        yawDeg = 32f
        pitchDeg = 42f
        distanceFt = 64f
        targetY = 2.5f
    }

    private var lastGeneratedPlot: PlotSpec? = null
    private var doorAnimJob: Job? = null

    val savedProjects: StateFlow<List<HouseProject>> = (repository?.savedProjects ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(HouseDesignerUiState())
    val uiState: StateFlow<HouseDesignerUiState> = _uiState.asStateFlow()

    init {
        initializeStarterProject()
    }

    fun initializeStarterProject() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingInitial = true, errorMessage = null, fatalError = null) }
            try {
                val starter = withContext(Dispatchers.IO) {
                    repository?.ensureStarterProject() ?: createDefaultFallbackProject()
                }
                val solved = PlotGeometrySolver.solve(starter.plot)
                lastGeneratedPlot = starter.plot
                val groundFloor = starter.floors.firstOrNull { it.floorIndex == 0 } ?: starter.floors.firstOrNull()
                val navReport = if (groundFloor != null) LayoutNavigationEngine.analyze(groundFloor, solved) else LayoutNavigationReport.EMPTY
                val spaceReport = if (groundFloor != null) {
                    SmartSpacePlanner.analyzeExistingFloor(groundFloor, solved, starter.style.wallThicknessInches)
                } else {
                    SpacePlanReport.EMPTY
                }

                // Mount the 2D app shell immediately with solved plot before running 3D mesh generation
                _uiState.update { state ->
                    state.copy(
                        project = starter,
                        solvedPlot = solved,
                        navigationReport = navReport,
                        spacePlanReport = spaceReport,
                        activeFloorIndex = 0,
                        selectedElement = null,
                        errorMessage = storageInitError
                    )
                }

                // Build initial 3D geometry off the Main Thread so the UI never freezes on startup
                val currentSettings = _uiState.value.viewerSettings
                val (mesh, plotMesh) = withContext(Dispatchers.Default) {
                    val m = HouseMeshBuilder.build(
                        project = starter,
                        solvedPlot = solved,
                        viewerSettings = currentSettings,
                        activeFloorIndex = 0,
                        doorOpenAnimProgress = 0f,
                        navigationReport = navReport
                    )
                    val pm = HouseMeshBuilder.buildPlotOnly3D(
                        project = starter,
                        solvedPlot = solved
                    )
                    m to pm
                }

                cameraController.updateModelBounds(mesh.modelSpanFt, mesh.totalHeightFt)
                cameraController.applyPreset(CameraPreset.ORBIT_3D)
                plotPreviewCamera.updateModelBounds(plotMesh.modelSpanFt, plotMesh.totalHeightFt)
                plotPreviewCamera.applyPreset(CameraPreset.ORBIT_3D)

                _uiState.update { state ->
                    state.copy(
                        meshData = mesh,
                        plotPreviewMeshData = plotMesh,
                        is3DReady = true,
                        isLoadingInitial = false
                    )
                }
            } catch (t: Throwable) {
                val fallback = createDefaultFallbackProject()
                loadProjectIntoEditor(fallback, showMessage = false)
                _uiState.update {
                    it.copy(
                        isLoadingInitial = false,
                        errorMessage = t.message ?: "Loaded default design (local storage unavailable)"
                    )
                }
            }
        }
    }

    private fun createDefaultFallbackProject(): HouseProject {
        val fallbackPlot = PlotSpec()
        return HouseProject(
            name = "Duplex Villa 30×40",
            plot = fallbackPlot,
            floors = listOf(SmartLayoutGenerator.generateDefaultFloor(0, fallbackPlot))
        )
    }

    fun resetToDefaultDesign() {
        val fallback = createDefaultFallbackProject()
        loadProjectIntoEditor(fallback, showMessage = false)
        _uiState.update {
            it.copy(
                activeTab = AppTab.PLOT,
                isLoadingInitial = false,
                errorMessage = null,
                fatalError = null,
                snackbarMessage = AppStrings.tr(it.language, "Restored default 30×40 house plan", "डिफ़ॉल्ट 30×40 प्लान रीसेट किया गया")
            )
        }
    }

    fun reportFatalError(message: String) {
        _uiState.update { it.copy(fatalError = message) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleLanguage() {
        _uiState.update {
            it.copy(language = if (it.language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN)
        }
    }

    fun toggleSnapToWalls() {
        _uiState.update { it.copy(snapToWallsEnabled = !it.snapToWallsEnabled) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    // ==================== 1. PLOT MEASUREMENT UPDATES ====================

    fun updatePlotShapeMode(mode: PlotShapeMode) {
        updatePlot { current ->
            if (mode == PlotShapeMode.RECTANGULAR) {
                val diag = hypot(current.frontFt.toDouble(), current.leftFt.toDouble()).toFloat()
                current.copy(
                    shapeMode = mode,
                    backFt = current.frontFt,
                    rightFt = current.leftFt,
                    diagonalAcFt = round(diag * 10f) / 10f,
                    cornerAngleADeg = 90f
                )
            } else {
                val diag = PlotGeometrySolver.suggestedDiagonalFt(current.frontFt, current.backFt, current.leftFt, current.rightFt)
                current.copy(shapeMode = mode, diagonalAcFt = diag)
            }
        }
    }

    fun updateIrregularConstraint(type: IrregularConstraintType) {
        updatePlot { it.copy(constraintType = type) }
    }

    fun updatePlotSides(
        frontFt: Float? = null,
        backFt: Float? = null,
        leftFt: Float? = null,
        rightFt: Float? = null,
        diagonalAcFt: Float? = null,
        cornerAngleADeg: Float? = null
    ) {
        updatePlot { current ->
            val f = frontFt ?: current.frontFt
            val b = backFt ?: current.backFt
            val l = leftFt ?: current.leftFt
            val r = rightFt ?: current.rightFt

            if (diagonalAcFt != null) {
                return@updatePlot current.copy(
                    shapeMode = PlotShapeMode.IRREGULAR,
                    constraintType = IrregularConstraintType.DIAGONAL,
                    frontFt = f,
                    backFt = b,
                    leftFt = l,
                    rightFt = r,
                    diagonalAcFt = diagonalAcFt
                )
            }

            if (cornerAngleADeg != null) {
                return@updatePlot current.copy(
                    shapeMode = PlotShapeMode.IRREGULAR,
                    constraintType = IrregularConstraintType.CORNER_ANGLE,
                    frontFt = f,
                    backFt = b,
                    leftFt = l,
                    rightFt = r,
                    cornerAngleADeg = cornerAngleADeg
                )
            }

            val editedBackOrRight = (backFt != null && abs(backFt - f) > 0.05f) ||
                (rightFt != null && abs(rightFt - l) > 0.05f)

            if (current.shapeMode == PlotShapeMode.RECTANGULAR && !editedBackOrRight) {
                val diag = hypot(f.toDouble(), l.toDouble()).toFloat()
                current.copy(
                    frontFt = f,
                    backFt = f,
                    leftFt = l,
                    rightFt = l,
                    diagonalAcFt = round(diag * 10f) / 10f,
                    cornerAngleADeg = 90f
                )
            } else {
                val autoDiag = if (current.shapeMode == PlotShapeMode.RECTANGULAR && editedBackOrRight) {
                    PlotGeometrySolver.suggestedDiagonalFt(f, b, l, r)
                } else {
                    current.diagonalAcFt
                }
                current.copy(
                    shapeMode = PlotShapeMode.IRREGULAR,
                    constraintType = if (current.shapeMode == PlotShapeMode.RECTANGULAR) {
                        IrregularConstraintType.DIAGONAL
                    } else {
                        current.constraintType
                    },
                    frontFt = f,
                    backFt = b,
                    leftFt = l,
                    rightFt = r,
                    diagonalAcFt = autoDiag
                )
            }
        }
    }

    fun autoFitDiagonal() {
        updatePlot { current ->
            val suggested = PlotGeometrySolver.suggestedDiagonalFt(
                current.frontFt, current.backFt, current.leftFt, current.rightFt
            )
            current.copy(
                shapeMode = PlotShapeMode.IRREGULAR,
                constraintType = IrregularConstraintType.DIAGONAL,
                diagonalAcFt = suggested
            )
        }
    }

    fun generate3DHouse() {
        val state = _uiState.value
        val solved = PlotGeometrySolver.solve(state.project.plot)
        if (!solved.isValid) {
            showMessage(AppStrings.tr(state.language, "Please enter valid plot measurements first", "कृपया पहले प्लॉट की सही माप दर्ज करें"))
            return
        }

        val plotChanged = lastGeneratedPlot != state.project.plot
        val roomsOutOfBounds = state.project.floors.any { floor ->
            floor.rooms.isEmpty() || floor.rooms.any { room ->
                room.xFt < solved.minX - 0.5f ||
                    room.yFt < solved.minY - 0.5f ||
                    room.xFt + room.widthFt > solved.maxX + 0.5f ||
                    room.yFt + room.lengthFt > solved.maxY + 0.5f
            }
        }

        _uiState.update { current ->
            val updatedFloors = if (plotChanged || roomsOutOfBounds) {
                current.project.floors.map { floor ->
                    SmartLayoutGenerator.generateDefaultFloor(
                        floorIndex = floor.floorIndex,
                        plot = current.project.plot,
                        solved = solved,
                        wallThicknessInches = current.project.style.wallThicknessInches,
                        mirrorHorizontal = current.layoutMirrored
                    )
                }
            } else {
                current.project.floors
            }
            val updatedProject = current.project.copy(floors = updatedFloors)
            val rebuilt = rebuildState(
                current.copy(
                    project = updatedProject,
                    activeTab = AppTab.VIEW_3D,
                    selectedElement = null,
                    snackbarMessage = AppStrings.tr(
                        current.language,
                        "Smart ${rebuiltBedroomHint(updatedFloors)} 3D House generated for ${"%.0f".format(solved.areaSqFt)} sq.ft plot",
                        "${"%.0f".format(solved.areaSqFt)} वर्ग फीट प्लॉट का स्मार्ट 3D हाउस तैयार है"
                    )
                ),
                solved
            )
            cameraController.updateModelBounds(rebuilt.meshData.modelSpanFt, rebuilt.meshData.totalHeightFt)
            cameraController.applyPreset(CameraPreset.ORBIT_3D)
            lastGeneratedPlot = updatedProject.plot
            rebuilt
        }
    }

    private fun rebuiltBedroomHint(floors: List<FloorPlanData>): String {
        val beds = floors.firstOrNull { it.floorIndex == 0 }?.rooms?.count { it.type == RoomType.BEDROOM } ?: 2
        return "${beds} BHK"
    }

    /**
     * Automatically regenerates the optimal space plan for all floors using current plot dimensions
     * and wall thickness. Optionally mirrors the layout left-to-right for alternate orientation.
     */
    fun regenerateSmartSpacePlan(flipOrientation: Boolean = false) {
        _uiState.update { state ->
            val solved = PlotGeometrySolver.solve(state.project.plot)
            if (!solved.isValid) {
                return@update state.copy(
                    snackbarMessage = AppStrings.tr(state.language, "Enter valid plot dimensions first", "पहले प्लॉट की सही माप दर्ज करें")
                )
            }
            val nextMirrored = if (flipOrientation) !state.layoutMirrored else state.layoutMirrored
            val regeneratedFloors = state.project.floors.map { floor ->
                SmartLayoutGenerator.generateDefaultFloor(
                    floorIndex = floor.floorIndex,
                    plot = state.project.plot,
                    solved = solved,
                    wallThicknessInches = state.project.style.wallThicknessInches,
                    mirrorHorizontal = nextMirrored
                )
            }
            val updatedProject = state.project.copy(floors = regeneratedFloors)
            lastGeneratedPlot = updatedProject.plot
            val rebuilt = rebuildState(
                state.copy(
                    project = updatedProject,
                    layoutMirrored = nextMirrored,
                    selectedElement = null,
                    snackbarMessage = AppStrings.tr(
                        state.language,
                        "Auto-planned ${rebuiltBedroomHint(regeneratedFloors)} layout for ${"%.0f".format(solved.areaSqFt)} sq.ft",
                        "${"%.0f".format(solved.areaSqFt)} वर्ग फीट के लिए ${rebuiltBedroomHint(regeneratedFloors)} स्मार्ट प्लान तैयार"
                    )
                ),
                solved
            )
            cameraController.updateModelBounds(rebuilt.meshData.modelSpanFt, rebuilt.meshData.totalHeightFt)
            rebuilt
        }
    }

    fun applyPlotPreset(spec: PlotSpec, regenerateRooms: Boolean = true) {
        val solved = PlotGeometrySolver.solve(spec)
        _uiState.update { state ->
            val newFloors = if (regenerateRooms && solved.isValid) {
                state.project.floors.map { floor ->
                    SmartLayoutGenerator.generateDefaultFloor(
                        floorIndex = floor.floorIndex,
                        plot = spec,
                        solved = solved,
                        wallThicknessInches = state.project.style.wallThicknessInches,
                        mirrorHorizontal = state.layoutMirrored
                    )
                }
            } else state.project.floors
            val updatedProject = state.project.copy(plot = spec, floors = newFloors)
            lastGeneratedPlot = spec
            rebuildState(state.copy(project = updatedProject, selectedElement = null), solved)
        }
    }

    private fun updatePlot(transform: (PlotSpec) -> PlotSpec) {
        _uiState.update { state ->
            val newPlot = transform(state.project.plot)
            val solved = PlotGeometrySolver.solve(newPlot)
            // Automatically recalculate & regenerate practical rooms whenever plot dimensions change validly!
            val newFloors = if (solved.isValid) {
                state.project.floors.map { floor ->
                    SmartLayoutGenerator.generateDefaultFloor(
                        floorIndex = floor.floorIndex,
                        plot = newPlot,
                        solved = solved,
                        wallThicknessInches = state.project.style.wallThicknessInches,
                        mirrorHorizontal = state.layoutMirrored
                    )
                }
            } else {
                state.project.floors
            }
            if (solved.isValid) {
                lastGeneratedPlot = newPlot
            }
            val updatedProject = state.project.copy(plot = newPlot, floors = newFloors)
            rebuildState(state.copy(project = updatedProject, selectedElement = null), solved)
        }
    }

    // ==================== 2. BUILDING STYLE, WALLS, FLOORS & CEILING ====================

    fun updateBuildingStyle(transform: (BuildingStyle) -> BuildingStyle) {
        _uiState.update { state ->
            val newStyle = transform(state.project.style)
            rebuildState(state.copy(project = state.project.copy(style = newStyle)))
        }
    }

    fun updateWallHeight(feet: Float) = updateBuildingStyle { it.copy(wallHeightFt = feet.coerceIn(8f, 16f)) }
    fun updateWallThicknessInches(inches: Float) = updateBuildingStyle { it.copy(wallThicknessInches = inches.coerceIn(4.5f, 18f)) }
    fun updateExteriorColor(hex: Long) = updateBuildingStyle { it.copy(exteriorWallColor = hex) }
    fun updateInteriorColor(hex: Long) = updateBuildingStyle { it.copy(interiorWallColor = hex) }
    fun updateRoofColor(hex: Long) = updateBuildingStyle { it.copy(roofColor = hex) }
    fun updateRoofStyle(style: RoofStyle) = updateBuildingStyle { it.copy(roofStyle = style) }
    fun updateWallMaterial(mat: WallMaterial) = updateBuildingStyle { it.copy(wallMaterial = mat) }
    fun updateFloorMaterial(mat: FloorMaterial) = updateBuildingStyle { it.copy(floorMaterial = mat) }
    fun updateCeilingStyle(style: CeilingStyle) = updateBuildingStyle { it.copy(ceilingStyle = style) }

    // ==================== 3. FLOOR SYSTEM (GROUND / 1ST / 2ND) ====================

    fun selectFloor(index: Int) {
        _uiState.update { state ->
            if (state.project.floors.none { it.floorIndex == index }) state
            else rebuildState(state.copy(activeFloorIndex = index, selectedElement = null))
        }
    }

    fun addFloor(copyFromBelow: Boolean = true) {
        _uiState.update { state ->
            val existing = state.project.floors.map { it.floorIndex }.toSet()
            val nextIdx = (0..2).firstOrNull { it !in existing } ?: return@update state
            val newFloor = if (copyFromBelow) {
                val below = state.project.floors.maxByOrNull { it.floorIndex }
                if (below != null) {
                    FloorPlanData(
                        floorIndex = nextIdx,
                        rooms = below.rooms.map { it.copy(id = UUID.randomUUID().toString()) },
                        openings = below.openings.map { it.copy(id = UUID.randomUUID().toString()) },
                        stairs = below.stairs.map { it.copy(id = UUID.randomUUID().toString()) },
                        objects = below.objects
                            .filter { it.type.category != ComponentCategory.EXTERIOR }
                            .map { it.copy(id = UUID.randomUUID().toString()) }
                    )
                } else SmartLayoutGenerator.generateDefaultFloor(nextIdx, state.project.plot, state.solvedPlot)
            } else {
                SmartLayoutGenerator.generateDefaultFloor(nextIdx, state.project.plot, state.solvedPlot)
            }
            val updatedFloors = (state.project.floors + newFloor).sortedBy { it.floorIndex }
            val msg = AppStrings.tr(
                state.language,
                "${AppStrings.floorName(AppLanguage.EN, nextIdx)} added",
                "${AppStrings.floorName(AppLanguage.HI, nextIdx)} जोड़ा गया"
            )
            rebuildState(
                state.copy(
                    project = state.project.copy(floors = updatedFloors),
                    activeFloorIndex = nextIdx,
                    selectedElement = null,
                    snackbarMessage = msg
                )
            )
        }
    }

    fun removeFloor(index: Int) {
        if (index == 0) return
        _uiState.update { state ->
            val remaining = state.project.floors.filterNot { it.floorIndex == index }
                .sortedBy { it.floorIndex }
                .mapIndexed { i, f -> f.copy(floorIndex = i) }
            val newActive = state.activeFloorIndex.coerceIn(0, remaining.lastIndex)
            rebuildState(
                state.copy(
                    project = state.project.copy(floors = remaining),
                    activeFloorIndex = newActive,
                    selectedElement = null,
                    snackbarMessage = AppStrings.tr(state.language, "Floor removed", "फ्लोर हटाया गया")
                )
            )
        }
    }

    // ==================== 4. ROOMS, DOORS, WINDOWS, STAIRS & 3D OBJECTS ====================

    fun selectPlanElement(element: SelectedPlanElement?) {
        _uiState.update { it.copy(selectedElement = element) }
    }

    fun autoLayoutActiveFloor() {
        _uiState.update { state ->
            val generated = SmartLayoutGenerator.generateDefaultFloor(
                state.activeFloorIndex,
                state.project.plot,
                state.solvedPlot
            )
            updateActiveFloorInState(state, generated, clearSelection = true).copy(
                snackbarMessage = AppStrings.tr(state.language, "Smart room layout generated", "स्मार्ट रूम लेआउट तैयार हो गया")
            )
        }
    }

    fun addRoom(type: RoomType, customName: String, widthFt: Float, lengthFt: Float) {
        _uiState.update { state ->
            val bounds = PlotGeometrySolver.innerSafeBounds(state.solvedPlot, 1f)
            val w = widthFt.coerceIn(3f, bounds.width)
            val l = lengthFt.coerceIn(3f, bounds.height)
            val offsetShift = (state.activeFloor.rooms.size % 4) * 1.5f
            val rx = snapHalf((bounds.minX + offsetShift).coerceIn(bounds.minX, (bounds.maxX - w).coerceAtLeast(bounds.minX)))
            val ry = snapHalf((bounds.minY + offsetShift).coerceIn(bounds.minY, (bounds.maxY - l).coerceAtLeast(bounds.minY)))
            val room = RoomItem(
                type = type,
                customName = customName.trim(),
                xFt = rx,
                yFt = ry,
                widthFt = snapHalf(w),
                lengthFt = snapHalf(l)
            )
            val floor = state.activeFloor.copy(rooms = state.activeFloor.rooms + room)
            updateActiveFloorInState(state, floor).copy(selectedElement = SelectedPlanElement.Room(room.id))
        }
    }

    fun moveRoom(roomId: String, newXFt: Float, newYFt: Float) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val floor = state.activeFloor
            val updatedRooms = floor.rooms.map { r ->
                if (r.id == roomId) {
                    val clampedX = snapHalf(newXFt).coerceIn(geom.minX, (geom.maxX - r.widthFt).coerceAtLeast(geom.minX))
                    val clampedY = snapHalf(newYFt).coerceIn(geom.minY, (geom.maxY - r.lengthFt).coerceAtLeast(geom.minY))
                    r.copy(xFt = clampedX, yFt = clampedY)
                } else r
            }
            updateActiveFloorInState(state, floor.copy(rooms = updatedRooms))
        }
    }

    fun updateRoomDetails(roomId: String, type: RoomType, customName: String, widthFt: Float, lengthFt: Float) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val floor = state.activeFloor
            val updatedRooms = floor.rooms.map { r ->
                if (r.id == roomId) {
                    val w = snapHalf(widthFt.coerceIn(3f, geom.widthSpanFt))
                    val l = snapHalf(lengthFt.coerceIn(3f, geom.depthSpanFt))
                    val cx = r.xFt.coerceIn(geom.minX, (geom.maxX - w).coerceAtLeast(geom.minX))
                    val cy = r.yFt.coerceIn(geom.minY, (geom.maxY - l).coerceAtLeast(geom.minY))
                    r.copy(type = type, customName = customName.trim(), widthFt = w, lengthFt = l, xFt = cx, yFt = cy)
                } else r
            }
            updateActiveFloorInState(state, floor.copy(rooms = updatedRooms))
        }
    }

    fun deleteRoom(roomId: String) {
        _uiState.update { state ->
            val floor = state.activeFloor.copy(rooms = state.activeFloor.rooms.filterNot { it.id == roomId })
            updateActiveFloorInState(state, floor, clearSelection = true)
        }
    }

    // ---- DOORS & WINDOWS ----

    fun addDoor(style: DoorStyle = DoorStyle.BEDROOM, material: DoorMaterial = DoorMaterial.WOOD) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val rawX = if (style == DoorStyle.MAIN_ENTRANCE) geom.centerX else geom.centerX
            val rawY = if (style == DoorStyle.MAIN_ENTRANCE) geom.minY else geom.centerY
            val snap = WallSnapper.snapToNearestWall(rawX, rawY, 0, geom, state.activeFloor, thresholdFt = 6f)
            val op = OpeningItem(
                type = OpeningType.DOOR,
                xFt = snapHalf(snap.xFt),
                yFt = snapHalf(snap.yFt),
                widthFt = style.defaultWidthFt,
                heightFt = style.defaultHeightFt,
                sillHeightFt = 0f,
                rotationDeg = snap.rotationDeg,
                doorStyle = style,
                doorMaterial = material,
                isOpen = false
            )
            val floor = state.activeFloor.copy(openings = state.activeFloor.openings + op)
            updateActiveFloorInState(state, floor).copy(
                selectedElement = SelectedPlanElement.Opening(op.id),
                snackbarMessage = AppStrings.tr(state.language, "Added ${AppStrings.doorStyleName(AppLanguage.EN, style)}", "${AppStrings.doorStyleName(AppLanguage.HI, style)} जोड़ा गया")
            )
        }
    }

    fun addWindow(style: WindowStyle = WindowStyle.SLIDING_WINDOW) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val snap = WallSnapper.snapToNearestWall(geom.centerX, geom.minY + 0.2f, 0, geom, state.activeFloor, thresholdFt = 6f)
            val op = OpeningItem(
                type = OpeningType.WINDOW,
                xFt = snapHalf(snap.xFt),
                yFt = snapHalf(snap.yFt),
                widthFt = style.defaultWidthFt,
                heightFt = style.defaultHeightFt,
                sillHeightFt = style.defaultSillFt,
                rotationDeg = snap.rotationDeg,
                windowStyle = style
            )
            val floor = state.activeFloor.copy(openings = state.activeFloor.openings + op)
            updateActiveFloorInState(state, floor).copy(
                selectedElement = SelectedPlanElement.Opening(op.id),
                snackbarMessage = AppStrings.tr(state.language, "Added ${AppStrings.windowStyleName(AppLanguage.EN, style)}", "${AppStrings.windowStyleName(AppLanguage.HI, style)} जोड़ी गई")
            )
        }
    }

    fun addOpening(type: OpeningType, widthFt: Float = if (type == OpeningType.DOOR) 3.5f else 4.5f) {
        if (type == OpeningType.DOOR) addDoor() else addWindow()
    }

    fun moveOpening(id: String, newXFt: Float, newYFt: Float) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val floor = state.activeFloor
            val updated = floor.openings.map { o ->
                if (o.id == id) {
                    val clampedX = newXFt.coerceIn(geom.minX, geom.maxX)
                    val clampedY = newYFt.coerceIn(geom.minY, geom.maxY)
                    if (state.snapToWallsEnabled) {
                        val snap = WallSnapper.snapToNearestWall(clampedX, clampedY, o.rotationDeg, geom, floor, thresholdFt = 2.4f)
                        o.copy(xFt = snapHalf(snap.xFt), yFt = snapHalf(snap.yFt), rotationDeg = snap.rotationDeg)
                    } else {
                        o.copy(xFt = snapHalf(clampedX), yFt = snapHalf(clampedY))
                    }
                } else o
            }
            updateActiveFloorInState(state, floor.copy(openings = updated))
        }
    }

    fun updateOpening(
        id: String,
        widthFt: Float? = null,
        heightFt: Float? = null,
        sillHeightFt: Float? = null,
        doorStyle: DoorStyle? = null,
        doorMaterial: DoorMaterial? = null,
        windowStyle: WindowStyle? = null,
        isOpen: Boolean? = null
    ) {
        _uiState.update { state ->
            val floor = state.activeFloor
            val updated = floor.openings.map { o ->
                if (o.id == id) {
                    o.copy(
                        widthFt = widthFt?.let { snapHalf(it.coerceIn(2.0f, 10.0f)) } ?: o.widthFt,
                        heightFt = heightFt?.let { snapHalf(it.coerceIn(1.5f, 9.2f)) } ?: o.heightFt,
                        sillHeightFt = sillHeightFt?.let { snapHalf(it.coerceIn(0f, 7.8f)) } ?: o.sillHeightFt,
                        doorStyle = doorStyle ?: o.doorStyle,
                        doorMaterial = doorMaterial ?: o.doorMaterial,
                        windowStyle = windowStyle ?: o.windowStyle,
                        isOpen = isOpen ?: o.isOpen
                    )
                } else o
            }
            updateActiveFloorInState(state, floor.copy(openings = updated))
        }
    }

    fun rotateOpening(id: String) {
        _uiState.update { state ->
            val floor = state.activeFloor
            val updated = floor.openings.map { o ->
                if (o.id == id) o.copy(rotationDeg = (o.rotationDeg + 90) % 360) else o
            }
            updateActiveFloorInState(state, floor.copy(openings = updated))
        }
    }

    fun resizeOpening(id: String, widthFt: Float) = updateOpening(id, widthFt = widthFt)

    fun toggleSingleDoorOpen(id: String) {
        val current = _uiState.value.activeFloor.openings.firstOrNull { it.id == id } ?: return
        updateOpening(id, isOpen = !current.isOpen)
    }

    fun toggleAnimatedDoors3D() {
        val targetOpen = !_uiState.value.viewerSettings.doorsOpenAnimTarget
        _uiState.update {
            it.copy(viewerSettings = it.viewerSettings.copy(doorsOpenAnimTarget = targetOpen))
        }
        doorAnimJob?.cancel()
        doorAnimJob = viewModelScope.launch {
            val start = _uiState.value.doorAnimProgress
            val end = if (targetOpen) 1f else 0f
            val steps = 14
            for (i in 1..steps) {
                val t = i.toFloat() / steps.toFloat()
                // Smooth ease-in-out cubic
                val eased = if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f) / 2f
                val progress = start + (end - start) * eased
                _uiState.update { s -> rebuildState(s.copy(doorAnimProgress = progress)) }
                delay(24L)
            }
        }
    }

    fun deleteOpening(id: String) {
        _uiState.update { state ->
            val floor = state.activeFloor.copy(openings = state.activeFloor.openings.filterNot { it.id == id })
            updateActiveFloorInState(state, floor, clearSelection = true)
        }
    }

    // ---- STAIRS (STRAIGHT, L-SHAPED, U-SHAPED, SPIRAL) ----

    fun addStair(style: StairStyle = StairStyle.STRAIGHT) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val w = style.defaultWidthFt
            val l = style.defaultLengthFt
            val st = StairItem(
                xFt = snapHalf((geom.centerX - w * 0.5f).coerceAtLeast(geom.minX + 1f)),
                yFt = snapHalf((geom.centerY - l * 0.5f).coerceAtLeast(geom.minY + 1f)),
                widthFt = w,
                lengthFt = l,
                rotationDeg = 0,
                style = style,
                hasHandrails = true
            )
            val floor = state.activeFloor.copy(stairs = state.activeFloor.stairs + st)
            updateActiveFloorInState(state, floor).copy(
                selectedElement = SelectedPlanElement.Stair(st.id),
                snackbarMessage = AppStrings.tr(state.language, "Added ${AppStrings.stairStyleName(AppLanguage.EN, style)}", "${AppStrings.stairStyleName(AppLanguage.HI, style)} जोड़ी गई")
            )
        }
    }

    fun moveStair(id: String, newXFt: Float, newYFt: Float) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val floor = state.activeFloor
            val updated = floor.stairs.map { s ->
                if (s.id == id) {
                    s.copy(
                        xFt = snapHalf(newXFt).coerceIn(geom.minX, (geom.maxX - s.widthFt).coerceAtLeast(geom.minX)),
                        yFt = snapHalf(newYFt).coerceIn(geom.minY, (geom.maxY - s.lengthFt).coerceAtLeast(geom.minY))
                    )
                } else s
            }
            updateActiveFloorInState(state, floor.copy(stairs = updated))
        }
    }

    fun updateStair(
        id: String,
        style: StairStyle? = null,
        widthFt: Float? = null,
        lengthFt: Float? = null,
        hasHandrails: Boolean? = null
    ) {
        _uiState.update { state ->
            val floor = state.activeFloor
            val updated = floor.stairs.map { s ->
                if (s.id == id) {
                    val newStyle = style ?: s.style
                    s.copy(
                        style = newStyle,
                        widthFt = widthFt?.let { snapHalf(it.coerceIn(3f, 14f)) } ?: if (style != null) newStyle.defaultWidthFt else s.widthFt,
                        lengthFt = lengthFt?.let { snapHalf(it.coerceIn(4f, 18f)) } ?: if (style != null) newStyle.defaultLengthFt else s.lengthFt,
                        hasHandrails = hasHandrails ?: s.hasHandrails
                    )
                } else s
            }
            updateActiveFloorInState(state, floor.copy(stairs = updated))
        }
    }

    fun rotateStair(id: String) {
        _uiState.update { state ->
            val floor = state.activeFloor
            val updated = floor.stairs.map { s ->
                if (s.id == id) {
                    s.copy(rotationDeg = (s.rotationDeg + 90) % 360)
                } else s
            }
            updateActiveFloorInState(state, floor.copy(stairs = updated))
        }
    }

    fun deleteStair(id: String) {
        _uiState.update { state ->
            val floor = state.activeFloor.copy(stairs = state.activeFloor.stairs.filterNot { it.id == id })
            updateActiveFloorInState(state, floor, clearSelection = true)
        }
    }

    // ---- CATALOG 3D OBJECTS (FURNITURE, KITCHEN/BATH, ELECTRICAL, EXTERIOR) ----

    fun addCatalogObject(type: CatalogObjectType) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val isExterior = type.category == ComponentCategory.EXTERIOR
            val startX = if (isExterior) geom.centerX else geom.centerX
            val startY = if (isExterior) (geom.minY - 3.5f) else geom.centerY
            val obj = CatalogObjectItem(
                type = type,
                xFt = snapHalf(startX),
                yFt = snapHalf(startY),
                widthFt = type.defaultWidthFt,
                depthFt = type.defaultDepthFt,
                heightFt = type.defaultHeightFt,
                elevationFt = type.defaultElevationFt,
                rotationDeg = 0
            )
            val floor = state.activeFloor.copy(objects = state.activeFloor.objects + obj)
            updateActiveFloorInState(state, floor).copy(
                selectedElement = SelectedPlanElement.CatalogObject(obj.id),
                snackbarMessage = AppStrings.tr(
                    state.language,
                    "Added ${AppStrings.catalogObjectName(AppLanguage.EN, type)}",
                    "${AppStrings.catalogObjectName(AppLanguage.HI, type)} जोड़ा गया"
                )
            )
        }
    }

    fun moveCatalogObject(id: String, newXFt: Float, newYFt: Float) {
        _uiState.update { state ->
            val geom = state.solvedPlot
            val floor = state.activeFloor
            val updated = floor.objects.map { obj ->
                if (obj.id == id) {
                    val isExterior = obj.type.category == ComponentCategory.EXTERIOR
                    val pad = if (isExterior) 14f else 0f
                    val clampedX = newXFt.coerceIn(geom.minX - pad, geom.maxX + pad)
                    val clampedY = newYFt.coerceIn(geom.minY - pad, geom.maxY + pad)

                    if (state.snapToWallsEnabled && obj.type.prefersWallSnap && !isExterior) {
                        val snap = WallSnapper.snapToNearestWall(
                            xFt = clampedX,
                            yFt = clampedY,
                            currentRotationDeg = obj.rotationDeg,
                            solvedPlot = geom,
                            floor = floor,
                            thresholdFt = 2.0f,
                            inwardOffsetFt = obj.depthFt * 0.5f + 0.3f
                        )
                        obj.copy(xFt = snapHalf(snap.xFt), yFt = snapHalf(snap.yFt), rotationDeg = snap.rotationDeg)
                    } else {
                        obj.copy(xFt = snapHalf(clampedX), yFt = snapHalf(clampedY))
                    }
                } else obj
            }
            updateActiveFloorInState(state, floor.copy(objects = updated))
        }
    }

    fun nudgeSelectedObject(dxFt: Float, dyFt: Float) {
        val sel = _uiState.value.selectedElement ?: return
        val floor = _uiState.value.activeFloor
        when (sel) {
            is SelectedPlanElement.CatalogObject -> {
                val o = floor.objects.firstOrNull { it.id == sel.id } ?: return
                moveCatalogObject(o.id, o.xFt + dxFt, o.yFt + dyFt)
            }
            is SelectedPlanElement.Opening -> {
                val o = floor.openings.firstOrNull { it.id == sel.id } ?: return
                moveOpening(o.id, o.xFt + dxFt, o.yFt + dyFt)
            }
            is SelectedPlanElement.Stair -> {
                val s = floor.stairs.firstOrNull { it.id == sel.id } ?: return
                moveStair(s.id, s.xFt + dxFt, s.yFt + dyFt)
            }
            is SelectedPlanElement.Room -> {
                val r = floor.rooms.firstOrNull { it.id == sel.id } ?: return
                moveRoom(r.id, r.xFt + dxFt, r.yFt + dyFt)
            }
        }
    }

    fun rotateCatalogObject(id: String) {
        _uiState.update { state ->
            val floor = state.activeFloor
            val updated = floor.objects.map { o ->
                if (o.id == id) o.copy(rotationDeg = (o.rotationDeg + 90) % 360) else o
            }
            updateActiveFloorInState(state, floor.copy(objects = updated))
        }
    }

    fun resizeCatalogObject(id: String, widthFt: Float, depthFt: Float, heightFt: Float) {
        _uiState.update { state ->
            val floor = state.activeFloor
            val updated = floor.objects.map { o ->
                if (o.id == id) {
                    o.copy(
                        widthFt = snapHalf(widthFt.coerceIn(0.6f, 24f)),
                        depthFt = snapHalf(depthFt.coerceIn(0.3f, 24f)),
                        heightFt = snapHalf(heightFt.coerceIn(0.3f, 14f))
                    )
                } else o
            }
            updateActiveFloorInState(state, floor.copy(objects = updated))
        }
    }

    fun deleteCatalogObject(id: String) {
        _uiState.update { state ->
            val floor = state.activeFloor.copy(objects = state.activeFloor.objects.filterNot { it.id == id })
            updateActiveFloorInState(state, floor, clearSelection = true)
        }
    }

    // ==================== 5. 3D VIEW CONTROLS ====================

    fun setCameraPreset(preset: CameraPreset) {
        val state = _uiState.value
        val storyH = state.project.style.wallHeightFt + HouseMeshBuilder.SLAB_THICKNESS_FT
        val activeBaseY = HouseMeshBuilder.PLINTH_HEIGHT_FT + HouseMeshBuilder.SLAB_THICKNESS_FT + state.activeFloorIndex * storyH
        val livingRoom = state.activeFloor.rooms.firstOrNull { it.type == RoomType.LIVING_ROOM } ?: state.activeFloor.rooms.firstOrNull()
        val startX = if (livingRoom != null) (livingRoom.xFt + livingRoom.widthFt * 0.5f) - state.solvedPlot.centerX else 0f
        val startZ = if (livingRoom != null) -((livingRoom.yFt + livingRoom.lengthFt * 0.5f) - state.solvedPlot.centerY) else 0f

        cameraController.applyPreset(preset, activeBaseY, startX, startZ)
        _uiState.update { it.copy(viewerSettings = it.viewerSettings.copy(activePreset = preset)) }
    }

    fun toggleRoofVisibility() {
        _uiState.update { state ->
            val nextRoof = !state.viewerSettings.showRoof
            rebuildState(
                state.copy(
                    viewerSettings = state.viewerSettings.copy(
                        showRoof = nextRoof,
                        cutawayMode = if (nextRoof) false else state.viewerSettings.cutawayMode
                    )
                )
            )
        }
    }

    fun toggleExteriorWallsVisibility() {
        _uiState.update { state ->
            rebuildState(state.copy(viewerSettings = state.viewerSettings.copy(showExteriorWalls = !state.viewerSettings.showExteriorWalls)))
        }
    }

    fun toggleTransparentWalls() {
        _uiState.update { state ->
            val next = !state.viewerSettings.transparentWalls
            rebuildState(
                state.copy(
                    viewerSettings = state.viewerSettings.copy(
                        transparentWalls = next,
                        cutawayMode = if (next) false else state.viewerSettings.cutawayMode
                    )
                )
            )
        }
    }

    fun toggleCutawayMode() {
        _uiState.update { state ->
            val next = !state.viewerSettings.cutawayMode
            rebuildState(
                state.copy(
                    viewerSettings = state.viewerSettings.copy(
                        cutawayMode = next,
                        transparentWalls = if (next) false else state.viewerSettings.transparentWalls
                    )
                )
            )
        }
    }

    fun toggleRoomLabels3D() {
        _uiState.update { state ->
            state.copy(viewerSettings = state.viewerSettings.copy(showRoomLabels = !state.viewerSettings.showRoomLabels))
        }
    }

    fun toggleWalkingRoutes() {
        _uiState.update { state ->
            val next = !state.viewerSettings.showWalkingRoutes
            rebuildState(
                state.copy(
                    viewerSettings = state.viewerSettings.copy(
                        showWalkingRoutes = next,
                        highlightRoutes = if (!next) false else state.viewerSettings.highlightRoutes
                    )
                )
            )
        }
    }

    fun toggleHighlightRoutes() {
        _uiState.update { state ->
            val next = !state.viewerSettings.highlightRoutes
            rebuildState(
                state.copy(
                    viewerSettings = state.viewerSettings.copy(
                        highlightRoutes = next,
                        showWalkingRoutes = if (next) true else state.viewerSettings.showWalkingRoutes
                    )
                )
            )
        }
    }

    fun toggleShowAllFloors() {
        _uiState.update { state ->
            rebuildState(state.copy(viewerSettings = state.viewerSettings.copy(showAllFloors = !state.viewerSettings.showAllFloors)))
        }
    }

    fun toggleFullScreen3D() {
        _uiState.update { state ->
            state.copy(viewerSettings = state.viewerSettings.copy(isFullScreen = !state.viewerSettings.isFullScreen))
        }
    }

    // ==================== 6. LOCAL PROJECT SAVE / LOAD / RENAME / DELETE ====================

    fun saveCurrentProject(customName: String? = null) {
        viewModelScope.launch {
            try {
                val repo = repository ?: throw IllegalStateException(storageInitError ?: "Local storage unavailable")
                val state = _uiState.value
                val toSave = state.project.copy(
                    name = customName?.trim()?.takeIf { it.isNotEmpty() } ?: state.project.name
                )
                val id = repo.saveProject(toSave)
                _uiState.update {
                    it.copy(
                        project = toSave.copy(id = id),
                        snackbarMessage = AppStrings.tr(it.language, "Saved '${toSave.name}' locally", "'${toSave.name}' सेव हो गया")
                    )
                }
            } catch (t: Throwable) {
                showMessage(t.message ?: "Failed to save project locally")
            }
        }
    }

    fun createNewProject(name: String, plot: PlotSpec = PlotSpec()) {
        viewModelScope.launch {
            try {
                val solved = PlotGeometrySolver.solve(plot)
                val project = HouseProject(
                    id = 0L,
                    name = name.trim().ifBlank { "New House Plan" },
                    plot = plot,
                    style = BuildingStyle(),
                    floors = listOf(SmartLayoutGenerator.generateDefaultFloor(0, plot, solved)),
                    updatedAt = System.currentTimeMillis()
                )
                val id = repository?.saveProject(project) ?: 0L
                loadProjectIntoEditor(project.copy(id = id), showMessage = true)
            } catch (t: Throwable) {
                showMessage(t.message ?: "Failed to create project")
            }
        }
    }

    fun loadProject(project: HouseProject) {
        loadProjectIntoEditor(project, showMessage = true)
    }

    fun renameSavedProject(id: Long, newName: String) {
        viewModelScope.launch {
            try {
                val repo = repository ?: throw IllegalStateException(storageInitError ?: "Local storage unavailable")
                repo.renameProject(id, newName)
                _uiState.update { state ->
                    val updatedCurrent = if (state.project.id == id) {
                        state.project.copy(name = newName.trim().ifBlank { state.project.name })
                    } else state.project
                    state.copy(
                        project = updatedCurrent,
                        snackbarMessage = AppStrings.tr(state.language, "Project renamed", "प्रोजेक्ट का नाम बदला गया")
                    )
                }
            } catch (t: Throwable) {
                showMessage(t.message ?: "Failed to rename project")
            }
        }
    }

    fun deleteSavedProject(id: Long) {
        viewModelScope.launch {
            try {
                val repo = repository ?: throw IllegalStateException(storageInitError ?: "Local storage unavailable")
                repo.deleteProject(id)
                _uiState.update { state ->
                    val resetCurrent = if (state.project.id == id) state.project.copy(id = 0L) else state.project
                    state.copy(
                        project = resetCurrent,
                        snackbarMessage = AppStrings.tr(state.language, "Project deleted", "प्रोजेक्ट हटाया गया")
                    )
                }
            } catch (t: Throwable) {
                showMessage(t.message ?: "Failed to delete project")
            }
        }
    }

    private fun loadProjectIntoEditor(project: HouseProject, showMessage: Boolean) {
        val solved = PlotGeometrySolver.solve(project.plot)
        lastGeneratedPlot = project.plot
        _uiState.update { state ->
            val msg = if (showMessage) AppStrings.tr(state.language, "Loaded '${project.name}'", "'${project.name}' लोड हो गया") else null
            val next = rebuildState(
                state.copy(
                    project = project,
                    activeFloorIndex = 0,
                    selectedElement = null,
                    snackbarMessage = msg
                ),
                solved
            )
            cameraController.updateModelBounds(next.meshData.modelSpanFt, next.meshData.totalHeightFt)
            cameraController.applyPreset(CameraPreset.ORBIT_3D)
            plotPreviewCamera.updateModelBounds(next.plotPreviewMeshData.modelSpanFt, next.plotPreviewMeshData.totalHeightFt)
            plotPreviewCamera.applyPreset(CameraPreset.ORBIT_3D)
            next
        }
    }

    private fun updateActiveFloorInState(
        state: HouseDesignerUiState,
        updatedFloor: FloorPlanData,
        clearSelection: Boolean = false
    ): HouseDesignerUiState {
        val newFloors = state.project.floors.map {
            if (it.floorIndex == updatedFloor.floorIndex) updatedFloor else it
        }
        return rebuildState(
            state.copy(
                project = state.project.copy(floors = newFloors),
                selectedElement = if (clearSelection) null else state.selectedElement
            )
        )
    }

    private fun rebuildState(
        state: HouseDesignerUiState,
        solvedOverride: SolvedPlotGeometry? = null
    ): HouseDesignerUiState {
        return try {
            val solved = solvedOverride ?: PlotGeometrySolver.solve(state.project.plot)
            val activeFl = state.project.floors.firstOrNull { it.floorIndex == state.activeFloorIndex }
                ?: state.project.floors.firstOrNull()
            val navReport = if (activeFl != null) {
                LayoutNavigationEngine.analyze(activeFl, solved)
            } else {
                LayoutNavigationReport.EMPTY
            }
            val spaceReport = if (activeFl != null) {
                SmartSpacePlanner.analyzeExistingFloor(activeFl, solved, state.project.style.wallThicknessInches)
            } else {
                SpacePlanReport.EMPTY
            }
            val mesh = HouseMeshBuilder.build(
                project = state.project,
                solvedPlot = solved,
                viewerSettings = state.viewerSettings,
                activeFloorIndex = state.activeFloorIndex,
                doorOpenAnimProgress = state.doorAnimProgress,
                navigationReport = navReport
            )
            val plotMesh = HouseMeshBuilder.buildPlotOnly3D(
                project = state.project,
                solvedPlot = solved
            )
            plotPreviewCamera.updateModelBounds(plotMesh.modelSpanFt, plotMesh.totalHeightFt)
            state.copy(
                solvedPlot = solved,
                meshData = mesh,
                plotPreviewMeshData = plotMesh,
                navigationReport = navReport,
                spacePlanReport = spaceReport,
                is3DReady = true,
                errorMessage = null
            )
        } catch (t: Throwable) {
            state.copy(errorMessage = t.message ?: "Geometry build error")
        }
    }

    private fun snapHalf(v: Float): Float = round(v * 2f) / 2f
}
