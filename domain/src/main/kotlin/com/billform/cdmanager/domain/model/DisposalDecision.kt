package com.billform.cdmanager.domain.model

/**
 * 处置决策：用户对已到期存单的回答。
 * 见 docs/03-规格契约.md UC-04。
 */
enum class DisposalDecision {
    /** 删除：记录物理删除 */
    DELETE,

    /** 保留：状态转为 EXPIRED */
    RETAIN,
}
