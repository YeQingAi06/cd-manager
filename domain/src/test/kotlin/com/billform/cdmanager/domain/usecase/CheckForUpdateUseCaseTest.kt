package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.ReleaseArtifact
import com.billform.cdmanager.domain.model.UpdateCheckResult
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.testdoubles.FakeAppUpdateRemoteStore
import com.billform.cdmanager.domain.testdoubles.InMemorySyncCredentialsStore
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-85、T-86、T-89，契约见 docs/03-规格契约.md UC-13 / UC-14。
 */
class CheckForUpdateUseCaseTest {

    private val credentials = WebDavCredentials("https://dav.jianguoyun.com/dav/", "me@example.com", "pass")
    private val currentVersion = "1.0.0"

    private fun artifact(version: String) = ReleaseArtifact(
        fileName = "cdmanager-release-$version.apk",
        version = version,
        sizeBytes = 12_000_000L,
        downloadUrl = "https://dav.jianguoyun.com/dav/cdmanager/apk-release/cdmanager-release-$version.apk",
    )

    private fun checkUseCase(
        store: FakeAppUpdateRemoteStore,
        configured: Boolean = true,
        version: String = currentVersion,
    ) = CheckForUpdateUseCase(
        credentialStore = InMemorySyncCredentialsStore(if (configured) credentials else null),
        updateStore = store,
        currentVersion = version,
    )

    // T-85
    @Test
    fun `检查更新_云端版本更高_返回有新版本`() = runTest {
        val store = FakeAppUpdateRemoteStore(latest = artifact("1.0.1"))

        val result = checkUseCase(store).invoke()

        assertTrue(result is UpdateCheckResult.NewerAvailable)
        assertEquals("1.0.1", (result as UpdateCheckResult.NewerAvailable).artifact.version)
    }

    // T-85
    @Test
    fun `检查更新_版本相同_返回已是最新`() = runTest {
        val store = FakeAppUpdateRemoteStore(latest = artifact("1.0.0"))

        assertEquals(UpdateCheckResult.UpToDate(artifact("1.0.0")), checkUseCase(store).invoke())
    }

    // T-85：云端更低也算最新
    @Test
    fun `检查更新_云端版本更低_返回已是最新`() = runTest {
        val store = FakeAppUpdateRemoteStore(latest = artifact("0.9.9"))

        assertTrue(checkUseCase(store).invoke() is UpdateCheckResult.UpToDate)
    }

    // T-86
    @Test
    fun `检查更新_未配置凭据_返回E011`() = runTest {
        val store = FakeAppUpdateRemoteStore(latest = artifact("1.0.1"))

        assertEquals(ErrorCode.E011, errorCodeOf { checkUseCase(store, configured = false).invoke() })
        assertEquals(0, store.fetchCount)
    }

    // T-86
    @Test
    fun `检查更新_云端无安装包_返回E018`() = runTest {
        val store = FakeAppUpdateRemoteStore(latest = null)

        assertEquals(ErrorCode.E018, errorCodeOf { checkUseCase(store).invoke() })
    }

    @Test
    fun `检查更新_认证失败_返回E012`() = runTest {
        val store = FakeAppUpdateRemoteStore(fetchError = ErrorCode.E012)

        assertEquals(ErrorCode.E012, errorCodeOf { checkUseCase(store).invoke() })
    }

    // T-89
    @Test
    fun `下载安装包_写入目标文件并回报进度`() = runTest {
        val store = FakeAppUpdateRemoteStore()
        val useCase = DownloadReleaseUseCase(InMemorySyncCredentialsStore(credentials), store)
        val target = File.createTempFile("cdmanager-test", ".apk").apply { deleteOnExit() }
        var lastPercent = -1

        useCase(artifact("1.0.1"), target) { lastPercent = it }

        assertEquals(1, store.downloadCount)
        assertEquals(100, lastPercent)
        assertTrue(target.length() > 0)
    }

    // T-89
    @Test
    fun `下载安装包_未配置凭据_返回E011`() = runTest {
        val store = FakeAppUpdateRemoteStore()
        val useCase = DownloadReleaseUseCase(InMemorySyncCredentialsStore(null), store)
        val target = File.createTempFile("cdmanager-test", ".apk").apply { deleteOnExit() }

        assertEquals(
            ErrorCode.E011,
            errorCodeOf { useCase(artifact("1.0.1"), target) {} },
        )
        assertEquals(0, store.downloadCount)
    }
}
