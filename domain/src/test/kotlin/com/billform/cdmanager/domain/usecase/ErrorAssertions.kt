package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode

/** 挂起上下文中的错误码断言助手。 */
suspend fun errorCodeOf(block: suspend () -> Unit): ErrorCode {
    try {
        block()
    } catch (e: DomainException) {
        return e.errorCode
    }
    throw AssertionError("预期抛出 DomainException，但调用成功返回")
}
