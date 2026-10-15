package com.bookkeeper.app.core.account

/**
 * 账号体系结果类型（Backend Foundation Phase 4 / D4）。
 *
 * 只覆盖邮箱注册 / 登录两个接口（Phase 3 后端能力），不含任何账本语义；
 * 失败一律给出稳定错误码 + 面向用户的中文说明（错误码与后端 `/api/v1/auth/register|login` 对齐）。
 */

/** 注册结果（POST /api/v1/auth/register）。 */
sealed class RegisterResult {
    /** 注册成功；[email] 为归一化（trim + 小写）后的邮箱。 */
    data class Ok(val email: String) : RegisterResult()

    data class Failure(val code: String, val message: String) : RegisterResult()
}

/** 登录结果（POST /api/v1/auth/login）。 */
sealed class LoginResult {
    /**
     * 登录成功。[token] 为访问令牌（只保存在本机）；
     * [expiresInSeconds] 为令牌剩余有效期（后端返回 `expires_in`）。
     */
    data class Ok(
        val token: String,
        val email: String,
        val expiresInSeconds: Int,
    ) : LoginResult()

    data class Failure(val code: String, val message: String) : LoginResult()
}

/** 当前用户信息结果（GET /api/v1/users/me，Bearer Token）。 */
sealed class MeResult {
    data class Ok(val userId: String, val email: String, val status: String) : MeResult()

    data class Failure(val code: String, val message: String) : MeResult()
}

/** 客户端侧的输入校验（与后端 Pydantic 规则保持一致：邮箱格式、密码 ≥8 位）。 */
object AccountValidation {

    const val MIN_PASSWORD_LENGTH = 8

    private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun isEmail(value: String): Boolean = EMAIL_PATTERN.matches(value.trim())

    fun isPasswordLongEnough(value: String): Boolean = value.length >= MIN_PASSWORD_LENGTH

    /** 归一化邮箱（与后端 `_normalize_email` 同口径：trim + 小写）。 */
    fun normalizeEmail(value: String): String = value.trim().lowercase()
}
