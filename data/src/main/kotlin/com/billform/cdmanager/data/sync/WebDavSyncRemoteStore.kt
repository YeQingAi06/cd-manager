package com.billform.cdmanager.data.sync

import android.util.Base64
import android.util.Log
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.port.SyncRemoteStore
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * 基于 WebDAV 的云端文档读写（默认适配坚果云，端口见 docs/02-架构边界.md §5）。
 *
 * 远端固定路径：`<serverUrl>/cdmanager/sync.json`；父目录不存在时用 MKCOL 创建。
 *
 * 使用 OkHttp 而非 HttpURLConnection：后者不允许自定义 HTTP 方法（MKCOL 会抛
 * `ProtocolException`），见 docs/02-架构边界.md ADR-011。
 *
 * 错误映射：401/403 → `E012`；其余网络或服务端异常 → `E013`。
 */
class WebDavSyncRemoteStore(
    private val client: OkHttpClient = defaultClient(),
) : SyncRemoteStore {

    override suspend fun download(credentials: WebDavCredentials): String? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(targetUrl(credentials, REMOTE_FILE))
                .header("Authorization", basicAuth(credentials))
                .header("Accept", "application/json")
                .get()
                .build()

            execute(request).use { response ->
                when (response.code) {
                    HTTP_OK -> response.body?.string()

                    // 文件不存在，或其父目录尚未创建（坚果云对缺失父目录返回 409）
                    HTTP_NOT_FOUND, HTTP_CONFLICT -> null

                    HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> {
                        Log.w(TAG, "GET 认证失败：${response.code} ${response.message}")
                        throw DomainException(ErrorCode.E012)
                    }

                    else -> {
                        Log.w(TAG, "GET 非预期状态：${response.code} ${response.message}")
                        throw DomainException(ErrorCode.E013)
                    }
                }
            }
        }

    override suspend fun upload(credentials: WebDavCredentials, document: String) {
        withContext(Dispatchers.IO) {
            val body = document.toRequestBody(JSON_MEDIA_TYPE)

            var code = put(credentials, body)
            if (code in SUCCESS_RANGE) {
                Log.i(TAG, "PUT 成功：$code")
                return@withContext
            }

            // 父目录不存在：坚果云返回 409 Conflict（部分实现返回 404），先建目录再重试一次
            if (code == HTTP_CONFLICT || code == HTTP_NOT_FOUND) {
                val mkcolCode = mkcol(credentials)
                Log.i(TAG, "MKCOL -> $mkcolCode")
                if (mkcolCode in SUCCESS_RANGE || mkcolCode == HTTP_METHOD_NOT_ALLOWED) {
                    code = put(credentials, body)
                    if (code in SUCCESS_RANGE) {
                        Log.i(TAG, "PUT 重试成功：$code")
                        return@withContext
                    }
                }
            }

            Log.w(TAG, "PUT 失败：$code")
            throw DomainException(mapUploadError(code))
        }
    }

    private fun put(credentials: WebDavCredentials, body: okhttp3.RequestBody): Int {
        val request = Request.Builder()
            .url(targetUrl(credentials, REMOTE_FILE))
            .header("Authorization", basicAuth(credentials))
            .header("Content-Type", "application/json; charset=utf-8")
            .put(body)
            .build()

        return execute(request).use { it.code }
    }

    private fun mkcol(credentials: WebDavCredentials): Int {
        val request = Request.Builder()
            .url(targetUrl(credentials, REMOTE_DIR))
            .header("Authorization", basicAuth(credentials))
            .method("MKCOL", null)
            .build()

        return execute(request).use { it.code }
    }

    private fun execute(request: Request): Response = try {
        client.newCall(request).execute()
    } catch (e: IOException) {
        Log.w(TAG, "${request.method} ${request.url.host} 连接失败：${e.javaClass.simpleName}: ${e.message}")
        throw DomainException(ErrorCode.E013)
    }

    private fun targetUrl(credentials: WebDavCredentials, path: String): String =
        "${credentials.serverUrl.trimEnd('/')}/$path"

    private fun basicAuth(credentials: WebDavCredentials): String {
        val raw = "${credentials.username}:${credentials.appPassword}"
        return "Basic " + Base64.encodeToString(raw.toByteArray(), Base64.NO_WRAP)
    }

    private fun mapUploadError(status: Int): ErrorCode = when (status) {
        HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> ErrorCode.E012
        else -> ErrorCode.E013
    }

    companion object {
        const val TAG = "CdSync"

        private const val REMOTE_DIR = "cdmanager"
        private const val REMOTE_FILE = "cdmanager/sync.json"

        private const val HTTP_OK = 200
        private const val HTTP_NOT_FOUND = 404
        private const val HTTP_CONFLICT = 409
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403
        private const val HTTP_METHOD_NOT_ALLOWED = 405

        private val SUCCESS_RANGE = 200..299
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
