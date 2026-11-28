package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.Certificate
import java.time.LocalDate

/**
 * 临期清单口径（R14 / R41）。
 *
 * 纳入条件：`daysToMaturity <= 30`——已过期（含今日到期）或距到期 30 天以内，**不限条数**。
 */
object UpcomingPolicy {

    /** 临期窗口天数：距到期 30 天内（含当天）。 */
    const val WINDOW_DAYS = 30L

    fun isUpcoming(certificate: Certificate, today: LocalDate): Boolean =
        certificate.daysToMaturity(today) <= WINDOW_DAYS
}
