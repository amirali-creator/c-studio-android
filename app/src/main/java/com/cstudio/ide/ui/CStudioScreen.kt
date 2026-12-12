package com.cstudio.ide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cstudio.ide.data.ProjectRepository
import com.cstudio.ide.editor.CSyntaxVisualTransformation
import com.cstudio.ide.model.BottomPanelTab
import com.cstudio.ide.model.CStandard
import com.cstudio.ide.model.DiagnosticSeverity
import com.cstudio.ide.model.SidebarTab
import com.cstudio.ide.model.ThemeMode
import com.cstudio.ide.ui.theme.LocalCStudioPalette
import com.cstudio.ide.viewmodel.IdeUiState
import com.cstudio.ide.viewmodel.IdeViewModel

@Composable
fun CStudioScreen(viewModel: IdeViewModel) {
    val state by viewModel.uiState.collectAsState()
    val palette = LocalCStudioPalette.current

    var sidebarWidthDp by remember { mutableFloatStateOf(260f) }
    var bottomHeightDp by remember { mutableFloatStateOf(220f) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.isCtrlPressed) {
                    when (event.key) {
                        Key.Enter -> {
                            viewModel.buildProject(thenRun = true)
                            true
                        }
                        Key.B -> {
                            viewModel.toggleSidebar()
                            true
                        }
                        Key.J -> {
                            viewModel.toggleBottomPanel()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        // 1. TOP IDE TOOLBAR
        TopIdeBar(
            state = state,
            onBuild = { viewModel.buildProject(thenRun = false) },
            onRun = { viewModel.runCompiledProgram() },
            onBuildAndRun = { viewModel.buildProject(thenRun = true) },
            onStop = { viewModel.stopExecution() },
            onSelectStandard = { viewModel.updateStandard(it) },
            onOpenSettings = { showSettingsDialog = true }
        )

        // 2. MAIN WORKSPACE ROW
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Activity Rail
            Column(
                modifier = Modifier
                    .width(46.dp)
                    .fillMaxHeight()
                    .background(palette.surface)
                    .border(width = 1.dp, color = palette.border)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RailButton(
                    icon = Icons.Default.Folder,
                    active = state.sidebarOpen && state.sidebarTab == SidebarTab.EXPLORER,
                    contentDesc = "Project Explorer",
                    onClick = { viewModel.toggleSidebar(SidebarTab.EXPLORER) }
                )
                RailButton(
                    icon = Icons.Default.MenuBook,
                    active = state.sidebarOpen && state.sidebarTab == SidebarTab.DOCS,
                    contentDesc = "C Standard Docs",
                    onClick = { viewModel.toggleSidebar(SidebarTab.DOCS) }
                )
                RailButton(
                    icon = Icons.Default.Memory,
                    active = state.sidebarOpen && state.sidebarTab == SidebarTab.TOOLCHAIN,
                    contentDesc = "Toolchain & Flags",
                    onClick = { viewModel.toggleSidebar(SidebarTab.TOOLCHAIN) }
                )
            }

            // Resizable Left Sidebar
            if (state.sidebarOpen) {
                Box(
                    modifier = Modifier
                        .width(sidebarWidthDp.dp)
                        .fillMaxHeight()
                        .background(palette.surface)
                ) {
                    SidebarContent(
                        state = state,
                        onSelectProject = { viewModel.selectProject(it) },
                        onOpenFile = { viewModel.openFile(it) },
                        onDeleteFile = { viewModel.deleteFile(it) },
                        onNewFileClick = { showNewFileDialog = true },
                        onNewProjectClick = { showNewProjectDialog = true },
                        onUpdateBuildConfig = { viewModel.updateBuildConfig(it) }
                    )
                }

                // Vertical Splitter
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(palette.border)
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                sidebarWidthDp = (sidebarWidthDp + dragAmount.x / density).coerceIn(200f, 420f)
                            }
                        }
                )
            }

            // Center Editor + Bottom Tool Window
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Multi-file Tabs
                EditorTabBar(
                    state = state,
                    onSelectTab = { viewModel.openFile(it) },
                    onCloseTab = { viewModel.closeTab(it) }
                )

                // C Code Editor
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    CCodeEditor(
                        content = state.activeFileContent,
                        fontSizeSp = state.settings.fontSizeSp,
                        lineHeightMultiplier = state.settings.lineHeightMultiplier,
                        isLight = palette.isLight,
                        onContentChange = { viewModel.updateActiveFileContent(it) }
                    )
                }

                // Resizable Bottom Panel
                if (state.bottomPanelOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(palette.border)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    bottomHeightDp = (bottomHeightDp - dragAmount.y / density).coerceIn(140f, 440f)
                                }
                            }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bottomHeightDp.dp)
                            .background(palette.surface)
                    ) {
                        BottomToolWindow(
                            state = state,
                            onSelectTab = { viewModel.toggleBottomPanel(it) },
                            onClose = { viewModel.toggleBottomPanel() },
                            onSendStdin = { viewModel.sendStdinLine(it) },
                            onClearRun = { viewModel.clearRunOutput() },
                            onOpenDiagnosticFile = { viewModel.openFile(it) },
                            onRunTerminalCmd = { viewModel.runTerminalCommand(it) }
                        )
                    }
                }
            }
        }

        // 3. COMPACT STATUS FOOTER
        val errorCount = state.diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
        val warningCount = state.diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(palette.surface)
                .border(width = 1.dp, color = palette.border)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$errorCount Errors · $warningCount Warnings",
                    color = if (errorCount > 0) palette.red else palette.textMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable { viewModel.toggleBottomPanel(BottomPanelTab.PROBLEMS) }
                )
                Text(
                    text = state.activeProject?.buildConfig?.standard?.label ?: "C17",
                    color = palette.purple,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = state.statusMessage,
                    color = palette.green,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = state.activeProject?.activeFile ?: "No file",
                color = palette.textMuted,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }

    if (showSettingsDialog) {
        SettingsDialog(
            state = state,
            onUpdate = { viewModel.updateSettings(it) },
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showNewFileDialog) {
        NewItemDialog(
            title = "New C / Header File",
            placeholder = "functions.c or functions.h",
            onConfirm = { name ->
                viewModel.createFile(name)
                showNewFileDialog = false
            },
            onDismiss = { showNewFileDialog = false }
        )
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            onConfirm = { name, multi ->
                viewModel.createProject(name, multi)
                showNewProjectDialog = false
            },
            onDismiss = { showNewProjectDialog = false }
        )
    }
}

