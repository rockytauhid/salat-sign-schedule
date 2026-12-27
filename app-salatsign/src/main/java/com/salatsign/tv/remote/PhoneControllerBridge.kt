// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.remote

import com.salatsign.tv.security.ActivePairingCode
import com.salatsign.tv.security.RemoteRole
import kotlinx.coroutines.flow.StateFlow

/**
 * Decouples MosqueSettingsViewModel from SalatSignApp and SalatSignLocalServer
 * so settings logic can be unit-tested on the JVM without Android or sockets.
 */
interface PhoneControllerBridge {
    val isRunning: StateFlow<Boolean>
    val controllerUrl: StateFlow<String?>
    val tvFingerprintV2: String? get() = null
    fun setEnabled(enabled: Boolean)
    fun generatePairingCode(role: RemoteRole): ActivePairingCode
    fun cancelPairingCode()
    fun notifyDeviceRevoked()
    suspend fun resetAppData() {}
}
