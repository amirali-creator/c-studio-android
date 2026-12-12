package com.cstudio.ide.data

import android.content.Context
import com.cstudio.ide.model.CProject
import com.cstudio.ide.model.CStdDoc
import com.cstudio.ide.model.ProjectFile
import java.io.File

class ProjectRepository(context: Context) {

    private val projectsRoot: File = File(context.filesDir, "projects").apply { mkdirs() }

    private val safeIdRegex = Regex("^[a-zA-Z0-9_-]{1,64}$")

    fun getProjectsRoot(): File = projectsRoot

    fun resolveProjectDir(projectId: String): File {
        require(safeIdRegex.matches(projectId)) { "Invalid project ID: $projectId" }
        val dir = File(projectsRoot, projectId)
        val rootCanonical = projectsRoot.canonicalPath
        val dirCanonical = dir.canonicalPath
        require(dirCanonical.startsWith(rootCanonical + File.separator)) {
            "Project path escapes sandbox."
        }
        return dir
    }

    fun resolveProjectFile(projectDir: File, relativePath: String): File {
        require(!relativePath.contains('\u0000')) { "Invalid path." }
        val clean = relativePath.trimStart('/')
        val target = File(projectDir, clean)
        val rootCanonical = projectDir.canonicalPath
        val targetCanonical = target.canonicalPath
        require(
            targetCanonical == rootCanonical ||
                targetCanonical.startsWith(rootCanonical + File.separator)
        ) {
            "File path escapes project directory: $relativePath"
        }
        return target
    }

    fun ensureStarterProjects(): List<CProject> {
        val existing = projectsRoot.listFiles()?.filter { it.isDirectory } ?: emptyList()
        if (existing.isEmpty()) {
            seedStarterProjects()
        }
        return loadAllProjects()
    }

    fun loadAllProjects(): List<CProject> {
        val dirs = projectsRoot.listFiles()
            ?.filter { it.isDirectory && safeIdRegex.matches(it.name) }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

        return dirs.map { dir ->
            val files = readProjectFiles(dir)
            val firstFile = files.firstOrNull { !it.isDirectory && it.relativePath == "main.c" }?.relativePath
                ?: files.firstOrNull { !it.isDirectory }?.relativePath
                ?: ""
            CProject(
                id = dir.name,
                name = dir.name,
                files = files,
                openTabs = if (firstFile.isNotEmpty()) listOf(firstFile) else emptyList(),
                activeFile = firstFile
            )
        }
    }

