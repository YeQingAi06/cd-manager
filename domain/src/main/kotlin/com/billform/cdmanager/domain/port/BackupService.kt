package com.billform.cdmanager.domain.port

import com.billform.cdmanager.domain.model.Certificate

/**
 * 备份编解码端口。实现见 :data 的 JsonBackupService。
 * 见 docs/03-规格契约.md UC-07 / UC-08。
 */
interface BackupService {

    /** 导出为 JSON 文本，不含系统内部字段。 */
    suspend fun encode(certificates: List<Certificate>): String

    /**
     * 解析 JSON 文本为原始条目（字段可为空，交由用例逐条校验）。
     * @throws com.billform.cdmanager.domain.model.DomainException E009 / E010
     */
    suspend fun decode(json: String): List<BackupEntry>
}

/** 备份文件中的单条原始记录，字段全部可空以便逐条容错。 */
data class BackupEntry(
    val id: String? = null,
    val bankName: String? = null,
    val tailNumber: String? = null,
    val ownerCode: String? = null,
    val depositDate: String? = null,
    val termYears: String? = null,
    val maturityDate: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val disposalDecision: String? = null,
    val autoRenew: Boolean = false,
)

/** 导入结果。 */
data class ImportResult(
    val imported: Int,
    val skipped: Int,
)
