package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.export.PdfPlanExporter
import com.example.export.PngSnapshotExporter
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.render3d.Viewport3DHandle
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.HouseDesignerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseDesignerApp(
    viewModel: HouseDesignerViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val viewportHandle = remember { Viewport3DHandle() }
    var pendingAutoPngCapture by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    fun triggerPdfExport() {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                PdfPlanExporter.exportFloorPlanPdf(context, state.project, state.solvedPlot, state.language)
            }
            if (result.success && result.file != null) {
                viewModel.showMessage(
                    AppStrings.tr(state.language, "PDF exported: ${result.fileName}", "PDF तैयार: ${result.fileName}")
                )
                PdfPlanExporter.shareFile(
                    context,
                    result.file,
                    "application/pdf",
                    AppStrings.tr(state.language, "Share 2D Floor Plan PDF", "2D नक्शा PDF शेयर करें")
                )
            } else {
                viewModel.showMessage(result.error ?: "PDF export failed")
            }
        }
    }

    fun triggerPngCaptureNow() {
        if (state.activeTab != AppTab.VIEW_3D) {
            pendingAutoPngCapture = true
            viewModel.selectTab(AppTab.VIEW_3D)
            return
        }
        viewportHandle.capturePng { rawBitmap ->
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    PngSnapshotExporter.saveAndPreparePng(context, rawBitmap, state.project, state.solvedPlot)
                }
                rawBitmap.recycle()
                if (result.success && result.file != null) {
                    viewModel.showMessage(
                        AppStrings.tr(state.language, "3D PNG saved: ${result.fileName}", "3D PNG सेव: ${result.fileName}")
                    )
                    PdfPlanExporter.shareFile(
                        context,
                        result.file,
                        "image/png",
                        AppStrings.tr(state.language, "Share 3D House Image", "3D हाउस इमेज शेयर करें")
                    )
                } else {
                    viewModel.showMessage(result.error ?: "PNG export failed")
                }
            }
        }
    }

    // If PNG export was clicked from Projects tab, switch to 3D tab, wait for GL frame, then capture!
    LaunchedEffect(state.activeTab, pendingAutoPngCapture) {
        if (pendingAutoPngCapture && state.activeTab == AppTab.VIEW_3D) {
            delay(450L)
            pendingAutoPngCapture = false
            triggerPngCaptureNow()
        }
    }

    val isFullScreen3D = state.activeTab == AppTab.VIEW_3D && state.viewerSettings.isFullScreen
    val lang = state.language

    if (state.fatalError != null) {
        AppErrorScreen(
            title = AppStrings.tr(lang, "Something Went Wrong", "कुछ तकनीकी समस्या आ गई"),
            message = state.fatalError!!,
            onRetry = { viewModel.initializeStarterProject() },
            onResetDefault = { viewModel.resetToDefaultDesign() }
        )
        return
    }

    if (isFullScreen3D) {
        Box(modifier = Modifier.fillMaxSize()) {
            Viewer3DScreen(
                state = state,
                viewModel = viewModel,
                viewportHandle = viewportHandle,
                onExportPng = ::triggerPngCaptureNow,
                modifier = Modifier.fillMaxSize()
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            )
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BlueprintNavy,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(WarmAmber)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Architecture,
                                contentDescription = null,
                                tint = BlueprintNavy,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = AppStrings.tr(lang, "3D House Map Designer", "3D हाउस मैप डिज़ाइनर"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.project.name} • ${"%.0f".format(state.solvedPlot.areaSqFt)} sq.ft",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBFDBFE),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.saveCurrentProject() },
                        modifier = Modifier.testTag("topbar_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = AppStrings.tr(lang, "Save", "सेव")
                        )
                    }
                    // Bilingual EN / हिं Toggle Pill
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { viewModel.toggleLanguage() }
                            .testTag("language_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LangChip("EN", selected = lang == AppLanguage.EN)
                            LangChip("हिं", selected = lang == AppLanguage.HI)
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                windowInsets = WindowInsets.navigationBars,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                NavigationBarItem(
                    selected = state.activeTab == AppTab.PLOT,
                    onClick = { viewModel.selectTab(AppTab.PLOT) },
                    icon = { Icon(Icons.Default.SquareFoot, contentDescription = null) },
                    label = { Text(AppStrings.tr(lang, "Plot", "प्लॉट"), maxLines = 1) },
                    modifier = Modifier.testTag("nav_tab_plot")
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.PLAN_2D,
                    onClick = { viewModel.selectTab(AppTab.PLAN_2D) },
                    icon = { Icon(Icons.Default.GridView, contentDescription = null) },
                    label = { Text(AppStrings.tr(lang, "2D Plan", "2D नक्शा"), maxLines = 1) },
                    modifier = Modifier.testTag("nav_tab_plan")
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.VIEW_3D,
                    onClick = { viewModel.selectTab(AppTab.VIEW_3D) },
                    icon = { Icon(Icons.Default.ViewInAr, contentDescription = null) },
                    label = { Text(AppStrings.tr(lang, "3D View", "3D मॉडल"), maxLines = 1) },
                    modifier = Modifier.testTag("nav_tab_3d")
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.PROJECTS,
                    onClick = { viewModel.selectTab(AppTab.PROJECTS) },
                    icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                    label = { Text(AppStrings.tr(lang, "Projects", "प्रोजेक्ट्स"), maxLines = 1) },
                    modifier = Modifier.testTag("nav_tab_projects")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (state.isLoadingInitial) {
                LinearProgressIndicator(
                    color = WarmAmber,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            state.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.dismissError() }) {
                            Text(AppStrings.tr(lang, "Dismiss", "बंद करें"))
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (state.activeTab) {
                    AppTab.PLOT -> PlotScreen(state = state, viewModel = viewModel)
                    AppTab.PLAN_2D -> FloorPlanScreen(state = state, viewModel = viewModel)
                    AppTab.VIEW_3D -> Viewer3DScreen(
                        state = state,
                        viewModel = viewModel,
                        viewportHandle = viewportHandle,
                        onExportPng = ::triggerPngCaptureNow
                    )
                    AppTab.PROJECTS -> ProjectsScreen(
                        state = state,
                        savedProjects = savedProjects,
                        viewModel = viewModel,
                        onExportPdf = ::triggerPdfExport,
                        onExportPng = ::triggerPngCaptureNow
                    )
                }
            }
        }
    }
}

@Composable
private fun LangChip(text: String, selected: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) WarmAmber else Color.Transparent)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) BlueprintNavy else Color.White
        )
    }
}

@Composable
fun AppErrorScreen(
    title: String,
    message: String,
    onRetry: () -> Unit,
    onResetDefault: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_error_screen")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(22.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onResetDefault,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("error_reset_default_button")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Reset Plan")
                        }
                        Button(
                            onClick = onRetry,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("error_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Retry")
                        }
                    }
                }
            }
        }
    }
}
