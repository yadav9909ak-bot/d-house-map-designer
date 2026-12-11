package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Countertops
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Fence
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Shower
import androidx.compose.material.icons.filled.Stairs
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.CatalogObjectItem
import com.example.model.CatalogObjectType
import com.example.model.ComponentCategory
import com.example.model.DoorMaterial
import com.example.model.DoorStyle
import com.example.model.OpeningItem
import com.example.model.OpeningType
import com.example.model.StairItem
import com.example.model.StairStyle
import com.example.model.WindowStyle
import com.example.ui.theme.BlueprintCobalt
import com.example.ui.viewmodel.HouseDesignerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComponentLibrarySheet(
    language: AppLanguage,
    initialCategory: ComponentCategory = ComponentCategory.DOORS,
    viewModel: HouseDesignerViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeCategory by remember { mutableStateOf(initialCategory) }
    var selectedDoorMaterial by remember { mutableStateOf(DoorMaterial.WOOD) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = AppStrings.tr(language, "House Construction Library (3D)", "हाउस कंस्ट्रक्शन लाइब्रेरी (3D)"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Category Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComponentCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { activeCategory = cat },
                        label = { Text(AppStrings.categoryName(language, cat), fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("lib_cat_${cat.name.lowercase()}")
                    )
                }
            }

            when (activeCategory) {
                ComponentCategory.DOORS -> {
                    // Door Material selector (Wood / Glass / Metal)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.tr(language, "Material:", "मटेरियल:"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        DoorMaterial.entries.forEach { mat ->
                            FilterChip(
                                selected = selectedDoorMaterial == mat,
                                onClick = { selectedDoorMaterial = mat },
                                label = { Text(AppStrings.doorMaterialName(language, mat)) },
                                modifier = Modifier.testTag("door_mat_${mat.name.lowercase()}")
                            )
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        items(DoorStyle.entries) { dStyle ->
                            LibraryItemCard(
                                title = AppStrings.doorStyleName(language, dStyle),
                                subtitle = "${"%.1f".format(dStyle.defaultWidthFt)}' × ${"%.1f".format(dStyle.defaultHeightFt)}' • ${AppStrings.doorMaterialName(language, selectedDoorMaterial)}",
                                icon = Icons.Default.DoorFront,
                                accentColor = Color(selectedDoorMaterial.leafColorHex),
                                tag = "add_door_${dStyle.name.lowercase()}",
                                onClick = {
                                    viewModel.addDoor(dStyle, selectedDoorMaterial)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                ComponentCategory.WINDOWS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.heightIn(max = 320.dp)
                    ) {
                        items(WindowStyle.entries) { wStyle ->
                            LibraryItemCard(
                                title = AppStrings.windowStyleName(language, wStyle),
                                subtitle = "${"%.1f".format(wStyle.defaultWidthFt)}' × ${"%.1f".format(wStyle.defaultHeightFt)}' (Sill ${"%.0f".format(wStyle.defaultSillFt)}')",
                                icon = Icons.Default.Window,
                                accentColor = Color(0xFF0284C7),
                                tag = "add_window_${wStyle.name.lowercase()}",
                                onClick = {
                                    viewModel.addWindow(wStyle)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                ComponentCategory.STAIRS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.heightIn(max = 320.dp)
                    ) {
                        items(StairStyle.entries) { sStyle ->
                            LibraryItemCard(
                                title = AppStrings.stairStyleName(language, sStyle),
                                subtitle = "${"%.1f".format(sStyle.defaultWidthFt)}' × ${"%.1f".format(sStyle.defaultLengthFt)}' • Handrails",
                                icon = Icons.Default.Stairs,
                                accentColor = Color(0xFFD97706),
                                tag = "add_stair_${sStyle.name.lowercase()}",
                                onClick = {
                                    viewModel.addStair(sStyle)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                else -> {
                    val itemsForCat = remember(activeCategory) {
                        CatalogObjectType.entries.filter { it.category == activeCategory }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.heightIn(max = 380.dp)
                    ) {
                        items(itemsForCat) { objType ->
                            LibraryItemCard(
                                title = AppStrings.catalogObjectName(language, objType),
                                subtitle = "${"%.1f".format(objType.defaultWidthFt)}' × ${"%.1f".format(objType.defaultDepthFt)}' × ${"%.1f".format(objType.defaultHeightFt)}'",
                                icon = iconForObject(objType),
                                accentColor = Color(objType.planColorHex),
                                tag = "add_obj_${objType.name.lowercase()}",
                                onClick = {
                                    viewModel.addCatalogObject(objType)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryItemCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.35f))
            ) {
                Icon(icon, contentDescription = null, tint = BlueprintCobalt, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun iconForObject(type: CatalogObjectType): ImageVector = when (type) {
    CatalogObjectType.BED -> Icons.Default.Bed
    CatalogObjectType.SOFA -> Icons.Default.Weekend
    CatalogObjectType.DINING_TABLE -> Icons.Default.TableRestaurant
    CatalogObjectType.CHAIR -> Icons.Default.Chair
    CatalogObjectType.TV_UNIT -> Icons.Default.Tv
    CatalogObjectType.REFRIGERATOR -> Icons.Default.Kitchen
    CatalogObjectType.KITCHEN_PLATFORM, CatalogObjectType.KITCHEN_CABINET, CatalogObjectType.CHIMNEY, CatalogObjectType.SINK -> Icons.Default.Countertops
    CatalogObjectType.BATHTUB -> Icons.Default.Bathtub
    CatalogObjectType.SHOWER, CatalogObjectType.WASHBASIN, CatalogObjectType.TOILET, CatalogObjectType.WATER_TAP -> Icons.Default.Shower
    CatalogObjectType.AIR_CONDITIONER, CatalogObjectType.CEILING_FAN, CatalogObjectType.EXHAUST_FAN -> Icons.Default.AcUnit
    CatalogObjectType.LIGHT_FIXTURE -> Icons.Default.Lightbulb
    CatalogObjectType.SWITCH_BOARD, CatalogObjectType.PLUG_SOCKET -> Icons.Default.Bolt
    CatalogObjectType.GARDEN_PATCH -> Icons.Default.Park
    CatalogObjectType.PARKING_BAY -> Icons.Default.DirectionsCar
    else -> Icons.Default.Fence
}

// ==================== EDIT DIALOGS FOR DOORS, WINDOWS, STAIRS & 3D OBJECTS ====================

@Composable
fun OpeningEditorDialog(
    language: AppLanguage,
    opening: OpeningItem,
    onDismiss: () -> Unit,
    onSave: (Float, Float, Float, DoorStyle, DoorMaterial, WindowStyle, Boolean) -> Unit
) {
    var widthStr by remember { mutableStateOf("%.1f".format(opening.widthFt)) }
    var heightStr by remember { mutableStateOf("%.1f".format(opening.heightFt)) }
    var sillStr by remember { mutableStateOf("%.1f".format(opening.sillHeightFt)) }
    var doorStyle by remember { mutableStateOf(opening.doorStyle) }
    var doorMaterial by remember { mutableStateOf(opening.doorMaterial) }
    var windowStyle by remember { mutableStateOf(opening.windowStyle) }
    var isOpen by remember { mutableStateOf(opening.isOpen) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (opening.type == OpeningType.DOOR) AppStrings.tr(language, "Edit Door", "दरवाज़ा एडिट करें")
                else AppStrings.tr(language, "Edit Window", "खिड़की एडिट करें")
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (opening.type == OpeningType.DOOR) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DoorStyle.entries.forEach { ds ->
                            FilterChip(
                                selected = doorStyle == ds,
                                onClick = {
                                    doorStyle = ds
                                    widthStr = "%.1f".format(ds.defaultWidthFt)
                                    heightStr = "%.1f".format(ds.defaultHeightFt)
                                },
                                label = { Text(AppStrings.doorStyleName(language, ds)) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DoorMaterial.entries.forEach { dm ->
                            FilterChip(
                                selected = doorMaterial == dm,
                                onClick = { doorMaterial = dm },
                                label = { Text(AppStrings.doorMaterialName(language, dm)) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(AppStrings.tr(language, "Door Open in 3D", "3D में दरवाज़ा खुला रखें"))
                        Switch(checked = isOpen, onCheckedChange = { isOpen = it })
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WindowStyle.entries.forEach { ws ->
                            FilterChip(
                                selected = windowStyle == ws,
                                onClick = {
                                    windowStyle = ws
                                    widthStr = "%.1f".format(ws.defaultWidthFt)
                                    heightStr = "%.1f".format(ws.defaultHeightFt)
                                    sillStr = "%.1f".format(ws.defaultSillFt)
                                },
                                label = { Text(AppStrings.windowStyleName(language, ws)) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = widthStr,
                        onValueChange = { widthStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(language, "Width (ft)", "चौड़ाई (ft)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightStr,
                        onValueChange = { heightStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(language, "Height (ft)", "ऊँचाई (ft)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (opening.type == OpeningType.WINDOW) {
                    OutlinedTextField(
                        value = sillStr,
                        onValueChange = { sillStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(language, "Sill Height from Floor (ft)", "फर्श से ऊँचाई (ft)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    widthStr.toFloatOrNull() ?: opening.widthFt,
                    heightStr.toFloatOrNull() ?: opening.heightFt,
                    sillStr.toFloatOrNull() ?: opening.sillHeightFt,
                    doorStyle,
                    doorMaterial,
                    windowStyle,
                    isOpen
                )
            }) { Text(AppStrings.tr(language, "Apply", "लागू करें")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(AppStrings.tr(language, "Cancel", "रद्द")) }
        }
    )
}

@Composable
fun StairEditorDialog(
    language: AppLanguage,
    stair: StairItem,
    onDismiss: () -> Unit,
    onSave: (StairStyle, Float, Float, Boolean) -> Unit
) {
    var style by remember { mutableStateOf(stair.style) }
    var wStr by remember { mutableStateOf("%.1f".format(stair.widthFt)) }
    var lStr by remember { mutableStateOf("%.1f".format(stair.lengthFt)) }
    var handrails by remember { mutableStateOf(stair.hasHandrails) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AppStrings.tr(language, "Edit Staircase", "सीढ़ी एडिट करें")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StairStyle.entries.forEach { ss ->
                        FilterChip(
                            selected = style == ss,
                            onClick = {
                                style = ss
                                wStr = "%.1f".format(ss.defaultWidthFt)
                                lStr = "%.1f".format(ss.defaultLengthFt)
                            },
                            label = { Text(AppStrings.stairStyleName(language, ss)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wStr,
                        onValueChange = { wStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(language, "Width (ft)", "चौड़ाई (ft)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lStr,
                        onValueChange = { lStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(language, "Length (ft)", "लंबाई (ft)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(AppStrings.tr(language, "Handrails", "हैंडरेल"))
                    Switch(checked = handrails, onCheckedChange = { handrails = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    style,
                    wStr.toFloatOrNull() ?: stair.widthFt,
                    lStr.toFloatOrNull() ?: stair.lengthFt,
                    handrails
                )
            }) { Text(AppStrings.tr(language, "Apply", "लागू करें")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(AppStrings.tr(language, "Cancel", "रद्द")) }
        }
    )
}

@Composable
fun CatalogObjectResizeDialog(
    language: AppLanguage,
    item: CatalogObjectItem,
    onDismiss: () -> Unit,
    onSave: (Float, Float, Float) -> Unit
) {
    var wStr by remember { mutableStateOf("%.1f".format(item.widthFt)) }
    var dStr by remember { mutableStateOf("%.1f".format(item.depthFt)) }
    var hStr by remember { mutableStateOf("%.1f".format(item.heightFt)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${AppStrings.tr(language, "Resize", "आकार बदलें")}: ${AppStrings.catalogObjectName(language, item.type)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wStr,
                        onValueChange = { wStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(language, "Width (ft)", "चौड़ाई")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dStr,
                        onValueChange = { dStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(AppStrings.tr(language, "Depth (ft)", "गहराई")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = hStr,
                    onValueChange = { hStr = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(AppStrings.tr(language, "Height (ft)", "ऊँचाई (ft)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    wStr.toFloatOrNull() ?: item.widthFt,
                    dStr.toFloatOrNull() ?: item.depthFt,
                    hStr.toFloatOrNull() ?: item.heightFt
                )
            }) { Text(AppStrings.tr(language, "Save Size", "सेव करें")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(AppStrings.tr(language, "Cancel", "रद्द")) }
        }
    )
}
