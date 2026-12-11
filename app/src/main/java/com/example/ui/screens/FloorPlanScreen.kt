package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SensorDoor
import androidx.compose.material.icons.filled.Stairs
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Window
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.CatalogObjectItem
import com.example.model.ComponentCategory
import com.example.model.OpeningItem
import com.example.model.OpeningType
import com.example.model.RoomItem
import com.example.model.RoomType
import com.example.model.StairItem
import com.example.ui.components.CatalogObjectResizeDialog
import com.example.ui.components.ComponentLibrarySheet
import com.example.ui.components.FloorPlan2DCanvas
import com.example.ui.components.OpeningEditorDialog
import com.example.ui.components.StairEditorDialog
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.HouseDesignerUiState
import com.example.ui.viewmodel.HouseDesignerViewModel
import com.example.ui.viewmodel.SelectedPlanElement

@Composable
fun FloorPlanScreen(
    state: HouseDesignerUiState,
    viewModel: HouseDesignerViewModel,
    modifier: Modifier = Modifier
) {
    val lang = state.language
    val floor = state.activeFloor
    var zoom by remember { mutableFloatStateOf(1f) }
    var showAddRoomDialog by remember { mutableStateOf(false) }
    var showLegendDialog by remember { mutableStateOf(false) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var showSpacePlanDialog by remember { mutableStateOf(false) }
    var editingRoom by remember { mutableStateOf<RoomItem?>(null) }
    var editingOpening by remember { mutableStateOf<OpeningItem?>(null) }
    var editingStair by remember { mutableStateOf<StairItem?>(null) }
    var editingObject by remember { mutableStateOf<CatalogObjectItem?>(null) }
    var libraryCategoryToOpen by remember { mutableStateOf<ComponentCategory?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Multi-Floor Switcher Bar + Snap-to-Walls Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            state.project.floors.sortedBy { it.floorIndex }.forEach { fl ->
                val isSelected = fl.floorIndex == state.activeFloorIndex
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.selectFloor(fl.floorIndex) },
                    label = { Text(AppStrings.floorShortName(lang, fl.floorIndex), fontWeight = FontWeight.Bold) },
                    trailingIcon = if (fl.floorIndex > 0 && isSelected) {
                        {
                            IconButton(
                                onClick = { viewModel.removeFloor(fl.floorIndex) },
                                modifier = Modifier
                                    .size(20.dp)
                                    .testTag("remove_floor_${fl.floorIndex}")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove floor", modifier = Modifier.size(14.dp))
                            }
                        }
                    } else null,
                    modifier = Modifier.testTag("floor_tab_${fl.floorIndex}")
                )
            }

            if (state.project.floors.size < 3) {
                OutlinedButton(
                    onClick = { viewModel.addFloor(copyFromBelow = true) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("add_floor_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(AppStrings.tr(lang, "Add Floor", "फ्लोर जोड़ें"), style = MaterialTheme.typography.labelMedium)
                }
            }

            FilterChip(
                selected = state.snapToWallsEnabled,
                onClick = viewModel::toggleSnapToWalls,
                leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text(AppStrings.tr(lang, "Wall Snap", "वॉल स्नैप"), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("toggle_wall_snap")
            )

            FilterChip(
                selected = state.viewerSettings.showWalkingRoutes,
                onClick = viewModel::toggleWalkingRoutes,
                leadingIcon = { Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text(AppStrings.tr(lang, "Routes", "रास्ते"), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("toggle_2d_routes")
            )

            FilterChip(
                selected = state.viewerSettings.highlightRoutes,
                onClick = viewModel::toggleHighlightRoutes,
                leadingIcon = { Icon(Icons.Default.Highlight, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text(AppStrings.tr(lang, "Highlight", "हाइलाइट"), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("toggle_2d_highlight")
            )

            FilterChip(
                selected = showLegendDialog,
                onClick = { showLegendDialog = true },
                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text(AppStrings.tr(lang, "Legend", "संकेत सूची"), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("open_2d_legend_button")
            )

            FilterChip(
                selected = showSpacePlanDialog,
                onClick = { showSpacePlanDialog = true },
                leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text(AppStrings.tr(lang, "Area Plan", "एरिया प्लान"), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("open_2d_space_plan_button")
            )
        }

        // 2. Quick Add Rooms & Complete Construction Library Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { libraryCategoryToOpen = ComponentCategory.FURNITURE },
                colors = ButtonDefaults.buttonColors(containerColor = WarmAmber),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("open_library_button")
            ) {
                Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(AppStrings.tr(lang, "3D Library", "3D लाइब्रेरी"), fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = { showAddRoomDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_room_button")
            ) {
                Icon(Icons.Default.MeetingRoom, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(AppStrings.tr(lang, "+ Room", "+ कमरा"))
            }
            FilledTonalButton(
                onClick = { libraryCategoryToOpen = ComponentCategory.DOORS },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_door_button")
            ) {
                Icon(Icons.Default.DoorFront, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(AppStrings.tr(lang, "+ Doors", "+ दरवाज़े"))
            }
            FilledTonalButton(
                onClick = { libraryCategoryToOpen = ComponentCategory.WINDOWS },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_window_button")
            ) {
                Icon(Icons.Default.Window, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(AppStrings.tr(lang, "+ Windows", "+ खिड़की"))
            }
            FilledTonalButton(
                onClick = { libraryCategoryToOpen = ComponentCategory.STAIRS },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_stair_button")
            ) {
                Icon(Icons.Default.Stairs, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(AppStrings.tr(lang, "+ Stairs", "+ सीढ़ी"))
            }
            OutlinedButton(
                onClick = { viewModel.autoLayoutActiveFloor() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("auto_layout_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(AppStrings.tr(lang, "Auto Plan", "ऑटो प्लान"))
            }
        }

        // 3. Interactive Drag & Drop 2D Blueprint Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            FloorPlan2DCanvas(
                solvedPlot = state.solvedPlot,
                floor = floor,
                navigationReport = state.navigationReport,
                showWalkingRoutes = state.viewerSettings.showWalkingRoutes,
                highlightRoutes = state.viewerSettings.highlightRoutes,
                selectedElement = state.selectedElement,
                language = lang,
                zoomMultiplier = zoom,
                onSelectElement = viewModel::selectPlanElement,
                onMoveRoom = viewModel::moveRoom,
                onMoveOpening = viewModel::moveOpening,
                onMoveStair = viewModel::moveStair,
                onMoveCatalogObject = viewModel::moveCatalogObject,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("floor_plan_2d_canvas")
            )

            // Live Architectural Access Validation Pill on Top-Left
            val nav = state.navigationReport
            val isOk = nav.isValid && nav.issues.isEmpty()
            Surface(
                color = if (isOk) Color(0xFF065F46).copy(alpha = 0.92f) else Color(0xFFB91C1C).copy(alpha = 0.92f),
                shape = RoundedCornerShape(10.dp),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clickable { showValidationDialog = true }
                    .testTag("validation_badge_2d")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isOk) {
                            AppStrings.tr(lang, "✓ ${nav.accessibleRoomsCount}/${nav.totalCheckableRooms} Rooms Accessible", "✓ ${nav.accessibleRoomsCount}/${nav.totalCheckableRooms} कमरे सुलभ")
                        } else {
                            AppStrings.tr(lang, "${nav.issues.size} Access Issue(s) • Tap", "${nav.issues.size} रास्ता समस्या • टैप करें")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { zoom = (zoom + 0.2f).coerceAtMost(2.2f) },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = AppStrings.tr(lang, "Zoom In", "ज़ूम इन"))
                }
                FilledTonalIconButton(
                    onClick = { zoom = (zoom - 0.2f).coerceAtLeast(0.75f) },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.ZoomOut, contentDescription = AppStrings.tr(lang, "Zoom Out", "ज़ूम आउट"))
                }
            }
        }

        // 4. Contextual Inspector Card for Selected Room / Door / Window / Stair / 3D Component
        SelectedElementInspector(
            state = state,
            lang = lang,
            onEditRoom = { editingRoom = it },
            onEditOpening = { editingOpening = it },
            onEditStair = { editingStair = it },
            onEditObject = { editingObject = it },
            viewModel = viewModel
        )
    }

    // Construction Components Library Bottom Sheet
    libraryCategoryToOpen?.let { startCat ->
        ComponentLibrarySheet(
            language = lang,
            initialCategory = startCat,
            viewModel = viewModel,
            onDismiss = { libraryCategoryToOpen = null }
        )
    }

    if (showAddRoomDialog) {
        RoomEditorDialog(
            lang = lang,
            initialRoom = null,
            onDismiss = { showAddRoomDialog = false },
            onConfirm = { type, name, w, l ->
                viewModel.addRoom(type, name, w, l)
                showAddRoomDialog = false
            }
        )
    }

    editingRoom?.let { target ->
        RoomEditorDialog(
            lang = lang,
            initialRoom = target,
            onDismiss = { editingRoom = null },
            onConfirm = { type, name, w, l ->
                viewModel.updateRoomDetails(target.id, type, name, w, l)
                editingRoom = null
            }
        )
    }

    editingOpening?.let { target ->
        OpeningEditorDialog(
            language = lang,
            opening = target,
            onDismiss = { editingOpening = null },
            onSave = { w, h, sill, dStyle, dMat, wStyle, isOpen ->
                viewModel.updateOpening(target.id, w, h, sill, dStyle, dMat, wStyle, isOpen)
                editingOpening = null
            }
        )
    }

    editingStair?.let { target ->
        StairEditorDialog(
            language = lang,
            stair = target,
            onDismiss = { editingStair = null },
            onSave = { sStyle, w, l, handrails ->
                viewModel.updateStair(target.id, sStyle, w, l, handrails)
                editingStair = null
            }
        )
    }

    editingObject?.let { target ->
        CatalogObjectResizeDialog(
            language = lang,
            item = target,
            onDismiss = { editingObject = null },
            onSave = { w, d, h ->
                viewModel.resizeCatalogObject(target.id, w, d, h)
                editingObject = null
            }
        )
    }

    if (showLegendDialog) {
        FloorPlanLegendDialog(
            lang = lang,
            onDismiss = { showLegendDialog = false }
        )
    }

    if (showValidationDialog) {
        val nav = state.navigationReport
        AlertDialog(
            onDismissRequest = { showValidationDialog = false },
            title = {
                Text(
                    text = AppStrings.tr(lang, "Room Access & Path Check", "कमरे व मार्ग सत्यापन"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = AppStrings.tr(
                            lang,
                            "Accessible Rooms: ${nav.accessibleRoomsCount} / ${nav.totalCheckableRooms}",
                            "सुलभ कमरे: ${nav.accessibleRoomsCount} / ${nav.totalCheckableRooms}"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (nav.issues.isEmpty()) {
                        Text(
                            text = AppStrings.tr(
                                lang,
                                "All rooms have usable doors, BATHROOM & TOILET are reachable without crossing a bedroom, and all walking paths are unobstructed.",
                                "सभी कमरों में दरवाज़े हैं, बाथरूम और टॉयलेट बिना बेडरूम पार किए पहुँच योग्य हैं, और सभी रास्ते खुले हैं।"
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
                        Text(AppStrings.tr(lang, "Auto-Fix Plan", "ऑटो-फ़िक्स प्लान"))
                    }
                }
                TextButton(onClick = { showValidationDialog = false }) {
                    Text(AppStrings.tr(lang, "Close", "बंद करें"))
                }
            }
        )
    }

    if (showSpacePlanDialog) {
        AlertDialog(
            onDismissRequest = { showSpacePlanDialog = false },
            modifier = Modifier.testTag("space_plan_summary_dialog"),
            title = {
                Text(
                    text = AppStrings.tr(lang, "Smart Area & Room Breakdown", "स्मार्ट एरिया और कमरे विवरण"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.example.ui.components.SmartSpacePlanCard(
                        report = state.spacePlanReport,
                        language = lang,
                        onRegenerate = {
                            viewModel.regenerateSmartSpacePlan(flipOrientation = false)
                            showSpacePlanDialog = false
                        },
                        onFlipOrientation = {
                            viewModel.regenerateSmartSpacePlan(flipOrientation = true)
                            showSpacePlanDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpacePlanDialog = false }) {
                    Text(AppStrings.tr(lang, "Close", "बंद करें"))
                }
            }
        )
    }
}

@Composable
private fun FloorPlanLegendDialog(
    lang: AppLanguage,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("floor_plan_legend_dialog"),
        title = {
            Text(
                text = AppStrings.tr(lang, "2D Floor Plan Legend", "2D नक्शा संकेत सूची (Legend)"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendRow(Color(0xFFD97706), AppStrings.tr(lang, "MAIN GATE — Compound entrance & front boundary wall", "मेन गेट — बाहरी कंपाउंड दीवार और मुख्य द्वार"))
                LegendRow(Color(0xFF047857), AppStrings.tr(lang, "MAIN ENTRANCE — Front house door with inward arrow", "मुख्य प्रवेश — अंदर की ओर तीर वाला घर का मुख्य दरवाज़ा"))
                LegendRow(Color(0xFFB45309), AppStrings.tr(lang, "Door & Swing Arc — Dashed quarter-circle shows opening direction", "दरवाज़ा व स्विंग आर्क — खुलने की दिशा दिखाता है"))
                LegendRow(Color(0xFF0284C7), AppStrings.tr(lang, "Window — Double-line glazed wall opening", "खिड़की — डबल-लाइन काँच की खिड़की"))
                LegendRow(Color(0xFF334155), AppStrings.tr(lang, "Stairs (UP) — Step treads & climb direction", "सीढ़ियाँ (UP) — ऊपर जाने की दिशा"))
                LegendRow(Color(0xFF10B981), AppStrings.tr(lang, "Green Route — Main Gate → Main Entrance → Living Room", "हरा मार्ग — मेन गेट → मुख्य प्रवेश → लिविंग रूम"))
                LegendRow(Color(0xFF2563EB), AppStrings.tr(lang, "Blue Route — Passage → Bedrooms", "नीला मार्ग — पैसेज → बेडरूम"))
                LegendRow(Color(0xFFEA580C), AppStrings.tr(lang, "Orange Route — Living / Passage → Kitchen & Dining", "नारंगी मार्ग — लिविंग / पैसेज → किचन और डाइनिंग"))
                LegendRow(Color(0xFF0891B2), AppStrings.tr(lang, "Cyan Route — Passage → Independent BATHROOM & TOILET", "सियान मार्ग — पैसेज → स्वतंत्र बाथरूम और टॉयलेट"))
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(AppStrings.tr(lang, "Got It", "समझ गया"))
            }
        }
    )
}

@Composable
private fun LegendRow(dotColor: Color, text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(10.dp)
                .background(dotColor, CircleShape)
        )
        Text(text = text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SelectedElementInspector(
    state: HouseDesignerUiState,
    lang: AppLanguage,
    onEditRoom: (RoomItem) -> Unit,
    onEditOpening: (OpeningItem) -> Unit,
    onEditStair: (StairItem) -> Unit,
    onEditObject: (CatalogObjectItem) -> Unit,
    viewModel: HouseDesignerViewModel
) {
    val sel = state.selectedElement
    val floor = state.activeFloor

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        when (sel) {
            is SelectedPlanElement.Room -> {
                val room = floor.rooms.firstOrNull { it.id == sel.id }
                if (room != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = room.customName.ifBlank { AppStrings.roomTypeName(lang, room.type) },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${"%.1f".format(room.widthFt)} × ${"%.1f".format(room.lengthFt)} ft (${"%.0f".format(room.areaSqFt)} sq.ft)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalButton(onClick = { onEditRoom(room) }, modifier = Modifier.testTag("edit_selected_room")) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(AppStrings.tr(lang, "Resize", "आकार"))
                            }
                            IconButton(onClick = { viewModel.deleteRoom(room.id) }, modifier = Modifier.testTag("delete_selected_room")) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            is SelectedPlanElement.Opening -> {
                val op = floor.openings.firstOrNull { it.id == sel.id }
                if (op != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val title = if (op.type == OpeningType.DOOR) {
                                AppStrings.doorStyleName(lang, op.doorStyle)
                            } else {
                                AppStrings.windowStyleName(lang, op.windowStyle)
                            }
                            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${"%.1f".format(op.widthFt)}'×${"%.1f".format(op.heightFt)}' • ${op.rotationDeg}°",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (op.type == OpeningType.DOOR) {
                                IconButton(
                                    onClick = { viewModel.toggleSingleDoorOpen(op.id) },
                                    modifier = Modifier.testTag("toggle_single_door_open")
                                ) {
                                    Icon(
                                        Icons.Default.SensorDoor,
                                        contentDescription = "Open/Close Door",
                                        tint = if (op.isOpen) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            IconButton(onClick = { onEditOpening(op) }, modifier = Modifier.testTag("edit_selected_opening")) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = { viewModel.rotateOpening(op.id) }) {
                                Icon(Icons.Default.Rotate90DegreesCw, contentDescription = "Rotate")
                            }
                            IconButton(onClick = { viewModel.deleteOpening(op.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            is SelectedPlanElement.Stair -> {
                val st = floor.stairs.firstOrNull { it.id == sel.id }
                if (st != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(AppStrings.stairStyleName(lang, st.style), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(
                                text = "${"%.1f".format(st.widthFt)}' × ${"%.1f".format(st.lengthFt)}' • ${st.rotationDeg}°",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { onEditStair(st) }, modifier = Modifier.testTag("edit_selected_stair")) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Stair")
                            }
                            IconButton(onClick = { viewModel.rotateStair(st.id) }) {
                                Icon(Icons.Default.Rotate90DegreesCw, contentDescription = "Rotate")
                            }
                            IconButton(onClick = { viewModel.deleteStair(st.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            is SelectedPlanElement.CatalogObject -> {
                val obj = floor.objects.firstOrNull { it.id == sel.id }
                if (obj != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.catalogObjectName(lang, obj.type),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${"%.1f".format(obj.widthFt)}'×${"%.1f".format(obj.depthFt)}'×${"%.1f".format(obj.heightFt)}' • ${obj.rotationDeg}°",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { onEditObject(obj) }, modifier = Modifier.testTag("edit_selected_object")) {
                                Icon(Icons.Default.Edit, contentDescription = "Resize")
                            }
                            IconButton(onClick = { viewModel.rotateCatalogObject(obj.id) }, modifier = Modifier.testTag("rotate_selected_object")) {
                                Icon(Icons.Default.Rotate90DegreesCw, contentDescription = "Rotate")
                            }
                            IconButton(onClick = { viewModel.deleteCatalogObject(obj.id) }, modifier = Modifier.testTag("delete_selected_object")) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppStrings.tr(
                            lang,
                            "${floor.rooms.size} Rooms • ${floor.openings.size} Doors/Win • ${floor.objects.size} Objects",
                            "${floor.rooms.size} कमरे • ${floor.openings.size} द्वार/खिड़की • ${floor.objects.size} ऑब्जेक्ट्स"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = AppStrings.tr(lang, "Tap item to edit", "एडिट हेतु टैप करें"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomEditorDialog(
    lang: AppLanguage,
    initialRoom: RoomItem?,
    onDismiss: () -> Unit,
    onConfirm: (RoomType, String, Float, Float) -> Unit
) {
    var selectedType by remember { mutableStateOf(initialRoom?.type ?: RoomType.BEDROOM) }
    var customName by remember { mutableStateOf(initialRoom?.customName ?: "") }
    var widthStr by remember { mutableStateOf((initialRoom?.widthFt ?: selectedType.defaultWidthFt).toString()) }
    var lengthStr by remember { mutableStateOf((initialRoom?.lengthFt ?: selectedType.defaultLengthFt).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialRoom == null) AppStrings.tr(lang, "Add Custom Room", "नया कमरा जोड़ें")
                else AppStrings.tr(lang, "Edit Room Dimensions", "कमरे का आकार बदलें"),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = AppStrings.tr(lang, "Room Type", "कमरे का प्रकार"), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoomType.entries.forEach { rt ->
                        FilterChip(
                            selected = selectedType == rt,
                            onClick = {
                                selectedType = rt
                                if (initialRoom == null) {
                                    widthStr = rt.defaultWidthFt.toInt().toString()
                                    lengthStr = rt.defaultLengthFt.toInt().toString()
                                }
                            },
                            label = { Text(AppStrings.roomTypeName(lang, rt)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text(AppStrings.tr(lang, "Room Label (Optional)", "कमरे का नाम (वैकल्पिक)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = widthStr,
                        onValueChange = { widthStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(lang, "Width (ft)", "चौड़ाई (फीट)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lengthStr,
                        onValueChange = { lengthStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(lang, "Length (ft)", "लंबाई (फीट)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = widthStr.toFloatOrNull() ?: selectedType.defaultWidthFt
                    val l = lengthStr.toFloatOrNull() ?: selectedType.defaultLengthFt
                    onConfirm(selectedType, customName, w, l)
                },
                modifier = Modifier.testTag("confirm_room_dialog")
            ) {
                Text(AppStrings.tr(lang, "Save Room", "कमरा सेव करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(AppStrings.tr(lang, "Cancel", "रद्द करें")) }
        }
    )
}
