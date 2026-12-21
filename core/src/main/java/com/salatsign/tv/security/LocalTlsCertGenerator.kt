// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.net.InetAddress
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext

/**
 * Pure-Kotlin DER-encoded X.509 v3 self-signed ECDSA (P-256) TLS certificate generator
 * for SalatSign's local LAN HTTPS Phone Controller & Peer Sync server.
 *
 * Uses zero third-party dependencies and only Android API 26+ / JVM standard JCA classes.
 * Binds the TV's persistent EC P-256 identity keypair directly into the TLS server certificate
 * so the TLS certificate's public key matches the TV's identity fingerprint shown on screen.
 */
object LocalTlsCertGenerator {

    private val secureRandom = SecureRandom()

    data class TlsServerMaterial(
        val sslContext: SSLContext,
        val certificate: X509Certificate,
        val certDerBase64: String,
        val certSha256Fingerprint: String,
        val identityPublicKeyBase64: String,
        val identityFingerprint: String,
        val identityFingerprintV2: String = PeerJoinCrypto.keyFingerprintV2(identityPublicKeyBase64),
        val identityDisplayFingerprint: String = PeerJoinCrypto.displayKeyFingerprint(identityPublicKeyBase64)
    )

    private const val RENEW_BEFORE_EXPIRY_MILLIS = 30L * 24L * 60L * 60L * 1000L
    private const val CERT_VALIDITY_MILLIS = 365L * 24L * 60L * 60L * 1000L
    private const val UTC_TIME_CUTOFF_EPOCH_MILLIS = 2_524_608_000_000L // 2050-01-01T00:00:00Z

