package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.testdoubles.Certificates
import com.billform.cdmanager.domain.testdoubles.InMemoryCertificateRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 覆盖 T-38，契约见 docs/03-规格契约.md UC-09 / UI-14。 */
class ObserveCertificatesUseCaseTest {

    // T-38
    @Test
    fun `全量排序_到期日升序_同日按创建时间升序_含过期`() = runTest {
        val repository = InMemoryCertificateRepository(
            listOf(
                Certificates.certificate(
                    id = "expired", tailNumber = "0001", maturityDate = "2026-01-01",
                    disposalDecision = DisposalDecision.RETAIN, createdAt = Certificates.instant("2025-01-01"),
                ),
                Certificates.certificate(
                    id = "late", tailNumber = "0002", maturityDate = "2026-05-01",
                    createdAt = Certificates.instant("2025-01-01"),
                ),
                Certificates.certificate(
                    id = "sameDayLater", tailNumber = "0003", maturityDate = "2026-05-01",
                    createdAt = Certificates.instant("2025-06-01"),
                ),
                Certificates.certificate(
                    id = "early", tailNumber = "0004", maturityDate = "2026-03-01",
                    createdAt = Certificates.instant("2025-01-01"),
                ),
            )
        )

        val ids = ObserveCertificatesUseCase(repository).invoke().first().map { it.id }

        assertEquals(listOf("expired", "early", "late", "sameDayLater"), ids)
    }

    @Test
    fun `全量排序_空集返回空列表`() = runTest {
        val result = ObserveCertificatesUseCase(InMemoryCertificateRepository()).invoke().first()

        assertTrue(result.isEmpty())
    }
}
