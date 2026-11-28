package com.billform.cdmanager.ui.startup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.model.DisposalDecision
import com.billform.cdmanager.domain.policy.StartupPrompt
import com.billform.cdmanager.domain.policy.StartupPromptPolicy
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.usecase.DisposeExpiredCertificateUseCase
import com.billform.cdmanager.domain.usecase.ObserveCertificatesUseCase
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 启动提醒弹窗（R11 / R19 / UI-12 / UI-15）。
 *
 * 每次冷启动都会汇总一次：快到期存单仅提示，已到期未处理存单提供删除 / 保留。
 * 本次启动内关闭后不再弹出，下次冷启动重新汇总。
 */
class StartupPromptViewModel(
    observeCertificates: ObserveCertificatesUseCase,
    private val disposeExpiredCertificate: DisposeExpiredCertificateUseCase,
    private val clock: Clock,
) : ViewModel() {

    /** 用于「剩 N 天到期」文案展示。 */
    val today: LocalDate = clock.today()

    var prompt: StartupPrompt by mutableStateOf(StartupPrompt())
        private set

    var visible: Boolean by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val first = observeCertificates().first()
            val evaluated = StartupPromptPolicy.evaluate(first, clock.today())
            prompt = evaluated
            visible = !evaluated.isEmpty
        }
    }

    /** 直接关闭弹窗：未处理的存单保持待处置，本次启动不再弹出。 */
    fun dismiss() {
        visible = false
    }

    fun decide(certificateId: String, decision: DisposalDecision) {
        viewModelScope.launch {
            runCatching { disposeExpiredCertificate(certificateId, decision) }
            prompt = prompt.copy(
                pendingDisposal = prompt.pendingDisposal.filterNot { it.id == certificateId }
            )
            if (prompt.isEmpty) {
                visible = false
            }
        }
    }
}
