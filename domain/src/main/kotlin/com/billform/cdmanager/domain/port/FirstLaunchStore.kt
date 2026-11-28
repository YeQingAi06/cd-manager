package com.billform.cdmanager.domain.port

/**
 * 首次启动引导状态（R47）。
 *
 * 用于「新安装后首次进入应用时询问是否查看使用说明」——只询问一次。
 * 实现见 :data 的 DataStoreFirstLaunchStore。
 */
interface FirstLaunchStore {

    /** 是否已经询问过使用说明。 */
    suspend fun isGuidePrompted(): Boolean

    /** 标记已询问（无论用户是否查看）。 */
    suspend fun markGuidePrompted()
}
