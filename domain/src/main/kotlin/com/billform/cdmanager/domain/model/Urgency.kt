package com.billform.cdmanager.domain.model

/**
 * 存单紧迫度：界面强调色的依据（UI-22）。
 *
 * 由「今天」与到期日期推导，不落库、不参与唯一键。
 */
enum class Urgency {
    /** 距到期 4 天及以上 */
    NORMAL,

    /** 快到期：距到期 1..3 天（与 R6「提前三天提醒」窗口一致） */
    NEARING,

    /** 已到期（含到期日当天） */
    EXPIRED,

    ;

    companion object {
        /** 快到期窗口天数：到期日前 3 天内（含）。 */
        const val NEARING_WINDOW_DAYS = 3L
    }
}