    private fun readProjectFiles(projectDir: File): List<ProjectFile> {
        val result = mutableListOf<ProjectFile>()
        fun walk(current: File, prefix: String) {
            val entries = current.listFiles()?.sortedWith(
                compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() }
            ) ?: return
            for (entry in entries) {
                if (entry.name.startsWith(".cstudio")) continue
                val rel = if (prefix.isEmpty()) entry.name else "$prefix/${entry.name}"
                if (entry.isDirectory) {
                    result.add(ProjectFile(relativePath = rel, content = "", isDirectory = true))
                    walk(entry, rel)
                } else {
                    val content = runCatching { entry.readText(Charsets.UTF_8) }.getOrDefault("")
                    result.add(ProjectFile(relativePath = rel, content = content, isDirectory = false))
                }
            }
        }
        walk(projectDir, "")
        return result
    }

    fun saveFile(projectId: String, relativePath: String, content: String) {
        val dir = resolveProjectDir(projectId).apply { mkdirs() }
        val file = resolveProjectFile(dir, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
    }

    fun createFolder(projectId: String, relativePath: String) {
        val dir = resolveProjectDir(projectId).apply { mkdirs() }
        val folder = resolveProjectFile(dir, relativePath)
        folder.mkdirs()
    }

    fun deletePath(projectId: String, relativePath: String) {
        val dir = resolveProjectDir(projectId)
        val target = resolveProjectFile(dir, relativePath)
        if (target.exists() && target.canonicalPath != dir.canonicalPath) {
            target.deleteRecursively()
        }
    }

    fun createProject(name: String, multiFile: Boolean): CProject {
        val cleanId = name.replace(Regex("[^a-zA-Z0-9_-]"), "").ifEmpty { "CProject" }
        val dir = resolveProjectDir(cleanId).apply { mkdirs() }
        if (multiFile) {
            resolveProjectFile(dir, "main.c").writeText(
                """
                #include <stdio.h>
                #include "functions.h"

                int main(void)
                {
                    int sum = add_numbers(17, 25);
                    printf("17 + 25 = %d\n", sum);
                    return 0;
                }
                """.trimIndent() + "\n"
            )
            resolveProjectFile(dir, "functions.h").writeText(
                """
                #ifndef FUNCTIONS_H
                #define FUNCTIONS_H

                int add_numbers(int a, int b);

                #endif /* FUNCTIONS_H */
                """.trimIndent() + "\n"
            )
            resolveProjectFile(dir, "functions.c").writeText(
                """
                #include "functions.h"

                int add_numbers(int a, int b)
                {
                    return a + b;
                }
                """.trimIndent() + "\n"
            )
        } else {
            resolveProjectFile(dir, "main.c").writeText(
                """
                #include <stdio.h>

                int main(void)
                {
                    printf("Hello from C Studio on Android!\n");
                    return 0;
                }
                """.trimIndent() + "\n"
            )
        }
        val files = readProjectFiles(dir)
        return CProject(
            id = cleanId,
            name = cleanId,
            files = files,
            openTabs = files.filter { !it.isDirectory }.map { it.relativePath }.take(3),
            activeFile = "main.c"
        )
    }

    private fun seedStarterProjects() {
        // 1. NumberInput (Spec Section 5 interactive scanf starter)
        val p1 = resolveProjectDir("NumberInput").apply { mkdirs() }
        resolveProjectFile(p1, "main.c").writeText(
            """
            #include <stdio.h>

            int main(void)
            {
                int number;

                printf("Enter a number: ");
                fflush(stdout);
                if (scanf("%d", &number) != 1) {
                    fprintf(stderr, "Invalid number.\n");
                    return 1;
                }

                printf("Your number is %d\n", number);

                return 0;
            }
            """.trimIndent() + "\n"
        )
        resolveProjectFile(p1, "README.md").writeText(
            "# NumberInput\n\nStarter project for testing interactive scanf and printf in C Studio.\n"
        )

        // 2. CardCounter (Multi-file Head First C project)
        val p2 = resolveProjectDir("CardCounter").apply { mkdirs() }
        resolveProjectFile(p2, "main.c").writeText(
            """
            #include <stdio.h>
            #include "cards.h"

            int main(void)
            {
                char card_name[8];
                int count = 0;

                while (1) {
                    printf("Enter card name (or X to exit): ");
                    fflush(stdout);
                    if (scanf("%7s", card_name) != 1) break;
                    if (card_name[0] == 'X' || card_name[0] == 'x') break;

                    int val = card_value(card_name);
                    if (val < 1 || val > 11) {
                        puts("Unknown card value.");
                        continue;
                    }
                    count += count_delta(val);
                    printf("Current count: %d\n", count);
                }

                printf("Final count: %d\n", count);
                return 0;
            }
            """.trimIndent() + "\n"
        )
        resolveProjectFile(p2, "cards.h").writeText(
            """
            #ifndef CARDS_H
            #define CARDS_H

            int card_value(const char *card_name);
            int count_delta(int value);

            #endif /* CARDS_H */
            """.trimIndent() + "\n"
        )
        resolveProjectFile(p2, "cards.c").writeText(
            """
            #include <stdlib.h>
            #include "cards.h"

            int card_value(const char *card_name)
            {
                switch (card_name[0]) {
                    case 'K':
                    case 'Q':
                    case 'J':
                        return 10;
                    case 'A':
                        return 11;
                    default: {
                        int v = atoi(card_name);
                        return (v >= 1 && v <= 10) ? v : -1;
                    }
                }
            }

            int count_delta(int value)
            {
                if (value >= 3 && value <= 6) return 1;
                if (value == 10) return -1;
                return 0;
            }
            """.trimIndent() + "\n"
        )

        // 3. BermudaPointers (Head First C Chapter 2)
        val p3 = resolveProjectDir("BermudaPointers").apply { mkdirs() }
        resolveProjectFile(p3, "main.c").writeText(
            """
            #include <stdio.h>

            static void go_south_east(int *lat, int *lon)
            {
                *lat = *lat - 1;
                *lon = *lon + 1;
            }

            int main(void)
            {
                int latitude = 32;
                int longitude = -64;

                go_south_east(&latitude, &longitude);
                printf("Avast! Now at: [%d, %d]\n", latitude, longitude);
                return 0;
            }
            """.trimIndent() + "\n"
        )
    }

    companion object {
        val STANDARD_C_DOCS: List<CStdDoc> = listOf(
            CStdDoc(
                name = "printf",
                header = "<stdio.h>",
                signature = "int printf(const char *format, ...);",
                summary = "Writes formatted output to stdout (%d, %f, %s, %c, %p, %zu).",
                example = "printf(\"Number: %d\\n\", number);"
            ),
            CStdDoc(
                name = "scanf",
                header = "<stdio.h>",
                signature = "int scanf(const char *format, ...);",
                summary = "Reads formatted input from stdin into pointer arguments.",
                example = "int n;\nif (scanf(\"%d\", &n) == 1) printf(\"%d\\n\", n);"
            ),
            CStdDoc(
                name = "fgets",
                header = "<stdio.h>",
                signature = "char *fgets(char *str, int count, FILE *stream);",
                summary = "Safely reads up to count - 1 characters from a stream such as stdin.",
                example = "char line[128];\nfgets(line, sizeof(line), stdin);"
            ),
            CStdDoc(
                name = "malloc",
                header = "<stdlib.h>",
                signature = "void *malloc(size_t size);",
                summary = "Allocates size bytes on the heap. Always check for NULL and call free().",
                example = "int *arr = malloc(10 * sizeof(int));\nif (!arr) return 1;"
            ),
            CStdDoc(
                name = "free",
                header = "<stdlib.h>",
                signature = "void free(void *ptr);",
                summary = "Releases heap memory previously allocated with malloc/calloc/realloc.",
                example = "free(arr);\narr = NULL;"
            ),
            CStdDoc(
                name = "strlen",
                header = "<string.h>",
                signature = "size_t strlen(const char *str);",
                summary = "Returns the length of a null-terminated string excluding '\\0'.",
                example = "size_t len = strlen(name);"
            ),
            CStdDoc(
                name = "strcmp",
                header = "<string.h>",
                signature = "int strcmp(const char *lhs, const char *rhs);",
                summary = "Compares two strings lexicographically. Returns 0 when equal.",
                example = "if (strcmp(cmd, \"quit\") == 0) break;"
            ),
            CStdDoc(
                name = "strstr",
                header = "<string.h>",
                signature = "char *strstr(const char *haystack, const char *needle);",
                summary = "Searches for the first occurrence of substring needle inside haystack.",
                example = "if (strstr(track, \"love\") != NULL) puts(track);"
            ),
            CStdDoc(
                name = "fopen",
                header = "<stdio.h>",
                signature = "FILE *fopen(const char *filename, const char *mode);",
                summary = "Opens a local file stream with mode \"r\", \"w\", or \"a\".",
                example = "FILE *fp = fopen(\"notes.txt\", \"r\");"
            )
        )
    }
}
