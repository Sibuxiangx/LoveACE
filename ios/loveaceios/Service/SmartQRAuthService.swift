import Foundation
import CryptoKit

// MARK: - Models

nonisolated struct ParsedQRChallenge: Sendable, Equatable {
    let version: String
    let challengeId: String
    /// 服务端一次性临时公钥（Curve25519 raw representation）
    let serverEphPub: Data
    /// 链接中的 e 字段原始文本
    let expiryRaw: String
    let expiresAt: Date
    let keyId: String
    let signature: Data
}

nonisolated struct EncryptedQRPayload: Sendable, Equatable {
    let challengeId: String
    let keyId: String
    let clientEphPub: String
    let iv: String
    let ciphertext: String

    var jsonObject: [String: Any] {
        [
            "challenge_id": challengeId,
            "key_id": keyId,
            "client_eph_pub": clientEphPub,
            "iv": iv,
            "ciphertext": ciphertext,
        ]
    }
}

nonisolated struct SmartQRApproveResult: Sendable, Equatable {
    let userId: String?
    let accountMasked: String?
}

nonisolated struct SmartQRCaptchaChallenge: Sendable, Equatable, Identifiable {
    let captchaId: String
    let imageData: Data
    var id: String { captchaId }
}

nonisolated enum SmartQRApproveOutcome: Sendable {
    case approved(SmartQRApproveResult)
    case captchaRequired(SmartQRCaptchaChallenge)
}

nonisolated enum SmartQRAuthError: LocalizedError {
    case invalidQRCode(String)
    case unsupportedVersion(String)
    case expiredChallenge
    case invalidKey(String)
    case signatureInvalid
    case publicKeyUnavailable
    case cryptoFailed(String)
    case captchaImageUnavailable
    case server(String, status: Int)
    case network(String)

    var errorDescription: String? {
        switch self {
        case .invalidQRCode(let reason): return "二维码无效：\(reason)"
        case .unsupportedVersion(let v): return "二维码版本不受支持（v\(v)），请更新彩带小工具"
        case .expiredChallenge: return "二维码已过期，请在电脑上刷新网页端二维码后重试"
        case .invalidKey(let reason): return "二维码密钥无效：\(reason)"
        case .signatureInvalid: return "二维码签名校验失败，请确认扫描的是彩带小工具智能排课网页端二维码"
        case .publicKeyUnavailable: return "无法获取服务器公钥，请检查网络后重试"
        case .cryptoFailed(let reason): return "加密失败：\(reason)"
        case .captchaImageUnavailable: return "验证码图片加载失败"
        case .server(let message, let status): return status > 0 ? message : message
        case .network(let message): return "网络错误：\(message)"
        }
    }
}

// MARK: - Pure crypto & parsing

