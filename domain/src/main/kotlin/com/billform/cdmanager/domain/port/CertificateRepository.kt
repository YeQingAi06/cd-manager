package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.Certificate
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** 存单仓储端口。实现见 :data 的 RoomCertificateRepository。 */
interface CertificateRepository {

    /** 全量存单数据流（未排序，排序由用例负责）。 */
    fun observeAll(): Flow<List<Certificate>>

    suspend fun getAll(): List<Certificate>

    suspend fun findById(id: String): Certificate?

    /**
     * 查询唯一键冲突记录。
     * @param excludeId 编辑时排除自身
     */
    suspend fun findDuplicate(
        bankName: String,
        tailNumber: String,
        ownerCode: String,
        maturityDate: LocalDate,
        excludeId: String? = null,
    ): Certificate?

    suspend fun insert(certificate: Certificate)

    suspend fun update(certificate: Certificate)

    suspend fun delete(id: String)
}
