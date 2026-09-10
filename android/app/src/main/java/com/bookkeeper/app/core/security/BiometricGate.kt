package com.bookkeeper.app.core.security

import android.app.Activity
import android.content.Context
import android.os.CancellationSignal
import android.os.Handler
import androidx.core.hardware.fingerprint.FingerprintManagerCompat
import com.bookkeeper.app.R

/** 生物识别验证结果（成功 / 单次失败 / 用户取消 / 设备不可用 / 其他错误）。 */
enum class BiometricOutcome {
    SUCCESS,
    FAILED,
    CANCELED,
    UNAVAILABLE,
    ERROR,
}

/** 生物识别能力抽象（便于测试注入假实现；生产实现见 [SystemFingerprintGate]）。 */
interface BiometricGate {
    fun isAvailable(context: Context): Boolean
    fun authenticate(activity: Activity, onResult: (BiometricOutcome) -> Unit)
}

/**
 * 系统指纹实现（Stage 6.7，**零新增依赖**）。
 *
 * 用 `androidx.core`（已在 D10 白名单）的 [FingerprintManagerCompat]，底层就是 Android 系统
 * `android.hardware.fingerprint.FingerprintManager`：系统弹窗、系统校验，App 只拿到成功/失败回调，
 * **不接触、不存储、不上传任何生物特征数据**。
 *
 * 边界（如实登记）：API 28+ 的"统一生物识别弹窗"在 App 侧只有 `androidx.biometric`（**新增依赖，
 * 须先批准**）；平台的 `android.hardware.biometrics.BiometricPrompt` 是 @SystemApi，普通 App 不可用。
 * 因此本阶段用系统指纹能力：覆盖有指纹硬件的设备；只有人脸/无指纹设备会得到
 * "本机没有可用的生物识别"，并允许用户显式关闭锁（不会把用户锁在门外）。
 */
class SystemFingerprintGate : BiometricGate {

    override fun isAvailable(context: Context): Boolean {
        val fingerprint = FingerprintManagerCompat.from(context)
        return fingerprint.isHardwareDetected && fingerprint.hasEnrolledFingerprints()
    }

    override fun authenticate(activity: Activity, onResult: (BiometricOutcome) -> Unit) {
        val callback = object : FingerprintManagerCompat.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: FingerprintManagerCompat.AuthenticationResult) =
                onResult(BiometricOutcome.SUCCESS)

            /** 单次不匹配：系统仍在等待重试，这里只提示，不结束会话。 */
            override fun onAuthenticationFailed() = onResult(BiometricOutcome.FAILED)

            /** 可恢复提示（如手指太湿）：不打扰用户。 */
            override fun onAuthenticationHelp(helpMsgId: Int, helpString: CharSequence) = Unit

            override fun onAuthenticationError(errMsgId: Int, errString: CharSequence) {
                onResult(
                    when (errMsgId) {
                        ERROR_CANCELED, ERROR_USER_CANCELED -> BiometricOutcome.CANCELED
                        ERROR_HW_UNAVAILABLE, ERROR_HW_NOT_PRESENT, ERROR_NO_FINGERPRINTS ->
                            BiometricOutcome.UNAVAILABLE
                        else -> BiometricOutcome.ERROR
                    }
                )
            }
        }
        val fingerprint = FingerprintManagerCompat.from(activity)
        fingerprint.authenticate(
            null as FingerprintManagerCompat.CryptoObject?,
            0,
            null as CancellationSignal?,
            callback,
            null as Handler?,
        )
    }

    private companion object {
        // Android 系统指纹错误码（android.hardware.fingerprint.FingerprintManager 公开常量，
        // androidx.core 的 compat 层未再导出这些常量，这里按平台公开值登记）。
        const val ERROR_HW_UNAVAILABLE = 1
        const val ERROR_CANCELED = 5
        const val ERROR_USER_CANCELED = 10
        const val ERROR_NO_FINGERPRINTS = 11
        const val ERROR_HW_NOT_PRESENT = 12
    }
}
