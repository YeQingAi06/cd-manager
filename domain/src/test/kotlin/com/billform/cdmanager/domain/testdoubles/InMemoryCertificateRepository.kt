package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.CertificateKey
import com.billform.cdmanager.domain.port.CertificateRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 内存仓储替身，不依赖 Room。见 docs/04-测试场景.md §5。 */
class InMemoryCertificateRepository(
    initial: List<Certificate> = emptyList(),
) : CertificateRepository {

    private val state = MutableStateFlow(initial)

    override fun observeAll(): Flow<List<Certificate>> = state

    override suspend fun getAll(): List<Certificate> = state.value

    override suspend fun findById(id: String): Certificate? =
        state.value.firstOrNull { it.id == id }

    override suspend fun findDuplicate(
        bankName: String,
        tailNumber: String,
        ownerCode: String,
        maturityDate: LocalDate,
        excludeId: String?,
    ): Certificate? {
        val key = CertificateKey(bankName, tailNumber, ownerCode, maturityDate)
        return state.value.firstOrNull { it.id != excludeId && it.uniqueKey() == key }
    }

    override suspend fun insert(certificate: Certificate) {
        state.value = state.value + certificate
    }

    override suspend fun update(certificate: Certificate) {
        state.value = state.value.map { if (it.id == certificate.id) certificate else it }
    }

    override suspend fun delete(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }
}