    fun buildServerTlsMaterial(
        identityPrivateKeyBase64: String,
        identityPublicKeyBase64: String,
        sanIpv4Addresses: Set<String> = emptySet(),
        sanDnsNames: Set<String> = setOf("localhost", "salatsign.local"),
        existingCertDerBase64: String? = null,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): TlsServerMaterial {
        val kf = KeyFactory.getInstance("EC")
        val privateKey = kf.generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(identityPrivateKeyBase64.trim())))
        val publicKey = kf.generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(identityPublicKeyBase64.trim())))
        val requiredIps = sanIpv4Addresses.map { it.trim() }.filter { it.isNotEmpty() }.toSet() + "127.0.0.1"
        val requiredDns = sanDnsNames.map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        val reusedCert = existingCertDerBase64
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { tryReuseCertificate(it, publicKey, requiredIps, requiredDns, nowEpochMillis) }

        val cert = reusedCert ?: generateSelfSignedEcCert(
            privateKey = privateKey,
            publicKey = publicKey,
            sanIpv4Addresses = requiredIps,
            sanDnsNames = requiredDns,
            nowEpochMillis = nowEpochMillis
        )
        val certDerBase64 = Base64.getEncoder().encodeToString(cert.encoded)

        val ksPassword = CharArray(0)
        val keyStore = KeyStore.getInstance("PKCS12").apply {
            load(null, ksPassword)
            setKeyEntry("salatsign-tv", privateKey, ksPassword, arrayOf(cert))
        }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(keyStore, ksPassword)
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, null, secureRandom)
        }

        return TlsServerMaterial(
            sslContext = sslContext,
            certificate = cert,
            certDerBase64 = certDerBase64,
            certSha256Fingerprint = certSha256Fingerprint(cert),
            identityPublicKeyBase64 = identityPublicKeyBase64.trim(),
            identityFingerprint = PeerJoinCrypto.keyFingerprint(identityPublicKeyBase64),
            identityFingerprintV2 = PeerJoinCrypto.keyFingerprintV2(identityPublicKeyBase64),
            identityDisplayFingerprint = PeerJoinCrypto.displayKeyFingerprint(identityPublicKeyBase64)
        )
    }

    private fun tryReuseCertificate(
        certDerBase64: String,
        expectedPublicKey: PublicKey,
        requiredIps: Set<String>,
        requiredDns: Set<String>,
        nowEpochMillis: Long
    ): X509Certificate? {
        return runCatching {
            val der = Base64.getDecoder().decode(certDerBase64)
            val cf = CertificateFactory.getInstance("X.509")
            val cert = cf.generateCertificate(ByteArrayInputStream(der)) as X509Certificate
            if (!MessageDigest.isEqual(cert.publicKey.encoded, expectedPublicKey.encoded)) {
                return null
            }
            if (nowEpochMillis < cert.notBefore.time || nowEpochMillis + RENEW_BEFORE_EXPIRY_MILLIS > cert.notAfter.time) {
                return null
            }
            val maxAllowedValidityMillis = CERT_VALIDITY_MILLIS + 3L * 24L * 60L * 60L * 1000L
            if ((cert.notAfter.time - cert.notBefore.time) > maxAllowedValidityMillis) {
                return null
            }
            val existingSans = cert.subjectAlternativeNames
                ?.mapNotNull { entry -> entry.getOrNull(1)?.toString()?.trim() }
                ?.toSet()
                .orEmpty()
            if (!requiredIps.all { it in existingSans } || !requiredDns.all { it in existingSans }) {
                return null
            }
            cert
        }.getOrNull()
    }

    /**
     * 128-bit formatted SHA-256 fingerprint of the DER-encoded X.509 certificate
     * (`XXXX-XXXX-...`, 32 uppercase hex chars).
     */
    fun certSha256Fingerprint(cert: X509Certificate): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
        val hex32 = PinHasher.bytesToHex(digest).take(32).uppercase(Locale.ROOT)
        return hex32.chunked(4).joinToString("-")
    }

    fun generateSelfSignedEcCert(
        privateKey: PrivateKey,
        publicKey: PublicKey,
        sanIpv4Addresses: Set<String>,
        sanDnsNames: Set<String>,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): X509Certificate {
        val serialBytes = ByteArray(15).also { secureRandom.nextBytes(it) }
        val serial = BigInteger(1, serialBytes).add(BigInteger.ONE)

        val notBefore = Date(nowEpochMillis - 24L * 60L * 60L * 1000L)
        val notAfter = Date(nowEpochMillis + CERT_VALIDITY_MILLIS)

        // OID 1.2.840.10045.4.3.2 = ecdsa-with-SHA256
        val sigAlgId = derSequence(derOid(intArrayOf(1, 2, 840, 10045, 4, 3, 2)))
        val name = buildCommonName("SalatSign TV")
        val validity = derSequence(derGeneralizedOrUtcTime(notBefore), derGeneralizedOrUtcTime(notAfter))
        val spki = publicKey.encoded

        val extensions = buildExtensions(sanIpv4Addresses, sanDnsNames)
        val tbsCertificate = derSequence(
            derContextExplicit(0, derInteger(BigInteger.valueOf(2L))), // v3
            derInteger(serial),
            sigAlgId,
            name, // issuer
            validity,
            name, // subject
            spki,
            derContextExplicit(3, extensions)
        )

        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey, secureRandom)
        signer.update(tbsCertificate)
        val sigBytes = signer.sign()

        val fullCertDer = derSequence(
            tbsCertificate,
            sigAlgId,
            derBitString(sigBytes)
        )

        val cf = CertificateFactory.getInstance("X.509")
        return cf.generateCertificate(ByteArrayInputStream(fullCertDer)) as X509Certificate
    }

    private fun buildCommonName(cn: String): ByteArray {
        val attr = derSequence(
            derOid(intArrayOf(2, 5, 4, 3)),
            derUtf8String(cn)
        )
        return derSequence(derSet(attr))
    }

    private fun buildExtensions(sanIpv4Addresses: Set<String>, sanDnsNames: Set<String>): ByteArray {
        val list = mutableListOf<ByteArray>()

        // BasicConstraints (2.5.29.19): CA=FALSE
        list += derExtension(
            oid = intArrayOf(2, 5, 29, 19),
            critical = true,
            value = derSequence()
        )

        // KeyUsage (2.5.29.15): digitalSignature
        list += derExtension(
            oid = intArrayOf(2, 5, 29, 15),
            critical = true,
            value = derBitString(byteArrayOf(0x80.toByte()), unusedBits = 7)
        )

        // ExtendedKeyUsage (2.5.29.37): id-kp-serverAuth
        list += derExtension(
            oid = intArrayOf(2, 5, 29, 37),
            critical = false,
            value = derSequence(derOid(intArrayOf(1, 3, 6, 1, 5, 5, 7, 3, 1)))
        )

        // SubjectAlternativeName (2.5.29.17)
        val sanEntries = mutableListOf<ByteArray>()
        sanDnsNames.filter { it.isNotBlank() }.sorted().forEach { dns ->
            sanEntries += derContextPrimitive(2, dns.trim().toByteArray(StandardCharsets.US_ASCII))
        }
        sanIpv4Addresses.filter { it.isNotBlank() }.sorted().forEach { ip ->
            runCatching {
                val addr = InetAddress.getByName(ip.trim()).address
                if (addr.size == 4 || addr.size == 16) {
                    sanEntries += derContextPrimitive(7, addr)
                }
            }
        }
        if (sanEntries.isNotEmpty()) {
            list += derExtension(
                oid = intArrayOf(2, 5, 29, 17),
                critical = false,
                value = derSequence(*sanEntries.toTypedArray())
            )
        }

        return derSequence(*list.toTypedArray())
    }

    private fun derExtension(oid: IntArray, critical: Boolean, value: ByteArray): ByteArray {
        return if (critical) {
            derSequence(derOid(oid), byteArrayOf(0x01, 0x01, 0xFF.toByte()), derOctetString(value))
        } else {
            derSequence(derOid(oid), derOctetString(value))
        }
    }

    private fun derGeneralizedOrUtcTime(date: Date): ByteArray {
        return if (date.time < UTC_TIME_CUTOFF_EPOCH_MILLIS) {
            val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            derTlv(0x17, fmt.format(date).toByteArray(StandardCharsets.US_ASCII))
        } else {
            val fmt = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            derTlv(0x18, fmt.format(date).toByteArray(StandardCharsets.US_ASCII))
        }
    }

    private fun derSequence(vararg elements: ByteArray): ByteArray = derTlv(0x30, concat(*elements))

    private fun derSet(vararg elements: ByteArray): ByteArray = derTlv(0x31, concat(*elements))

    private fun derContextExplicit(tagNum: Int, content: ByteArray): ByteArray =
        derTlv(0xA0 or tagNum, content)

    private fun derContextPrimitive(tagNum: Int, content: ByteArray): ByteArray =
        derTlv(0x80 or tagNum, content)

    private fun derInteger(value: BigInteger): ByteArray = derTlv(0x02, value.toByteArray())

    private fun derOctetString(bytes: ByteArray): ByteArray = derTlv(0x04, bytes)

    private fun derUtf8String(value: String): ByteArray = derTlv(0x0C, value.toByteArray(StandardCharsets.UTF_8))

    private fun derBitString(bytes: ByteArray, unusedBits: Int = 0): ByteArray {
        val out = ByteArray(bytes.size + 1)
        out[0] = unusedBits.toByte()
        System.arraycopy(bytes, 0, out, 1, bytes.size)
        return derTlv(0x03, out)
    }

    private fun derOid(arcs: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            var v = arcs[i]
            val stack = IntArray(5)
            var len = 0
            stack[len++] = v and 0x7F
            v = v ushr 7
            while (v > 0) {
                stack[len++] = (v and 0x7F) or 0x80
                v = v ushr 7
            }
            for (j in len - 1 downTo 0) {
                out.write(stack[j])
            }
        }
        return derTlv(0x06, out.toByteArray())
    }

    private fun derTlv(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 128 -> {
                out.write(len)
            }

            len < 256 -> {
                out.write(0x81)
                out.write(len)
            }

            len < 65536 -> {
                out.write(0x82)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }

            else -> {
                out.write(0x83)
                out.write((len ushr 16) and 0xFF)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun concat(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (p in parts) out.write(p)
        return out.toByteArray()
    }
}