nonisolated enum SmartQRCrypto {
    /// 已固定的签名公钥（kid -> base64url raw public key）
    nonisolated static let pinnedPublicKeys: [String: String] = [
        "v1": "4nk0ZgF_TpQskHkvrkGovnZWxbh4KnvrAtmNcH7lwLA",
    ]

    // MARK: Base64URL

    nonisolated static func base64URLDecode(_ input: String) -> Data? {
        var s = input
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        let remainder = s.count % 4
        if remainder == 1 { return nil }
        if remainder > 0 {
            s += String(repeating: "=", count: 4 - remainder)
        }
        return Data(base64Encoded: s)
    }

    nonisolated static func base64URLEncode(_ data: Data) -> String {
        data.base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }

    // MARK: Parsing

    /// 解析 loveace://auth/qr?v=1&c=...&k=...&e=...&kid=...&s=...
    nonisolated static func parseQRURI(_ raw: String, now: Date = Date()) throws -> ParsedQRChallenge {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            throw SmartQRAuthError.invalidQRCode("内容为空")
        }
        guard let components = URLComponents(string: trimmed),
              components.scheme?.lowercased() == "loveace",
              components.host?.lowercased() == "auth",
              components.path == "/qr" else {
            throw SmartQRAuthError.invalidQRCode("不是彩带小工具授权二维码")
        }
        var params: [String: String] = [:]
        for item in components.queryItems ?? [] {
            if let value = item.value {
                params[item.name] = value
            }
        }
        func require(_ key: String) throws -> String {
            guard let value = params[key], !value.isEmpty else {
                throw SmartQRAuthError.invalidQRCode("缺少参数 \(key)")
            }
            return value
        }
        let version = try require("v")
        guard version == "1" else {
            throw SmartQRAuthError.unsupportedVersion(version)
        }
        let challengeId = try require("c")
        let keyRaw = try require("k")
        let expiryRaw = try require("e")
        let keyId = try require("kid")
        let sigRaw = try require("s")

        guard let serverEphPub = base64URLDecode(keyRaw), serverEphPub.count == 32 else {
            throw SmartQRAuthError.invalidKey("临时公钥格式错误")
        }
        guard let signature = base64URLDecode(sigRaw), !signature.isEmpty else {
            throw SmartQRAuthError.invalidQRCode("签名格式错误")
        }
        let expiresAt = try parseExpiry(expiryRaw)
        guard expiresAt > now else {
            throw SmartQRAuthError.expiredChallenge
        }
        return ParsedQRChallenge(
            version: version,
            challengeId: challengeId,
            serverEphPub: serverEphPub,
            expiryRaw: expiryRaw,
            expiresAt: expiresAt,
            keyId: keyId,
            signature: signature
        )
    }

    private static func parseExpiry(_ raw: String) throws -> Date {
        if let seconds = Double(raw) {
            // 兼容毫秒时间戳
            let normalized = seconds > 10_000_000_000 ? seconds / 1000.0 : seconds
            return Date(timeIntervalSince1970: normalized)
        }
        let iso = ISO8601DateFormatter()
        iso.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        if let date = iso.date(from: raw) { return date }
        iso.formatOptions = [.withInternetDateTime]
        if let date = iso.date(from: raw) { return date }
        throw SmartQRAuthError.invalidQRCode("过期时间格式错误")
    }

    // MARK: Signature verification

    nonisolated static func canonicalMessage(for challenge: ParsedQRChallenge) -> Data {
        Data("loveace-qr-v1\n\(challenge.challengeId)\n\(base64URLEncode(challenge.serverEphPub))\n\(challenge.expiryRaw)\n\(challenge.keyId)".utf8)
    }

    nonisolated static func verifySignature(challenge: ParsedQRChallenge, publicKeyBase64URL: String) throws {
        guard let keyData = base64URLDecode(publicKeyBase64URL), keyData.count == 32 else {
            throw SmartQRAuthError.invalidKey("服务器公钥格式错误")
        }
        do {
            let publicKey = try Curve25519.Signing.PublicKey(rawRepresentation: keyData)
            let message = canonicalMessage(for: challenge)
            guard publicKey.isValidSignature(challenge.signature, for: message) else {
                throw SmartQRAuthError.signatureInvalid
            }
        } catch let error as SmartQRAuthError {
            throw error
        } catch {
            throw SmartQRAuthError.signatureInvalid
        }
    }

    // MARK: Encryption

    nonisolated static func encryptCredentials(
        account: String,
        password: String,
        gatewayPassword: String,
        challenge: ParsedQRChallenge,
        now: Date = Date()
    ) throws -> EncryptedQRPayload {
        do {
            let ephemeralPrivate = Curve25519.KeyAgreement.PrivateKey()
            let serverPublic: Curve25519.KeyAgreement.PublicKey
            do {
                serverPublic = try Curve25519.KeyAgreement.PublicKey(rawRepresentation: challenge.serverEphPub)
            } catch {
                throw SmartQRAuthError.invalidKey("服务端临时公钥无效")
            }
            let sharedSecret = try ephemeralPrivate.sharedSecretFromKeyAgreement(with: serverPublic)
            let symKey = sharedSecret.hkdfDerivedSymmetricKey(
                using: SHA256.self,
                salt: Data(challenge.challengeId.utf8),
                sharedInfo: Data("loveace-qr-cred-v1".utf8),
                outputByteCount: 32
            )
            let payload: [String: Any] = [
                "account": account,
                "password": password,
                "gateway_password": gatewayPassword,
                "ts": Int(now.timeIntervalSince1970),
                "nonce": UUID().uuidString,
            ]
            let plaintext = try JSONSerialization.data(withJSONObject: payload, options: [.sortedKeys])
            let nonce = AES.GCM.Nonce()
            let aad = Data("loveace-qr-v1:\(challenge.challengeId)".utf8)
            let sealed = try AES.GCM.seal(plaintext, using: symKey, nonce: nonce, authenticating: aad)
            var combined = Data(sealed.ciphertext)
            combined.append(sealed.tag)
            return EncryptedQRPayload(
                challengeId: challenge.challengeId,
                keyId: challenge.keyId,
                clientEphPub: base64URLEncode(ephemeralPrivate.publicKey.rawRepresentation),
                iv: base64URLEncode(Data(nonce)),
                ciphertext: base64URLEncode(combined)
            )
        } catch let error as SmartQRAuthError {
            throw error
        } catch {
            throw SmartQRAuthError.cryptoFailed(error.localizedDescription)
        }
    }
}

