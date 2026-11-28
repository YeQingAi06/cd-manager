package com.billform.cdmanager.data.update

import android.util.Base64
import android.util.Log
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.ReleaseArtifact
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.policy.VersionComparator
import com.billform.cdmanager.domain.port.AppUpdateRemoteStore
import java.io.File
import java.io.IOException
import java.io.StringReader
import java.net.URLDecoder
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.w3c.dom.Element
import org.xml.sax.InputSource

/**
 * 基于 WebDAV 的安装包检查与下载（R43 / R44 / ADR-014）。
 *
 * 远端目录固定为 `<serverUrl>/cdmanager/apk-release/`：
 * - 检查更新：`PROPFIND`（`Depth: 1`）只取文件名与大小；
 * - 下载：`GET` 文件体，边读边写并回报进度。
 *
 * 错误映射：401/403 → `E012`；404/409（目录不存在）→ 视为无安装包；其余 → `E013`。
 */
class WebDavUpdateRemoteStore(
    private val client: OkHttpClient = defaultClient(),
) : AppUpdateRemoteStore {

    override suspend fun fetchLatestRelease(credentials: WebDavCredentials): ReleaseArtifact? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(targetUrl(credentials, REMOTE_DIR))
                .header("Authorization", basicAuth(credentials))
                .header("Depth", "1")
                .header("Content-Type", "application/xml; charset=utf-8")
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE))
                .build()

            val body = execute(request).use { response ->
                when (response.code) {
                    HTTP_MULTI_STATUS, HTTP_OK -> response.body?.string().orEmpty()

                    // 目录不存在（坚果云对缺失父目录返回 409）
                    HTTP_NOT_FOUND, HTTP_CONFLICT -> return@withContext null

                    HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> {
                        Log.w(TAG, "PROPFIND 认证失败：${response.code}")
                        throw DomainException(ErrorCode.E012)
                    }

                    else -> {
                        Log.w(TAG, "PROPFIND 非预期状态：${response.code} ${response.message}")
                        throw DomainException(ErrorCode.E013)
                    }
                }
            }

            latestArtifact(credentials, parseEntries(body))
        }

    override suspend fun downloadRelease(
        credentials: WebDavCredentials,
        artifact: ReleaseArtifact,
        targetFile: File,
        onProgress: (Int) -> Unit,
    ) {
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(artifact.downloadUrl)
                .header("Authorization", basicAuth(credentials))
                .get()
                .build()

            try {
                execute(request).use { response ->
                    if (response.code !in SUCCESS_RANGE) {
                        Log.w(TAG, "GET apk 失败：${response.code} ${response.message}")
                        throw DomainException(mapStatus(response.code))
                    }
                    val body = response.body ?: throw DomainException(ErrorCode.E013)
                    val stream = body.byteStream()
                    val total = body.contentLength().takeIf { it > 0 } ?: artifact.sizeBytes

                    targetFile.parentFile?.mkdirs()
                    stream.use { input ->
                        targetFile.outputStream().use { output ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            var written = 0L
                            var lastPercent = -1
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                written += read
                                if (total > 0) {
                                    val percent = ((written * 100) / total).toInt().coerceIn(0, 100)
                                    if (percent != lastPercent) {
                                        lastPercent = percent
                                        onProgress(percent)
                                    }
                                }
                            }
                        }
                    }
                }
                onProgress(100)
            } catch (e: DomainException) {
                targetFile.delete()
                throw e
            } catch (e: IOException) {
                targetFile.delete()
                throw DomainException(ErrorCode.E013)
            }
        }
    }

    /** 从目录条目中挑出版本号最高的 apk。 */
    private fun latestArtifact(
        credentials: WebDavCredentials,
        entries: List<DirEntry>,
    ): ReleaseArtifact? {
        val candidates = entries.mapNotNull { entry ->
            if (!entry.fileName.endsWith(APK_SUFFIX, ignoreCase = true)) return@mapNotNull null
            val version = versionOf(entry.fileName) ?: return@mapNotNull null
            val segments = VersionComparator.parseVersion(version) ?: return@mapNotNull null
            Triple(entry, version, segments)
        }
        val best = candidates.maxWithOrNull { a, b ->
            VersionComparator.compareVersions(a.third, b.third)
        } ?: return null

        val url = credentials.serverUrl.trimEnd('/').toHttpUrl()
            .resolve(best.first.href)
            ?.toString()
            ?: targetUrl(credentials, "$REMOTE_DIR/${best.first.fileName}")

        return ReleaseArtifact(
            fileName = best.first.fileName,
            version = best.second,
            sizeBytes = best.first.sizeBytes,
            downloadUrl = url,
        )
    }

    /** 从文件名中提取版本号：取最后一个形如 `1.2.3` 的数字段。 */
    private fun versionOf(fileName: String): String? =
        VERSION_PATTERN.findAll(fileName).lastOrNull()?.value

    /** 解析 `multistatus` 响应，得到每个条目的 href 与大小。 */
    private fun parseEntries(xml: String): List<DirEntry> {
        if (xml.isBlank()) return emptyList()
        val document = try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                // 禁用外部实体（并非所有实现都支持该特性，忽略失败）
                runCatching {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                }
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        } catch (e: Exception) {
            Log.w(TAG, "PROPFIND 响应解析失败：${e.javaClass.simpleName}")
            throw DomainException(ErrorCode.E013)
        }

        val responses = document.getElementsByTagNameNS(WILDCARD, "response")
        val entries = mutableListOf<DirEntry>()
        for (index in 0 until responses.length) {
            val element = responses.item(index) as? Element ?: continue
            val href = element.firstText("href") ?: continue
            val size = element.firstText("getcontentlength")?.toLongOrNull() ?: -1L
            entries += DirEntry(href = href, sizeBytes = size)
        }
        return entries
    }

    private fun Element.firstText(tag: String): String? =
        getElementsByTagNameNS(WILDCARD, tag).item(0)?.textContent?.trim()?.takeIf { it.isNotEmpty() }

    private data class DirEntry(val href: String, val sizeBytes: Long) {
        /** href 的最后一段（URL 解码后）；目录条目以 `/` 结尾，不会命中 apk 过滤。 */
        val fileName: String
            get() {
                val raw = href.substringAfterLast('/')
                if (raw.isEmpty()) return ""
                return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            }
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

    private fun mapStatus(status: Int): ErrorCode = when (status) {
        HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> ErrorCode.E012
        else -> ErrorCode.E013
    }

    companion object {
        const val TAG = "CdUpdate"

        /** 与 `sync.json` 同级目录（ADR-014）。 */
        private const val REMOTE_DIR = "cdmanager/apk-release"

        private const val HTTP_OK = 200
        private const val HTTP_MULTI_STATUS = 207
        private const val HTTP_NOT_FOUND = 404
        private const val HTTP_CONFLICT = 409
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403

        private val SUCCESS_RANGE = 200..299
        private const val BUFFER_SIZE = 64 * 1024

        private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()

        private const val PROPFIND_BODY =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
                "<d:propfind xmlns:d=\"DAV:\"><d:prop>" +
                "<d:displayname/><d:getcontentlength/>" +
                "</d:prop></d:propfind>"

        private val VERSION_PATTERN = Regex("\\d+(?:\\.\\d+){0,3}")

        private const val APK_SUFFIX = ".apk"

        private const val WILDCARD = "*"

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
