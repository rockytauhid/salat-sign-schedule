// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class PhoneSessionCryptoTest {

    @Test
    fun ecdhP256AndTranscriptBoundHkdfDeriveMatchingKeys() {
        val alice = PhoneSessionCrypto.generateKeyPair()
        val bob = PhoneSessionCrypto.generateKeyPair()

        val sharedAB = PhoneSessionCrypto.computeSharedSecret(
            alice.privateKey,
            Base64.getDecoder().decode(bob.publicKeySpkiBase64)
        )
        val sharedBA = PhoneSessionCrypto.computeSharedSecret(
            bob.privateKey,
            Base64.getDecoder().decode(alice.publicKeySpkiBase64)
        )
        assertArrayEquals(sharedAB, sharedBA)

        val transcript = PhoneSessionCrypto.buildHandshakeTranscript(
            challengeId = "ch-1",
            clientPublicKeyBase64 = alice.publicKeySpkiBase64,
            clientNonceHex = "0102030405060708090a0b0c0d0e0f10",
            serverPublicKeyBase64 = bob.publicKeySpkiBase64,
            serverNonceHex = "100f0e0d0c0b0a090807060504030201",
            identityPublicKeyBase64 = bob.publicKeySpkiBase64
        )
        val keysA = PhoneSessionCrypto.deriveHandshakeKeys(sharedAB, transcript)
        val keysB = PhoneSessionCrypto.deriveHandshakeKeys(sharedBA, transcript)
        assertArrayEquals(keysA.reqEncKey, keysB.reqEncKey)
        assertArrayEquals(keysA.respEncKey, keysB.respEncKey)
        assertFalse(keysA.reqEncKey.contentEquals(keysA.respEncKey))

        val alteredTranscript = PhoneSessionCrypto.buildHandshakeTranscript(
            challengeId = "ch-2",
            clientPublicKeyBase64 = alice.publicKeySpkiBase64,
            clientNonceHex = "0102030405060708090a0b0c0d0e0f10",
            serverPublicKeyBase64 = bob.publicKeySpkiBase64,
            serverNonceHex = "100f0e0d0c0b0a090807060504030201",
            identityPublicKeyBase64 = bob.publicKeySpkiBase64
        )
        val alteredKeys = PhoneSessionCrypto.deriveHandshakeKeys(sharedAB, alteredTranscript)
        assertFalse(keysA.reqEncKey.contentEquals(alteredKeys.reqEncKey))
    }

    @Test
    fun deriveSessionKeysEnforcesStrictKeySeparation() {
        val master = PhoneSessionCrypto.randomBytes(32)
        val derived = PhoneSessionCrypto.deriveSessionKeys(master, "sess-123")
        assertFalse(master.contentEquals(derived.reqEncKey))
        assertFalse(master.contentEquals(derived.respEncKey))
        assertFalse(master.contentEquals(derived.sigMacKey))
        assertFalse(derived.reqEncKey.contentEquals(derived.respEncKey))
        assertFalse(derived.reqEncKey.contentEquals(derived.sigMacKey))
        assertFalse(derived.respEncKey.contentEquals(derived.sigMacKey))
    }

    @Test
    fun aesGcmSealAndOpenDetectTamperingAndAadMismatch() {
        val alice = PhoneSessionCrypto.generateKeyPair()
        val bob = PhoneSessionCrypto.generateKeyPair()
        val shared = PhoneSessionCrypto.computeSharedSecret(
            alice.privateKey,
            Base64.getDecoder().decode(bob.publicKeySpkiBase64)
        )
        val transcript = PhoneSessionCrypto.buildHandshakeTranscript(
            "ch-1",
            alice.publicKeySpkiBase64,
            "aaa1",
            bob.publicKeySpkiBase64,
            "bbb2",
            bob.publicKeySpkiBase64
        )
        val keys = PhoneSessionCrypto.deriveHandshakeKeys(shared, transcript)

        val msg = """{"password":"superSecretPassword123"}""".toByteArray(StandardCharsets.UTF_8)
        val sealed = PhoneSessionCrypto.seal(keys.reqEncKey, "POST:/api/v1/auth:ch-1", msg)
        val opened = PhoneSessionCrypto.open(
            keys.reqEncKey,
            "POST:/api/v1/auth:ch-1",
            sealed.ivBase64,
            sealed.ciphertextBase64
        )
        assertArrayEquals(msg, opened)

        assertThrows(IllegalArgumentException::class.java) {
            PhoneSessionCrypto.open(
                keys.reqEncKey,
                "POST:/api/v1/pair:ch-1",
                sealed.ivBase64,
                sealed.ciphertextBase64
            )
        }
    }

    @Test
    fun ecdsaHandshakeSignatureDetectsMitmServerKeySubstitution() {
        val tvId = PeerJoinCrypto.generateEphemeralKeyPair()
        val tvPubB64 = PeerJoinCrypto.encodePublicKey(tvId)
        val tvPrivB64 = PeerJoinCrypto.encodePrivateKey(tvId)

        val transcript = PhoneSessionCrypto.buildHandshakeTranscript(
            challengeId = "ch-42",
            clientPublicKeyBase64 = "Y2xpZW50UHVi",
            clientNonceHex = "0102030405060708090a0b0c0d0e0f10",
            serverPublicKeyBase64 = "c2VydmVyUHVi",
            serverNonceHex = "100f0e0d0c0b0a090807060504030201",
            identityPublicKeyBase64 = tvPubB64
        )
        val sig = PhoneSessionCrypto.signHandshakeTranscript(tvPrivB64, transcript)
        assertTrue(PhoneSessionCrypto.verifyHandshakeTranscript(tvPubB64, transcript, sig))

        val mitmTranscript = PhoneSessionCrypto.buildHandshakeTranscript(
            challengeId = "ch-42",
            clientPublicKeyBase64 = "Y2xpZW50UHVi",
            clientNonceHex = "0102030405060708090a0b0c0d0e0f10",
            serverPublicKeyBase64 = "bWl0bVB1Yg==",
            serverNonceHex = "100f0e0d0c0b0a090807060504030201",
            identityPublicKeyBase64 = tvPubB64
        )
        assertFalse(PhoneSessionCrypto.verifyHandshakeTranscript(tvPubB64, mitmTranscript, sig))
    }

    @Test
    fun localTlsCertGeneratorUsesUtcTimeBefore2050GeneralizedAfter365DayValidityAnd256BitV2Fingerprint() {
        val tvId = PeerJoinCrypto.generateEphemeralKeyPair()
        val tvPubB64 = PeerJoinCrypto.encodePublicKey(tvId)
        val tvPrivB64 = PeerJoinCrypto.encodePrivateKey(tvId)

        val now2026 = 1_797_500_000_000L
        val material = LocalTlsCertGenerator.buildServerTlsMaterial(
            identityPrivateKeyBase64 = tvPrivB64,
            identityPublicKeyBase64 = tvPubB64,
            sanIpv4Addresses = setOf("192.168.4.93"),
            nowEpochMillis = now2026
        )
        assertArrayEquals(tvId.public.encoded, material.certificate.publicKey.encoded)
        assertEquals(PeerJoinCrypto.keyFingerprint(tvPubB64), material.identityFingerprint)
        assertTrue(material.identityFingerprintV2.matches(Regex("^v2:[A-Za-z0-9_-]{43}$")))
        assertTrue(material.identityDisplayFingerprint.matches(Regex("^([0-9A-F]{4}-){7}[0-9A-F]{4}$")))
        assertTrue(material.certSha256Fingerprint.matches(Regex("^([0-9A-F]{4}-){7}[0-9A-F]{4}$")))

        val validityDays = (material.certificate.notAfter.time - material.certificate.notBefore.time) / (24L * 60L * 60L * 1000L)
        assertTrue("Expected <= 367 days validity, got $validityDays", validityDays in 365..367)

        val certDer = material.certificate.encoded
        assertTrue("Pre-2050 cert must contain UTCTime (0x17)", certDer.contains(0x17.toByte()))

        val now2055 = 2_682_374_400_000L
        val cert2055 = LocalTlsCertGenerator.generateSelfSignedEcCert(
            privateKey = tvId.private,
            publicKey = tvId.public,
            sanIpv4Addresses = setOf("192.168.4.93"),
            sanDnsNames = setOf("localhost", "salatsign.local"),
            nowEpochMillis = now2055
        )
        assertTrue("Post-2050 cert must contain GeneralizedTime (0x18)", cert2055.encoded.contains(0x18.toByte()))

        val sans = material.certificate.subjectAlternativeNames?.map { it[1].toString() }.orEmpty()
        assertTrue(sans.contains("192.168.4.93"))
        assertTrue(sans.contains("127.0.0.1"))
        assertTrue(sans.contains("salatsign.local"))

        val reused = LocalTlsCertGenerator.buildServerTlsMaterial(
            identityPrivateKeyBase64 = tvPrivB64,
            identityPublicKeyBase64 = tvPubB64,
            sanIpv4Addresses = setOf("192.168.4.93"),
            existingCertDerBase64 = material.certDerBase64,
            nowEpochMillis = now2026
        )
        assertEquals(material.certDerBase64, reused.certDerBase64)
        assertEquals(material.certSha256Fingerprint, reused.certSha256Fingerprint)
        assertEquals(material.certificate.serialNumber, reused.certificate.serialNumber)

        val newIpCert = LocalTlsCertGenerator.buildServerTlsMaterial(
            identityPrivateKeyBase64 = tvPrivB64,
            identityPublicKeyBase64 = tvPubB64,
            sanIpv4Addresses = setOf("192.168.4.99"),
            existingCertDerBase64 = material.certDerBase64,
            nowEpochMillis = now2026
        )
        assertNotEquals(material.certDerBase64, newIpCert.certDerBase64)
        assertTrue(newIpCert.certificate.subjectAlternativeNames.map { it[1].toString() }.contains("192.168.4.99"))
    }
}
