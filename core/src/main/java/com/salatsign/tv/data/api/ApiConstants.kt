// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.data.api

/**
 * Constants for the SalatSign Local Controller and Remote Management API.
 */
object ApiConstants {
    /**
     * API Protocol Version for remote TV administration and phone controller communication.
     * Bumped to 2 when AES-256-GCM HKDF-SHA256 peer sync encryption became mandatory.
     */
    const val API_VERSION: Int = 2

    /**
     * Peer-to-peer sync envelope version (all TVs in a Multi-TV group must be updated together).
     */
    const val PEER_SYNC_VERSION: Int = 2

    /**
     * Default network port for the local TV management service (planned).
     */
    const val DEFAULT_HTTP_PORT: Int = 8088

    /**
     * mDNS service discovery type for pairing with phone controllers.
     */
    const val MDNS_SERVICE_TYPE: String = "_salatsign._tcp."
}
