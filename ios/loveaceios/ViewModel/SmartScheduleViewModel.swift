import Foundation
import Observation

/// 智能排课二维码授权登录状态机。
/// 流程：解析并校验二维码签名 -> 用户确认 -> 加密凭据并提交 -> 可能返回图形验证码 -> 再次提交。
@MainActor
@Observable
final class SmartScheduleViewModel {
    var isProcessing = false
    var errorMessage: String?
    var successMessage: String?
    var pendingChallenge: ParsedQRChallenge?
    var captcha: SmartQRCaptchaChallenge?
    var approvedResult: SmartQRApproveResult?

    private let service: SmartQRAuthService
    private var encryptedPayload: EncryptedQRPayload?

    init(service: SmartQRAuthService = SmartQRAuthService()) {
        self.service = service
    }

    var hasPendingChallenge: Bool { pendingChallenge != nil }
    var isAwaitingCaptcha: Bool { captcha != nil }

    /// 清空上一次报错，供新一轮扫码使用
    func resetFeedback() {
        errorMessage = nil
        successMessage = nil
    }

    /// 第一步：解析二维码并校验签名，成功后将 challenge 放入 pendingChallenge
    func verifyQRCode(_ raw: String) async -> Bool {
        resetFeedback()
        isProcessing = true
        defer { isProcessing = false }
        do {
            let challenge = try await service.parseAndVerify(raw)
            pendingChallenge = challenge
            encryptedPayload = nil
            captcha = nil
            approvedResult = nil
            return true
        } catch {
            pendingChallenge = nil
            encryptedPayload = nil
            captcha = nil
            errorMessage = error.localizedDescription
            return false
        }
    }

    /// 第二步：用当前登录凭据加密并提交授权
    func confirmAuthorization(credentials: UserCredentials) async {
        guard let challenge = pendingChallenge else {
            errorMessage = "二维码信息已失效，请重新扫码"
            return
        }
        resetFeedback()
        isProcessing = true
        defer { isProcessing = false }
        do {
            let payload = try SmartQRCrypto.encryptCredentials(
                account: credentials.userId,
                password: credentials.password,
                gatewayPassword: credentials.ecPassword,
                challenge: challenge
            )
            encryptedPayload = payload
            let outcome = try await service.approve(payload: payload)
            handleOutcome(outcome)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    /// 第三步：提交图形验证码并重新完成授权
    func submitCaptcha(answer: String, credentials: UserCredentials) async {
        guard let captcha else {
            errorMessage = "验证码已失效，请重新授权"
            return
        }
        let code = answer.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !code.isEmpty else {
            errorMessage = "请输入图形验证码"
            return
        }
        guard let challenge = pendingChallenge else {
            errorMessage = "二维码信息已失效，请重新扫码"
            return
        }
        resetFeedback()
        isProcessing = true
        defer { isProcessing = false }
        do {
            let payload: EncryptedQRPayload
            if let existing = encryptedPayload {
                payload = existing
            } else {
                payload = try SmartQRCrypto.encryptCredentials(
                    account: credentials.userId,
                    password: credentials.password,
                    gatewayPassword: credentials.ecPassword,
                    challenge: challenge
                )
                encryptedPayload = payload
            }
            let outcome = try await service.solveCaptcha(captchaId: captcha.captchaId, answer: code, payload: payload)
            handleOutcome(outcome)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    /// 放弃当前授权流程
    func cancelAuthorization() {
        pendingChallenge = nil
        encryptedPayload = nil
        captcha = nil
    }

    private func handleOutcome(_ outcome: SmartQRApproveOutcome) {
        switch outcome {
        case .approved(let result):
            approvedResult = result
            captcha = nil
            pendingChallenge = nil
            encryptedPayload = nil
            let account = result.accountMasked ?? result.userId
            if let account, !account.isEmpty {
                successMessage = "授权成功，已在电脑端登录彩带小工具智能排课（账号：\(account)）"
            } else {
                successMessage = "授权成功，已在电脑端登录彩带小工具智能排课"
            }
        case .captchaRequired(let challenge):
            captcha = challenge
        }
    }
}
