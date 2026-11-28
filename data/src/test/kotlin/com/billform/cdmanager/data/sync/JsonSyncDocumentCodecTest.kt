package com.billform.cdmanager.data.sync

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.SyncSnapshot
import com.billform.cdmanager.domain.model.SyncTombstone
import com.billform.cdmanager.domain.port.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 云同步文档编解码测试，覆盖 T-58 ~ T-61、T-79、T-80 与旧版本兼容。 */
class JsonSyncDocumentCodecTest {

    private val clock = object : Clock {
        override val zone: ZoneId = ZoneId.of("Asia/Shanghai")
        override fun now(): Instant = Instant.parse("2026-06-01T00:00:00Z")
    }

    private val codec = JsonSyncDocumentCodec(clock)

    private fun certificate(id: String, termYears: Int? = null) = Certificate(
        id = id,
        bankName = "农业银行",
        tailNumber = "0023",
        ownerCode = "老张",
        depositDate = LocalDate.parse("2026-03-01"),
        termYears = termYears,
        maturityDate = LocalDate.parse("2026-09-01"),
        createdAt = Instant.parse("2026-03-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-05-01T00:00:00Z"),
        disposalDecision = DisposalDecision.RETAIN,
    )

    // T-58
    @Test
    fun `编解码往返_存单与墓碑等价`() = runTest {
        val snapshot = SyncSnapshot(
            certificates = listOf(certificate("A"), certificate("B")),
            tombstones = listOf(SyncTombstone("Z", Instant.parse("2026-04-01T00:00:00Z"))),
        )

        val decoded = codec.decode(codec.encode(snapshot))

        assertEquals(snapshot.certificates, decoded.certificates)
        assertEquals(snapshot.tombstones, decoded.tombstones)
    }

    // T-59
    @Test
    fun `非法JSON_返回E014`() = runTest {
        val error = runCatching { codec.decode("这不是 JSON") }
            .exceptionOrNull()
            .let { (it as? DomainException)?.errorCode }

        assertEquals(ErrorCode.E014, error)
    }

    // T-60
    @Test
    fun `版本不支持_返回E015`() = runTest {
        val error = runCatching {
            codec.decode("""{"schemaVersion": 5, "exportedAt": "2026-06-01T00:00:00Z"}""")
        }.exceptionOrNull().let { (it as? DomainException)?.errorCode }

        assertEquals(ErrorCode.E015, error)
    }

    // T-61
    @Test
    fun `脏条目被跳过_不影响其余数据`() = runTest {
        val document = """
            {
              "schemaVersion": 4,
              "exportedAt": "2026-06-01T00:00:00Z",
              "certificates": [
                {"id": "GOOD", "bankName": "农业银行", "tailNumber": "0001", "ownerCode": "老张",
                 "depositDate": "2026-03-01", "maturityDate": "2026-09-01",
                 "createdAt": "2026-03-01T00:00:00Z", "updatedAt": "2026-05-01T00:00:00Z"},
                {"id": "NO_DATES", "bankName": "农业银行", "tailNumber": "0002", "ownerCode": "老张"},
                {"id": "BAD_DATE", "bankName": "农业银行", "tailNumber": "0003", "ownerCode": "老张",
                 "depositDate": "not-a-date", "maturityDate": "2026-09-01",
                 "createdAt": "2026-03-01T00:00:00Z", "updatedAt": "2026-05-01T00:00:00Z"}
              ],
              "tombstones": [
                {"certificateId": "OK_TOMB", "deletedAt": "2026-04-01T00:00:00Z"},
                {"certificateId": "BAD_TOMB", "deletedAt": "bad"}
              ],
              "unknownField": {"ignored": true}
            }
        """.trimIndent()

        val decoded = codec.decode(document)

        assertEquals(listOf("GOOD"), decoded.certificates.map { it.id })
        assertEquals(listOf("OK_TOMB"), decoded.tombstones.map { it.certificateId })
    }

    @Test
    fun `导出_不含系统内部字段_且含schemaVersion`() = runTest {
        val json = codec.encode(SyncSnapshot(certificates = listOf(certificate("A", termYears = 3))))

        assertTrue(json.contains("\"schemaVersion\": 4"))
        assertTrue(json.contains("\"termYears\": 3"))
        assertTrue(!json.contains("calendarEventId"))
        // v1.0.8 起不再写出 settings 区
        assertTrue(!json.contains("\"settings\""))
    }

    @Test
    fun `空文档_解码为空快照`() = runTest {
        val decoded = codec.decode("""{"schemaVersion": 4, "exportedAt": "2026-06-01T00:00:00Z"}""")

        assertTrue(decoded.certificates.isEmpty())
        assertTrue(decoded.tombstones.isEmpty())
    }

    // T-79
    @Test
    fun `读取v2文档_年限按日期反算`() = runTest {
        val document = """
            {
              "schemaVersion": 2,
              "exportedAt": "2026-06-01T00:00:00Z",
              "certificates": [
                {"id": "OLD", "bankName": "农商银行", "tailNumber": "1245", "ownerCode": "老李",
                 "depositDate": "2025-11-28", "maturityDate": "2028-11-28",
                 "createdAt": "2025-11-28T00:00:00Z", "updatedAt": "2025-11-28T00:00:00Z"}
              ]
            }
        """.trimIndent()

        val decoded = codec.decode(document)

        assertEquals(1, decoded.certificates.size)
        assertEquals(3, decoded.certificates.single().termYears)
    }

    // v1.0.8：v3 文档（含 settings 区）仍可读取，settings 被忽略
    @Test
    fun `读取v3文档_忽略settings区`() = runTest {
        val document = """
            {
              "schemaVersion": 3,
              "exportedAt": "2026-06-01T00:00:00Z",
              "certificates": [
                {"id": "A", "bankName": "农业银行", "tailNumber": "0023", "ownerCode": "老张",
                 "depositDate": "2026-03-01", "termYears": 3, "maturityDate": "2029-03-01",
                 "createdAt": "2026-03-01T00:00:00Z", "updatedAt": "2026-05-01T00:00:00Z"}
              ],
              "settings": {"upcomingLimit": 7, "updatedAt": "2026-05-02T00:00:00Z"}
            }
        """.trimIndent()

        val decoded = codec.decode(document)

        assertEquals(listOf("A"), decoded.certificates.map { it.id })
        assertEquals(3, decoded.certificates.single().termYears)
    }

    // T-80
    @Test
    fun `往返_年限保持一致`() = runTest {
        val snapshot = SyncSnapshot(certificates = listOf(certificate("A", termYears = 3)))

        val decoded = codec.decode(codec.encode(snapshot))

        assertEquals(snapshot.certificates, decoded.certificates)
    }
}