// MARK: - Service

actor SmartQRAuthService {
    nonisolated static let defaultBaseURL = "https://goace.linota.cn"

    private let baseURL: String
    private let session: URLSession
    private var cachedPublicKeys: [String: String]
    private static let timeout: TimeInterval = 20

    init(baseURL: String = SmartQRAuthService.defaultBaseURL, session: URLSession? = nil) {
        self.baseURL = baseURL.hasSuffix("/") ? String(baseURL.dropLast()) : baseURL
        if let session {
            self.session = session
        } else {
            let config = URLSessionConfiguration.ephemeral
            config.timeoutIntervalForRequest = Self.timeout
            config.timeoutIntervalForResource = Self.timeout
            config.requestCachePolicy = .reloadIgnoringLocalCacheData
            self.session = URLSession(configuration: config)
        }
        self.cachedPublicKeys = [:]
    }

    // MARK: Public key resolution

    /// 解析二维码并校验签名。kid 未固定时向服务器获取并缓存公钥。
    func parseAndVerify(_ raw: String, now: Date = Date()) async throws -> ParsedQRChallenge {
        let challenge = try SmartQRCrypto.parseQRURI(raw, now: now)
        let key: String
        if let pinned = SmartQRCrypto.pinnedPublicKeys[challenge.keyId] {
            key = pinned
        } else if let cached = cachedPublicKeys[challenge.keyId] {
            key = cached
        } else {
            key = try await fetchPublicKey(expectedKid: challenge.keyId)
        }
        try SmartQRCrypto.verifySignature(challenge: challenge, publicKeyBase64URL: key)
        return challenge
    }

    private func fetchPublicKey(expectedKid: String) async throws -> String {
        let url = try makeURL(path: "/v1/auth/qr/public-key", query: [:])
        let (data, response) = try await perform(request: URLRequest(url: url))
        guard (200..<300).contains(response.statusCode) else {
            throw mapServerError(data: data, status: response.statusCode, fallback: "无法获取服务器公钥")
        }
        let json = try? JSONSerialization.jsonObject(with: data)
        let root = (json as? [String: Any])
        let body = (root?["data"] as? [String: Any]) ?? root
        guard let body,
              let kid = body["kid"] as? String,
              let key = (body["public_key"] as? String) ?? (body["publicKey"] as? String) ?? (body["key"] as? String),
              kid == expectedKid else {
            throw SmartQRAuthError.publicKeyUnavailable
        }
        cachedPublicKeys[kid] = key
        return key
    }

    // MARK: Approve

    func approve(payload: EncryptedQRPayload) async throws -> SmartQRApproveOutcome {
        try await submitApprove(path: "/v1/auth/qr/approve", body: payload.jsonObject)
    }

    func solveCaptcha(
        captchaId: String,
        answer: String,
        payload: EncryptedQRPayload
    ) async throws -> SmartQRApproveOutcome {
        let encodedId = captchaId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? captchaId
        let body: [String: Any] = [
            "challenge_id": payload.challengeId,
            "code": answer,
        ]
        return try await submitApprove(path: "/v1/auth/qr/challenges/\(encodedId)/solution", body: body)
    }

    private func submitApprove(path: String, body: [String: Any]) async throws -> SmartQRApproveOutcome {
        let data = try JSONSerialization.data(withJSONObject: body, options: [.sortedKeys])
        let url = try makeURL(path: path, query: [:])
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.httpBody = data

        let (responseData, response) = try await perform(request: request)
        let status = response.statusCode
        let json = try? JSONSerialization.jsonObject(with: responseData)
        let obj = json as? [String: Any]

        switch status {
        case 200..<300:
            let inner = (obj?["data"] as? [String: Any]) ?? obj
            let result = SmartQRApproveResult(
                userId: (inner?["user_id"] as? String) ?? (inner?["userId"] as? String) ?? (inner?["account"] as? String),
                accountMasked: (inner?["account_masked"] as? String) ?? (inner?["accountMasked"] as? String)
            )
            return .approved(result)
        case 409:
            let err = (obj?["code"] as? String) ?? (obj?["error"] as? String) ?? ""
            let inner = (obj?["data"] as? [String: Any]) ?? obj
            let captchaId = (inner?["challenge_id"] as? String)
                ?? (inner?["captcha_id"] as? String)
                ?? (inner?["captchaId"] as? String)
                ?? (obj?["challenge_id"] as? String)
                ?? (obj?["captcha_id"] as? String)
            if err == "school.captcha_required"
                || err == "captcha_required"
                || !(captchaId ?? "").isEmpty
                || (obj?["captcha_required"] as? Bool) == true {
                guard let captchaId, !captchaId.isEmpty else {
                    throw SmartQRAuthError.server("需要图形验证码，但服务器未返回验证码编号", status: status)
                }
                let imageData = try await fetchCaptchaImage(captchaId: captchaId)
                return .captchaRequired(SmartQRCaptchaChallenge(captchaId: captchaId, imageData: imageData))
            }
            throw mapServerError(data: responseData, status: status, fallback: "请求冲突")
        default:
            throw mapServerError(data: responseData, status: status, fallback: "授权失败")
        }
    }

    func fetchCaptchaImage(captchaId: String) async throws -> Data {
        let encodedId = captchaId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? captchaId
        let url = try makeURL(path: "/v1/auth/challenges/\(encodedId)/image", query: [:])
        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        request.setValue("image/*", forHTTPHeaderField: "Accept")
        let (data, response) = try await perform(request: request)
        guard (200..<300).contains(response.statusCode), !data.isEmpty else {
            throw SmartQRAuthError.captchaImageUnavailable
        }
        return data
    }

    // MARK: HTTP helpers

    private func makeURL(path: String, query: [String: String]) throws -> URL {
        guard var components = URLComponents(string: baseURL + path) else {
            throw SmartQRAuthError.network("服务器地址无效")
        }
        if !query.isEmpty {
            components.queryItems = query.map { URLQueryItem(name: $0.key, value: $0.value) }
        }
        guard let url = components.url else {
            throw SmartQRAuthError.network("服务器地址无效")
        }
        return url
    }

    private func perform(request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        do {
            let (data, response) = try await session.data(for: request)
            guard let http = response as? HTTPURLResponse else {
                throw SmartQRAuthError.network("无效响应")
            }
            return (data, http)
        } catch let error as SmartQRAuthError {
            throw error
        } catch {
            throw SmartQRAuthError.network(error.localizedDescription)
        }
    }

    /// 解析 RFC 9457 problem details 或通用 JSON 错误
    private func mapServerError(data: Data, status: Int, fallback: String) -> SmartQRAuthError {
        if let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
            let inner = (json["data"] as? [String: Any]) ?? json
            let detail = (inner["detail"] as? String)
                ?? (inner["message"] as? String)
                ?? (json["detail"] as? String)
                ?? (json["message"] as? String)
            let title = (inner["title"] as? String) ?? (json["title"] as? String)
            let code = (json["error"] as? String) ?? (json["code"] as? String) ?? ""
            if code == "expired_token" || code == "challenge_expired" || code == "invalid_grant" {
                return SmartQRAuthError.expiredChallenge
            }
            if let detail, !detail.isEmpty {
                return SmartQRAuthError.server(detail, status: status)
            }
            if let title, !title.isEmpty {
                return SmartQRAuthError.server(title, status: status)
            }
            if !code.isEmpty {
                return SmartQRAuthError.server("\(fallback)（\(code)）", status: status)
            }
        }
        return SmartQRAuthError.server("\(fallback)（HTTP \(status)）", status: status)
    }
}
