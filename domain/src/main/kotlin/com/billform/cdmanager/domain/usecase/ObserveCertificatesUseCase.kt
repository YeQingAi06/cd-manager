package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.policy.CertificateMaturityComparator
import com.billform.cdmanager.domain.port.CertificateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * UC-09 全量存单列表（单据页数据源）。
 * 排序：到期日升序，同日按创建时间升序；不分组，已到期存单天然排在前。
 */
class ObserveCertificatesUseCase(
    private val repository: CertificateRepository,
) {
    operator fun invoke(): Flow<List<Certificate>> =
        repository.observeAll().map { certificates ->
            certificates.sortedWith(CertificateMaturityComparator)
        }
}
