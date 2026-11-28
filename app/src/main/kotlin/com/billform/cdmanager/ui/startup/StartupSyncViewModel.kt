package com.billform.cdmanager.ui.startup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.usecase.SyncCertificatesUseCase
import kotlinx.coroutines.launch

/**
 * 冷启动自动云同步（R31 / UI-17）。
 *
 * 静默执行：未配置凭据（`E011`）或任何失败都不打扰用户，结果由设置页查看。
 * 由 ViewModel 承载，因此配置变更不会重复触发。
 */
class StartupSyncViewModel(
    syncCertificates: SyncCertificatesUseCase,
) : ViewModel() {

    init {
        viewModelScope.launch {
            runCatching { syncCertificates() }
        }
    }
}
