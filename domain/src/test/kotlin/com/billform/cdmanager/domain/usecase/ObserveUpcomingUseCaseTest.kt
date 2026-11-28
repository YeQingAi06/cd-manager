package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.testdoubles.Certificates
import com.billform.cdmanager.domain.testdoubles.FixedClock
import com.billform.cdmanager.domain.testdoubles.InMemoryCertificateRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-20 ~ T-23 与场景 S-11 / S-13，契约见 docs/03-规格契约.md UC-05（R14 / R41）。
 */
class ObserveUpcomingUseCaseTest {

    private val today = LocalDate.parse("2026-02-15")

    private fun fixtures(): List<Certificate> = listOf(
        Certificates.certificate(
            id = "C", tailNumber = "0003", maturityDate = "2026-01-01",
            disposalDecision = DisposalDecision.RETAIN, createdAt = Certificates.instant("2025-01-01"),
        ),
        Certificates.certificate(
            id = "D", tailNumber = "0004", maturityDate = "2026-02-01",
            createdAt = Certificates.instant("2025-02-01"),
        ),
        Certificates.certificate(
            id = "E", tailNumber = "0005", maturityDate = "2026-03-01",
            createdAt = Certificates.instant("2025-03-01"),
        ),
        Certificates.certificate(
            id = "F", tailNumber = "0006", maturityDate = "2026-04-01",
            createdAt = Certificates.instant("2025-04-01"),
        ),
        Certificates.certificate(
            id = "G", tailNumber = "0007", maturityDate = "2026-05-01",
            createdAt = Certificates.instant("2025-05-01"),
        ),
        Certificates.certificate(
            id = "H", tailNumber = "0008", maturityDate = "2026-06-01",
            createdAt = Certificates.instant("2025-06-01"),
        ),
    )

    private fun useCase(repository: InMemoryCertificateRepository) =
        ObserveUpcomingUseCase(repository, FixedClock.at(today))

    // S-11 / T-20
    @Test
    fun `临期_已过期与30天内纳入_其余不纳入且按到期日升序`() = runTest {
        val repository = InMemoryCertificateRepository(fixtures())

        val ids = useCase(repository).invoke().first().map { it.id }

        assertEquals(listOf("C", "D", "E"), ids)
    }

    // T-20 边界：正好第 30 天纳入，第 31 天不纳入
    @Test
    fun `临期_30天边界_当天纳入次天不纳入`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(id = "day30", tailNumber = "0030", maturityDate = "2026-03-17"),
                Certificates.certificate(id = "day31", tailNumber = "0031", maturityDate = "2026-03-18"),
            )
        )

        val ids = useCase(repository).invoke().first().map { it.id }

        assertEquals(listOf("day30"), ids)
    }

    // T-22
    @Test
    fun `临期_不限条数_符合条件者全部返回`() = runTest {
        val repository = InMemoryCertificateRepository(
            (1..6).map {
                Certificates.certificate(
                    id = "C$it",
                    tailNumber = "00$it",
                    maturityDate = "2026-02-${10 + it}",
                )
            }
        )

        val result = useCase(repository).invoke().first()

        assertEquals(6, result.size)
    }

    // T-21
    @Test
    fun `临期_同到期日_按创建时间稳定排序`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(
                    id = "later", tailNumber = "0011", maturityDate = "2026-02-20",
                    createdAt = Certificates.instant("2025-06-01"),
                ),
                Certificates.certificate(
                    id = "earlier", tailNumber = "0012", maturityDate = "2026-02-20",
                    createdAt = Certificates.instant("2025-01-01"),
                ),
            )
        )

        val ids = useCase(repository).invoke().first().map { it.id }

        assertEquals(listOf("earlier", "later"), ids)
    }

    // T-23
    @Test
    fun `临期_空集返回空列表`() = runTest {
        val repository = InMemoryCertificateRepository()

        val result = useCase(repository).invoke().first()

        assertTrue(result.isEmpty())
    }

    // T-23：全部在 30 天以外 → 仍为空列表（界面显示「无临期存单」）
    @Test
    fun `临期_全部在30天以外_返回空列表`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(id = "far1", tailNumber = "0041", maturityDate = "2026-12-01"),
                Certificates.certificate(id = "far2", tailNumber = "0042", maturityDate = "2027-06-01"),
            )
        )

        val result = useCase(repository).invoke().first()

        assertTrue(result.isEmpty())
    }
}
