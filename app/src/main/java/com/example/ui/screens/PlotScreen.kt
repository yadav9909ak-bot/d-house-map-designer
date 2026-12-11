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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.CeilingStyle
import com.example.model.FloorMaterial
import com.example.model.IrregularConstraintType
import com.example.model.PlotShapeMode
import com.example.model.PlotSpec
import com.example.model.RoofStyle
import com.example.model.WallMaterial
import com.example.render3d.House3DViewport
import com.example.render3d.Viewport3DHandle
import com.example.ui.components.PlotPreviewCanvas
import com.example.ui.components.SmartSpacePlanCard
import com.example.ui.theme.BlueprintCobalt
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.StructuralEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.HouseDesignerUiState
import com.example.ui.viewmodel.HouseDesignerViewModel
import kotlin.math.roundToInt

private val ExteriorSwatches = listOf(
    0xFFF2ECE1L, 0xFFE5DFD3L, 0xFFF8FAFC, 0xFFFDE68A, 0xFFFED7AA, 0xFFCBD5E1, 0xFFD6D3D1
)
private val InteriorSwatches = listOf(
    0xFFFAF8F5L, 0xFFF1F5F9, 0xFFFEF9C3, 0xFFECFDF5, 0xFFFCE7F3, 0xFFE0F2FE
)
private val RoofSwatches = listOf(
    0xFF8C4A32L, 0xFF475569L, 0xFF7C2D12L, 0xFF1E3A5FL, 0xFF3F6212L, 0xFF57534EL
)

private enum class PlotPreviewMode { OUTLINE_2D, MODEL_3D }

