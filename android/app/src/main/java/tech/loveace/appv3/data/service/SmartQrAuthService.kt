package tech.loveace.appv3.data.service

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.bouncycastle.crypto.agreement.X25519Agreement
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.params.HKDFParameters
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters
import org.bouncycastle.crypto.params.X25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class SmartQrException(message: String) : Exception(message)

data class ParsedQrChallenge(
    val challengeId: String,
    val serverEphPub: String,
    val expiryUnix: Long,
    val kid: String,
    val signature: String,
    val rawUri: String,
)

data class EncryptedQrPayload(
    val challengeId: String,
    val clientEphPub: String,
    val iv: String,
    val ciphertext: String,
)

sealed class QrApproveResult {
    data class Approved(val accountMasked: String) : QrApproveResult()
    data class CaptchaRequired(
        val qrChallengeId: String,
        val captchaId: String,
        val imageBytes: ByteArray,
    ) : QrApproveResult()
    data class Failure(val message: String) : QrApproveResult()
}

/**
 * 智能排课网页端扫码授权所需的纯 JVM 加密实现。
 * 不依赖 android.util.Base64 / android.net.Uri，便于在普通 JUnit 环境中测试。
 */
object SmartQrCrypto {
    const val QR_SCHEME = "loveace"
    const val QR_HOST = "auth"
    const val QR_PATH = "/qr"

    private val base64UrlEncoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
    private val base64UrlDecoder: Base64.Decoder = Base64.getUrlDecoder()

    /** 生产环境二维码签名公钥（kid -> raw 32-byte Ed25519 public key, base64url） */
    val PINNED_PUBLIC_KEYS: Map<String, ByteArray> = mapOf(
        "v1" to decodeBase64Url("4nk0ZgF_TpQskHkvrkGovnZWxbh4KnvrAtmNcH7lwLA")
    )

    fun encodeBase64Url(bytes: ByteArray): String = base64UrlEncoder.encodeToString(bytes)

    fun decodeBase64Url(value: String): ByteArray {
        val padded = when (value.length % 4) {
            2 -> "$value=="
            3 -> "$value="
            1 -> value
            else -> value
        }
        return base64UrlDecoder.decode(padded)
    }

    fun canonicalMessage(challengeId: String, serverEphPub: String, expiry: String, kid: String): String =
        "loveace-qr-v1\n$challengeId\n$serverEphPub\n$expiry\n$kid"

    /**
     * 解析并校验二维码 URI：loveace://auth/qr?v=1&c=...&k=...&e=...&kid=...&s=...
     */
    fun parseQrUri(raw: String, nowSeconds: Long = System.currentTimeMillis() / 1000L): ParsedQrChallenge {
        val uri = try {
            URI(raw.trim())
        } catch (_: Exception) {
            throw SmartQrException("二维码格式无效")
        }
        if (!uri.scheme.equals(QR_SCHEME, ignoreCase = true) ||
            !uri.host.equals(QR_HOST, ignoreCase = true) ||
            uri.path?.trimEnd('/') != QR_PATH
        ) {
            throw SmartQrException("这不是智能排课授权二维码")
        }
        val params = parseQuery(uri.rawQuery)
        if (params["v"] != "1") {
            throw SmartQrException("二维码版本不受支持，请更新彩带小工具")
        }
        val c = params["c"].orEmpty()
        val k = params["k"].orEmpty()
        val eRaw = params["e"].orEmpty()
        val kid = params["kid"].orEmpty()
        val s = params["s"].orEmpty()
        if (c.isBlank() || k.isBlank() || eRaw.isBlank() || kid.isBlank() || s.isBlank()) {
            throw SmartQrException("二维码信息不完整")
        }
        val e = eRaw.toLongOrNull() ?: throw SmartQrException("二维码有效期无效")
        if (e <= nowSeconds) {
            throw SmartQrException("二维码已过期，请在网页端刷新后重新扫码")
        }
        runCatching { decodeBase64Url(k) }.getOrElse {
            throw SmartQrException("二维码公钥格式无效")
        }
        runCatching { decodeBase64Url(s) }.getOrElse {
            throw SmartQrException("二维码签名格式无效")
        }
        return ParsedQrChallenge(
            challengeId = c,
            serverEphPub = k,
            expiryUnix = e,
            kid = kid,
            signature = s,
            rawUri = raw.trim(),
        )
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        rawQuery.split('&').forEach { part ->
            if (part.isBlank()) return@forEach
            val idx = part.indexOf('=')
            val key = if (idx >= 0) part.substring(0, idx) else part
            val value = if (idx >= 0) part.substring(idx + 1) else ""
            result[URLDecoder.decode(key, "UTF-8")] = URLDecoder.decode(value, "UTF-8")
        }
        return result
    }

