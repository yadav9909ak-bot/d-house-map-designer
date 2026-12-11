package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Roofing
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SensorDoor
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.CameraPreset
import com.example.model.ComponentCategory
import com.example.model.RoomType
import com.example.render3d.House3DViewport
import com.example.render3d.HouseMeshBuilder
import com.example.render3d.Viewport3DHandle
import com.example.ui.components.ComponentLibrarySheet
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.StructuralEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.HouseDesignerUiState
import com.example.ui.viewmodel.HouseDesignerViewModel
import com.example.ui.viewmodel.SelectedPlanElement
import kotlin.math.roundToInt

@Composable
fun Viewer3DScreen(
    state: HouseDesignerUiState,
    viewModel: HouseDesignerViewModel,
    viewportHandle: Viewport3DHandle,
    onExportPng: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = state.language
    val vs = state.viewerSettings
    var showLibrarySheet by remember { mutableStateOf(false) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }

    if (vs.isFullScreen) {
        BackHandler { viewModel.toggleFullScreen3D() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFD6E8F8))
            .onSizeChanged { viewportSize = it }
    ) {
        // 1. Live Hardware-Accelerated OpenGL ES 2.0 3D House Viewport
        House3DViewport(
            meshData = state.meshData,
            cameraController = viewModel.cameraController,
            handle = viewportHandle,
            modifier = Modifier
                .fillMaxSize()
                .testTag("house_3d_viewport")
        )

        // 1B. Floating In-Room 3D Labels (Room names inside every room + MAIN GATE + MAIN ENTRANCE!)
        if (vs.showRoomLabels && state.is3DReady && viewportSize.width > 10 && viewportSize.height > 10) {
            RoomLabels3DOverlay(
                state = state,
                viewModel = viewModel,
                viewportSize = viewportSize,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("room_labels_3d_overlay")
            )
        }

        // 2. Top Floating Camera Preset Selector Row + Live Access Validation Badge
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .then(if (vs.isFullScreen) Modifier.statusBarsPadding() else Modifier)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CameraPreset.entries.forEach { preset ->
                    val selected = vs.activePreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setCameraPreset(preset) },
                        label = {
                            Text(
                                text = AppStrings.cameraPresetName(lang, preset),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = BlueprintNavy.copy(alpha = 0.80f),
                            labelColor = Color.White,
                            selectedContainerColor = WarmAmber,
                            selectedLabelColor = Color(0xFF0F172A)
                        ),
                        border = null,
                        modifier = Modifier.testTag("camera_preset_${preset.name.lowercase()}")
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Live Room Access Validation Status Pill
                val nav = state.navigationReport
                val badgeBg = if (nav.isValid && nav.issues.isEmpty()) Color(0xFF065F46) else Color(0xFF9A3412)
                Surface(
                    color = badgeBg.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clickable { showValidationDialog = true }
                        .testTag("validation_badge_3d")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (nav.isValid && nav.issues.isEmpty()) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (nav.isValid && nav.issues.isEmpty()) {
                                AppStrings.tr(lang, "${nav.accessibleRoomsCount}/${nav.totalCheckableRooms} Rooms OK", "${nav.accessibleRoomsCount}/${nav.totalCheckableRooms} कमरे सही")
                            } else {
                                AppStrings.tr(lang, "${nav.issues.size} Access Alert", "${nav.issues.size} मार्ग चेतावनी")
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Route Color Legend Mini-Pill when routes are active
                if (vs.showWalkingRoutes) {
                    Surface(
                        color = BlueprintNavy.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RouteDot(Color(0xFF10B981), AppStrings.tr(lang, "Entry", "प्रवेश"))
                            RouteDot(Color(0xFF2563EB), AppStrings.tr(lang, "Bed", "बेड"))
                            RouteDot(Color(0xFFEA580C), AppStrings.tr(lang, "Kit", "किचन"))
                            RouteDot(Color(0xFF0891B2), AppStrings.tr(lang, "Bath", "बाथ"))
                        }
                    }
                }
            }
        }

        // 3. Right Floating Action Stack (Add 3D Component, Full-screen, Zoom +/-, Up/Down, Export PNG)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            HudIconBtn(
                icon = Icons.Default.AddBusiness,
                contentDescription = AppStrings.tr(lang, "Add 3D Component", "3D ऑब्जेक्ट जोड़ें"),
                tag = "add_3d_component_hud",
                containerColor = StructuralEmerald,
                contentColor = Color.White,
                onClick = { showLibrarySheet = true }
            )
            HudIconBtn(
                icon = if (vs.isFullScreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                contentDescription = AppStrings.tr(lang, "Full Screen", "फुल स्क्रीन"),
                tag = "toggle_fullscreen_3d",
                onClick = viewModel::toggleFullScreen3D
            )
            HudIconBtn(
                icon = Icons.Default.ZoomIn,
                contentDescription = AppStrings.tr(lang, "Zoom In", "ज़ूम इन"),
                tag = "camera_zoom_in",
                onClick = { viewModel.cameraController.zoomByStep(zoomIn = true) }
            )
            HudIconBtn(
                icon = Icons.Default.ZoomOut,
                contentDescription = AppStrings.tr(lang, "Zoom Out", "ज़ूम आउट"),
                tag = "camera_zoom_out",
                onClick = { viewModel.cameraController.zoomByStep(zoomIn = false) }
            )
            HudIconBtn(
                icon = Icons.Default.ArrowUpward,
                contentDescription = AppStrings.tr(lang, "Camera Up", "कैमरा ऊपर"),
                tag = "camera_move_up",
                onClick = { viewModel.cameraController.moveVertical(2.5f) }
            )
            HudIconBtn(
                icon = Icons.Default.ArrowDownward,
                contentDescription = AppStrings.tr(lang, "Camera Down", "कैमरा नीचे"),
                tag = "camera_move_down",
                onClick = { viewModel.cameraController.moveVertical(-2.5f) }
            )
            HudIconBtn(
                icon = Icons.Default.CameraAlt,
                contentDescription = AppStrings.tr(lang, "Export 3D PNG", "3D PNG सेव करें"),
                tag = "export_3d_png_hud",
                containerColor = WarmAmber,
                contentColor = Color(0xFF0F172A),
                onClick = onExportPng
            )
        }

        // 4A. Floating Selected 3D Component Move / Rotate / Delete Mini-Bar
        val selected = state.selectedElement
        if (selected != null && vs.activePreset != CameraPreset.FIRST_PERSON) {
            Surface(
                color = BlueprintNavy.copy(alpha = 0.88f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = if (vs.isFullScreen) 84.dp else 68.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = { viewModel.nudgeSelectedObject(-1f, 0f) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move Left", tint = Color.White)
                    }
                    IconButton(onClick = { viewModel.nudgeSelectedObject(0f, 1f) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Back", tint = Color.White)
                    }
                    IconButton(onClick = { viewModel.nudgeSelectedObject(0f, -1f) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Front", tint = Color.White)
                    }
                    IconButton(onClick = { viewModel.nudgeSelectedObject(1f, 0f) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move Right", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            when (selected) {
                                is SelectedPlanElement.CatalogObject -> viewModel.rotateCatalogObject(selected.id)
                                is SelectedPlanElement.Opening -> viewModel.rotateOpening(selected.id)
                                is SelectedPlanElement.Stair -> viewModel.rotateStair(selected.id)
                                is SelectedPlanElement.Room -> Unit
                            }
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Rotate90DegreesCw, contentDescription = "Rotate", tint = WarmAmber)
                    }
                    IconButton(
                        onClick = {
                            when (selected) {
                                is SelectedPlanElement.CatalogObject -> viewModel.deleteCatalogObject(selected.id)
                                is SelectedPlanElement.Opening -> viewModel.deleteOpening(selected.id)
                                is SelectedPlanElement.Stair -> viewModel.deleteStair(selected.id)
                                is SelectedPlanElement.Room -> viewModel.deleteRoom(selected.id)
                            }
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171))
                    }
                }
            }
        }

        // 4B. First-Person Walkthrough Directional Pad
        if (vs.activePreset == CameraPreset.FIRST_PERSON) {
            Surface(
                color = BlueprintNavy.copy(alpha = 0.78f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = if (vs.isFullScreen) 92.dp else 76.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(6.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.cameraController.walkFirstPerson(forward = 3.0f, strafe = 0f) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fp_walk_forward")
                    ) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Forward", tint = Color.White)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { viewModel.cameraController.walkFirstPerson(forward = 0f, strafe = -2.5f) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fp_walk_left")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Left", tint = Color.White)
                        }
                        IconButton(
                            onClick = { viewModel.cameraController.walkFirstPerson(forward = -3.0f, strafe = 0f) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fp_walk_back")
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Back", tint = Color.White)
                        }
                        IconButton(
                            onClick = { viewModel.cameraController.walkFirstPerson(forward = 0f, strafe = 2.5f) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fp_walk_right")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Right", tint = Color.White)
                        }
                    }
                }
            }
        }

        // 5. Bottom 3D Visualization & Navigation Controls (Roof ON/OFF, Cutaway, Transparent Walls, Labels, Walking Paths, Highlight, Open Doors)
        Surface(
            color = BlueprintNavy.copy(alpha = 0.90f),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(if (vs.isFullScreen) Modifier.navigationBarsPadding() else Modifier)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToggleLayerChip(
                    selected = vs.cutawayMode,
                    label = AppStrings.tr(lang, "Cutaway 3D", "कटअवे 3D"),
                    icon = Icons.Default.ContentCut,
                    tag = "toggle_cutaway_3d",
                    onClick = viewModel::toggleCutawayMode
                )
                ToggleLayerChip(
                    selected = vs.transparentWalls,
                    label = AppStrings.tr(lang, "Glass Walls", "पारदर्शी दीवार"),
                    icon = Icons.Default.Opacity,
                    tag = "toggle_transparent_walls",
                    onClick = viewModel::toggleTransparentWalls
                )
                ToggleLayerChip(
                    selected = vs.showRoof && !vs.cutawayMode && !vs.transparentWalls,
                    label = if (vs.showRoof && !vs.cutawayMode && !vs.transparentWalls) {
                        AppStrings.tr(lang, "Roof ON", "छत चालू")
                    } else {
                        AppStrings.tr(lang, "Roof OFF", "छत बंद")
                    },
                    icon = Icons.Default.Roofing,
                    tag = "toggle_roof",
                    onClick = viewModel::toggleRoofVisibility
                )
                ToggleLayerChip(
                    selected = vs.showWalkingRoutes,
                    label = AppStrings.tr(lang, "Routes", "रास्ते"),
                    icon = Icons.Default.Route,
                    tag = "toggle_walking_routes",
                    onClick = viewModel::toggleWalkingRoutes
                )
                ToggleLayerChip(
                    selected = vs.highlightRoutes,
                    label = AppStrings.tr(lang, "Highlight Path", "हाइलाइट मार्ग"),
                    icon = Icons.Default.Highlight,
                    tag = "toggle_highlight_routes",
                    onClick = viewModel::toggleHighlightRoutes
                )
                ToggleLayerChip(
                    selected = vs.showRoomLabels,
                    label = AppStrings.tr(lang, "Labels", "कमरे के नाम"),
                    icon = Icons.AutoMirrored.Filled.Label,
                    tag = "toggle_room_labels",
                    onClick = viewModel::toggleRoomLabels3D
                )
                ToggleLayerChip(
                    selected = vs.doorsOpenAnimTarget,
                    label = if (vs.doorsOpenAnimTarget) AppStrings.tr(lang, "Doors Open", "द्वार खुले")
                    else AppStrings.tr(lang, "Open Doors", "द्वार खोलें"),
                    icon = Icons.Default.SensorDoor,
                    tag = "toggle_animate_doors",
                    onClick = viewModel::toggleAnimatedDoors3D
                )
                ToggleLayerChip(
                    selected = vs.showExteriorWalls,
                    label = AppStrings.tr(lang, "Walls", "दीवारें"),
                    icon = Icons.AutoMirrored.Filled.ViewSidebar,
                    tag = "toggle_walls",
                    onClick = viewModel::toggleExteriorWallsVisibility
                )
                ToggleLayerChip(
                    selected = vs.showAllFloors,
                    label = AppStrings.tr(lang, "All Floors", "सभी फ्लोर"),
                    icon = Icons.Default.Layers,
                    tag = "toggle_all_floors",
                    onClick = viewModel::toggleShowAllFloors
                )
                state.project.floors.sortedBy { it.floorIndex }.forEach { fl ->
                    val active = state.activeFloorIndex == fl.floorIndex
                    FilterChip(
                        selected = active && !vs.showAllFloors,
                        onClick = {
                            viewModel.selectFloor(fl.floorIndex)
                            if (vs.activePreset == CameraPreset.FIRST_PERSON) {
                                viewModel.setCameraPreset(CameraPreset.FIRST_PERSON)
                            }
                        },
                        label = { Text(AppStrings.floorShortName(lang, fl.floorIndex), style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            labelColor = Color.White,
                            selectedContainerColor = Color(0xFF38BDF8),
                            selectedLabelColor = Color(0xFF0F172A)
                        ),
                        border = null
                    )
                }
            }
        }
    }

    if (showLibrarySheet) {
        ComponentLibrarySheet(
            language = lang,
            initialCategory = ComponentCategory.FURNITURE,
            viewModel = viewModel,
            onDismiss = { showLibrarySheet = false }
        )
    }

    if (showValidationDialog) {
        val nav = state.navigationReport
        AlertDialog(
            onDismissRequest = { showValidationDialog = false },
            title = {
                Text(
                    text = AppStrings.tr(lang, "House Access & Path Validation", "घर का रास्ता और प्रवेश जाँच"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = AppStrings.tr(
                            lang,
                            "Accessible rooms: ${nav.accessibleRoomsCount} / ${nav.totalCheckableRooms} • Active walking routes: ${nav.routes.size}",
                            "पहुँच योग्य कमरे: ${nav.accessibleRoomsCount} / ${nav.totalCheckableRooms} • सक्रिय मार्ग: ${nav.routes.size}"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (nav.issues.isEmpty()) {
                        Text(
                            text = AppStrings.tr(
                                lang,
                                "Every room has a usable doorway, BATHROOM & TOILET are independently reachable via the passage (not through a bedroom), and all paths from MAIN GATE to MAIN ENTRANCE are clear.",
                                "हर कमरे में दरवाज़ा है, बाथरूम और टॉयलेट बिना बेडरूम से गुज़रे पैसेज से जुड़े हैं, और मेन गेट से मुख्य प्रवेश द्वार तक रास्ता साफ है।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF047857)
                        )
                    } else {
                        nav.issues.forEach { issue ->
                            Text(
                                text = "• ${if (lang == AppLanguage.HI) issue.messageHi else issue.messageEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (nav.issues.isNotEmpty()) {
                    Button(
                        onClick = {
                            viewModel.autoLayoutActiveFloor()
                            showValidationDialog = false
                        }
                    ) {
                        Text(AppStrings.tr(lang, "Auto-Fix Layout", "ऑटो-फ़िक्स प्लान"))
                    }
                }
                TextButton(onClick = { showValidationDialog = false }) {
                    Text(AppStrings.tr(lang, "Close", "बंद करें"))
                }
            }
        )
    }
}

/**
 * Projects every active-floor room center, MAIN GATE, and MAIN ENTRANCE from 3D world space
 * into live screen coordinates so users can immediately read every room directly inside the 3D view.
 */
@Composable
private fun RoomLabels3DOverlay(
    state: HouseDesignerUiState,
    viewModel: HouseDesignerViewModel,
    viewportSize: IntSize,
    modifier: Modifier = Modifier
) {
    val cameraRevision by viewModel.cameraController.cameraRevision.collectAsStateWithLifecycle()

    val wPx = viewportSize.width.toFloat()
    val hPx = viewportSize.height.toFloat()
    val cx = state.solvedPlot.centerX
    val cy = state.solvedPlot.centerY
    val storyH = state.project.style.wallHeightFt + HouseMeshBuilder.SLAB_THICKNESS_FT
    val floorY = HouseMeshBuilder.PLINTH_HEIGHT_FT + HouseMeshBuilder.SLAB_THICKNESS_FT + state.activeFloorIndex * storyH
    val labelY = floorY + if (state.viewerSettings.cutawayMode) 2.2f else 3.2f
    val nav = state.navigationReport
    val lang = state.language

    // Read cameraRevision so Compose recomposes label positions only when the camera moves
    val tickRead = cameraRevision

    Box(modifier = modifier) {
        if (tickRead >= 0L) {
            // 1. Room labels directly inside every room
            state.activeFloor.rooms.forEach { room ->
                val wx = (room.xFt + room.widthFt * 0.5f) - cx
                val wz = -((room.yFt + room.lengthFt * 0.5f) - cy)
                val projected = viewModel.cameraController.projectWorldToScreen(wx, labelY, wz, wPx, hPx)
                if (projected != null) {
                    val (px, py) = projected
                    val name = room.customName.ifBlank { AppStrings.roomTypeName(lang, room.type) }
                    val bg = when (room.type) {
                        RoomType.BATHROOM, RoomType.TOILET -> Color(0xFF0E7490)
                        RoomType.KITCHEN -> Color(0xFFC2410C)
                        RoomType.UTILITY -> Color(0xFF0369A1)
                        RoomType.STORAGE -> Color(0xFF854D0E)
                        RoomType.LIVING_ROOM -> Color(0xFF047857)
                        RoomType.PASSAGE -> Color(0xFF334155)
                        else -> BlueprintNavy
                    }
                    Floating3DLabelPill(
                        text = name,
                        bgColor = bg.copy(alpha = 0.86f),
                        textColor = Color.White,
                        xPx = px,
                        yPx = py
                    )
                }
            }

            // 2. MAIN GATE & MAIN ENTRANCE 3D Landmark Badges (on Ground Floor)
            if (state.activeFloorIndex == 0) {
                val gateWx = nav.mainGatePos.x - cx
                val gateWz = -(nav.mainGatePos.y - cy)
                viewModel.cameraController.projectWorldToScreen(gateWx, 5.2f, gateWz, wPx, hPx)?.let { (px, py) ->
                    Floating3DLabelPill(
                        text = AppStrings.tr(lang, "MAIN GATE", "मेन गेट"),
                        bgColor = Color(0xFFD97706),
                        textColor = Color(0xFF0F172A),
                        xPx = px,
                        yPx = py,
                        borderColor = Color.White
                    )
                }

                val entWx = nav.mainEntrancePos.x - cx
                val entWz = -(nav.mainEntrancePos.y - cy)
                viewModel.cameraController.projectWorldToScreen(entWx, floorY + 5.5f, entWz, wPx, hPx)?.let { (px, py) ->
                    Floating3DLabelPill(
                        text = AppStrings.tr(lang, "MAIN ENTRANCE ↑", "मुख्य प्रवेश ↑"),
                        bgColor = Color(0xFF059669),
                        textColor = Color.White,
                        xPx = px,
                        yPx = py,
                        borderColor = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun Floating3DLabelPill(
    text: String,
    bgColor: Color,
    textColor: Color,
    xPx: Float,
    yPx: Float,
    borderColor: Color = Color.White.copy(alpha = 0.55f)
) {
    Box(
        modifier = Modifier
            .offset { IntOffset((xPx - 44f).roundToInt(), (yPx - 14f).roundToInt()) }
            .background(bgColor, RoundedCornerShape(8.dp))
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun RouteDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape)
        )
        Text(text = label, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HudIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tag: String,
    containerColor: Color = BlueprintNavy.copy(alpha = 0.82f),
    contentColor: Color = Color.White,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = Modifier
            .size(46.dp)
            .background(containerColor, CircleShape)
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ToggleLayerChip(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White.copy(alpha = 0.14f),
            labelColor = Color(0xFFCBD5E1),
            iconColor = Color(0xFFCBD5E1),
            selectedContainerColor = Color(0xFF10B981),
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White
        ),
        border = null,
        modifier = Modifier.testTag(tag)
    )
}
