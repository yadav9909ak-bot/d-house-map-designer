package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Roofing
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.SensorDoor
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppStrings
import com.example.model.CameraPreset
import com.example.model.ComponentCategory
import com.example.render3d.House3DViewport
import com.example.render3d.Viewport3DHandle
import com.example.ui.components.ComponentLibrarySheet
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.StructuralEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.HouseDesignerUiState
import com.example.ui.viewmodel.HouseDesignerViewModel
import com.example.ui.viewmodel.SelectedPlanElement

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

    if (vs.isFullScreen) {
        BackHandler { viewModel.toggleFullScreen3D() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFD6E8F8))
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

        // 2. Top Floating Camera Preset Selector Row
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
                            containerColor = BlueprintNavy.copy(alpha = 0.78f),
                            labelColor = Color.White,
                            selectedContainerColor = WarmAmber,
                            selectedLabelColor = Color(0xFF0F172A)
                        ),
                        border = null,
                        modifier = Modifier.testTag("camera_preset_${preset.name.lowercase()}")
                    )
                }
            }

            Surface(
                color = BlueprintNavy.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp)
            ) {
                val hint = if (vs.activePreset == CameraPreset.FIRST_PERSON) {
                    AppStrings.tr(lang, "Drag to look 360° • Use arrows below to walk inside", "360° देखने के लिए ड्रैग करें • नीचे के तीर से अंदर चलें")
                } else {
                    AppStrings.tr(lang, "Drag to rotate 360° • Pinch to zoom • Tap + to add 3D objects", "360° घुमाएँ • पिंच ज़ूम • + से 3D ऑब्जेक्ट्स जोड़ें")
                }
                Text(
                    text = hint,
                    color = Color(0xFFE2E8F0),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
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

        // 4A. Floating Selected 3D Component Move / Rotate / Delete Mini-Bar (when an item is selected in 3D!)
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
                        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Move Left", tint = Color.White)
                    }
                    IconButton(onClick = { viewModel.nudgeSelectedObject(0f, 1f) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Back", tint = Color.White)
                    }
                    IconButton(onClick = { viewModel.nudgeSelectedObject(0f, -1f) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Front", tint = Color.White)
                    }
                    IconButton(onClick = { viewModel.nudgeSelectedObject(1f, 0f) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Move Right", tint = Color.White)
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
                            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Left", tint = Color.White)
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
                            Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Right", tint = Color.White)
                        }
                    }
                }
            }
        }

        // 5. Bottom Visibility & Door Animation Toggles
        Surface(
            color = BlueprintNavy.copy(alpha = 0.88f),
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
                    selected = vs.doorsOpenAnimTarget,
                    label = if (vs.doorsOpenAnimTarget) AppStrings.tr(lang, "Doors Open", "द्वार खुले")
                    else AppStrings.tr(lang, "Open Doors", "द्वार खोलें"),
                    icon = Icons.Default.SensorDoor,
                    tag = "toggle_animate_doors",
                    onClick = viewModel::toggleAnimatedDoors3D
                )
                ToggleLayerChip(
                    selected = vs.showRoof,
                    label = AppStrings.tr(lang, "Roof", "छत"),
                    icon = Icons.Default.Roofing,
                    tag = "toggle_roof",
                    onClick = viewModel::toggleRoofVisibility
                )
                ToggleLayerChip(
                    selected = vs.showExteriorWalls,
                    label = AppStrings.tr(lang, "Walls", "दीवारें"),
                    icon = Icons.Default.ViewSidebar,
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
