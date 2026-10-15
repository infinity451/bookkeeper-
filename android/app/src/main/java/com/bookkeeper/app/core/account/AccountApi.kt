package com.bookkeeper.app.core.account

/**
 * 账号接口（Phase 4 最小面：注册 / 登录）。
 *
 * 边界（D3 / D4）：
 * - 只发送 email / password 两个字段，不发送任何账本数据；
 * - 未登录不影响任何本地记账功能（本接口只被「账号与登录」页调用）。
 */
interface AccountApi {

    fun register(email: String, password: String): RegisterResult

    fun login(email: String, password: String): LoginResult

    /** 当前用户信息（用于校验登录态是否仍然有效）。 */
    fun me(token: String): MeResult
}
