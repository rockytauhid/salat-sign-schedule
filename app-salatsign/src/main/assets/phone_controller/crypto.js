/* Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors.
 * Standard Web Crypto API (crypto.subtle) ECDH P-256 + HKDF-SHA256 + AES-256-GCM + ECDSA P-256.
 * Zero custom cryptographic primitives; exact parity with Kotlin PhoneSessionCrypto (JCA API 26+). */
(function (root) {
  'use strict';

  var IV_BYTES = 12;

  function requireSubtle() {
    if (typeof crypto === 'undefined' || !crypto.subtle) {
      throw new Error('Secure HTTPS browser context (Web Crypto API) is required');
    }
    return crypto.subtle;
  }

  function utf8Encode(str) {
    return new TextEncoder().encode(String(str));
  }

  function utf8Decode(bytes) {
    return new TextDecoder().decode(bytes);
  }

  function randomBytes(length) {
    var out = new Uint8Array(length);
    if (typeof crypto !== 'undefined' && typeof crypto.getRandomValues === 'function') {
      crypto.getRandomValues(out);
      return out;
    }
    throw new Error('Secure random generator unavailable');
  }

  function bytesToHex(bytes) {
    var out = '';
    for (var i = 0; i < bytes.length; i++) {
      out += (bytes[i] < 16 ? '0' : '') + bytes[i].toString(16);
    }
    return out;
  }

  function bytesToBase64(bytes) {
    var bin = '';
    var chunk = 0x8000;
    for (var i = 0; i < bytes.length; i += chunk) {
      bin += String.fromCharCode.apply(null, bytes.subarray(i, Math.min(i + chunk, bytes.length)));
    }
    return btoa(bin);
  }

  function bytesToBase64Url(bytes) {
    return bytesToBase64(bytes).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
  }

  function base64ToBytes(b64) {
    var bin = atob(b64);
    var out = new Uint8Array(bin.length);
    for (var i = 0; i < bin.length; i++) {
      out[i] = bin.charCodeAt(i);
    }
    return out;
  }

  function sha256(data) {
    var subtle = requireSubtle();
    return subtle.digest('SHA-256', data).then(function (buf) {
      return new Uint8Array(buf);
    });
  }

  function sha256Hex(data) {
    return sha256(data).then(bytesToHex);
  }

  function frameFields(domain, fields) {
    var out = domain;
    for (var i = 0; i < fields.length; i++) {
      var val = String(fields[i] == null ? '' : fields[i]);
      var len = utf8Encode(val).length;
      out += '|' + len + ':' + val;
    }
    return utf8Encode(out);
  }

  function generateKeyPair() {
    var subtle = requireSubtle();
    return subtle
      .generateKey({ name: 'ECDH', namedCurve: 'P-256' }, false, ['deriveBits'])
      .then(function (kp) {
        return subtle.exportKey('spki', kp.publicKey).then(function (spkiBuf) {
          return {
            privateKey: kp.privateKey,
            publicKeySpkiBase64: bytesToBase64(new Uint8Array(spkiBuf)),
          };
        });
      });
  }

  function computeSharedSecret(privateKey, peerPublicKeySpkiBase64) {
    var subtle = requireSubtle();
    var spkiBytes = base64ToBytes(String(peerPublicKeySpkiBase64 || '').trim());
    return subtle
      .importKey('spki', spkiBytes, { name: 'ECDH', namedCurve: 'P-256' }, false, [])
      .then(function (peerPubKey) {
        return subtle.deriveBits({ name: 'ECDH', public: peerPubKey }, privateKey, 256);
      })
      .then(function (bits) {
        var shared = new Uint8Array(bits);
        var acc = 0;
        for (var i = 0; i < shared.length; i++) {
          acc |= shared[i];
        }
        if (acc === 0) {
          throw new Error('Degenerate ECDH shared secret rejected');
        }
        return shared;
      });
  }

  function hkdfDeriveKey(ikmBytes, saltBytes, infoStr, algorithm, usages) {
    var subtle = requireSubtle();
    return subtle.importKey('raw', ikmBytes, 'HKDF', false, ['deriveKey']).then(function (baseKey) {
      return subtle.deriveKey(
        {
          name: 'HKDF',
          hash: 'SHA-256',
          salt: saltBytes,
          info: utf8Encode(infoStr),
        },
        baseKey,
        algorithm,
        false,
        usages
      );
    });
  }

  function buildHandshakeTranscript(
    challengeId,
    clientPublicKeyBase64,
    clientNonceHex,
    serverPublicKeyBase64,
    serverNonceHex,
    identityPublicKeyBase64
  ) {
    return frameFields('salatsign-hs-v3', [
      challengeId,
      clientPublicKeyBase64,
      clientNonceHex,
      serverPublicKeyBase64,
      serverNonceHex,
      identityPublicKeyBase64,
    ]);
  }

  function deriveHandshakeKeys(sharedSecretBytes, transcriptBytes) {
    return sha256(transcriptBytes).then(function (salt) {
      return Promise.all([
        hkdfDeriveKey(
          sharedSecretBytes,
          salt,
          'salatsign-phone-hs-v3-req-enc',
          { name: 'AES-GCM', length: 256 },
          ['encrypt']
        ),
        hkdfDeriveKey(
          sharedSecretBytes,
          salt,
          'salatsign-phone-hs-v3-resp-enc',
          { name: 'AES-GCM', length: 256 },
          ['decrypt']
        ),
      ]).then(function (keys) {
        return {
          reqEncKey: keys[0],
          respEncKey: keys[1],
        };
      });
    });
  }

  function deriveSessionKeys(sessionKeyBytes, sessionId) {
    return sha256(utf8Encode('salatsign-phone-sess-salt-v2:' + sessionId)).then(function (salt) {
      return Promise.all([
        hkdfDeriveKey(
          sessionKeyBytes,
          salt,
          'salatsign-phone-sess-v2-req-enc',
          { name: 'AES-GCM', length: 256 },
          ['encrypt']
        ),
        hkdfDeriveKey(
          sessionKeyBytes,
          salt,
          'salatsign-phone-sess-v2-resp-enc',
          { name: 'AES-GCM', length: 256 },
          ['decrypt']
        ),
        hkdfDeriveKey(
          sessionKeyBytes,
          salt,
          'salatsign-phone-sess-v2-req-sig',
          { name: 'HMAC', hash: 'SHA-256', length: 256 },
          ['sign']
        ),
      ]).then(function (keys) {
        return {
          reqEncKey: keys[0],
          respEncKey: keys[1],
          sigMacKey: keys[2],
        };
      });
    });
  }

  function seal(aesGcmKey, aadStr, plaintextBytes, ivOverride) {
    var subtle = requireSubtle();
    var iv = ivOverride || randomBytes(IV_BYTES);
    return subtle
      .encrypt(
        {
          name: 'AES-GCM',
          iv: iv,
          additionalData: utf8Encode(aadStr),
          tagLength: 128,
        },
        aesGcmKey,
        plaintextBytes
      )
      .then(function (ctBuf) {
        return {
          ivBase64: bytesToBase64(iv),
          ciphertextBase64: bytesToBase64(new Uint8Array(ctBuf)),
        };
      });
  }

  function open(aesGcmKey, aadStr, ivBase64, ciphertextBase64) {
    var subtle = requireSubtle();
    var iv = base64ToBytes(ivBase64);
    var ciphertext = base64ToBytes(ciphertextBase64);
    if (iv.length !== IV_BYTES || ciphertext.length < 16) {
      return Promise.reject(new Error('Malformed encrypted envelope'));
    }
    return subtle
      .decrypt(
        {
          name: 'AES-GCM',
          iv: iv,
          additionalData: utf8Encode(aadStr),
          tagLength: 128,
        },
        aesGcmKey,
        ciphertext
      )
      .then(function (plainBuf) {
        return new Uint8Array(plainBuf);
      })
      .catch(function () {
        throw new Error('Encrypted response failed authentication');
      });
  }

  function computeRequestSignature(
    sigMacKey,
    method,
    pathWithQuery,
    timestampMillis,
    nonceHex,
    bodySha256Hex
  ) {
    var subtle = requireSubtle();
    var canonical = frameFields('salatsign-req-v2', [
      method,
      pathWithQuery,
      timestampMillis,
      nonceHex,
      bodySha256Hex,
    ]);
    return subtle.sign('HMAC', sigMacKey, canonical).then(function (sigBuf) {
      return bytesToHex(new Uint8Array(sigBuf));
    });
  }

  function keyFingerprintLegacy(identityPublicKeyBase64) {
    var clean = String(identityPublicKeyBase64 || '').trim();
    if (!clean) return Promise.resolve('');
    return sha256Hex(utf8Encode(clean)).then(function (hex) {
      var hex16 = hex.slice(0, 16).toUpperCase();
      return (
        hex16.slice(0, 4) +
        '-' +
        hex16.slice(4, 8) +
        '-' +
        hex16.slice(8, 12) +
        '-' +
        hex16.slice(12, 16)
      );
    });
  }

  function keyFingerprintV2(identityPublicKeyBase64) {
    var clean = String(identityPublicKeyBase64 || '').trim();
    if (!clean) return Promise.resolve('');
    var spkiBytes = base64ToBytes(clean);
    return sha256(spkiBytes).then(function (digest) {
      return 'v2:' + bytesToBase64Url(digest);
    });
  }

  function displayKeyFingerprint(identityPublicKeyBase64) {
    var clean = String(identityPublicKeyBase64 || '').trim();
    if (!clean) return Promise.resolve('');
    var spkiBytes = base64ToBytes(clean);
    return sha256Hex(spkiBytes).then(function (hex) {
      var hex32 = hex.slice(0, 32).toUpperCase();
      var groups = [];
      for (var i = 0; i < 32; i += 4) {
        groups.push(hex32.slice(i, i + 4));
      }
      return groups.join('-');
    });
  }

  function verifyHandshakeSignature(identityPublicKeyBase64, transcriptBytes, signatureP1363Base64) {
    var subtle = requireSubtle();
    var spkiBytes = base64ToBytes(String(identityPublicKeyBase64 || '').trim());
    var sigBytes = base64ToBytes(String(signatureP1363Base64 || '').trim());
    if (sigBytes.length !== 64) {
      return Promise.resolve(false);
    }
    return subtle
      .importKey('spki', spkiBytes, { name: 'ECDSA', namedCurve: 'P-256' }, false, ['verify'])
      .then(function (pubKey) {
        return subtle.verify(
          { name: 'ECDSA', hash: 'SHA-256' },
          pubKey,
          sigBytes,
          transcriptBytes
        );
      })
      .catch(function () {
        return false;
      });
  }

  function computePairCodeProof(
    normalizedCode,
    challengeId,
    clientPublicKeyBase64,
    serverPublicKeyBase64,
    identityPublicKeyBase64
  ) {
    var subtle = requireSubtle();
    var msg = frameFields('pair-v3', [
      challengeId,
      clientPublicKeyBase64,
      serverPublicKeyBase64,
      identityPublicKeyBase64,
    ]);
    return subtle
      .importKey(
        'raw',
        utf8Encode(normalizedCode),
        { name: 'HMAC', hash: 'SHA-256' },
        false,
        ['sign']
      )
      .then(function (hmacKey) {
        return subtle.sign('HMAC', hmacKey, msg);
      })
      .then(function (sigBuf) {
        return bytesToHex(new Uint8Array(sigBuf));
      });
  }

  var api = {
    utf8Encode: utf8Encode,
    utf8Decode: utf8Decode,
    randomBytes: randomBytes,
    bytesToHex: bytesToHex,
    bytesToBase64: bytesToBase64,
    bytesToBase64Url: bytesToBase64Url,
    base64ToBytes: base64ToBytes,
    sha256: sha256,
    sha256Hex: sha256Hex,
    frameFields: frameFields,
    generateKeyPair: generateKeyPair,
    computeSharedSecret: computeSharedSecret,
    buildHandshakeTranscript: buildHandshakeTranscript,
    deriveHandshakeKeys: deriveHandshakeKeys,
    deriveSessionKeys: deriveSessionKeys,
    seal: seal,
    open: open,
    computeRequestSignature: computeRequestSignature,
    keyFingerprintLegacy: keyFingerprintLegacy,
    keyFingerprintV2: keyFingerprintV2,
    displayKeyFingerprint: displayKeyFingerprint,
    verifyHandshakeSignature: verifyHandshakeSignature,
    computePairCodeProof: computePairCodeProof,
  };

  if (typeof root !== 'undefined' && root) {
    root.SalatSignCrypto = api;
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
})(typeof window !== 'undefined' ? window : globalThis);
