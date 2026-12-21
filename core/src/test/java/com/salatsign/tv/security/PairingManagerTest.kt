// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingManagerTest {

    private fun pairViaProof(
        mgr: PairingManager,
        code: String,
        deviceName: String,
        remoteIp: String,
        password: String = "MosquePass123"
    ): PairRedeemResult {
        val verify = mgr.verifyPairCodeProof(
            codeProofHex = PhoneSessionCrypto.computePairCodeProof(
                normalizedCode = code,
                challengeId = "ch-test",
                clientPublicKeyBase64 = "Y2xpZW50UHVi",
                serverPublicKeyBase64 = "c2VydmVyUHVi",
                identityPublicKeyBase64 = "aWRlbnRpdHlQdWI="
            ),
            challengeId = "ch-test",
            clientPublicKeyBase64 = "Y2xpZW50UHVi",
            serverPublicKeyBase64 = "c2VydmVyUHVi",
            identityPublicKeyBase64 = "aWRlbnRpdHlQdWI=",
            remoteIp = remoteIp
        )
        return when (verify) {
            is PairCodeVerifyResult.Valid -> mgr.completeVerifiedPairing(
                expectedCode = verify.normalizedCode,
                deviceName = deviceName,
                remoteIp = remoteIp,
                hashedPassword = PinHasher.createHashedWebPassword(password)
            )

            is PairCodeVerifyResult.NoActivePairing -> PairRedeemResult.NoActivePairing

            is PairCodeVerifyResult.Expired -> PairRedeemResult.Expired

            is PairCodeVerifyResult.InvalidCode -> PairRedeemResult.InvalidCode

            is PairCodeVerifyResult.RateLimited -> PairRedeemResult.RateLimited(verify.remainingSeconds)
        }
    }

    @Test
    fun verifyAndCompletePairing_isSingleUseAndProducesHashedToken() {
        val now = 1_700_000_000_000L
        val mgr = PairingManager(nowMillisProvider = { now })

        val active = mgr.generatePairingCode(RemoteRole.MANAGE)
        assertEquals(6, active.code.length)
        assertTrue(active.code.all { it.isDigit() })

        val first = pairViaProof(mgr, active.code, "Imam Phone", "192.168.4.50")
        assertTrue(first is PairRedeemResult.Success)
        val success = first as PairRedeemResult.Success
        assertEquals("Imam Phone", success.record.deviceName)
        assertEquals(RemoteRole.MANAGE, success.record.role)
        assertEquals(64, success.rawToken.length)
        assertNotEquals(success.rawToken, success.record.tokenHash)
        assertEquals(PairingManager.sha256Hex(success.rawToken), success.record.tokenHash)

        // Second redeem of the same code must fail (single-use)
        val second = pairViaProof(mgr, active.code, "Second Phone", "192.168.4.51")
        assertTrue(second is PairRedeemResult.NoActivePairing)
    }

    @Test
    fun verifyPairCodeProof_enforcesExpiryAndPerIpRateLimitingWithoutGlobalLockout() {
        var now = 1_700_000_000_000L
        val mgr = PairingManager(nowMillisProvider = { now }, codeTtlMillis = 120_000L)
        val active = mgr.generatePairingCode(RemoteRole.MANAGE)
        val wrongCode = if (active.code == "000000") "999999" else "000000"

        repeat(PairingManager.MAX_WRONG_CODES_PER_IP - 1) {
            assertTrue(pairViaProof(mgr, wrongCode, "Bad", "192.168.4.99") is PairRedeemResult.InvalidCode)
        }
        val locked = pairViaProof(mgr, wrongCode, "Bad", "192.168.4.99")
        assertTrue("Attacker IP must be rate-limited", locked is PairRedeemResult.RateLimited)

        val legit = pairViaProof(mgr, active.code, "Admin Phone", "192.168.4.20")
        assertTrue("Legitimate IP must not be blocked by attacker IP", legit is PairRedeemResult.Success)

        val expiring = mgr.generatePairingCode(RemoteRole.NOTIFY)
        now += 121_000L
        assertTrue(pairViaProof(mgr, expiring.code, "Late Phone", "192.168.4.20") is PairRedeemResult.Expired)
    }

    @Test
    fun findMatchingActiveDevice_respectsRevocationAndInactivityExpiry() {
        val now = 1_700_000_000_000L
        val rawToken = "a".repeat(64)
        val active = PairedDeviceRecord(
            deviceId = "dev_1",
            deviceName = "Phone 1",
            tokenHash = PairingManager.sha256Hex(rawToken),
            role = RemoteRole.MANAGE,
            createdAtEpochMillis = now - 10_000L,
            lastSeenAtEpochMillis = now - (35L * 24 * 60 * 60 * 1000)
        )

        assertNotNull(PairingManager.findMatchingActiveDevice(rawToken, listOf(active), now, expiryDays = 0))
        assertNotNull(PairingManager.findMatchingActiveDevice(rawToken, listOf(active), now, expiryDays = 90))
        assertNull(PairingManager.findMatchingActiveDevice(rawToken, listOf(active), now, expiryDays = 30))

        val revoked = active.copy(revokedAtEpochMillis = now)
        assertNull(PairingManager.findMatchingActiveDevice(rawToken, listOf(revoked), now, expiryDays = 0))
    }

    @Test
    fun verifyPairCodeProof_invalidatesActiveCodeAfterGlobalFailureCap() {
        val now = 1_700_000_000_000L
        val mgr = PairingManager(nowMillisProvider = { now })
        val active = mgr.generatePairingCode(RemoteRole.MANAGE)
        val wrongCode = if (active.code == "000000") "999999" else "000000"

        repeat(PairingManager.MAX_GLOBAL_WRONG_CODES_PER_CODE) { i ->
            assertTrue(pairViaProof(mgr, wrongCode, "Bot", "192.168.4.${10 + i}") is PairRedeemResult.InvalidCode)
        }
        assertNull(mgr.currentActiveCode())
        assertTrue(pairViaProof(mgr, active.code, "Late Admin", "192.168.4.200") is PairRedeemResult.NoActivePairing)
    }

    @Test
    fun rolePermissions_enforceHierarchy() {
        assertTrue(RemoteRole.CRITICAL.hasPermission(RemoteRole.MANAGE))
        assertTrue(RemoteRole.MANAGE.hasPermission(RemoteRole.MANAGE))
        assertTrue(RemoteRole.MANAGE.hasPermission(RemoteRole.NOTIFY))
        assertTrue(RemoteRole.NOTIFY.hasPermission(RemoteRole.NOTIFY))
        assertFalse(RemoteRole.NOTIFY.hasPermission(RemoteRole.MANAGE))
        assertFalse(RemoteRole.MANAGE.hasPermission(RemoteRole.CRITICAL))
    }
}
