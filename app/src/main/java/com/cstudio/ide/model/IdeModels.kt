package com.cstudio.ide.model

enum class CStandard(val flag: String, val label: String) {
    C90("-std=c90", "C90"),
    C99("-std=c99", "C99"),
    C11("-std=c11", "C11"),
    C17("-std=c17", "C17"),
    C23("-std=c2x", "C23")
}

enum class ThemeMode(val label: String) {
    PURE_BLACK("Pure Black High Contrast"),
    CHARCOAL("Charcoal Dark"),
    LIGHT("Daylight Light")
}

enum class SidebarTab {
    EXPLORER,
    DOCS,
    TOOLCHAIN
}

enum class BottomPanelTab {
    RUN,
    BUILD,
    PROBLEMS,
    TERMINAL
}

enum class DiagnosticSeverity {
    ERROR,
    WARNING,
    NOTE
}

data class ProjectFile(
    val relativePath: String,
    val content: String,
    val isDirectory: Boolean = false
)

data class BuildConfig(
    val standard: CStandard = CStandard.C17,
    val compileAllFiles: Boolean = true,
    val warningsAll: Boolean = true,
    val warningsExtra: Boolean = true,
    val warningsAsErrors: Boolean = false,
    val pedantic: Boolean = false,
    val debugSymbols: Boolean = true,
    val optimization: String = "-O0",
    val customFlags: String = "",
    val cliArgs: String = ""
)

data class CProject(
    val id: String,
    val name: String,
    val files: List<ProjectFile>,
    val openTabs: List<String>,
    val activeFile: String,
    val buildConfig: BuildConfig = BuildConfig()
)

data class CompilerDiagnostic(
    val file: String,
    val line: Int,
    val column: Int,
    val severity: DiagnosticSeverity,
    val message: String
)

data class BuildResult(
    val success: Boolean,
    val command: String,
    val output: String,
    val diagnostics: List<CompilerDiagnostic>,
    val durationMs: Long,
    val binaryPath: String? = null
)

data class IdeSettings(
    val theme: ThemeMode = ThemeMode.PURE_BLACK,
    val fontSizeSp: Int = 14,
    val lineHeightMultiplier: Float = 1.5f,
    val tabSize: Int = 4,
    val wordWrap: Boolean = false
)

data class CStdDoc(
    val name: String,
    val header: String,
    val signature: String,
    val summary: String,
    val example: String
)

data class ToolchainStatus(
    val available: Boolean,
    val compilerName: String,
    val compilerPath: String?,
    val versionLine: String,
    val arch: String
)
