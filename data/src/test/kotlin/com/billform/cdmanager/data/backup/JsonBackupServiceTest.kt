package com.billform.cdmanager.data.backup

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.port.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 真实 JSON 编解码测试，覆盖 T-25（往返等价）、T-26（E009）、T-27（E010）。
 * 见 docs/04-测试场景.md §5 说明：文本解析属适配器职责，测试落在 :data。
 */
class JsonBackupServiceTest {

    private val clock = object : Clock {
        override val zone: ZoneId = ZoneId.of("Asia/Shanghai")
        override fun now(): Instant = Instant.parse("2026-03-01T00:00:00Z")
    }

    private val service = JsonBackupService(clock)

    private fun certificate(
        id: String = "A",
        tailNumber: String = "0023",
        termYears: Int? = null,
        maturityDate: String = "2026-09-01",
        disposalDecision: DisposalDecision? = null,
    ) = Certificate(
        id = id,
        bankName = "农业银行",
        tailNumber = tailNumber,
        ownerCode = "老张",
        depositDate = LocalDate.parse("2026-03-01"),
        termYears = termYears,
        maturityDate = LocalDate.parse(maturityDate),
        createdAt = Instant.parse("2026-03-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-03-01T00:00:00Z"),
        disposalDecision = disposalDecision,
    )

    // T-25
    @Test
    fun `导出再导入_业务字段等价`() = runTest {
        val source = listOf(
            certificate(id = "A"),
            certificate(id = "B", tailNumber = "0099", maturityDate = "2027-01-01", disposalDecision = DisposalDecision.RETAIN),
        )

        val json = service.encode(source)
        val entries = service.decode(json)

        assertEquals(2, entries.size)
        val first = entries[0]
        assertEquals("A", first.id)
        assertEquals("农业银行", first.bankName)
        assertEquals("0023", first.tailNumber)
        assertEquals("老张", first.ownerCode)
        assertEquals("2026-03-01", first.depositDate)
        assertEquals("2026-09-01", first.maturityDate)
        assertEquals("2026-03-01T00:00:00Z", first.createdAt)
        assertNull(first.disposalDecision)

        assertEquals(DisposalDecision.RETAIN.name, entries[1].disposalDecision)
    }

    @Test
    fun `导出内容_不含系统内部字段`() = runTest {
        val json = service.encode(listOf(certificate(termYears = 3)))

        assertTrue(json.contains("\"schemaVersion\": 2"))
        assertTrue(json.contains("\"exportedAt\""))
        assertTrue(json.contains("\"termYears\": 3"))
        assertTrue(!json.contains("calendarEventId"))
    }

    @Test
    fun `导出_时间来自时钟端口`() = runTest {
        val json = service.encode(emptyList())

        assertTrue(json.contains("2026-03-01T00:00:00Z"))
    }

    // T-26
    @Test
    fun `非法JSON_返回E009`() = runTest {
        val error = try {
            service.decode("这不是 JSON")
            null
        } catch (e: DomainException) {
            e.errorCode
        }
        assertEquals(ErrorCode.E009, error)
    }

    @Test
    fun `字段结构不符_返回E009`() = runTest {
        val error = try {
            service.decode("""{"schemaVersion": "abc", "exportedAt": [], "certificates": {}}""")
            null
        } catch (e: DomainException) {
            e.errorCode
        }
        assertEquals(ErrorCode.E009, error)
    }

    // T-27
    @Test
    fun `版本不支持_返回E010`() = runTest {
        val error = try {
            service.decode("""{"schemaVersion": 99, "exportedAt": "2026-03-01T00:00:00Z", "certificates": []}""")
            null
        } catch (e: DomainException) {
            e.errorCode
        }
        assertEquals(ErrorCode.E010, error)
    }

    // T-78
    @Test
    fun `读取v1文档_兼容且年限为空`() = runTest {
        val json = """
            {
              "schemaVersion": 1,
              "exportedAt": "2026-03-01T00:00:00Z",
              "certificates": [
                {"id": "OLD", "bankName": "农商银行", "tailNumber": "1245", "ownerCode": "老李",
                 "depositDate": "2025-11-28", "maturityDate": "2028-11-28",
                 "createdAt": "2025-11-28T00:00:00Z", "updatedAt": "2025-11-28T00:00:00Z"}
              ]
            }
        """.trimIndent()

        val entries = service.decode(json)

        assertEquals(1, entries.size)
        assertEquals("OLD", entries[0].id)
        // v1 无 termYears，交由导入用例按 R37 反算
        assertNull(entries[0].termYears)
    }

    @Test
    fun `未知字段_被忽略`() = runTest {
        val json = """
            {
              "schemaVersion": 1,
              "exportedAt": "2026-03-01T00:00:00Z",
              "futureField": "ignored",
              "certificates": [{"id": "A", "bankName": "农业银行", "unknown": 1}]
            }
        """.trimIndent()

        val entries = service.decode(json)

        assertEquals(1, entries.size)
        assertEquals("A", entries[0].id)
        assertNull(entries[0].tailNumber)
    }
}
