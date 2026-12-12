package com.cstudio.ide.toolchain

import android.content.Context
import android.os.Build
import com.cstudio.ide.model.BuildConfig
import com.cstudio.ide.model.BuildResult
import com.cstudio.ide.model.CompilerDiagnostic
import com.cstudio.ide.model.DiagnosticSeverity
import com.cstudio.ide.model.ToolchainStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

class CToolchainRunner(private val context: Context) {

    private var activeProcess: Process? = null
    private var stdinWriter: OutputStreamWriter? = null

    private val allowedFlags = setOf(
        "-Wall", "-Wextra", "-Werror", "-pedantic", "-Wpedantic",
        "-Wshadow", "-Wconversion", "-g", "-g3",
        "-O0", "-O1", "-O2", "-O3", "-Os", "-lm", "-pthread"
    )
    private val defineFlagRegex = Regex("^-D[A-Za-z_][A-Za-z0-9_]*(=[A-Za-z0-9_.-]{1,64})?$")
    private val diagnosticRegex = Regex("^(.+?):(\\d+):(\\d+):\\s+(fatal error|error|warning|note):\\s+(.+)$")

    /**
     * Locates an executable ARM64 Clang/GCC binary.
     * On Android 10+ (API 29+), W^X SELinux policy restricts execve() inside filesDir unless
     * binaries are packaged as native libs (libclang.so in nativeLibraryDir with extractNativeLibs=true)
     * or provided by a compatible companion toolchain.
     */
    fun detectToolchain(): ToolchainStatus {
        val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val companionDir = File(context.filesDir, "toolchain/bin")

        val candidates = listOf(
            File(nativeDir, "libclang.so"),
            File(nativeDir, "libgcc.so"),
            File(companionDir, "clang"),
            File(companionDir, "gcc"),
            File("/system/bin/clang")
        )

        val found = candidates.firstOrNull { it.exists() && it.canExecute() }
        if (found == null) {
            return ToolchainStatus(
                available = false,
                compilerName = "Clang / LLVM (Companion Toolchain)",
                compilerPath = null,
                versionLine = "Place ARM64 libclang.so + sysroot in app/src/main/jniLibs/arm64-v8a/ or install companion bundle.",
                arch = arch
            )
        }

        val versionLine = runCatching {
            val proc = ProcessBuilder(found.absolutePath, "--version")
                .redirectErrorStream(true)
                .start()
            val firstLine = proc.inputStream.bufferedReader().readLine() ?: found.name
            proc.waitFor(3, TimeUnit.SECONDS)
            firstLine
        }.getOrDefault(found.name)

        return ToolchainStatus(
            available = true,
            compilerName = if (found.name.contains("gcc")) "GCC" else "Clang / LLVM",
            compilerPath = found.absolutePath,
            versionLine = versionLine,
            arch = arch
        )
    }

    suspend fun buildProject(
        projectDir: File,
        activeFile: String,
        config: BuildConfig
    ): BuildResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val status = detectToolchain()
        val compilerPath = status.compilerPath

        if (compilerPath == null) {
            return@withContext BuildResult(
                success = false,
                command = "clang ${config.standard.flag} ...",
                output = buildString {
                    appendLine("C compiler binary not bundled yet.")
                    appendLine()
                    appendLine("To enable on-device ARM64 compilation:")
                    appendLine("1. Add an ARM64 Clang/LLVM binary (named libclang.so) under:")
                    appendLine("   app/src/main/jniLibs/arm64-v8a/libclang.so")
                    appendLine("2. Place Bionic/musl C headers and sysroot libraries under:")
                    appendLine("   ${File(context.filesDir, "toolchain/sysroot").absolutePath}")
                    appendLine()
                    appendLine("C Studio automatically discovers nativeLibraryDir/libclang.so on launch.")
                },
                diagnostics = emptyList(),
                durationMs = System.currentTimeMillis() - startMs
            )
        }

        val cFiles = if (config.compileAllFiles) {
            projectDir.walkTopDown()
                .filter { it.isFile && it.extension == "c" }
                .map { it.relativeTo(projectDir).path }
                .toList()
        } else {
            listOf(activeFile).filter { it.endsWith(".c") }
        }

        if (cFiles.isEmpty()) {
            return@withContext BuildResult(
                success = false,
                command = compilerPath,
                output = "No .c source files found in project.",
                diagnostics = emptyList(),
                durationMs = System.currentTimeMillis() - startMs
            )
        }

        val outBin = File(projectDir, ".cstudio-bin")
        if (outBin.exists()) outBin.delete()

        val args = mutableListOf(compilerPath, config.standard.flag)
        val sysrootDir = File(context.filesDir, "toolchain/sysroot")
        if (sysrootDir.exists()) {
            args.add("--sysroot=${sysrootDir.absolutePath}")
        }
        if (config.warningsAll) args.add("-Wall")
        if (config.warningsExtra) args.add("-Wextra")
        if (config.warningsAsErrors) args.add("-Werror")
        if (config.pedantic) args.add("-pedantic")
        if (config.debugSymbols) args.add("-g")
        if (config.optimization in allowedFlags) args.add(config.optimization)

