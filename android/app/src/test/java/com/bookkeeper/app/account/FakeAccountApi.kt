package com.bookkeeper.app.account

import com.bookkeeper.app.core.account.AccountApi
import com.bookkeeper.app.core.account.LoginResult
import com.bookkeeper.app.core.account.MeResult
import com.bookkeeper.app.core.account.RegisterResult

/**
 * 测试替身（仅测试期）：记录调用并返回预设结果。
 * 真实 HTTP 行为（请求体 / 错误码映射）由 [HttpAccountApiTest] 的本地 stub 验证。
 */
class FakeAccountApi : AccountApi {

    data class Call(val email: String, val password: String)

    var registerResult: RegisterResult = RegisterResult.Ok("user@example.com")
    var loginResult: LoginResult = LoginResult.Ok("token-1", "user@example.com", 3_600)
    var meResult: MeResult = MeResult.Ok("user-1", "user@example.com", "active")

    val registerCalls = mutableListOf<Call>()
    val loginCalls = mutableListOf<Call>()
    val meCalls = mutableListOf<String>()

    override fun register(email: String, password: String): RegisterResult {
        registerCalls.add(Call(email, password))
        return registerResult
    }

    override fun login(email: String, password: String): LoginResult {
        loginCalls.add(Call(email, password))
        return loginResult
    }

    override fun me(token: String): MeResult {
        meCalls.add(token)
        return meResult
    }
}
