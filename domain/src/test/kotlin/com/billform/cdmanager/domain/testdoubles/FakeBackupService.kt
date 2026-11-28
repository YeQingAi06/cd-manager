package com.billform.cdmanager.domain.testdoubles

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.port.BackupEntry
import com.billform.cdmanager.domain.port.BackupService

/**
 * 备份编解码替身：返回预置条目、记录导出入参。
 * 真实 JSON 编解码由 :data 的 JsonBackupService 承担，其单测见 :data 模块。
 */
class FakeBackupService(
    private val entries: List<BackupEntry> = emptyList(),
    /** 非空时 [decode] 抛出对应错误码，用于模拟 E009 / E010。 */
    private val decodeError: ErrorCode? = null,
) : BackupService {

    var encodedCertificates: List<Certificate>? = null
        private set

    override suspend fun encode(certificates: List<Certificate>): String {
        encodedCertificates = certificates
        return certificates.joinToString("\n") { it.id }
    }

    override suspend fun decode(json: String): List<BackupEntry> {
        decodeError?.let { throw DomainException(it) }
        return entries
    }

    companion object {
        /** 由领域对象构造原始条目，模拟「导出后再导入」的字段往返。 */
        fun entryOf(certificate: Certificate): BackupEntry = BackupEntry(
            id = certificate.id,
            bankName = certificate.bankName,
            tailNumber = certificate.tailNumber,
            ownerCode = certificate.ownerCode,
            depositDate = certificate.depositDate.toString(),
            termYears = certificate.termYears?.toString(),
            maturityDate = certificate.maturityDate.toString(),
            createdAt = certificate.createdAt.toString(),
            updatedAt = certificate.updatedAt.toString(),
            disposalDecision = certificate.disposalDecision?.name,
        )
    }
}