        val customTokens = config.customFlags.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val linkerFlags = mutableListOf<String>()
        for (tok in customTokens) {
            if (tok == "-lm" || tok == "-pthread") {
                linkerFlags.add(tok)
            } else if (tok in allowedFlags || defineFlagRegex.matches(tok)) {
                args.add(tok)
            }
        }

        args.addAll(listOf("-I", "."))
        args.addAll(cFiles)
        args.addAll(listOf("-o", outBin.absolutePath))
        args.addAll(linkerFlags)

        return@withContext try {
            val pb = ProcessBuilder(args)
                .directory(projectDir)
                .redirectErrorStream(true)
            val proc = pb.start()
            val output = proc.inputStream.bufferedReader().readText()
            val finished = proc.waitFor(20, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
            }
            val exitCode = if (finished) proc.exitValue() else -1
            val diagnostics = parseDiagnostics(output, projectDir)
            val success = finished && exitCode == 0 && outBin.exists()
            if (success) outBin.setExecutable(true, true)

            BuildResult(
                success = success,
                command = args.joinToString(" "),
                output = output.trim(),
                diagnostics = diagnostics,
                durationMs = System.currentTimeMillis() - startMs,
                binaryPath = if (success) outBin.absolutePath else null
            )
        } catch (e: Exception) {
            BuildResult(
                success = false,
                command = args.joinToString(" "),
                output = "Compilation failed: ${e.message}",
                diagnostics = emptyList(),
                durationMs = System.currentTimeMillis() - startMs
            )
        }
    }

    suspend fun runBinary(
        projectDir: File,
        cliArgs: String,
        onOutput: (String) -> Unit,
        onExit: (Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        stopRunningProcess()
        val bin = File(projectDir, ".cstudio-bin")
        if (!bin.exists()) {
            onOutput("No compiled binary found. Run Build first.\n")
            onExit(-1)
            return@withContext
        }

        val parsedArgs = cliArgs.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val command = listOf(bin.absolutePath) + parsedArgs

        try {
            val proc = ProcessBuilder(command)
                .directory(projectDir)
                .redirectErrorStream(true)
                .start()
            activeProcess = proc
            stdinWriter = OutputStreamWriter(proc.outputStream, Charsets.UTF_8)

            val reader = BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8))
            val buffer = CharArray(512)
            while (true) {
                val read = reader.read(buffer)
                if (read == -1) break
                onOutput(String(buffer, 0, read))
            }
            val code = proc.waitFor()
            activeProcess = null
            stdinWriter = null
            onExit(code)
        } catch (e: Exception) {
            activeProcess = null
            stdinWriter = null
            onOutput("Execution error: ${e.message}\n")
            onExit(-1)
        }
    }

    fun sendStdin(line: String) {
        runCatching {
            stdinWriter?.apply {
                write(line)
                flush()
            }
        }
    }

    fun stopRunningProcess() {
        runCatching { stdinWriter?.close() }
        stdinWriter = null
        activeProcess?.destroyForcibly()
        activeProcess = null
    }

    suspend fun runWorkspaceCommand(projectDir: File, rawCommand: String): String =
        withContext(Dispatchers.IO) {
            val tokens = rawCommand.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return@withContext ""
            val cmd = tokens[0]
            val args = tokens.drop(1)

            when (cmd) {
                "help" -> "Commands: ls, pwd, cat <file>, toolchain, clear, help\n"
                "pwd" -> "${projectDir.absolutePath}\n"
                "ls" -> {
                    val items = projectDir.listFiles()
                        ?.filter { !it.name.startsWith(".") }
                        ?.sortedBy { it.name }
                        ?.joinToString("  ") { if (it.isDirectory) "${it.name}/" else it.name }
                        ?: ""
                    "$items\n"
                }
                "cat" -> {
                    val name = args.firstOrNull() ?: return@withContext "cat: missing file\n"
                    val target = File(projectDir, name)
                    if (!target.canonicalPath.startsWith(projectDir.canonicalPath + File.separator) || !target.isFile) {
                        "cat: $name: No such file\n"
                    } else {
                        target.readText(Charsets.UTF_8) + "\n"
                    }
                }
                "toolchain" -> {
                    val st = detectToolchain()
                    "${st.compilerName} (${st.arch}): ${st.versionLine}\n"
                }
                else -> "cstudio-sh: unsupported command '$cmd'. Type 'help'.\n"
            }
        }

    private fun parseDiagnostics(raw: String, projectDir: File): List<CompilerDiagnostic> {
        val list = mutableListOf<CompilerDiagnostic>()
        val prefix = projectDir.absolutePath + File.separator
        for (line in raw.lines()) {
            val m = diagnosticRegex.find(line) ?: continue
            val file = m.groupValues[1].removePrefix(prefix).removePrefix("./")
            val lineNum = m.groupValues[2].toIntOrNull() ?: 1
            val colNum = m.groupValues[3].toIntOrNull() ?: 1
            val sev = when (m.groupValues[4]) {
                "warning" -> DiagnosticSeverity.WARNING
                "note" -> DiagnosticSeverity.NOTE
                else -> DiagnosticSeverity.ERROR
            }
            list.add(
                CompilerDiagnostic(
                    file = file,
                    line = lineNum,
                    column = colNum,
                    severity = sev,
                    message = m.groupValues[5].trim()
                )
            )
        }
        return list
    }
}
