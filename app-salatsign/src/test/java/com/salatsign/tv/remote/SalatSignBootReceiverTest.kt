// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.remote

import android.content.Intent
import com.salatsign.tv.data.model.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SalatSignBootReceiverTest {

    @Test
    fun allowedActions_onlyPermitsBootAndPackageReplace() {
        val allowed = SalatSignBootReceiver.ALLOWED_ACTIONS
        assertEquals(2, allowed.size)
        assertTrue(Intent.ACTION_BOOT_COMPLETED in allowed)
        assertTrue(Intent.ACTION_MY_PACKAGE_REPLACED in allowed)

        assertFalse("com.evil.SPOOFED_BOOT" in allowed)
        assertFalse(Intent.ACTION_VIEW in allowed)
    }

    @Test
    fun autoLaunch_isDecoupledFromPhoneControllerAndCustomPin() {
        val defaultSettings = AppSettings()
        assertFalse(SalatSignBootReceiver.shouldAutoLaunch(defaultSettings))
        assertFalse(SalatSignBootReceiver.shouldStartPhoneController(defaultSettings))

        val autoBootOnly = AppSettings(
            autoBootEnabled = true,
            phoneControllerAlwaysOn = false,
            hasCustomPin = false
        )
        assertTrue(SalatSignBootReceiver.shouldAutoLaunch(autoBootOnly))
        assertFalse(SalatSignBootReceiver.shouldStartPhoneController(autoBootOnly))

        val controllerOnlyWithCustomPin = AppSettings(
            autoBootEnabled = false,
            phoneControllerAlwaysOn = true,
            hasCustomPin = true
        )
        assertFalse(SalatSignBootReceiver.shouldAutoLaunch(controllerOnlyWithCustomPin))
        assertTrue(SalatSignBootReceiver.shouldStartPhoneController(controllerOnlyWithCustomPin))

        val controllerWithoutCustomPin = AppSettings(
            autoBootEnabled = false,
            phoneControllerAlwaysOn = true,
            hasCustomPin = false
        )
        assertFalse(SalatSignBootReceiver.shouldAutoLaunch(controllerWithoutCustomPin))
        assertFalse(SalatSignBootReceiver.shouldStartPhoneController(controllerWithoutCustomPin))
    }
}
