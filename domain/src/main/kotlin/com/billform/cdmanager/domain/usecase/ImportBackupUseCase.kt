package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.CertificateInput
import com.billform.cdmanager.domain.model.CertificateKey
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.policy.CertificateValidator
import com.billform.cdmanager.domain.policy.ReminderAction
import com.billform.cdmanager.domain.policy.ReminderPolicy
import com.billform.cdmanager.domain.port.BackupEntry
import com.billform.cdmanager.domain.port.BackupService
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.port.ImportResult
import com.billform.cdmanager.domain.port.ReminderScheduler
import com.billform.cdmanager.domain.port.TombstoneRepository
import java.time.Instant
import java.time.LocalDate

/**
 * UC-08 从 JSON 文本导入备份。
 *
 * 语义见 docs/03-规格契约.md UC-08：
 * - 校验 schemaVersion，不支持则 E010；
 * - 逐条按 §1 校验，非法条目跳过并计数；
 * - 完整恢复：保留原 id / createdAt / disposalDecision；
 * - 与现存记录 id 相同或唯一键四项全同 → 跳过并计数；文件内重复以先出现者为准；
 * - 导入完成后为未到期的 ACTIVE 存单重排提醒。
 */
class ImportBackupUseCase(
    private val repository: CertificateRepository,
    private val backupService: BackupService,
    private val tombstoneRepository: TombstoneRepository,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke(json: String): ImportResult {
        val entries = backupService.decode(json)

        val existing = repository.getAll()
        val existingIds = existing.mapTo(mutableSetOf()) { it.id }
        val existingKeys = existing.mapTo(mutableSetOf()) { it.uniqueKey() }

        val seenIds = mutableSetOf<String>()
        val seenKeys = mutableSetOf<CertificateKey>()
        val importedCertificates = mutableListOf<Certificate>()
        var skipped = 0

        for (entry in entries) {
            val certificate = try {
                parseEntry(entry)
            } catch (e: DomainException) {
                skipped++
                continue
            }

            if (!seenIds.add(certificate.id) || certificate.id in existingIds) {
                skipped++
                continue
            }
            val key = certificate.uniqueKey()
            if (!seenKeys.add(key) || key in existingKeys) {
                skipped++
                continue
            }

            repository.insert(certificate)
            // 该记录被重新导入，清除可能存在的删除墓碑，避免被同步再次删掉
            tombstoneRepository.deleteByCertificateId(certificate.id)
            importedCertificates += certificate
        }

        // 为未到期的导入存单重排提醒；已到期不排程（R8）。
        val today = clock.today()
        for (certificate in importedCertificates) {
            val maturityDate = certificate.effectiveMaturityDate(today)
            if (!today.isBefore(maturityDate)) continue
            when (val action = ReminderPolicy.decide(clock.now(), maturityDate, clock.zone)) {
                is ReminderAction.Schedule -> scheduler.scheduleTimed(certificate, action.triggerAt)
                ReminderAction.NotifyNow -> scheduler.notifyNow(certificate)
                ReminderAction.None -> Unit
            }
        }

        return ImportResult(imported = importedCertificates.size, skipped = skipped)
    }

    private fun parseEntry(entry: BackupEntry): Certificate {
        val id = entry.id?.takeIf { it.isNotBlank() } ?: throw DomainException(ErrorCode.E009)

        val validated = CertificateValidator.validate(
            CertificateInput(
                bankName = entry.bankName.orEmpty(),
                tailNumber = entry.tailNumber.orEmpty(),
                ownerCode = entry.ownerCode.orEmpty(),
                depositDate = parseDate(entry.depositDate),
                maturityDate = parseDate(entry.maturityDate),
                termYears = entry.termYears,
                autoRenew = entry.autoRenew,
            )
        )

        val decision = when (entry.disposalDecision?.trim()?.uppercase()) {
            null, "" -> null
            DisposalDecision.RETAIN.name -> DisposalDecision.RETAIN
            else -> throw DomainException(ErrorCode.E009)
        }

        return Certificate(
            id = id,
            bankName = validated.bankName,
            tailNumber = validated.tailNumber,
            ownerCode = validated.ownerCode,
            depositDate = validated.depositDate,
            termYears = validated.termYears,
            maturityDate = validated.maturityDate,
            createdAt = parseInstant(entry.createdAt) ?: Instant.EPOCH,
            updatedAt = parseInstant(entry.updatedAt) ?: Instant.EPOCH,
            disposalDecision = decision,
            autoRenew = entry.autoRenew,
        )
    }

    private fun parseDate(value: String?): LocalDate? =
        value?.takeIf { it.isNotBlank() }?.let {
            try {
                LocalDate.parse(it)
            } catch (e: Exception) {
                throw DomainException(ErrorCode.E009)
            }
        }

    private fun parseInstant(value: String?): Instant? =
        value?.takeIf { it.isNotBlank() }?.let {
            try {
                Instant.parse(it)
            } catch (e: Exception) {
                throw DomainException(ErrorCode.E009)
            }
        }
}
