package com.cstudio.ide.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cstudio.ide.data.ProjectRepository
import com.cstudio.ide.model.BottomPanelTab
import com.cstudio.ide.model.BuildConfig
import com.cstudio.ide.model.BuildResult
import com.cstudio.ide.model.CProject
import com.cstudio.ide.model.CStandard
import com.cstudio.ide.model.CompilerDiagnostic
import com.cstudio.ide.model.IdeSettings
import com.cstudio.ide.model.SidebarTab
import com.cstudio.ide.model.ToolchainStatus
import com.cstudio.ide.toolchain.CToolchainRunner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IdeUiState(
    val projects: List<CProject> = emptyList(),
    val activeProjectId: String = "",
    val settings: IdeSettings = IdeSettings(),
    val sidebarOpen: Boolean = true,
    val sidebarTab: SidebarTab = SidebarTab.EXPLORER,
    val bottomPanelOpen: Boolean = true,
    val bottomPanelTab: BottomPanelTab = BottomPanelTab.RUN,
    val isBuilding: Boolean = false,
    val isRunning: Boolean = false,
    val lastBuild: BuildResult? = null,
    val diagnostics: List<CompilerDiagnostic> = emptyList(),
    val runOutput: String = "",
    val lastExitCode: Int? = null,
    val terminalOutput: String = "C Studio Integrated Terminal. Type 'help' for workspace commands.\n",
    val toolchainStatus: ToolchainStatus? = null,
    val statusMessage: String = "Ready"
) {
    val activeProject: CProject?
        get() = projects.firstOrNull { it.id == activeProjectId } ?: projects.firstOrNull()

    val activeFileContent: String
        get() {
            val proj = activeProject ?: return ""
            return proj.files.firstOrNull { !it.isDirectory && it.relativePath == proj.activeFile }?.content ?: ""
        }
}

class IdeViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ProjectRepository(application)
    private val runner = CToolchainRunner(application)
    private var runJob: Job? = null

    private val _uiState = MutableStateFlow(IdeUiState())
    val uiState: StateFlow<IdeUiState> = _uiState.asStateFlow()

    init {
        val loaded = repo.ensureStarterProjects()
        val toolchain = runner.detectToolchain()
        _uiState.update {
            it.copy(
                projects = loaded,
                activeProjectId = loaded.firstOrNull()?.id ?: "",
                toolchainStatus = toolchain
            )
        }
    }

    fun selectProject(projectId: String) {
        _uiState.update {
            it.copy(
                activeProjectId = projectId,
                lastBuild = null,
                diagnostics = emptyList(),
                runOutput = "",
                lastExitCode = null,
                statusMessage = "Switched to $projectId"
            )
        }
    }

    fun createProject(name: String, multiFile: Boolean) {
        val created = repo.createProject(name, multiFile)
        val refreshed = repo.loadAllProjects()
        _uiState.update {
            it.copy(
                projects = refreshed,
                activeProjectId = created.id,
                statusMessage = "Created project ${created.name}"
            )
        }
    }

    fun openFile(relativePath: String) {
        updateActiveProject { proj ->
            val tabs = if (relativePath in proj.openTabs) proj.openTabs else proj.openTabs + relativePath
            proj.copy(activeFile = relativePath, openTabs = tabs)
        }
    }

    fun closeTab(relativePath: String) {
        updateActiveProject { proj ->
            val nextTabs = proj.openTabs.filterNot { it == relativePath }
            val nextActive = if (proj.activeFile == relativePath) {
                nextTabs.lastOrNull() ?: proj.files.firstOrNull { !it.isDirectory }?.relativePath ?: ""
            } else {
                proj.activeFile
            }
            proj.copy(openTabs = nextTabs, activeFile = nextActive)
        }
    }

    fun updateActiveFileContent(newContent: String) {
        val proj = _uiState.value.activeProject ?: return
        val filePath = proj.activeFile
        if (filePath.isEmpty()) return

        repo.saveFile(proj.id, filePath, newContent)
        updateActiveProject { p ->
            p.copy(
                files = p.files.map { f ->
                    if (f.relativePath == filePath) f.copy(content = newContent) else f
                }
            )
        }
    }

    fun createFile(relativePath: String, isFolder: Boolean = false) {
        val proj = _uiState.value.activeProject ?: return
        val clean = relativePath.trim().trimStart('/')
        if (clean.isEmpty()) return

        if (isFolder) {
            repo.createFolder(proj.id, clean)
        } else {
            val initial = when {
                clean.endsWith(".h") -> {
                    val guard = clean.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9]"), "_").uppercase()
                    "#ifndef $guard\n#define $guard\n\n#endif /* $guard */\n"
                }
                clean.endsWith(".c") -> "#include <stdio.h>\n\n"
                else -> ""
            }
            repo.saveFile(proj.id, clean, initial)
        }

        val refreshed = repo.loadAllProjects()
        _uiState.update { state ->
            state.copy(
                projects = refreshed.map { p ->
                    if (p.id == proj.id) {
                        val tabs = if (!isFolder) (proj.openTabs + clean).distinct() else proj.openTabs
                        p.copy(
                            openTabs = tabs,
                            activeFile = if (!isFolder) clean else proj.activeFile,
                            buildConfig = proj.buildConfig
                        )
                    } else p
                },
                statusMessage = "Created $clean"
            )
        }
    }

    fun deleteFile(relativePath: String) {
        val proj = _uiState.value.activeProject ?: return
        repo.deletePath(proj.id, relativePath)
        val refreshed = repo.loadAllProjects()
        _uiState.update { state ->
            state.copy(
                projects = refreshed.map { p ->
                    if (p.id == proj.id) p.copy(buildConfig = proj.buildConfig) else p
                },
                statusMessage = "Deleted $relativePath"
            )
        }
    }

    fun updateStandard(standard: CStandard) {
        updateActiveProject { it.copy(buildConfig = it.buildConfig.copy(standard = standard)) }
    }

    fun updateBuildConfig(transform: (BuildConfig) -> BuildConfig) {
        updateActiveProject { it.copy(buildConfig = transform(it.buildConfig)) }
    }

    fun updateSettings(transform: (IdeSettings) -> IdeSettings) {
        _uiState.update { it.copy(settings = transform(it.settings)) }
    }

    fun toggleSidebar(tab: SidebarTab? = null) {
        _uiState.update { state ->
            if (tab == null) {
                state.copy(sidebarOpen = !state.sidebarOpen)
            } else if (state.sidebarOpen && state.sidebarTab == tab) {
                state.copy(sidebarOpen = false)
            } else {
                state.copy(sidebarOpen = true, sidebarTab = tab)
            }
        }
    }

    fun toggleBottomPanel(tab: BottomPanelTab? = null) {
        _uiState.update { state ->
            if (tab == null) {
                state.copy(bottomPanelOpen = !state.bottomPanelOpen)
            } else {
                state.copy(bottomPanelOpen = true, bottomPanelTab = tab)
            }
        }
    }

    fun buildProject(thenRun: Boolean = false) {
        val proj = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBuilding = true, statusMessage = "Compiling ${proj.name}...") }
            val dir = repo.resolveProjectDir(proj.id)
            val result = runner.buildProject(dir, proj.activeFile, proj.buildConfig)
            _uiState.update {
                it.copy(
                    isBuilding = false,
                    lastBuild = result,
                    diagnostics = result.diagnostics,
                    bottomPanelOpen = true,
                    bottomPanelTab = when {
                        thenRun && result.success -> BottomPanelTab.RUN
                        !result.success && result.diagnostics.isNotEmpty() -> BottomPanelTab.PROBLEMS
                        else -> BottomPanelTab.BUILD
                    },
                    statusMessage = if (result.success) {
                        "Build succeeded (${result.durationMs} ms)"
                    } else {
                        "Build failed (${result.diagnostics.size} diagnostic(s))"
                    }
                )
            }
            if (thenRun && result.success) {
                runCompiledProgram()
            }
        }
    }

    fun runCompiledProgram() {
        val proj = _uiState.value.activeProject ?: return
        runJob?.cancel()
        runner.stopRunningProcess()

        _uiState.update {
            it.copy(
                isRunning = true,
                runOutput = "",
                lastExitCode = null,
                bottomPanelOpen = true,
                bottomPanelTab = BottomPanelTab.RUN,
                statusMessage = "Running ${proj.name}..."
            )
        }

        val dir = repo.resolveProjectDir(proj.id)
        runJob = viewModelScope.launch {
            runner.runBinary(
                projectDir = dir,
                cliArgs = proj.buildConfig.cliArgs,
                onOutput = { chunk ->
                    _uiState.update { it.copy(runOutput = it.runOutput + chunk) }
                },
                onExit = { code ->
                    _uiState.update {
                        it.copy(
                            isRunning = false,
                            lastExitCode = code,
                            statusMessage = "Exited with code $code"
                        )
                    }
                }
            )
        }
    }

    fun sendStdinLine(line: String) {
        _uiState.update { it.copy(runOutput = it.runOutput + line + "\n") }
        runner.sendStdin(line + "\n")
    }

    fun stopExecution() {
        runner.stopRunningProcess()
        runJob?.cancel()
        _uiState.update {
            it.copy(
                isRunning = false,
                runOutput = it.runOutput + "\n[Stopped by user]\n",
                statusMessage = "Execution stopped"
            )
        }
    }

    fun clearRunOutput() {
        _uiState.update { it.copy(runOutput = "", lastExitCode = null) }
    }

    fun runTerminalCommand(command: String) {
        val proj = _uiState.value.activeProject ?: return
        val trimmed = command.trim()
        if (trimmed == "clear") {
            _uiState.update { it.copy(terminalOutput = "") }
            return
        }
        viewModelScope.launch {
            val dir = repo.resolveProjectDir(proj.id)
            val result = runner.runWorkspaceCommand(dir, trimmed)
            _uiState.update {
                it.copy(
                    terminalOutput = it.terminalOutput + "${proj.name}$ $trimmed\n$result"
                )
            }
        }
    }

    private fun updateActiveProject(transform: (CProject) -> CProject) {
        _uiState.update { state ->
            state.copy(
                projects = state.projects.map { p ->
                    if (p.id == state.activeProjectId) transform(p) else p
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        runner.stopRunningProcess()
    }
}
