package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.testdoubles.Certificates
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-40 ~ T-42，契约见 docs/03-规格契约.md §3 UC-10 与 UI-12 / UI-15。
 */
class StartupPromptPolicyTest {

    private val today = LocalDate.parse("2026-09-01")

    private fun certificate(
        id: String,
        maturityDate: String,
        decision: DisposalDecision? = null,
    ) = Certificates.certificate(
        id = id,
        tailNumber = id.take(4).padStart(4, '0'),
        maturityDate = maturityDate,
        disposalDecision = decision,
    )

    // T-40
    @Test
    fun `快到期_三天内进入_四天不进入`() {
        val prompt = StartupPromptPolicy.evaluate(
            listOf(
                certificate("d1", "2026-09-02"),
                certificate("d3", "2026-09-04"),
                certificate("d4", "2026-09-05"),
            ),
            today,
        )

        assertEquals(listOf("d1", "d3"), prompt.nearingMaturity.map { it.id })
        assertTrue(prompt.pendingDisposal.isEmpty())
    }

    // T-41
    @Test
    fun `已到期未处理进入_已保留不进入_到期日当天算待处置`() {
        val prompt = StartupPromptPolicy.evaluate(
            listOf(
                certificate("today", "2026-09-01"),
                certificate("pending", "2026-08-15"),
                certificate("retained", "2026-08-01", DisposalDecision.RETAIN),
            ),
            today,
        )

        assertEquals(listOf("pending", "today"), prompt.pendingDisposal.map { it.id })
        assertTrue(prompt.nearingMaturity.isEmpty())
    }

    // T-42
    @Test
    fun `启动提醒_空集与排序`() {
        assertTrue(StartupPromptPolicy.evaluate(emptyList(), today).isEmpty)

        val prompt = StartupPromptPolicy.evaluate(
            listOf(
                certificate("late", "2026-09-03"),
                certificate("early", "2026-09-02"),
            ),
            today,
        )

        assertEquals(listOf("early", "late"), prompt.nearingMaturity.map { it.id })
        assertEquals(2, prompt.total)
    }

    @Test
    fun `启动提醒_远到期存单不进入`() {
        val prompt = StartupPromptPolicy.evaluate(
            listOf(certificate("far", "2027-09-01")),
            today,
        )

        assertTrue(prompt.isEmpty)
    }
}
