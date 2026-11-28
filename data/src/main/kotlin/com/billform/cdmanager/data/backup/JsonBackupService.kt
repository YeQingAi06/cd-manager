package com.billform.cdmanager.data.backup

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.port.BackupEntry
import com.billform.cdmanager.domain.port.BackupService
import com.billform.cdmanager.domain.port.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * JSON 备份编解码实现，见 docs/03-规格契约.md UC-07 / UC-08。
 *
 * 仅负责文本 ↔ 原始条目（[BackupEntry]）的双向转换；
 * 字段级校验、冲突去重、提醒重排由 ImportBackupUseCase 负责。
 *
 * 版本：写出 `schemaVersion = 2`（含 `termYears`），**兼容读取 1**（无 `termYears`，按 R37 反算）。
 */
class JsonBackupService(
    private val clock: Clock,
) : BackupService {

    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    override suspend fun encode(certificates: List<Certificate>): String {
        val file = BackupFileDto(
            schemaVersion = SCHEMA_VERSION,
            exportedAt = clock.now().toString(),
            certificates = certificates.map(::toDto),
        )
        return json.encodeToString(BackupFileDto.serializer(), file)
    }

    override suspend fun decode(json: String): List<BackupEntry> {
        val file = try {
            this.json.decodeFromString(BackupFileDto.serializer(), json)
        } catch (e: Exception) {
            throw DomainException(ErrorCode.E009)
        }

        if (file.schemaVersion !in MIN_SCHEMA_VERSION..SCHEMA_VERSION) {
            throw DomainException(ErrorCode.E010)
        }

        return file.certificates.map(::toEntry)
    }

    private fun toDto(certificate: Certificate) = CertificateDto(
        id = certificate.id,
        bankName = certificate.bankName,
        tailNumber = certificate.tailNumber,
        ownerCode = certificate.ownerCode,
        depositDate = certificate.depositDate.toString(),
        termYears = certificate.termYears,
        maturityDate = certificate.maturityDate.toString(),
        createdAt = certificate.createdAt.toString(),
        updatedAt = certificate.updatedAt.toString(),
        disposalDecision = certificate.disposalDecision?.name,
        autoRenew = certificate.autoRenew,
    )

    private fun toEntry(dto: CertificateDto) = BackupEntry(
        id = dto.id,
        bankName = dto.bankName,
        tailNumber = dto.tailNumber,
        ownerCode = dto.ownerCode,
        depositDate = dto.depositDate,
        // v1 文档无该字段 → null，由校验层按 R37 反算（T-78）
        termYears = dto.termYears?.toString(),
        maturityDate = dto.maturityDate,
        createdAt = dto.createdAt,
        updatedAt = dto.updatedAt,
        disposalDecision = dto.disposalDecision,
        autoRenew = dto.autoRenew,
    )

    companion object {
        /** 当前写出版本（新增 termYears）。 */
        const val SCHEMA_VERSION = 2

        /** 可读取的最早版本（兼容旧备份）。 */
        const val MIN_SCHEMA_VERSION = 1
    }
}

@Serializable
private data class BackupFileDto(
    val schemaVersion: Int,
    val exportedAt: String,
    val certificates: List<CertificateDto>,
)

@Serializable
private data class CertificateDto(
    val id: String? = null,
    val bankName: String? = null,
    val tailNumber: String? = null,
    val ownerCode: String? = null,
    val depositDate: String? = null,
    val termYears: Int? = null,
    val maturityDate: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val disposalDecision: String? = null,
    val autoRenew: Boolean = false,
)
