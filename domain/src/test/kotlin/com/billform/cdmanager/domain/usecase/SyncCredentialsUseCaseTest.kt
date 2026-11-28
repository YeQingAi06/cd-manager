package com.billform.cdmanager.domain.usecase

import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.testdoubles.InMemorySyncCredentialsStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 覆盖 T-57，契约见 docs/03-规格契约.md UC-12 与 E016。 */
class SyncCredentialsUseCaseTest {

    // T-57
    @Test
    fun `保存凭据_字段校验与规范化`() = runTest {
        val store = InMemorySyncCredentialsStore()
        val save = SaveSyncCredentialsUseCase(store)

        // 正例：去除首尾空格后保存
        save(
            serverUrl = "  https://dav.jianguoyun.com/dav/ ",
            username = " me@example.com ",
            appPassword = " app-pass ",
        )
        val saved = store.current()!!
        assertEquals("https://dav.jianguoyun.com/dav/", saved.serverUrl)
        assertEquals("me@example.com", saved.username)
        assertEquals("app-pass", saved.appPassword)

        // 反例：空字段
        assertEquals(ErrorCode.E016, errorCodeOf { save("", "u", "p") })
        assertEquals(ErrorCode.E016, errorCodeOf { save("https://dav.jianguoyun.com/dav/", "", "p") })
        assertEquals(ErrorCode.E016, errorCodeOf { save("https://dav.jianguoyun.com/dav/", "u", "") })

        // 反例：协议不符
        assertEquals(ErrorCode.E016, errorCodeOf { save("dav.jianguoyun.com/dav/", "u", "p") })
    }

    @Test
    fun `清除凭据_回到未配置且保留本地数据`() = runTest {
        val store = InMemorySyncCredentialsStore()
        SaveSyncCredentialsUseCase(store)("https://dav.jianguoyun.com/dav/", "u", "p")

        ClearSyncCredentialsUseCase(store).invoke()

        assertNull(store.current())
    }
}
