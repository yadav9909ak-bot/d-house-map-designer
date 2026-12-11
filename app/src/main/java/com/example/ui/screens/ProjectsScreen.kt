package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.geometry.PlotGeometrySolver
import com.example.model.AppStrings
import com.example.model.HouseProject
import com.example.ui.theme.BlueprintCobalt
import com.example.ui.theme.StructuralEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.HouseDesignerUiState
import com.example.ui.viewmodel.HouseDesignerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(
    state: HouseDesignerUiState,
    savedProjects: List<HouseProject>,
    viewModel: HouseDesignerViewModel,
    onExportPdf: () -> Unit,
    onExportPng: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = state.language
    var showNewDialog by remember { mutableStateOf(false) }
    var renamingProject by remember { mutableStateOf<HouseProject?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Current Active Design & Export Studio Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.tr(lang, "ACTIVE HOUSE DESIGN", "वर्तमान हाउस डिज़ाइन"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = state.project.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${"%.1f".format(state.solvedPlot.areaSqFt)} sq.ft  •  ${state.project.floors.size} ${AppStrings.tr(lang, "Floor(s)", "फ्लोर")}  •  ${state.project.floors.sumOf { it.rooms.size }} ${AppStrings.tr(lang, "Rooms", "कमरे")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { renamingProject = state.project }) {
                            Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.saveCurrentProject() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StructuralEmerald),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_project_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.tr(lang, "Save Local", "सेव करें"))
                        }
                        OutlinedButton(
                            onClick = { showNewDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("new_project_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.tr(lang, "New Design", "नया नक्शा"))
                        }
                    }

                    // Export 2D PDF & Export 3D PNG Buttons
                    Text(
                        text = AppStrings.tr(lang, "Export Architectural Files", "आर्किटेक्चरल फ़ाइल एक्सपोर्ट"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onExportPdf,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = BlueprintCobalt)
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.tr(lang, "2D Plan PDF", "2D प्लान PDF"), maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onExportPng,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("export_png_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, tint = WarmAmber)
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.tr(lang, "3D View PNG", "3D इमेज PNG"), maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2. Saved Projects Header
        item {
            Text(
                text = AppStrings.tr(lang, "Saved Projects (${savedProjects.size})", "सेव किए गए प्रोजेक्ट्स (${savedProjects.size})"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (savedProjects.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = AppStrings.tr(lang, "No saved designs yet. Tap 'Save Local' to store your house plan.", "अभी कोई डिज़ाइन सेव नहीं है। अपना नक्शा सेव करने के लिए 'सेव करें' दबाएँ।"),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(savedProjects, key = { it.id }) { proj ->
                val solved = remember(proj.plot) { PlotGeometrySolver.solve(proj.plot) }
                val isCurrent = proj.id == state.project.id
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = proj.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${"%.0f".format(solved.areaSqFt)} sq.ft • ${proj.floors.size} ${AppStrings.tr(lang, "Floor(s)", "फ्लोर")} • ${dateFmt.format(Date(proj.updatedAt))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    viewModel.loadProject(proj)
                                    viewModel.selectTab(AppTab.PLAN_2D)
                                }
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = "Open", tint = BlueprintCobalt)
                            }
                            IconButton(onClick = { renamingProject = proj }) {
                                Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename")
                            }
                            IconButton(onClick = { viewModel.deleteSavedProject(proj.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }

    if (showNewDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text(AppStrings.tr(lang, "Create New House Design", "नया हाउस डिज़ाइन बनाएँ")) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(AppStrings.tr(lang, "Project Name", "प्रोजेक्ट का नाम")) },
                    placeholder = { Text("e.g. Dream Villa 35×45") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createNewProject(newName.ifBlank { "My House Plan" })
                    showNewDialog = false
                    viewModel.selectTab(AppTab.PLOT)
                }) {
                    Text(AppStrings.tr(lang, "Create", "बनाएँ"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) {
                    Text(AppStrings.tr(lang, "Cancel", "रद्द करें"))
                }
            }
        )
    }

    renamingProject?.let { proj ->
        var editedName by remember(proj.id) { mutableStateOf(proj.name) }
        AlertDialog(
            onDismissRequest = { renamingProject = null },
            title = { Text(AppStrings.tr(lang, "Rename House Design", "डिज़ाइन का नाम बदलें")) },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    label = { Text(AppStrings.tr(lang, "New Name", "नया नाम")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (proj.id > 0L) {
                        viewModel.renameSavedProject(proj.id, editedName)
                    } else {
                        viewModel.saveCurrentProject(editedName)
                    }
                    renamingProject = null
                }) {
                    Text(AppStrings.tr(lang, "Save Name", "नाम सेव करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingProject = null }) {
                    Text(AppStrings.tr(lang, "Cancel", "रद्द करें"))
                }
            }
        )
    }
}
