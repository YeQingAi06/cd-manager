package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.model.CertificateStatus
import com.billform.cdmanager.domain.model.Urgency
import java.time.LocalDate

/**
 * 启动提醒内容：应用每次冷启动时汇总展示的存单集合（R11 / R19）。
 *
 * @param nearingMaturity 快到期：尚未到期但已进入提醒窗口（到期日前 3 天内），仅提示
 * @param pendingDisposal 已到期未处理：需用户回答删除或保留
 */
data class StartupPrompt(
    val nearingMaturity: List<Certificate> = emptyList(),
    val pendingDisposal: List<Certificate> = emptyList(),
) {
    val isEmpty: Boolean get() = nearingMaturity.isEmpty() && pendingDisposal.isEmpty()

    val total: Int get() = nearingMaturity.size + pendingDisposal.size
}

/**
 * 启动提醒判定策略。
 *
 * 快到期口径与 R6「提前三天提醒」一致：剩余天数在 1..[NEARING_WINDOW_DAYS] 之间。
 * 已到期未处理的判定与 [CertificateStatus.PENDING_DISPOSAL] 完全一致；
 * 用户已选择保留（[CertificateStatus.EXPIRED]）的存单不再进入启动提醒。
 */
object StartupPromptPolicy {

    /** 快到期窗口天数：到期日前 3 天内（含）。与 [Urgency.NEARING_WINDOW_DAYS] 同源。 */
    const val NEARING_WINDOW_DAYS = Urgency.NEARING_WINDOW_DAYS

    fun evaluate(certificates: List<Certificate>, today: LocalDate): StartupPrompt {
        val nearing = mutableListOf<Certificate>()
        val pending = mutableListOf<Certificate>()

        for (certificate in certificates) {
            when (certificate.status(today)) {
                CertificateStatus.PENDING_DISPOSAL -> pending += certificate

                CertificateStatus.ACTIVE -> {
                    // 剩余天数在 1..3 天：快到期。自动转存宽限期（剩余为负）不进入快到期提醒
                    if (certificate.daysToMaturity(today) in 1..NEARING_WINDOW_DAYS) {
                        nearing += certificate
                    }
                }

                CertificateStatus.EXPIRED -> Unit
            }
        }

        return StartupPrompt(
            nearingMaturity = nearing.sortedWith(CertificateMaturityComparator),
            pendingDisposal = pending.sortedWith(CertificateMaturityComparator),
        )
    }
}
