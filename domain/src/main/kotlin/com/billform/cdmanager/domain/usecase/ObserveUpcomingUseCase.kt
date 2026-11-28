package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.policy.CertificateMaturityComparator
import com.billform.cdmanager.domain.policy.UpcomingPolicy
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * UC-05 临期清单。
 *
 * 只纳入已过期与距到期 30 天内的存单（R14），按到期日升序、同日按创建时间升序，
 * **不截断**（R41）；无符合条件者返回空列表。
 */
class ObserveUpcomingUseCase(
    private val repository: CertificateRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<List<Certificate>> =
        repository.observeAll().map { certificates ->
            val today = clock.today()
            certificates
                .filter { UpcomingPolicy.isUpcoming(it, today) }
                .sortedWith(CertificateMaturityComparator)
        }
}