    fun verifySignature(parsed: ParsedQrChallenge, publicKeyBytes: ByteArray): Boolean {
        if (publicKeyBytes.size != 32) return false
        val signature = runCatching { decodeBase64Url(parsed.signature) }.getOrNull() ?: return false
        return try {
            val signer = Ed25519Signer()
            signer.init(false, Ed25519PublicKeyParameters(publicKeyBytes, 0))
            val message = canonicalMessage(
                parsed.challengeId,
                parsed.serverEphPub,
                parsed.expiryUnix.toString(),
                parsed.kid,
            ).toByteArray(Charsets.UTF_8)
            signer.update(message, 0, message.size)
            signer.verifySignature(signature)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 使用二维码中的服务端临时公钥进行 X25519 + HKDF-SHA256 + AES-256-GCM 加密凭据。
     */
    fun encryptCredentials(
        parsed: ParsedQrChallenge,
        account: String,
        password: String,
        ecPassword: String,
        nowUnix: Long = System.currentTimeMillis() / 1000L,
        random: SecureRandom = SecureRandom(),
    ): EncryptedQrPayload {
        val serverPubBytes = decodeBase64Url(parsed.serverEphPub)
        require(serverPubBytes.size == 32) { "Invalid server ephemeral public key" }

        val clientPriv = X25519PrivateKeyParameters(random)
        val clientPubBytes = clientPriv.generatePublicKey().encoded
        val serverPub = X25519PublicKeyParameters(serverPubBytes, 0)

        val sharedSecret = ByteArray(32)
        val agreement = X25519Agreement()
        agreement.init(clientPriv)
        agreement.calculateAgreement(serverPub, sharedSecret, 0)

        val aesKey = ByteArray(32)
        val hkdf = HKDFBytesGenerator(SHA256Digest())
        hkdf.init(
            HKDFParameters(
                sharedSecret,
                parsed.challengeId.toByteArray(Charsets.UTF_8),
                "loveace-qr-cred-v1".toByteArray(Charsets.UTF_8),
            )
        )
        hkdf.generateBytes(aesKey, 0, aesKey.size)

        val nonceBytes = ByteArray(8)
        random.nextBytes(nonceBytes)
        val nonceHex = nonceBytes.joinToString("") { "%02x".format(it) }

        val payloadJson = JSONObject()
            .put("account", account)
            .put("password", password)
            .put("gateway_password", ecPassword)
            .put("ts", nowUnix)
            .put("nonce", nonceHex)
        val payloadBytes = payloadJson.toString().toByteArray(Charsets.UTF_8)

        val iv = ByteArray(12)
        random.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD("loveace-qr-v1:${parsed.challengeId}".toByteArray(Charsets.UTF_8))
        val ciphertext = cipher.doFinal(payloadBytes)

        sharedSecret.fill(0)
        aesKey.fill(0)
        payloadBytes.fill(0)
        clientPriv.encoded?.fill(0)

        return EncryptedQrPayload(
            challengeId = parsed.challengeId,
            clientEphPub = encodeBase64Url(clientPubBytes),
            iv = encodeBase64Url(iv),
            ciphertext = encodeBase64Url(ciphertext),
        )
    }
}

/**
 * 智能排课网页端扫码授权 API 客户端。
 */
class SmartQrAuthService(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val nowSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    private val publicKeyCache = mutableMapOf<String, ByteArray>()

    fun parseAndVerify(qrUri: String): ParsedQrChallenge {
        val parsed = SmartQrCrypto.parseQrUri(qrUri, nowSeconds())
        val publicKey = resolvePublicKey(parsed.kid)
            ?: throw SmartQrException("无法验证二维码签名，请稍后重试")
        if (!SmartQrCrypto.verifySignature(parsed, publicKey)) {
            throw SmartQrException("二维码签名验证失败，可能已被篡改")
        }
        return parsed
    }

    /**
     * 获取并缓存 kid 对应的 Ed25519 公钥；固定公钥优先，未命中时向服务端拉取。
     */
    fun resolvePublicKey(kid: String): ByteArray? {
        SmartQrCrypto.PINNED_PUBLIC_KEYS[kid]?.let { return it }
        publicKeyCache[kid]?.let { return it }
        return try {
            val request = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/v1/auth/qr/public-key")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val responseKid = json.optString("kid")
                if (responseKid != kid) return null
                val keyValue = json.optString("public_key")
                    .ifBlank { json.optString("publicKey") }
                    .ifBlank { json.optString("key") }
                if (keyValue.isBlank()) return null
                val keyBytes = SmartQrCrypto.decodeBase64Url(keyValue)
                if (keyBytes.size != 32) return null
                publicKeyCache[kid] = keyBytes
                keyBytes
            }
        } catch (_: Exception) {
            null
        }
    }

    fun approveQr(
        qrUri: String,
        account: String,
        password: String,
        ecPassword: String,
    ): QrApproveResult {
        val parsed = try {
            parseAndVerify(qrUri)
        } catch (e: SmartQrException) {
            return QrApproveResult.Failure(e.message ?: "二维码校验失败")
        }
        val payload = SmartQrCrypto.encryptCredentials(
            parsed = parsed,
            account = account,
            password = password,
            ecPassword = ecPassword,
            nowUnix = nowSeconds(),
        )
        val body = JSONObject()
            .put("challenge_id", payload.challengeId)
            .put("client_eph_pub", payload.clientEphPub)
            .put("iv", payload.iv)
            .put("ciphertext", payload.ciphertext)
            .toString()
        return executeApprove(
            url = "${baseUrl.trimEnd('/')}/v1/auth/qr/approve",
            jsonBody = body,
            qrChallengeId = parsed.challengeId,
        )
    }

    fun solveQrCaptcha(
        qrChallengeId: String,
        captchaId: String,
        code: String,
    ): QrApproveResult {
        val body = JSONObject()
            .put("challenge_id", qrChallengeId)
            .put("code", code)
            .toString()
        return executeApprove(
            url = "${baseUrl.trimEnd('/')}/v1/auth/qr/challenges/$captchaId/solution",
            jsonBody = body,
            qrChallengeId = qrChallengeId,
        )
    }

    private fun executeApprove(url: String, jsonBody: String, qrChallengeId: String): QrApproveResult {
        return try {
            val request = Request.Builder()
                .url(url)
                .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                when (response.code) {
                    200 -> {
                        val masked = parseApprovedMask(rawBody)
                        QrApproveResult.Approved(masked)
                    }
                    409 -> {
                        val captchaId = parseCaptchaChallengeId(rawBody)
                        if (captchaId.isNullOrBlank()) {
                            QrApproveResult.Failure(parseErrorDetail(rawBody) ?: "授权失败，请重试")
                        } else {
                            val imageBytes = fetchCaptchaImage(captchaId)
                            if (imageBytes == null || imageBytes.isEmpty()) {
                                QrApproveResult.Failure("无法获取验证码图片，请重试")
                            } else {
                                QrApproveResult.CaptchaRequired(
                                    qrChallengeId = qrChallengeId,
                                    captchaId = captchaId,
                                    imageBytes = imageBytes,
                                )
                            }
                        }
                    }
                    else -> QrApproveResult.Failure(
                        parseErrorDetail(rawBody) ?: "授权失败（HTTP ${response.code}）"
                    )
                }
            }
        } catch (e: SmartQrException) {
            QrApproveResult.Failure(e.message ?: "授权失败")
        } catch (_: Exception) {
            QrApproveResult.Failure("网络连接失败，请检查网络后重试")
        }
    }

