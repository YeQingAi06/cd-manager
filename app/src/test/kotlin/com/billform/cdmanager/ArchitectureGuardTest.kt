package com.billform.cdmanager

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 架构守护测试，覆盖 T-29、T-30。
 *
 * T-29：`:domain` 源码不得出现 `import android.` / `import androidx.`
 * T-30：`:app` 源码中仅 `AppContainer.kt` 允许 import `com.billform.cdmanager.data.*`
 *
 * 说明：:domain 为 java-library 模块，Android 类库不在其 classpath，编译期已强约束 D1；
 * 本测试以源码扫描方式提供第二道门禁，并覆盖 D3（编译期无法约束的部分）。
 */
class ArchitectureGuardTest {

    private val projectRoot: File = File(System.getProperty("user.dir")).parentFile

    private fun sourceFiles(relativeDir: String): List<File> {
        val dir = File(projectRoot, relativeDir)
        assertTrue("源码目录不存在：${dir.absolutePath}", dir.isDirectory)
        return dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    // T-29
    @Test
    fun `domain 源码不含 Android 依赖`() {
        val violations = sourceFiles("domain/src/main/kotlin")
            .filter { file ->
                file.readLines().any { line ->
                    val trimmed = line.trimStart()
                    trimmed.startsWith("import android.") || trimmed.startsWith("import androidx.")
                }
            }
            .map { it.relativeTo(projectRoot).path }

        assertTrue(":domain 出现 Android 依赖：$violations", violations.isEmpty())
    }

    // T-30
    @Test
    fun `app 源码仅 AppContainer 引用 data 具体实现`() {
        val whitelist = "AppContainer.kt"

        val violations = sourceFiles("app/src/main/kotlin")
            .filter { it.name != whitelist }
            .filter { file ->
                file.readLines().any { line ->
                    line.trimStart().startsWith("import com.billform.cdmanager.data.")
                }
            }
            .map { it.relativeTo(projectRoot).path }

        assertTrue(
            ":app 仅 $whitelist 可 import data 具体实现，实际违规：$violations",
            violations.isEmpty(),
        )
    }

    @Test
    fun `app 不直接引用 Room 实体与 DAO`() {
        val forbidden = listOf(
            ".data.local.",
            ".data.prefs.",
            ".data.repository.",
            ".data.reminder.",
            ".data.backup.",
            ".data.sync.",
            ".data.clock.",
        )

        val violations = sourceFiles("app/src/main/kotlin")
            .flatMap { file ->
                file.readLines()
                    .filter { line -> forbidden.any { line.trimStart().startsWith("import") && line.contains(it) } }
                    .map { "${file.relativeTo(projectRoot).path} → ${it.trim()}" }
            }

        assertTrue(":app 不应直接引用 :data 内部实现：$violations", violations.isEmpty())
    }
}
