package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.port.BackupService
import com.billform.cdmanager.domain.port.CertificateRepository

/** UC-07 导出备份为 JSON 文本。 */
class ExportBackupUseCase(
    private val repository: CertificateRepository,
    private val backupService: BackupService,
) {
    suspend operator fun invoke(): String = backupService.encode(repository.getAll())
}
