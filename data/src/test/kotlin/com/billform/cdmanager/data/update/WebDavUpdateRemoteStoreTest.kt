package com.billform.cdmanager.data.update

import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.ReleaseArtifact
import com.billform.cdmanager.domain.model.WebDavCredentials
import java.io.File
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 覆盖 T-87、T-88：WebDAV 安装包目录列取（PROPFIND）的状态码映射与解析。
 *
 * 同时覆盖下载写入与进度回调。
 */
class WebDavUpdateRemoteStoreTest {

    private lateinit var server: MockWebServer
    private lateinit var store: WebDavUpdateRemoteStore
    private lateinit var credentials: WebDavCredentials

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        store = WebDavUpdateRemoteStore()
        credentials = WebDavCredentials(
            serverUrl = server.url("/dav").toString(),
            username = "me@example.com",
            appPassword = "app-pass",
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun multiStatus(vararg files: Pair<String, Long>): String {
        val entries = files.joinToString("") { (name, size) ->
            "<d:response><d:href>/dav/cdmanager/apk-release/$name</d:href>" +
                "<d:propstat><d:prop><d:getcontentlength>$size</d:getcontentlength>" +
                "</d:prop></d:propstat></d:response>"
        }
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<d:multistatus xmlns:d=\"DAV:\">" +
            "<d:response><d:href>/dav/cdmanager/apk-release/</d:href>" +
            "<d:propstat><d:prop><d:getcontentlength>0</d:getcontentlength></d:prop></d:propstat></d:response>" +
            entries +
            "</d:multistatus>"
    }

    // T-87
    @Test
    fun `列目录_解析apk文件名与大小_取版本最高者`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(207).setBody(
                multiStatus(
                    "cdmanager-release-1.0.1.apk" to 12_000_000L,
                    "cdmanager-release-1.0.10.apk" to 12_500_000L,
                    "cdmanager-release-1.0.9.apk" to 12_400_000L,
                    "readme.txt" to 100L,
                )
            )
        )

        val artifact = store.fetchLatestRelease(credentials)

        assertEquals("1.0.10", artifact?.version)
        assertEquals(12_500_000L, artifact?.sizeBytes)
        assertTrue(artifact!!.downloadUrl.endsWith("/cdmanager/apk-release/cdmanager-release-1.0.10.apk"))

        val request = server.takeRequest()
        assertEquals("PROPFIND", request.method)
        assertEquals("1", request.getHeader("Depth"))
        assertTrue(request.path!!.endsWith("/dav/cdmanager/apk-release"))
    }

    // T-87：没有可解析的 apk 时返回 null
    @Test
    fun `列目录_无非apk文件_返回null`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(207).setBody(multiStatus("notes.txt" to 10L))
        )

        assertNull(store.fetchLatestRelease(credentials))
    }

    // T-88
    @Test
    fun `列目录_目录不存在_返回null`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        assertNull(store.fetchLatestRelease(credentials))
    }

    // T-88
    @Test
    fun `列目录_父目录缺失409_返回null`() = runTest {
        server.enqueue(MockResponse().setResponseCode(409))
        assertNull(store.fetchLatestRelease(credentials))
    }

    // T-88
    @Test
    fun `列目录_认证失败_返回E012`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        assertEquals(ErrorCode.E012, errorCodeOf { store.fetchLatestRelease(credentials) })
    }

    // T-88
    @Test
    fun `列目录_服务端异常_返回E013`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        assertEquals(ErrorCode.E013, errorCodeOf { store.fetchLatestRelease(credentials) })
    }

    @Test
    fun `下载_写入文件并回报100`() = runTest {
        val payload = "A".repeat(4096)
        server.enqueue(MockResponse().setResponseCode(200).setBody(payload))
        val artifact = ReleaseArtifact(
            fileName = "cdmanager-release-1.0.1.apk",
            version = "1.0.1",
            sizeBytes = payload.length.toLong(),
            downloadUrl = server.url("/dav/cdmanager/apk-release/cdmanager-release-1.0.1.apk").toString(),
        )
        val target = File.createTempFile("cdmanager-update", ".apk").apply { deleteOnExit() }
        val progress = mutableListOf<Int>()

        store.downloadRelease(credentials, artifact, target) { progress += it }

        assertEquals(payload.length.toLong(), target.length())
        assertEquals(100, progress.last())
    }

    @Test
    fun `下载_失败时删除半成品文件`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403))
        val artifact = ReleaseArtifact(
            fileName = "cdmanager-release-1.0.1.apk",
            version = "1.0.1",
            sizeBytes = 10L,
            downloadUrl = server.url("/dav/cdmanager/apk-release/cdmanager-release-1.0.1.apk").toString(),
        )
        val target = File.createTempFile("cdmanager-update", ".apk").apply {
            deleteOnExit()
            writeBytes(ByteArray(8))
        }

        val error = errorCodeOf { store.downloadRelease(credentials, artifact, target) {} }

        assertEquals(ErrorCode.E012, error)
        assertTrue(!target.exists())
    }

    private suspend fun errorCodeOf(block: suspend () -> Unit): ErrorCode? = try {
        block()
        null
    } catch (e: DomainException) {
        e.errorCode
    }
}
