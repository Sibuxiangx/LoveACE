package tech.loveace.appv3

import org.bouncycastle.crypto.agreement.X25519Agreement
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.HKDFParameters
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters
import org.bouncycastle.crypto.params.X25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import tech.loveace.appv3.data.service.SmartQrCrypto
import tech.loveace.appv3.data.service.SmartQrException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class SmartQrCryptoTest {

    private val random = SecureRandom()

    private data class SignedQr(
        val uri: String,
        val challengeId: String,
        val serverPub: ByteArray,
        val expiry: Long,
        val kid: String,
        val publicKey: ByteArray,
    )

    private fun createSignedQr(
        now: Long,
        challengeId: String = "challenge-abc-123",
        expiry: Long = now + 180,
        kid: String = "test-kid",
    ): SignedQr {
        val serverPriv = X25519PrivateKeyParameters(random)
        val serverPub = serverPriv.generatePublicKey().encoded
        val serverPubB64 = SmartQrCrypto.encodeBase64Url(serverPub)

        val seed = ByteArray(32).also { random.nextBytes(it) }
        val signingKey = Ed25519PrivateKeyParameters(seed, 0)
        val publicKey = signingKey.generatePublicKey().encoded

        val canonical = SmartQrCrypto.canonicalMessage(
            challengeId = challengeId,
            serverEphPub = serverPubB64,
            expiry = expiry.toString(),
            kid = kid,
        )
        val signer = Ed25519Signer()
        signer.init(true, signingKey)
        val messageBytes = canonical.toByteArray(Charsets.UTF_8)
        signer.update(messageBytes, 0, messageBytes.size)
        val signatureB64 = SmartQrCrypto.encodeBase64Url(signer.generateSignature())

        val uri = "loveace://auth/qr?v=1&c=$challengeId&k=$serverPubB64&e=$expiry&kid=$kid&s=$signatureB64"
        return SignedQr(uri, challengeId, serverPub, expiry, kid, publicKey)
    }

    @Test
    fun pinnedProductionKeyIs32Bytes() {
        val key = SmartQrCrypto.PINNED_PUBLIC_KEYS["v1"]
        assertNotNull(key)
        assertEquals(32, key!!.size)
    }

    @Test
    fun parseQrUriAndVerifySignature_validPasses() {
        val now = 1_800_000_000L
        val qr = createSignedQr(now)

        val parsed = SmartQrCrypto.parseQrUri(qr.uri, nowSeconds = now)
        assertEquals(qr.challengeId, parsed.challengeId)
        assertEquals(qr.expiry, parsed.expiryUnix)
        assertEquals(qr.kid, parsed.kid)
        assertTrue(SmartQrCrypto.verifySignature(parsed, qr.publicKey))
    }

    @Test
    fun verifySignature_tamperedFails() {
        val now = 1_800_000_000L
        val qr = createSignedQr(now)
        val tamperedUri = qr.uri.replace(qr.challengeId, "challenge-other")
        val parsed = SmartQrCrypto.parseQrUri(tamperedUri, nowSeconds = now)
        assertFalse(SmartQrCrypto.verifySignature(parsed, qr.publicKey))
    }

    @Test
    fun parseQrUri_expiredRejected() {
        val now = 1_800_000_000L
        val qr = createSignedQr(now, expiry = now)
        try {
            SmartQrCrypto.parseQrUri(qr.uri, nowSeconds = now)
            fail("Expected expired QR to be rejected")
        } catch (e: SmartQrException) {
            assertTrue(e.message.orEmpty().contains("过期"))
        }
    }

    @Test
    fun parseQrUri_wrongSchemeRejected() {
        try {
            SmartQrCrypto.parseQrUri("https://example.com/qr?v=1", nowSeconds = 1L)
            fail("Expected foreign URI to be rejected")
        } catch (_: SmartQrException) {
            // expected
        }
    }

    @Test
    fun encryptCredentials_roundTripsWithServerEphemeralKey() {
        val now = 1_800_000_000L
        val qr = createSignedQr(now)

        // 服务端临时私钥需要与 QR 中公钥对应，因此这里重建一次可控的密钥对
        val serverPriv = X25519PrivateKeyParameters(random)
        val serverPub = serverPriv.generatePublicKey().encoded
        val serverPubB64 = SmartQrCrypto.encodeBase64Url(serverPub)
        val parsed = SmartQrCrypto.parseQrUri(
            "loveace://auth/qr?v=1&c=chal-777&k=$serverPubB64&e=${now + 180}&kid=v1&s=${SmartQrCrypto.encodeBase64Url(ByteArray(64))}",
            nowSeconds = now,
        )

        val account = "20230001"
        val password = "school-pass-!@#"
        val ecPassword = "gateway-pass-§"
        val payload = SmartQrCrypto.encryptCredentials(
            parsed = parsed,
            account = account,
            password = password,
            ecPassword = ecPassword,
            nowUnix = now,
            random = random,
        )

        assertEquals("chal-777", payload.challengeId)
        val clientPubBytes = SmartQrCrypto.decodeBase64Url(payload.clientEphPub)
        assertEquals(32, clientPubBytes.size)
        val iv = SmartQrCrypto.decodeBase64Url(payload.iv)
        assertEquals(12, iv.size)
        val ciphertext = SmartQrCrypto.decodeBase64Url(payload.ciphertext)

        // 服务端按同样流程派生共享密钥
        val sharedSecret = ByteArray(32)
        val agreement = X25519Agreement()
        agreement.init(serverPriv)
        agreement.calculateAgreement(X25519PublicKeyParameters(clientPubBytes, 0), sharedSecret, 0)

        val aesKey = ByteArray(32)
        val hkdf = HKDFBytesGenerator(SHA256Digest())
        hkdf.init(
            HKDFParameters(
                sharedSecret,
                "chal-777".toByteArray(Charsets.UTF_8),
                "loveace-qr-cred-v1".toByteArray(Charsets.UTF_8),
            )
        )
        hkdf.generateBytes(aesKey, 0, aesKey.size)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD("loveace-qr-v1:chal-777".toByteArray(Charsets.UTF_8))
        val plaintext = String(cipher.doFinal(ciphertext), Charsets.UTF_8)

        val json = JSONObject(plaintext)
        assertEquals(account, json.getString("account"))
        assertEquals(password, json.getString("password"))
        assertEquals(ecPassword, json.getString("gateway_password"))
        assertEquals(now, json.getLong("ts"))
        assertEquals(16, json.getString("nonce").length)
    }
}
