package com.billform.cdmanager.data.sync

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.model.SyncSnapshot
import com.billform.cdmanager.domain.model.SyncTombstone
import com.billform.cdmanager.domain.policy.TermCalculator
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.SyncDocumentCodec
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 云同步文档编解码（写出 schemaVersion = 4，兼容读取 2 / 3）。
 *
 * 与手动备份文档（`JsonBackupService`，schemaVersion = 2，仅存单）是两个独立文档，
 * 见 docs/02-架构边界.md ADR-008。
 *
 * v1.0.8 起文档不再包含 `settings` 区；旧文档（2 / 3）中的 `settings` 被安全忽略。
 */
class JsonSyncDocumentCodec(
    private val clock: Clock,
) : SyncDocumentCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    override suspend fun encode(snapshot: SyncSnapshot): String {
        val document = SyncDocumentDto(
            schemaVersion = SCHEMA_VERSION,
            exportedAt = clock.now().toString(),
            certificates = snapshot.certificates.map(::toDto),
            tombstones = snapshot.tombstones.map(::toDto),
        )
        return json.encodeToString(SyncDocumentDto.serializer(), document)
    }

    override suspend fun decode(document: String): SyncSnapshot {
        val parsed = try {
            json.decodeFromString(SyncDocumentDto.serializer(), document)
        } catch (e: Exception) {
            throw DomainException(ErrorCode.E014)
        }

        if (parsed.schemaVersion !in MIN_SCHEMA_VERSION..SCHEMA_VERSION) {
            throw DomainException(ErrorCode.E015)
        }

        return SyncSnapshot(
            certificates = parsed.certificates.mapNotNull(::toCertificate),
            tombstones = parsed.tombstones.mapNotNull(::toTombstone),
        )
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

    private fun toDto(tombstone: SyncTombstone) = TombstoneDto(
        certificateId = tombstone.certificateId,
        deletedAt = tombstone.deletedAt.toString(),
    )

    /** 云端条目字段缺失或不合法时跳过，避免单条脏数据破坏整次同步。 */
    private fun toCertificate(dto: CertificateDto): Certificate? = runCatching {
        val depositDate = LocalDate.parse(dto.depositDate)
        val maturityDate = LocalDate.parse(dto.maturityDate)
        Certificate(
            id = dto.id ?: return null,
            bankName = dto.bankName ?: return null,
            tailNumber = dto.tailNumber ?: return null,
            ownerCode = dto.ownerCode ?: return null,
            depositDate = depositDate,
            // v2 文档无该字段 → 按 R37 反算（T-79）
            termYears = dto.termYears
                ?: TermCalculator.derivedYearsOrNull(depositDate, maturityDate),
            maturityDate = maturityDate,
            createdAt = Instant.parse(dto.createdAt),
            updatedAt = Instant.parse(dto.updatedAt),
            disposalDecision = dto.disposalDecision?.let { DisposalDecision.valueOf(it) },
            autoRenew = dto.autoRenew,
        )
    }.getOrNull()

    private fun toTombstone(dto: TombstoneDto): SyncTombstone? = runCatching {
        SyncTombstone(dto.certificateId, Instant.parse(dto.deletedAt))
    }.getOrNull()

    companion object {
        /** 当前写出版本（移除 settings 区）。 */
        const val SCHEMA_VERSION = 4

        /** 可读取的最早版本（兼容旧云端文档，其中的 settings 被忽略）。 */
        const val MIN_SCHEMA_VERSION = 2
    }
}

@Serializable
private data class SyncDocumentDto(
    val schemaVersion: Int,
    val exportedAt: String,
    val certificates: List<CertificateDto> = emptyList(),
    val tombstones: List<TombstoneDto> = emptyList(),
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

@Serializable
private data class TombstoneDto(
    val certificateId: String,
    val deletedAt: String,
)