@Composable
private fun TopIdeBar(
    state: IdeUiState,
    onBuild: () -> Unit,
    onRun: () -> Unit,
    onBuildAndRun: () -> Unit,
    onStop: () -> Unit,
    onSelectStandard: (CStandard) -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalCStudioPalette.current
    val currentStd = state.activeProject?.buildConfig?.standard ?: CStandard.C17

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(palette.surface)
            .border(width = 1.dp, color = palette.border)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "C Studio",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Text(text = "/", color = palette.border)
            Text(
                text = state.activeProject?.name ?: "",
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = currentStd.label,
                color = palette.purple,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                    .clickable {
                        val all = CStandard.entries
                        val next = all[(all.indexOf(currentStd) + 1) % all.size]
                        onSelectStandard(next)
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolbarActionButton(
                label = if (state.isBuilding) "Building..." else "Build",
                icon = Icons.Default.Build,
                tint = palette.blue,
                filled = false,
                onClick = onBuild
            )
            ToolbarActionButton(
                label = "Run",
                icon = Icons.Default.PlayArrow,
                tint = palette.green,
                filled = false,
                onClick = onRun
            )
            ToolbarActionButton(
                label = "Build & Run",
                icon = Icons.Default.PlayArrow,
                tint = Color.White,
                filled = true,
                fillColor = Color(0xFF16A34A),
                onClick = onBuildAndRun
            )
            if (state.isRunning) {
                ToolbarActionButton(
                    label = "Stop",
                    icon = Icons.Default.Stop,
                    tint = Color.White,
                    filled = true,
                    fillColor = Color(0xFFDC2626),
                    onClick = onStop
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = palette.textSecondary)
            }
        }
    }
}