    private fun fetchCaptchaImage(captchaId: String): ByteArray? {
        return try {
            val request = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/v1/auth/challenges/$captchaId/image")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.bytes()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseApprovedMask(rawBody: String): String {
        return try {
            val json = JSONObject(rawBody)
            val masked = json.optString("account_masked")
                .ifBlank { json.optString("masked_account") }
                .ifBlank { json.optString("account") }
                .ifBlank { "已授权账号" }
            masked
        } catch (_: Exception) {
            "已授权账号"
        }
    }

    private fun parseCaptchaChallengeId(rawBody: String): String? {
        return try {
            val json = JSONObject(rawBody)
            json.optString("challenge_id")
                .ifBlank { json.optJSONObject("detail")?.optString("challenge_id").orEmpty() }
                .ifBlank { json.optJSONObject("error")?.optString("challenge_id").orEmpty() }
                .ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseErrorDetail(rawBody: String): String? {
        return try {
            val json = JSONObject(rawBody)
            val detail = when {
                json.has("detail") && !json.isNull("detail") -> json.opt("detail")?.toString()
                json.has("error") -> json.opt("error")?.toString()
                else -> null
            }
            detail?.takeIf { it.isNotBlank() && it != "null" }
        } catch (_: Exception) {
            rawBody.takeIf { it.isNotBlank() && it.length < 200 }
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://goace.linota.cn"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
