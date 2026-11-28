package com.billform.cdmanager.domain.model

/**
 * 存单派生状态（不落库，由到期日期与处置决策推导）。
 * 推导规则见 docs/01-统一语言.md §2。
 */
enum class CertificateStatus(val label: String) {
    /** 有效：today < 到期日 */
    ACTIVE("有效"),

    /** 待处置：已到期且用户尚未回答「删除 / 保留」 */
    PENDING_DISPOSAL("待处置"),

    /** 过期保留：已到期且用户选择保留 */
    EXPIRED("已过期"),
}