@Composable
private fun ToolbarActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    filled: Boolean,
    fillColor: Color = Color.Transparent,
    onClick: () -> Unit
) {
    val palette = LocalCStudioPalette.current
    Row(
        modifier = Modifier
            .height(34.dp)
            .background(if (filled) fillColor else palette.canvas, RoundedCornerShape(6.dp))
            .border(1.dp, if (filled) fillColor else palette.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            color = if (filled) Color.White else palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RailButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    contentDesc: String,
    onClick: () -> Unit
) {
    val palette = LocalCStudioPalette.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(if (active) palette.purple.copy(alpha = 0.2f) else Color.Transparent, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = if (active) palette.purple else palette.textMuted,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun SidebarContent(
    state: IdeUiState,
    onSelectProject: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onNewFileClick: () -> Unit,
    onNewProjectClick: () -> Unit,
    onUpdateBuildConfig: ((com.cstudio.ide.model.BuildConfig) -> com.cstudio.ide.model.BuildConfig) -> Unit
) {
    val palette = LocalCStudioPalette.current
    val activeProject = state.activeProject

    when (state.sidebarTab) {
        SidebarTab.EXPLORER -> {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Projects & Files", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row {
                        IconButton(onClick = onNewFileClick, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Add, contentDescription = "New File", tint = palette.blue, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Project Switcher Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.projects.forEach { proj ->
                        val selected = proj.id == activeProject?.id
                        Text(
                            text = proj.name,
                            color = if (selected) palette.purple else palette.textMuted,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .background(if (selected) palette.purple.copy(alpha = 0.16f) else palette.canvas, RoundedCornerShape(4.dp))
                                .border(1.dp, if (selected) palette.purple else palette.border, RoundedCornerShape(4.dp))
                                .clickable { onSelectProject(proj.id) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "+ Project",
                        color = palette.green,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                            .clickable(onClick = onNewProjectClick)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Spacer(Modifier.height(6.dp))

                LazyColumn(modifier = Modifier.weight(1f)) {
                    val files = activeProject?.files ?: emptyList()
                    items(files, key = { it.relativePath }) { file ->
                        val isSelected = file.relativePath == activeProject?.activeFile
                        val iconTint = when {
                            file.isDirectory -> palette.orange
                            file.relativePath.endsWith(".c") -> palette.blue
                            file.relativePath.endsWith(".h") -> palette.purple
                            else -> palette.green
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) palette.purple.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { if (!file.isDirectory) onOpenFile(file.relativePath) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = if (file.isDirectory) Icons.Default.Folder else Icons.Default.Code,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = file.relativePath,
                                    color = if (isSelected) palette.textPrimary else palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            if (file.relativePath != "main.c") {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = palette.textMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { onDeleteFile(file.relativePath) }
                                )
                            }
                        }
                    }
                }
            }
        }

        SidebarTab.DOCS -> {
            Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                Text("C Standard Library", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ProjectRepository.STANDARD_C_DOCS, key = { it.name }) { doc ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.canvas, RoundedCornerShape(6.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(doc.name, color = palette.blue, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text(doc.header, color = palette.orange, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                            Text(doc.signature, color = palette.purple, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text(doc.summary, color = palette.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                        }
                    }
                }
            }
        }

        SidebarTab.TOOLCHAIN -> {
            val cfg = activeProject?.buildConfig
            val tc = state.toolchainStatus
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Toolchain & Flags", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.canvas, RoundedCornerShape(6.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(tc?.compilerName ?: "Clang / LLVM", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = if (tc?.available == true) "Installed (${tc.arch})" else "Companion toolchain required (${tc?.arch ?: "arm64-v8a"})",
                        color = if (tc?.available == true) palette.green else palette.orange,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(tc?.versionLine ?: "", color = palette.textMuted, fontSize = 11.sp)
                }

                if (cfg != null) {
                    FlagToggleRow("-Wall", "Common warnings", cfg.warningsAll) { checked ->
                        onUpdateBuildConfig { it.copy(warningsAll = checked) }
                    }
                    FlagToggleRow("-Wextra", "Extra strict warnings", cfg.warningsExtra) { checked ->
                        onUpdateBuildConfig { it.copy(warningsExtra = checked) }
                    }
                    FlagToggleRow("-Werror", "Treat warnings as errors", cfg.warningsAsErrors) { checked ->
                        onUpdateBuildConfig { it.copy(warningsAsErrors = checked) }
                    }
                    FlagToggleRow("-pedantic", "Strict ISO C", cfg.pedantic) { checked ->
                        onUpdateBuildConfig { it.copy(pedantic = checked) }
                    }
                    FlagToggleRow("-g", "Debug symbols", cfg.debugSymbols) { checked ->
                        onUpdateBuildConfig { it.copy(debugSymbols = checked) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlagToggleRow(flag: String, desc: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalCStudioPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.canvas, RoundedCornerShape(6.dp))
            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(flag, color = palette.orange, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            Text(desc, color = palette.textMuted, fontSize = 11.sp)
        }
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EditorTabBar(
    state: IdeUiState,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit
) {
    val palette = LocalCStudioPalette.current
    val tabs = state.activeProject?.openTabs ?: emptyList()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .background(palette.surface)
            .border(1.dp, palette.border)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val active = tab == state.activeProject?.activeFile
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(if (active) palette.canvas else palette.surface)
                    .border(width = 1.dp, color = palette.border)
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = tab.substringAfterLast('/'),
                    color = if (active) palette.textPrimary else palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close tab",
                    tint = palette.textMuted,
                    modifier = Modifier
                        .size(13.dp)
                        .clickable { onCloseTab(tab) }
                )
            }
        }
    }
}

@Composable
private fun CCodeEditor(
    content: String,
    fontSizeSp: Int,
    lineHeightMultiplier: Float,
    isLight: Boolean,
    onContentChange: (String) -> Unit
) {
    val palette = LocalCStudioPalette.current
    val lineCount = remember(content) { content.count { it == '\n' } + 1 }
    val scrollVertical = rememberScrollState()
    val scrollHorizontal = rememberScrollState()
    val highlighter = remember(isLight) { CSyntaxVisualTransformation(isLight) }
    val lineHeightSp = (fontSizeSp * lineHeightMultiplier).sp

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .verticalScroll(scrollVertical)
    ) {
        // Line Number Gutter
        Column(
            modifier = Modifier
                .width(48.dp)
                .background(palette.surface)
                .padding(top = 12.dp, bottom = 48.dp, end = 8.dp),
            horizontalAlignment = Alignment.End
        ) {
            for (line in 1..lineCount) {
                Text(
                    text = line.toString(),
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSizeSp.sp,
                    lineHeight = lineHeightSp
                )
            }
        }

        // Editable Highlighted Code Surface
        BasicTextField(
            value = content,
            onValueChange = onContentChange,
            textStyle = TextStyle(
                color = palette.textPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp
            ),
            cursorBrush = SolidColor(palette.purple),
            visualTransformation = highlighter,
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollHorizontal)
                .padding(start = 12.dp, top = 12.dp, end = 24.dp, bottom = 48.dp)
        )
    }
}

@Composable
private fun BottomToolWindow(
    state: IdeUiState,
    onSelectTab: (BottomPanelTab) -> Unit,
    onClose: () -> Unit,
    onSendStdin: (String) -> Unit,
    onClearRun: () -> Unit,
    onOpenDiagnosticFile: (String) -> Unit,
    onRunTerminalCmd: (String) -> Unit
) {
    val palette = LocalCStudioPalette.current
    var stdinDraft by remember { mutableStateOf("") }
    var termDraft by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
        // Tab bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(palette.surface)
                .border(1.dp, palette.border)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BottomTabChip("Run", Icons.Default.PlayArrow, palette.green, state.bottomPanelTab == BottomPanelTab.RUN) {
                    onSelectTab(BottomPanelTab.RUN)
                }
                BottomTabChip("Build", Icons.Default.Build, palette.blue, state.bottomPanelTab == BottomPanelTab.BUILD) {
                    onSelectTab(BottomPanelTab.BUILD)
                }
                BottomTabChip("Problems (${state.diagnostics.size})", Icons.Default.Warning, palette.orange, state.bottomPanelTab == BottomPanelTab.PROBLEMS) {
                    onSelectTab(BottomPanelTab.PROBLEMS)
                }
                BottomTabChip("Terminal", Icons.Default.Terminal, palette.purple, state.bottomPanelTab == BottomPanelTab.TERMINAL) {
                    onSelectTab(BottomPanelTab.TERMINAL)
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close Panel", tint = palette.textMuted, modifier = Modifier.size(16.dp))
            }
        }

        when (state.bottomPanelTab) {
            BottomPanelTab.RUN -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = state.runOutput.ifEmpty { "Tap Build & Run (Ctrl+Enter) to compile and execute. Use stdin below for scanf()." },
                            color = if (state.runOutput.isEmpty()) palette.textMuted else palette.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surface)
                            .border(1.dp, palette.border)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("stdin >", color = palette.blue, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        BasicTextField(
                            value = stdinDraft,
                            onValueChange = { stdinDraft = it },
                            singleLine = true,
                            textStyle = TextStyle(color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                            cursorBrush = SolidColor(palette.blue),
                            modifier = Modifier
                                .weight(1f)
                                .background(palette.canvas, RoundedCornerShape(4.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        TextButton(onClick = {
                            if (state.isRunning) {
                                onSendStdin(stdinDraft)
                                stdinDraft = ""
                            }
                        }) {
                            Text("Send", color = palette.blue, fontSize = 12.sp)
                        }
                        TextButton(onClick = onClearRun) {
                            Text("Clear", color = palette.textMuted, fontSize = 12.sp)
                        }
                    }
                }
            }

            BottomPanelTab.BUILD -> {
                val build = state.lastBuild
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (build == null) {
                        Text("No build run yet.", color = palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    } else {
                        Text(
                            text = if (build.success) "Build succeeded (${build.durationMs} ms)" else "Build failed (${build.durationMs} ms)",
                            color = if (build.success) palette.green else palette.red,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        Text("$ ${build.command}", color = palette.purple, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text(build.output.ifEmpty { "0 errors, 0 warnings." }, color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                }
            }

            BottomPanelTab.PROBLEMS -> {
                if (state.diagnostics.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        Text("No compiler errors or warnings.", color = palette.green, fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(state.diagnostics) { diag ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenDiagnosticFile(diag.file) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${diag.severity}: ${diag.message}",
                                    color = if (diag.severity == DiagnosticSeverity.ERROR) palette.red else palette.orange,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${diag.file}:${diag.line}:${diag.column}",
                                    color = palette.blue,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            BottomPanelTab.TERMINAL -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = state.terminalOutput,
                            color = palette.textSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surface)
                            .border(1.dp, palette.border)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("$", color = palette.green, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        BasicTextField(
                            value = termDraft,
                            onValueChange = { termDraft = it },
                            singleLine = true,
                            textStyle = TextStyle(color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                            cursorBrush = SolidColor(palette.purple),
                            modifier = Modifier
                                .weight(1f)
                                .background(palette.canvas, RoundedCornerShape(4.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        TextButton(onClick = {
                            if (termDraft.isNotBlank()) {
                                onRunTerminalCmd(termDraft)
                                termDraft = ""
                            }
                        }) {
                            Text("Run", color = palette.purple, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    active: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalCStudioPalette.current
    Row(
        modifier = Modifier
            .background(if (active) palette.canvas else Color.Transparent, RoundedCornerShape(4.dp))
            .border(1.dp, if (active) palette.border else Color.Transparent, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(label, color = if (active) palette.textPrimary else palette.textMuted, fontSize = 12.sp)
    }
}

@Composable
private fun SettingsDialog(
    state: IdeUiState,
    onUpdate: ((com.cstudio.ide.model.IdeSettings) -> com.cstudio.ide.model.IdeSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalCStudioPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("C Studio Settings", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Theme", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = state.settings.theme == mode
                        Text(
                            text = mode.label.substringBefore(" "),
                            color = if (selected) palette.purple else palette.textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .border(1.dp, if (selected) palette.purple else palette.border, RoundedCornerShape(6.dp))
                                .clickable { onUpdate { it.copy(theme = mode) } }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Text("Font Size: ${state.settings.fontSizeSp}sp", color = palette.textSecondary, fontSize = 12.sp)
                Slider(
                    value = state.settings.fontSizeSp.toFloat(),
                    onValueChange = { v -> onUpdate { it.copy(fontSizeSp = v.toInt()) } },
                    valueRange = 12f..22f
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = palette.purple)
            }
        }
    )
}

@Composable
private fun NewItemDialog(
    title: String,
    placeholder: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalCStudioPalette.current
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(title, color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(placeholder, color = palette.textMuted, fontSize = 11.sp)
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                    cursorBrush = SolidColor(palette.purple),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.canvas, RoundedCornerShape(6.dp))
                        .border(1.dp, palette.purple, RoundedCornerShape(6.dp))
                        .padding(10.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text.trim()) }) {
                Text("Create", color = palette.purple)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textMuted)
            }
        }
    )
}

@Composable
private fun NewProjectDialog(
    onConfirm: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalCStudioPalette.current
    var name by remember { mutableStateOf("") }
    var multiFile by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("New C Project", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                    cursorBrush = SolidColor(palette.purple),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.canvas, RoundedCornerShape(6.dp))
                        .border(1.dp, palette.purple, RoundedCornerShape(6.dp))
                        .padding(10.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { multiFile = !multiFile }
                ) {
                    Checkbox(checked = multiFile, onCheckedChange = { multiFile = it })
                    Text("Multi-file template (main.c + functions.c/.h)", color = palette.textSecondary, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onConfirm(name.trim(), multiFile) }) {
                Text("Create", color = palette.purple)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textMuted)
            }
        }
    )
}
