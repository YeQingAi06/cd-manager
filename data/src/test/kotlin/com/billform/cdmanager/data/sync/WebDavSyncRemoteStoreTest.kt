package com.billform.cdmanager.data.sync

import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.WebDavCredentials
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
 * 覆盖 T-62 ~ T-69：WebDAV 适配器的状态码映射与「父目录缺失」处理。
 *
 * 这些用例是对真机缺陷（坚果云在父目录不存在时对 GET 返回 409，
 * 且 HttpURLConnection 无法发送 MKCOL）的回归防护。
 */
class WebDavSyncRemoteStoreTest {

    private lateinit var server: MockWebServer
    private lateinit var store: WebDavSyncRemoteStore
    private lateinit var credentials: WebDavCredentials

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        store = WebDavSyncRemoteStore()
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

    private suspend fun errorCodeOf(block: suspend () -> Unit): ErrorCode? = try {
        block()
        null
    } catch (e: DomainException) {
        e.errorCode
    }

    // T-62
    @Test
    fun `下载_200_返回文档内容`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"schemaVersion":2}"""))

        val document = store.download(credentials)

        assertEquals("""{"schemaVersion":2}""", document)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertTrue(request.path!!.endsWith("/dav/cdmanager/sync.json"))
        assertTrue(request.getHeader("Authorization")!!.startsWith("Basic "))
    }

    // T-63
    @Test
    fun `下载_404返回null`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))

        assertNull(store.download(credentials))
    }

    // T-64
    @Test
    fun `下载_409视为远端无数据_不报错`() = runTest {
        // 坚果云在父目录不存在时对 GET 返回 409
        server.enqueue(MockResponse().setResponseCode(409))

        assertNull(store.download(credentials))
    }

    // T-65
    @Test
    fun `下载_认证失败返回E012`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        assertEquals(ErrorCode.E012, errorCodeOf { store.download(credentials) })
    }

    @Test
    fun `下载_服务端错误返回E013`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        assertEquals(ErrorCode.E013, errorCodeOf { store.download(credentials) })
    }

    // T-66
    @Test
    fun `上传_201成功_只发一次PUT`() = runTest {
        server.enqueue(MockResponse().setResponseCode(201))

        store.upload(credentials, """{"schemaVersion":2}""")

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals(1, server.requestCount)
    }

    // T-67
    @Test
    fun `上传_父目录缺失_先MKCOL再重试PUT`() = runTest {
        server.enqueue(MockResponse().setResponseCode(409)) // 首次 PUT：父目录不存在
        server.enqueue(MockResponse().setResponseCode(201)) // MKCOL 成功
        server.enqueue(MockResponse().setResponseCode(204)) // 重试 PUT 成功

        store.upload(credentials, """{"schemaVersion":2}""")

        assertEquals("PUT", server.takeRequest().method)
        val second = server.takeRequest()
        assertEquals("MKCOL", second.method)
        assertTrue(second.path!!.endsWith("/dav/cdmanager"))
        assertEquals("PUT", server.takeRequest().method)
    }

    @Test
    fun `上传_父目录已存在时MKCOL返回405_仍重试PUT`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404)) // 首次 PUT：父目录缺失
        server.enqueue(MockResponse().setResponseCode(405)) // MKCOL：目录已存在
        server.enqueue(MockResponse().setResponseCode(201)) // 重试 PUT 成功

        store.upload(credentials, """{"schemaVersion":2}""")

        assertEquals(3, server.requestCount)
    }

    // T-68
    @Test
    fun `上传_认证失败返回E012`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        assertEquals(ErrorCode.E012, errorCodeOf { store.upload(credentials, "{}") })
    }

    // T-69
    @Test
    fun `上传_重试后仍失败返回E013`() = runTest {
        server.enqueue(MockResponse().setResponseCode(409)) // PUT
        server.enqueue(MockResponse().setResponseCode(201)) // MKCOL
        server.enqueue(MockResponse().setResponseCode(507)) // 重试 PUT：存储不足

        assertEquals(ErrorCode.E013, errorCodeOf { store.upload(credentials, "{}") })
    }

    @Test
    fun `连接失败返回E013`() = runTest {
        server.shutdown()

        assertEquals(ErrorCode.E013, errorCodeOf { store.download(credentials) })
    }
}