@Composable
fun PlotScreen(
    state: HouseDesignerUiState,
    viewModel: HouseDesignerViewModel,
    modifier: Modifier = Modifier
) {
    val lang = state.language
    val plot = state.project.plot
    val solved = state.solvedPlot
    val style = state.project.style
    var previewMode by remember { mutableStateOf(PlotPreviewMode.OUTLINE_2D) }
    val preview3DHandle = remember { Viewport3DHandle() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live 2D Plot Outline + Live Real 3D Plot Model Switcher
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp)
        ) {
            if (previewMode == PlotPreviewMode.OUTLINE_2D) {
                PlotPreviewCanvas(
                    solvedPlot = solved,
                    language = lang,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("plot_preview_canvas")
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.5.dp, Color(0xFF284B70), RoundedCornerShape(18.dp))
                ) {
                    House3DViewport(
                        meshData = state.plotPreviewMeshData,
                        cameraController = viewModel.plotPreviewCamera,
                        handle = preview3DHandle,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("plot_3d_preview_viewport")
                    )
                    Surface(
                        color = BlueprintNavy.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${"%.0f".format(solved.areaSqFt)} sq.ft • 3D Plot",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = BlueprintNavy.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = AppStrings.tr(lang, "Drag to rotate 3D plot", "3D प्लॉट घुमाने के लिए ड्रैग करें"),
                            color = Color(0xFFE2E8F0),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Sleek Bottom-Right 2D / 3D Plot Preview Toggle Pill
            Surface(
                color = BlueprintNavy.copy(alpha = 0.90f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PreviewModePill(
                        label = AppStrings.tr(lang, "2D Plot", "2D प्लॉट"),
                        selected = previewMode == PlotPreviewMode.OUTLINE_2D,
                        tag = "toggle_plot_2d_preview",
                        onClick = { previewMode = PlotPreviewMode.OUTLINE_2D }
                    )
                    PreviewModePill(
                        label = AppStrings.tr(lang, "3D Plot", "3D प्लॉट"),
                        selected = previewMode == PlotPreviewMode.MODEL_3D,
                        tag = "toggle_plot_3d_preview",
                        onClick = { previewMode = PlotPreviewMode.MODEL_3D }
                    )
                }
            }
        }

        // Validation Error Banner if invalid
        if (!solved.isValid && solved.errors.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plot_error_banner")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            solved.errors.forEach { err ->
                                Text(
                                    text = if (lang == AppLanguage.HI) err.messageHi else err.messageEn,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (solved.validDiagonalRange != null && plot.shapeMode == PlotShapeMode.IRREGULAR) {
                        OutlinedButton(
                            onClick = viewModel::autoFitDiagonal,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("auto_fit_diagonal_button")
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.tr(lang, "Auto-Fit Valid Diagonal", "सही विकर्ण ऑटो-सेट करें"))
                        }
                    }
                }
            }
        } else {
            // Area & Perimeter Summary Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatMiniCard(
                    label = AppStrings.tr(lang, "Total Plot Area", "कुल प्लॉट क्षेत्रफल"),
                    value = "${"%.1f".format(solved.areaSqFt)} sq.ft",
                    accent = StructuralEmerald,
                    modifier = Modifier.weight(1f)
                )
                StatMiniCard(
                    label = AppStrings.tr(lang, "Perimeter", "परिमाप"),
                    value = "${"%.1f".format(solved.perimeterFt)} ft",
                    accent = BlueprintCobalt,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Quick Plot Presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PresetChip("20×30 ft", "preset_20x30") {
                viewModel.applyPlotPreset(PlotSpec(PlotShapeMode.RECTANGULAR, 20f, 20f, 30f, 30f, diagonalAcFt = 36.1f))
            }
            PresetChip("30×40 ft", "preset_30x40") {
                viewModel.applyPlotPreset(PlotSpec(PlotShapeMode.RECTANGULAR, 30f, 30f, 40f, 40f, diagonalAcFt = 50f))
            }
            PresetChip("35×50 ft", "preset_35x50") {
                viewModel.applyPlotPreset(PlotSpec(PlotShapeMode.RECTANGULAR, 35f, 35f, 50f, 50f, diagonalAcFt = 61.0f))
            }
            PresetChip("40×60 ft", "preset_40x60") {
                viewModel.applyPlotPreset(PlotSpec(PlotShapeMode.RECTANGULAR, 40f, 40f, 60f, 60f, diagonalAcFt = 72.1f))
            }
            PresetChip(AppStrings.tr(lang, "Irregular Plot", "तिरछा प्लॉट"), "preset_irregular") {
                viewModel.applyPlotPreset(
                    PlotSpec(
                        shapeMode = PlotShapeMode.IRREGULAR,
                        frontFt = 32f,
                        backFt = 26f,
                        leftFt = 42f,
                        rightFt = 38f,
                        constraintType = IrregularConstraintType.DIAGONAL,
                        diagonalAcFt = 47f,
                        cornerAngleADeg = 84f
                    )
                )
            }
        }

        // 3. Land Measurement Input Card (All 4 Sides + Diagonal ALWAYS Editable)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = AppStrings.tr(lang, "Land Measurements (Feet)", "ज़मीन की माप (फीट में)"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                // Shape Mode Toggle (Rectangular vs Irregular)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = plot.shapeMode == PlotShapeMode.RECTANGULAR,
                        onClick = { viewModel.updatePlotShapeMode(PlotShapeMode.RECTANGULAR) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("mode_rectangular")
                    ) {
                        Text(AppStrings.tr(lang, "Rectangular", "आयताकार"), maxLines = 1)
                    }
                    SegmentedButton(
                        selected = plot.shapeMode == PlotShapeMode.IRREGULAR,
                        onClick = { viewModel.updatePlotShapeMode(PlotShapeMode.IRREGULAR) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("mode_irregular")
                    ) {
                        Text(AppStrings.tr(lang, "Irregular 4-Side", "तिरछा 4-भुजा"), maxLines = 1)
                    }
                }

                // All 4 Side Inputs ALWAYS editable in 2x2 Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NumericFeetField(
                        label = AppStrings.tr(lang, "Front Side (ft)", "सामने भुजा (फीट)"),
                        value = plot.frontFt,
                        onValueChange = { viewModel.updatePlotSides(frontFt = it) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_front_ft")
                    )
                    NumericFeetField(
                        label = AppStrings.tr(lang, "Back Side (ft)", "पीछे भुजा (फीट)"),
                        value = plot.backFt,
                        onValueChange = { viewModel.updatePlotSides(backFt = it) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_back_ft")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NumericFeetField(
                        label = AppStrings.tr(lang, "Left Side (ft)", "बाएँ भुजा (फीट)"),
                        value = plot.leftFt,
                        onValueChange = { viewModel.updatePlotSides(leftFt = it) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_left_ft")
                    )
                    NumericFeetField(
                        label = AppStrings.tr(lang, "Right Side (ft)", "दाएँ भुजा (फीट)"),
                        value = plot.rightFt,
                        onValueChange = { viewModel.updatePlotSides(rightFt = it) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_right_ft")
                    )
                }

                // Irregular geometry constraint toggle (Diagonal vs Corner Angle)
                if (plot.shapeMode == PlotShapeMode.IRREGULAR) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = plot.constraintType == IrregularConstraintType.DIAGONAL,
                            onClick = { viewModel.updateIrregularConstraint(IrregularConstraintType.DIAGONAL) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("constraint_diagonal")
                        ) {
                            Text(AppStrings.tr(lang, "Diagonal AC", "विकर्ण (Diagonal)"), maxLines = 1)
                        }
                        SegmentedButton(
                            selected = plot.constraintType == IrregularConstraintType.CORNER_ANGLE,
                            onClick = { viewModel.updateIrregularConstraint(IrregularConstraintType.CORNER_ANGLE) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("constraint_angle")
                        ) {
                            Text(AppStrings.tr(lang, "Corner Angle", "कोने का कोण"), maxLines = 1)
                        }
                    }
                }

                // Diagonal Input ALWAYS accessible (or Corner Angle slider if explicitly selected in Irregular mode)
                if (plot.shapeMode == PlotShapeMode.RECTANGULAR || plot.constraintType == IrregularConstraintType.DIAGONAL) {
                    val rangeHint = solved.validDiagonalRange?.let {
                        AppStrings.tr(
                            lang,
                            "Diagonal for irregular plot (Valid: ${"%.1f".format(it.start)} – ${"%.1f".format(it.endInclusive)} ft)",
                            "तिरछे प्लॉट के लिए विकर्ण (मान्य: ${"%.1f".format(it.start)} – ${"%.1f".format(it.endInclusive)} फीट)"
                        )
                    } ?: ""
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        NumericFeetField(
                            label = AppStrings.tr(lang, "Diagonal Measurement (ft)", "विकर्ण माप (फीट)"),
                            value = plot.diagonalAcFt,
                            supportingText = rangeHint,
                            onValueChange = { viewModel.updatePlotSides(diagonalAcFt = it) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_diagonal_ft")
                        )
                        if (plot.shapeMode == PlotShapeMode.IRREGULAR) {
                            OutlinedButton(
                                onClick = viewModel::autoFitDiagonal,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .height(52.dp)
                                    .testTag("auto_diagonal_chip")
                            ) {
                                Text(AppStrings.tr(lang, "Auto", "ऑटो"), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = AppStrings.tr(lang, "Front-Left Corner Angle", "सामने-बाएँ कोने का कोण"),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${"%.0f".format(plot.cornerAngleADeg)}°",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = plot.cornerAngleADeg.coerceIn(35f, 145f),
                            onValueChange = { viewModel.updatePlotSides(cornerAngleADeg = it.roundToInt().toFloat()) },
                            valueRange = 35f..145f,
                            modifier = Modifier.testTag("slider_corner_angle")
                        )
                    }
                }
            }
        }

        // Primary CTA -> Generate 3D House (placed prominently right after measurements!)
        Button(
            onClick = { viewModel.generate3DHouse() },
            enabled = solved.isValid,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("generate_3d_button")
        ) {
            Icon(Icons.Default.ViewInAr, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = AppStrings.tr(lang, "Generate 3D House", "3D हाउस बनाएँ"),
                style = MaterialTheme.typography.labelLarge
            )
        }

        // 3B. Live Intelligent Automatic Space Planning & Area Calculator Card
        if (solved.isValid) {
            SmartSpacePlanCard(
                report = state.spacePlanReport,
                language = lang,
                onRegenerate = { viewModel.regenerateSmartSpacePlan(flipOrientation = false) },
                onFlipOrientation = { viewModel.regenerateSmartSpacePlan(flipOrientation = true) },
                onOpen2DPlan = { viewModel.selectTab(AppTab.PLAN_2D) }
            )
        }

        // 4. 3D Wall & Roof Structure Settings Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = AppStrings.tr(lang, "3D Wall & Roof Settings", "3D दीवार और छत सेटिंग्स"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                // Wall Height Slider (default 10 ft)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = AppStrings.tr(lang, "Wall Height", "दीवार की ऊँचाई"),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${"%.1f".format(style.wallHeightFt)} ft",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = style.wallHeightFt,
                        onValueChange = { viewModel.updateWallHeight((it * 2f).roundToInt() / 2f) },
                        valueRange = 8f..16f,
                        steps = 15,
                        modifier = Modifier.testTag("slider_wall_height")
                    )
                }

                // Wall Thickness Chips (default 9 inches)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = AppStrings.tr(lang, "Wall Thickness (Inches)", "दीवार की मोटाई (इंच)"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(4.5f, 6f, 9f, 12f, 15f).forEach { thick ->
                            val label = if (thick == 4.5f) "4.5\"" else "${thick.toInt()}\""
                            FilterChip(
                                selected = kotlin.math.abs(style.wallThicknessInches - thick) < 0.2f,
                                onClick = { viewModel.updateWallThicknessInches(thick) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // Roof Style Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = AppStrings.tr(lang, "Roof Style", "छत का डिज़ाइन"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoofStyle.entries.forEach { rStyle ->
                            FilterChip(
                                selected = style.roofStyle == rStyle,
                                onClick = { viewModel.updateRoofStyle(rStyle) },
                                label = { Text(AppStrings.roofStyleName(lang, rStyle)) }
                            )
                        }
                    }
                }

                // Wall Material Selector (Plaster, Brick, Stone, Concrete)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = AppStrings.tr(lang, "Wall Material", "दीवार मटेरियल"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WallMaterial.entries.forEach { wMat ->
                            FilterChip(
                                selected = style.wallMaterial == wMat,
                                onClick = { viewModel.updateWallMaterial(wMat) },
                                label = { Text(AppStrings.wallMaterialName(lang, wMat)) },
                                modifier = Modifier.testTag("wall_mat_${wMat.name.lowercase()}")
                            )
                        }
                    }
                }

                // Flooring Material Selector (Tiles, Marble, Granite, Wood)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = AppStrings.tr(lang, "Flooring Material", "फर्श मटेरियल"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FloorMaterial.entries.forEach { fMat ->
                            FilterChip(
                                selected = style.floorMaterial == fMat,
                                onClick = { viewModel.updateFloorMaterial(fMat) },
                                label = { Text(AppStrings.floorMaterialName(lang, fMat)) },
                                modifier = Modifier.testTag("floor_mat_${fMat.name.lowercase()}")
                            )
                        }
                    }
                }

                // Ceiling Design Selector (Plain, Coffered POP, Wooden Beams)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = AppStrings.tr(lang, "Ceiling Design", "सीलिंग डिज़ाइन"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CeilingStyle.entries.forEach { cStyle ->
                            FilterChip(
                                selected = style.ceilingStyle == cStyle,
                                onClick = { viewModel.updateCeilingStyle(cStyle) },
                                label = { Text(AppStrings.ceilingStyleName(lang, cStyle)) },
                                modifier = Modifier.testTag("ceiling_style_${cStyle.name.lowercase()}")
                            )
                        }
                    }
                }

                // Paint Color Swatches
                ColorSwatchRow(
                    title = AppStrings.tr(lang, "Exterior Wall Color", "बाहरी दीवार का रंग"),
                    swatches = ExteriorSwatches,
                    selected = style.exteriorWallColor,
                    onSelect = viewModel::updateExteriorColor
                )
                ColorSwatchRow(
                    title = AppStrings.tr(lang, "Interior Wall Color", "अंदरूनी दीवार का रंग"),
                    swatches = InteriorSwatches,
                    selected = style.interiorWallColor,
                    onSelect = viewModel::updateInteriorColor
                )
                ColorSwatchRow(
                    title = AppStrings.tr(lang, "Roof & Parapet Color", "छत का रंग"),
                    swatches = RoofSwatches,
                    selected = style.roofColor,
                    onSelect = viewModel::updateRoofColor
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PreviewModePill(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) WarmAmber else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) BlueprintNavy else Color.White
        )
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PresetChip(label: String, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun NumericFeetField(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supportingText: String = ""
) {
    val formatted = remember(value) {
        if (value == value.toInt().toFloat()) value.toInt().toString() else "%.1f".format(value)
    }
    var text by remember { mutableStateOf(formatted) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value, isFocused) {
        if (!isFocused) {
            text = formatted
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            // Allow digits and at most one decimal point
            var seenDot = false
            val filtered = buildString {
                for (c in raw) {
                    if (c.isDigit()) {
                        append(c)
                    } else if (c == '.' && !seenDot) {
                        seenDot = true
                        append(c)
                    }
                }
            }
            text = filtered
            filtered.toFloatOrNull()?.let(onValueChange)
        },
        label = { Text(label, maxLines = 1) },
        supportingText = if (supportingText.isNotBlank()) {
            { Text(supportingText, style = MaterialTheme.typography.labelSmall) }
        } else null,
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.onFocusChanged { focusState ->
            isFocused = focusState.isFocused
            if (!focusState.isFocused) {
                text = formatted
            }
        }
    )
}

@Composable
private fun ColorSwatchRow(
    title: String,
    swatches: List<Long>,
    selected: Long,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            swatches.forEach { hex ->
                val isSelected = hex == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (isSelected) 3.dp else 1.5.dp,
                            color = if (isSelected) BlueprintCobalt else Color(0xFF94A3B8),
                            shape = CircleShape
                        )
                        .clickable { onSelect(hex) }
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
