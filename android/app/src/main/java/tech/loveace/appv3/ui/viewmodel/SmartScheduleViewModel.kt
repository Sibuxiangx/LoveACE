package tech.loveace.appv3.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.loveace.appv3.data.local.CredentialStore
import tech.loveace.appv3.data.model.UserCredentials
import tech.loveace.appv3.data.service.QrApproveResult
import tech.loveace.appv3.data.service.SmartQrAuthService
import tech.loveace.appv3.data.service.SmartQrException

/** 扫码页返回后的跨页面二维码传递（兼容宽屏 Shell 与详情页两种承载方式） */
object SmartQrScanBridge {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()

    fun deliver(raw: String) {
        _pending.value = raw
    }

    fun consume(): String? {
        val value = _pending.value
        _pending.value = null
        return value
    }
}

data class SmartQrCaptcha(
    val qrChallengeId: String,
    val captchaId: String,
    val imageBytes: ByteArray,
)

data class SmartScheduleUiState(
    val accountMasked: String = "",
    val pendingQrUri: String? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val statusSuccess: Boolean = false,
    val errorMessage: String? = null,
    val captcha: SmartQrCaptcha? = null,
)

class SmartScheduleViewModel(application: Application) : AndroidViewModel(application) {

    private val service = SmartQrAuthService()
    private val _uiState = MutableStateFlow(SmartScheduleUiState())
    val uiState: StateFlow<SmartScheduleUiState> = _uiState.asStateFlow()

    private fun loadCredentials(): UserCredentials? = try {
        CredentialStore(getApplication<Application>()).load()
    } catch (_: Exception) {
        null
    }

    /** 扫码返回：校验二维码签名与有效期后，等待用户确认是否授权 */
    fun onQrScanned(raw: String) {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(errorMessage = null, statusMessage = null)
        viewModelScope.launch {
            val credentials = withContext(Dispatchers.IO) { loadCredentials() }
            if (credentials == null) {
                _uiState.value = _uiState.value.copy(
                    pendingQrUri = null,
                    errorMessage = "未找到本机保存的登录凭证，请重新登录后再试",
                )
                return@launch
            }
            val parsedResult = withContext(Dispatchers.IO) {
                runCatching { service.parseAndVerify(raw) }
            }
            parsedResult.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        accountMasked = maskAccount(credentials.userId),
                        pendingQrUri = raw,
                        errorMessage = null,
                    )
                },
                onFailure = { error ->
                    val message = (error as? SmartQrException)?.message ?: "二维码无效，请重新扫码"
                    _uiState.value = _uiState.value.copy(
                        pendingQrUri = null,
                        errorMessage = message,
                    )
                },
            )
        }
    }

    fun cancelAuthorization() {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(pendingQrUri = null)
    }

    fun confirmAuthorization() {
        val state = _uiState.value
        if (state.isBusy) return
        val qrUri = state.pendingQrUri ?: return
        _uiState.value = state.copy(
            isBusy = true,
            pendingQrUri = null,
            errorMessage = null,
            statusMessage = null,
            captcha = null,
        )
        viewModelScope.launch {
            val credentials = withContext(Dispatchers.IO) { loadCredentials() }
            if (credentials == null) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    errorMessage = "未找到本机保存的登录凭证，请重新登录后再试",
                )
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                service.approveQr(
                    qrUri = qrUri,
                    account = credentials.userId,
                    password = credentials.password,
                    ecPassword = credentials.ecPassword,
                )
            }
            applyResult(result)
        }
    }

    fun submitCaptcha(code: String) {
        val state = _uiState.value
        if (state.isBusy) return
        val captcha = state.captcha ?: return
        val trimmed = code.trim()
        if (trimmed.isBlank()) return
        _uiState.value = state.copy(isBusy = true, errorMessage = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                service.solveQrCaptcha(
                    qrChallengeId = captcha.qrChallengeId,
                    captchaId = captcha.captchaId,
                    code = trimmed,
                )
            }
            applyResult(result)
        }
    }

    fun dismissCaptcha() {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(captcha = null)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, statusMessage = null)
    }

    private fun applyResult(result: QrApproveResult) {
        val current = _uiState.value
        _uiState.value = when (result) {
            is QrApproveResult.Approved -> current.copy(
                isBusy = false,
                captcha = null,
                errorMessage = null,
                statusSuccess = true,
                statusMessage = "已授权登录网页端智能排课（账号：${result.accountMasked}）",
            )
            is QrApproveResult.CaptchaRequired -> current.copy(
                isBusy = false,
                errorMessage = null,
                captcha = SmartQrCaptcha(
                    qrChallengeId = result.qrChallengeId,
                    captchaId = result.captchaId,
                    imageBytes = result.imageBytes,
                ),
            )
            is QrApproveResult.Failure -> current.copy(
                isBusy = false,
                captcha = null,
                statusSuccess = false,
                errorMessage = result.message,
            )
        }
    }

    companion object {
        fun maskAccount(account: String): String {
            val trimmed = account.trim()
            return when {
                trimmed.isEmpty() -> "当前账号"
                trimmed.length <= 2 -> "${trimmed.first()}*"
                trimmed.length <= 6 -> "${trimmed.first()}***${trimmed.last()}"
                else -> "${trimmed.take(3)}****${trimmed.takeLast(2)}"
            }
        }
    }
}
