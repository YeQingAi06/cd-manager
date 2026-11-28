package com.billform.cdmanager.data.repository

import com.billform.cdmanager.data.local.CertificateDao
import com.billform.cdmanager.data.local.CertificateMapper
import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.port.CertificateRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 基于 Room 的存单仓储实现。 */
class RoomCertificateRepository(
    private val dao: CertificateDao,
) : CertificateRepository {

    override fun observeAll(): Flow<List<Certificate>> =
        dao.observeAll().map { list -> list.map(CertificateMapper::toDomain) }

    override suspend fun getAll(): List<Certificate> =
        dao.getAll().map(CertificateMapper::toDomain)

    override suspend fun findById(id: String): Certificate? =
        dao.findById(id)?.let(CertificateMapper::toDomain)

    override suspend fun findDuplicate(
        bankName: String,
        tailNumber: String,
        ownerCode: String,
        maturityDate: LocalDate,
        excludeId: String?,
    ): Certificate? = dao.findDuplicate(
        bankName = bankName,
        tailNumber = tailNumber,
        ownerCode = ownerCode,
        maturityDate = maturityDate.toString(),
        excludeId = excludeId,
    )?.let(CertificateMapper::toDomain)

    override suspend fun insert(certificate: Certificate) {
        dao.insert(CertificateMapper.toEntity(certificate, calendarEventId = null))
    }

    override suspend fun update(certificate: Certificate) {
        // 保留已存在的日历事件 ID，避免编辑时丢失系统字段。
        val existing = dao.findById(certificate.id)
        dao.update(CertificateMapper.toEntity(certificate, calendarEventId = existing?.calendarEventId))
    }

    override suspend fun delete(id: String) {
        dao.delete(id)
    }
}
