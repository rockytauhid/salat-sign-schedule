const CONTROLLER_THEME_KEY = 'salatsign_controller_theme';
const THEME_I18N = {
  en: {
    dark: 'Dark',
    light: 'Light',
    toLightLabel: 'Theme: Dark. Switch to Light theme',
    toDarkLabel: 'Theme: Light. Switch to Dark theme'
  },
  id: {
    dark: 'Gelap',
    light: 'Terang',
    toLightLabel: 'Tema: Gelap. Beralih ke tema Terang',
    toDarkLabel: 'Tema: Terang. Beralih ke tema Gelap'
  }
};

function getControllerLang() {
  return document.documentElement.lang === 'id' ? 'id' : 'en';
}

function getStoredControllerTheme() {
  try {
    return localStorage.getItem(CONTROLLER_THEME_KEY) === 'light' ? 'light' : 'dark';
  } catch (_) {
    return document.documentElement.dataset.theme === 'light' ? 'light' : 'dark';
  }
}

function updateThemeToggleUi(theme) {
  const btn = document.getElementById('themeToggleBtn');
  if (!btn) return;
  const isLight = theme === 'light';
  const copy = THEME_I18N[getControllerLang()];
  const labelEl = document.getElementById('themeToggleLabel');
  const darkIcon = document.getElementById('themeIconDark');
  const lightIcon = document.getElementById('themeIconLight');
  if (labelEl) labelEl.textContent = isLight ? copy.light : copy.dark;
  if (darkIcon) darkIcon.classList.toggle('hidden', isLight);
  if (lightIcon) lightIcon.classList.toggle('hidden', !isLight);
  const aria = isLight ? copy.toDarkLabel : copy.toLightLabel;
  btn.setAttribute('aria-label', aria);
  btn.setAttribute('title', aria);
}

function applyControllerTheme(theme, persist) {
  const resolved = theme === 'light' ? 'light' : 'dark';
  document.documentElement.dataset.theme = resolved;
  const meta = document.querySelector('meta[name="color-scheme"]');
  if (meta) meta.setAttribute('content', resolved);
  if (persist) {
    try {
      localStorage.setItem(CONTROLLER_THEME_KEY, resolved);
    } catch (_) {}
  }
  updateThemeToggleUi(resolved);
}

function toggleControllerTheme() {
  const next = document.documentElement.dataset.theme === 'light' ? 'dark' : 'light';
  applyControllerTheme(next, true);
}

function setThemeControlVisible(visible) {
  const btn = document.getElementById('themeToggleBtn');
  if (btn) btn.classList.toggle('hidden', !visible);
}

const TRUSTED_TV_FP_KEY = 'salatsign_trusted_tv_fp';
const LAST_DEVICE_ID_KEY = 'salatsign_last_device_id';
const LEGACY_TOKEN_KEY = 'salatsign_token';

function normalizeStoredFingerprint(raw) {
  const clean = String(raw || '').trim();
  if (!clean) return '';
  if (clean.indexOf('v2:') === 0) return clean;
  return clean.toUpperCase();
}

function parseTvFingerprintFromHash() {
  const rawHash = (location && location.hash) || '';
  const v2Match = rawHash.match(/tvfp=(v2:[A-Za-z0-9_-]{43})/);
  const legacyMatch = !v2Match
    ? rawHash.match(/tvfp=([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})/)
    : null;
  return v2Match ? v2Match[1] : (legacyMatch ? legacyMatch[1].toUpperCase() : '');
}

const secState = {
  sessionId: '',
  sessionKeys: null,
  deviceId: localStorage.getItem(LAST_DEVICE_ID_KEY) || '',
  legacyToken: localStorage.getItem(LEGACY_TOKEN_KEY) || sessionStorage.getItem(LEGACY_TOKEN_KEY) || '',
  trustedTvFingerprint: normalizeStoredFingerprint(localStorage.getItem(TRUSTED_TV_FP_KEY) || ''),
  bootstrapTvFingerprint: parseTvFingerprintFromHash(),
  pendingTvSwitchFingerprint: '',
  resumeInFlight: null
};

function clearLegacyTokenSecrets() {
  secState.legacyToken = '';
  localStorage.removeItem(LEGACY_TOKEN_KEY);
  sessionStorage.removeItem(LEGACY_TOKEN_KEY);
}

async function saveActiveSession(sessionId, sessionKeyBase64, deviceId) {
  if (deviceId) {
    secState.deviceId = deviceId;
    localStorage.setItem(LAST_DEVICE_ID_KEY, deviceId);
  }
  if (!sessionId || !sessionKeyBase64) {
    secState.sessionId = '';
    secState.sessionKeys = null;
    return;
  }
  const rawKeyBytes = SalatSignCrypto.base64ToBytes(sessionKeyBase64);
  const derivedKeys = await SalatSignCrypto.deriveSessionKeys(rawKeyBytes, sessionId);
  rawKeyBytes.fill(0);
  secState.sessionId = sessionId;
  secState.sessionKeys = derivedKeys;
  clearLegacyTokenSecrets();
}

function setAuthState(state) {
  document.documentElement.dataset.authState = state;
}

function clearActiveSession() {
  secState.sessionId = '';
  secState.sessionKeys = null;
}

function showTvSwitchPrompt(oldFp, newFp) {
  secState.pendingTvSwitchFingerprint = normalizeStoredFingerprint(newFp);
  const banner = document.getElementById('tvSwitchBanner');
  const oldEl = document.getElementById('tvSwitchOldFp');
  const newEl = document.getElementById('tvSwitchNewFp');
  if (oldEl) oldEl.textContent = oldFp || '(none)';
  if (newEl) newEl.textContent = secState.pendingTvSwitchFingerprint || '(unknown)';
  if (banner) banner.classList.remove('hidden');
}

function hideTvSwitchPrompt() {
  secState.pendingTvSwitchFingerprint = '';
  const banner = document.getElementById('tvSwitchBanner');
  if (banner) banner.classList.add('hidden');
}

function pinTrustedTvFingerprint(fpV2, legacyFp) {
  const cleanV2 = normalizeStoredFingerprint(fpV2);
  if (!cleanV2) return;
  if (secState.trustedTvFingerprint && secState.trustedTvFingerprint !== cleanV2) {
    const isLegacyUpgrade = secState.trustedTvFingerprint.indexOf('v2:') !== 0 &&
      legacyFp && secState.trustedTvFingerprint === legacyFp.toUpperCase();
    if (!isLegacyUpgrade) return;
  }
  secState.trustedTvFingerprint = cleanV2;
  secState.bootstrapTvFingerprint = '';
  localStorage.setItem(TRUSTED_TV_FP_KEY, cleanV2);
}

async function encryptedAuthCall(endpoint, payloadObj) {
  if (secState.pendingTvSwitchFingerprint) {
    throw new Error('Confirm "Switch to New TV" or "Keep Saved TV" before connecting.');
  }
  const clientNonceHex = SalatSignCrypto.bytesToHex(SalatSignCrypto.randomBytes(16));
  const kp = await SalatSignCrypto.generateKeyPair();
  const clientPubB64 = kp.publicKeySpkiBase64;
  const hsRes = await fetch('/api/v1/auth/handshake', {
    method: 'POST',
    credentials: 'same-origin',
    cache: 'no-store',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      protocolVersion: 2,
      clientPublicKeyBase64: clientPubB64,
      clientNonceHex
    })
  });
  const hs = await hsRes.json().catch(() => null);
  if (!hsRes.ok || !hs || !hs.challengeId) {
    throw new Error((hs && hs.message) || ('Secure handshake failed (' + hsRes.status + ')'));
  }
  if (!hs.identityPublicKeyBase64 || !hs.handshakeSignatureBase64) {
    throw new Error('TV did not provide an authenticated identity signature');
  }
  const [computedFpV2, computedFpLegacy] = await Promise.all([
    SalatSignCrypto.keyFingerprintV2(hs.identityPublicKeyBase64),
    SalatSignCrypto.keyFingerprintLegacy(hs.identityPublicKeyBase64)
  ]);
  if (!computedFpV2 || (hs.identityFingerprintV2 && computedFpV2 !== hs.identityFingerprintV2)) {
    throw new Error('TV identity fingerprint mismatch');
  }
  const expectedFp = secState.trustedTvFingerprint || secState.bootstrapTvFingerprint;
  if (expectedFp) {
    const matchesPin = expectedFp.indexOf('v2:') === 0
      ? computedFpV2 === expectedFp
      : computedFpLegacy === expectedFp.toUpperCase();
    if (!matchesPin) {
      if (secState.trustedTvFingerprint) {
        showTvSwitchPrompt(secState.trustedTvFingerprint, computedFpV2);
      }
      throw new Error('TV identity key changed. Confirm switching TVs if you intentionally reset or changed TVs.');
    }
  }
  const transcript = SalatSignCrypto.buildHandshakeTranscript(
    hs.challengeId,
    clientPubB64,
    clientNonceHex,
    hs.serverPublicKeyBase64,
    hs.serverNonceHex,
    hs.identityPublicKeyBase64
  );
  const validSig = await SalatSignCrypto.verifyHandshakeSignature(
    hs.identityPublicKeyBase64,
    transcript,
    hs.handshakeSignatureBase64
  );
  if (!validSig) {
    throw new Error('TV handshake signature verification failed — connection aborted');
  }
  const shared = await SalatSignCrypto.computeSharedSecret(kp.privateKey, hs.serverPublicKeyBase64);
  const keys = await SalatSignCrypto.deriveHandshakeKeys(shared, transcript);
  shared.fill(0);

  const bodyToSeal = Object.assign({}, payloadObj);
  if (endpoint === '/api/v1/pair') {
    const normalizedCode = String(bodyToSeal.code || '').replace(/\D+/g, '');
    delete bodyToSeal.code;
    bodyToSeal.codeProofHex = await SalatSignCrypto.computePairCodeProof(
      normalizedCode,
      hs.challengeId,
      clientPubB64,
      hs.serverPublicKeyBase64,
      hs.identityPublicKeyBase64
    );
  }
  const aadReq = 'POST:' + endpoint + ':' + hs.challengeId;
  const sealed = await SalatSignCrypto.seal(
    keys.reqEncKey,
    aadReq,
    SalatSignCrypto.utf8Encode(JSON.stringify(bodyToSeal))
  );
  const res = await fetch(endpoint, {
    method: 'POST',
    credentials: 'same-origin',
    cache: 'no-store',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      challengeId: hs.challengeId,
      ivBase64: sealed.ivBase64,
      ciphertextBase64: sealed.ciphertextBase64
    })
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const err = new Error((data && data.message) || ('Request failed (' + res.status + ')'));
    err.status = res.status;
    err.data = data;
    throw err;
  }
  const aadResp = 'RESP:' + endpoint + ':' + hs.challengeId;
  const plainBytes = await SalatSignCrypto.open(
    keys.respEncKey,
    aadResp,
    data.ivBase64,
    data.ciphertextBase64
  );
  pinTrustedTvFingerprint(computedFpV2, computedFpLegacy);
  return JSON.parse(SalatSignCrypto.utf8Decode(plainBytes));
}

function resumeSessionIfPossible() {
  if (secState.resumeInFlight) return secState.resumeInFlight;
  const payload = secState.legacyToken ? { token: secState.legacyToken } : {};
  secState.resumeInFlight = encryptedAuthCall('/api/v1/auth/resume', payload)
    .then(async (res) => {
      await saveActiveSession(res.sessionId, res.sessionKeyBase64, res.deviceId);
      return true;
    })
    .catch(() => false)
    .finally(() => {
      secState.resumeInFlight = null;
    });
  return secState.resumeInFlight;
}
function defaultDeviceName() {
  const ua = navigator.userAgent || '';
  if (/iPhone/i.test(ua)) return 'iPhone';
  if (/iPad/i.test(ua)) return 'iPad';
  if (/Android/i.test(ua)) {
    const m = ua.match(/Android\s[^;]+;\s*([^;)]+?)(?:\s+Build\/|[;)])/i);
    const model = m && m[1] ? m[1].trim() : '';
    if (model && model !== 'K' && model.length >= 2) return model.slice(0, 48);
    return 'Android Phone';
  }
  if (/Mac/i.test(ua)) return 'Mac Browser';
  if (/Windows/i.test(ua)) return 'Windows Browser';
  return 'Phone Browser';
}
let cachedSlides = [];
let currentSchedDur = 60;
let jumuahSittings = ['13:00'];
let iqamahValues = { SUBUH: 0, ZUHUR: 0, ASHR: 0, MAGRIB: 0, ISYA: 0 };
let dailySilent = {};
const PRAYERS = [
  { key: 'SUBUH', label: 'Fajr' },
  { key: 'ZUHUR', label: 'Dhuhr' },
  { key: 'ASHR', label: 'Asr' },
  { key: 'MAGRIB', label: 'Maghrib' },
  { key: 'ISYA', label: 'Isha' }
];
const ISLAMIC_EVENTS = [
  { id: 'new_year', label: 'Islamic New Year', sub: '1 Muharram · Major' },
  { id: 'ashura', label: 'Day of Ashura', sub: '10 Muharram · Major' },
  { id: 'ramadan_start', label: 'Start of Ramadan', sub: '1 Ramadan · Major' },
  { id: 'eid_fitr', label: 'Eid al-Fitr', sub: '1 Shawwal · Major' },
  { id: 'arafah', label: 'Day of Arafah', sub: '9 Dhul Hijjah · Major' },
  { id: 'eid_adha', label: 'Eid al-Adha', sub: '10 Dhul Hijjah · Major' },
  { id: 'mawlid', label: 'Mawlid al-Nabi', sub: '12 Rabi al-Awwal · Commonly observed' },
  { id: 'isra_miraj', label: "Isra' & Mi'raj", sub: '27 Rajab · Commonly observed' },
  { id: 'nisfu_shaban', label: "Nisfu Sha'ban", sub: "15 Sha'ban · Commonly observed" },
  { id: 'nuzul_quran', label: 'Nuzul al-Quran', sub: '17 Ramadan · Commonly observed' },
  { id: 'last_ten_ramadan', label: 'Last 10 Nights of Ramadan', sub: '21–30 Ramadan · Commonly observed' },
  { id: 'tasua', label: "Tasu'a", sub: '9 Muharram · Fasting & other' },
  { id: 'six_shawwal', label: 'Six Days of Shawwal', sub: '2–7 Shawwal · Fasting & other' },
  { id: 'white_days', label: 'White Days (Ayyam al-Bid)', sub: '13–15 monthly · Fasting & other' },
  { id: 'first_ten_dhulhijjah', label: 'First 10 Days of Dhul Hijjah', sub: '1–10 Dhul Hijjah · Fasting & other' },
  { id: 'tashreeq', label: 'Days of Tashreeq', sub: '11–13 Dhul Hijjah · Fasting & other' }
];
let enabledIslamicEvents = new Set();

let activeTabName = 'silent';
let msgHideTimer = null;
const dirtyPanes = new Set();
let menuSlideTarget = null;
let liveSilentState = { active: false, remaining: 0 };
let liveNoticeState = { active: false, remaining: 0 };

function updateNowLiveHeadline() {
  const el = document.getElementById('nowLiveHeadline');
  if (!el) return;
  if (liveSilentState.active) {
    el.textContent = 'Silent screen · ' + (liveSilentState.remaining || 1) + ' min left';
    el.classList.add('live-gold');
  } else if (liveNoticeState.active) {
    el.textContent = 'Urgent notice · ' + (liveNoticeState.remaining || 1) + ' min left';
    el.classList.add('live-gold');
  } else {
    el.textContent = 'Schedule & slides running';
    el.classList.remove('live-gold');
  }
}

function syncAllSwitches() {
  document.querySelectorAll('[data-switch-for]').forEach(btn => {
    const id = btn.getAttribute('data-switch-for');
    const inp = document.getElementById(id);
    if (inp) {
      btn.setAttribute('aria-checked', inp.value === 'true' ? 'true' : 'false');
    }
  });
}

function showMsg(text, ok) {
  const el = document.getElementById('msg');
  el.textContent = text;
  el.className = 'msg ' + (ok ? 'ok' : 'err');
  if (msgHideTimer) clearTimeout(msgHideTimer);
  msgHideTimer = setTimeout(() => {
    el.className = 'msg';
  }, ok ? 3200 : 6000);
}
function setOnlineStatus(isOnline) {
  const dot = document.getElementById('onlineDot');
  if (dot) dot.classList.toggle('online', !!isOnline);
}
function updateStickySaveBar() {
  const bar = document.getElementById('stickySaveBar');
  if (!bar) return;
  const hasDirty = activeTabName === 'schedule'
    ? (dirtyPanes.has('schedule') || dirtyPanes.has('silentSchedule'))
    : dirtyPanes.has(activeTabName);
  bar.classList.toggle('hidden', !hasDirty);
}
function markPaneDirty(paneName) {
  dirtyPanes.add(paneName);
  updateStickySaveBar();
}
function clearPaneDirty(paneName) {
  dirtyPanes.delete(paneName);
  updateStickySaveBar();
}
async function saveActiveDirtyPane() {
  if (activeTabName === 'slides') await saveBuiltInSlides();
  else if (activeTabName === 'schedule') {
    const needSchedule = dirtyPanes.has('schedule');
    const needSilent = dirtyPanes.has('silentSchedule');
    if (needSchedule && needSilent) {
      const ok1 = await saveSchedule(true);
      const ok2 = await saveSilentSettings(true);
      if (ok1 && ok2) showMsg('Location, schedule & silent screen saved.', true);
      else if (ok1) showMsg('Location & schedule saved; silent screen failed.', false);
      else if (ok2) showMsg('Silent screen saved; location & schedule failed.', false);
    } else if (needSchedule) {
      await saveSchedule();
    } else if (needSilent) {
      await saveSilentSettings();
    }
  }
  else if (activeTabName === 'branding') await saveBranding();
  else if (activeTabName === 'notice') await saveTvIdentity();
}
function escapeHtml(s) {
  return String(s).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
}
function openTab(name) {
  activeTabName = name;
  ['slides','schedule','silent','notice','branding'].forEach(t => {
    document.getElementById('pane-' + t).classList.toggle('hidden', t !== name);
    const tabBtn = document.getElementById('tab-' + t);
    tabBtn.classList.toggle('active', t === name);
    if (t === name) tabBtn.setAttribute('aria-current', 'page');
    else tabBtn.removeAttribute('aria-current');
  });
  updateStickySaveBar();
}
async function api(path, opts = {}) {
  const method = (opts.method || 'GET').toUpperCase();
  const baseHeaders = Object.assign({}, opts.headers || {});
  const controller = new AbortController();
  const isLongOp = path === '/api/v1/logo' ||
    path.startsWith('/api/v1/slides/image') ||
    path.startsWith('/api/v1/peers') ||
    path === '/api/v1/notice';
  const timeoutMs = isLongOp ? 35000 : 10000;
  const timer = setTimeout(() => controller.abort(), timeoutMs);

  const handleUnauthorized = () => {
    clearActiveSession();
    currentAuth = null;
    document.getElementById('app').classList.add('hidden');
    document.getElementById('logoutBtn').classList.add('hidden');
    setThemeControlVisible(false);
    applyControllerTheme('dark', false);
    setAuthState('unauthenticated');
    document.getElementById('loginCard').classList.remove('hidden');
    showMsg('Session expired or device revoked. Sign in or pair again from TV Settings.', false);
    loadStatus();
  };

  if (path === '/api/v1/status') {
    let res;
    try {
      res = await fetch(path, {
        ...opts,
        method,
        credentials: 'same-origin',
        cache: 'no-store',
        headers: baseHeaders,
        signal: controller.signal
      });
    } catch (err) {
      clearTimeout(timer);
      setOnlineStatus(false);
      const offlineMsg = (err && err.name === 'AbortError')
        ? 'Request timed out. Check that the TV is awake on the same Wi-Fi.'
        : "Can't reach the TV. Check Wi-Fi and try again.";
      showMsg(offlineMsg, false);
      return { ok: false, status: 0, data: { error: 'network_error', message: offlineMsg } };
    }
    clearTimeout(timer);
    setOnlineStatus(true);
    const data = await res.json().catch(() => ({}));
    return { ok: res.ok, status: res.status, data };
  }

  if (!secState.sessionId || !secState.sessionKeys) {
    await resumeSessionIfPossible();
  }
  if (!secState.sessionId || !secState.sessionKeys) {
    clearTimeout(timer);
    if (!opts._silentAuth) handleUnauthorized();
    return { ok: false, status: 401, data: { error: 'unauthorized', message: 'Valid authenticated session required' } };
  }

  const ts = String(Date.now());
  const nonce = SalatSignCrypto.bytesToHex(SalatSignCrypto.randomBytes(16));
  const isBinaryBody = opts.body !== undefined && typeof opts.body !== 'string';
  let wireBodyBytes = new Uint8Array(0);
  let encryptSession = false;

  if (isBinaryBody) {
    if (opts.body instanceof Uint8Array) {
      wireBodyBytes = opts.body;
    } else if (typeof opts.body.arrayBuffer === 'function') {
      wireBodyBytes = new Uint8Array(await opts.body.arrayBuffer());
    }
  } else {
    encryptSession = true;
    baseHeaders['X-SalatSign-Encrypted'] = '1';
    if (typeof opts.body === 'string' && opts.body.length > 0) {
      const aadReq = method + ':' + path + ':' + secState.sessionId + ':' + ts + ':' + nonce;
      const sealed = await SalatSignCrypto.seal(
        secState.sessionKeys.reqEncKey,
        aadReq,
        SalatSignCrypto.utf8Encode(opts.body)
      );
      wireBodyBytes = SalatSignCrypto.utf8Encode(JSON.stringify(sealed));
      baseHeaders['Content-Type'] = 'application/json';
    }
  }

  const bodyHash = await SalatSignCrypto.sha256Hex(wireBodyBytes);
  const sig = await SalatSignCrypto.computeRequestSignature(
    secState.sessionKeys.sigMacKey,
    method,
    path,
    ts,
    nonce,
    bodyHash
  );
  baseHeaders['X-SalatSign-Session'] = secState.sessionId;
  baseHeaders['X-SalatSign-Ts'] = ts;
  baseHeaders['X-SalatSign-Nonce'] = nonce;
  baseHeaders['X-SalatSign-Sig'] = sig;

  let res;
  try {
    res = await fetch(path, {
      method,
      credentials: 'same-origin',
      cache: 'no-store',
      headers: baseHeaders,
      body: wireBodyBytes.length > 0 ? wireBodyBytes : undefined,
      signal: controller.signal
    });
  } catch (err) {
    clearTimeout(timer);
    setOnlineStatus(false);
    const offlineMsg = (err && err.name === 'AbortError')
      ? 'Request timed out. Check that the TV is awake on the same Wi-Fi.'
      : "Can't reach the TV. Check Wi-Fi and try again.";
    showMsg(offlineMsg, false);
    return { ok: false, status: 0, data: { error: 'network_error', message: offlineMsg } };
  }
  clearTimeout(timer);

  if (res.status === 401 && !opts._retried) {
    const resumed = await resumeSessionIfPossible();
    if (resumed) {
      return api(path, { ...opts, _retried: true });
    }
  }

  setOnlineStatus(true);
  let data = await res.json().catch(() => ({}));
  if (encryptSession && res.headers.get('X-SalatSign-Encrypted') === '1' && data && data.ivBase64 && data.ciphertextBase64) {
    try {
      const aadResp = 'RESP:' + method + ':' + path + ':' + secState.sessionId + ':' + ts + ':' + nonce;
      const plainBytes = await SalatSignCrypto.open(
        secState.sessionKeys.respEncKey,
        aadResp,
        data.ivBase64,
        data.ciphertextBase64
      );
      data = JSON.parse(SalatSignCrypto.utf8Decode(plainBytes));
    } catch (_) {
      return { ok: false, status: 401, data: { error: 'decryption_failed', message: 'Encrypted response failed authentication' } };
    }
  }

  if (res.status === 401) {
    handleUnauthorized();
  }
  return { ok: res.ok, status: res.status, data };
}
let currentAuth = null;
async function loadStatus() {
  const res = await api('/api/v1/status');
  if (res.ok) {
    setOnlineStatus(true);
    const label = res.data.deviceName ? res.data.deviceName : 'SalatSign TV';
    document.getElementById('statusLine').textContent = label + ' • Online · v' + (res.data.version || '1.0');
    const hasWebPw = !!res.data.webPasswordConfigured;
    const pwSec = document.getElementById('webPasswordLoginSection');
    if (pwSec) pwSec.classList.toggle('hidden', !hasWebPw);
    const pairBtn = document.getElementById('pairBtn');
    if (pairBtn) pairBtn.classList.toggle('secondary', hasWebPw);
  }
}
function setAuthButtonLoading(formId, btnId, busy, busyLabel, idleLabel) {
  const form = document.getElementById(formId);
  const btn = document.getElementById(btnId);
  if (form) {
    form.setAttribute('aria-busy', busy ? 'true' : 'false');
    form.querySelectorAll('input').forEach((inp) => { inp.disabled = busy; });
  }
  if (btn) {
    btn.disabled = busy;
    btn.classList.toggle('is-loading', busy);
    const spinner = btn.querySelector('.spinner');
    const label = btn.querySelector('.btn-label');
    if (spinner) spinner.classList.toggle('hidden', !busy);
    if (label) label.textContent = busy ? busyLabel : idleLabel;
  }
}

async function pairWithCode() {
  const raw = (document.getElementById('pairCodeInput').value || '').replace(/\D+/g, '');
  if (raw.length !== 6) { showMsg('Enter the 6-digit pairing code shown on the TV.', false); return; }
  const pw = (document.getElementById('pairPasswordInput').value || '');
  const confirmPw = (document.getElementById('pairConfirmPasswordInput').value || '');
  if (pw.length < 8) { showMsg('Create an 8+ character password before pairing.', false); return; }
  if (pw !== confirmPw) { showMsg('Passwords do not match.', false); return; }
  const devName = (document.getElementById('deviceNameInput').value || '').trim() || defaultDeviceName();
  setAuthButtonLoading('pairForm', 'pairBtn', true, 'Pairing with TV…', 'Set Password & Pair');
  try {
    const res = await encryptedAuthCall('/api/v1/pair', { code: raw, deviceName: devName, password: pw });
    await saveActiveSession(res.sessionId, res.sessionKeyBase64, res.deviceId);
    document.getElementById('pairCodeInput').value = '';
    document.getElementById('pairPasswordInput').value = '';
    document.getElementById('pairConfirmPasswordInput').value = '';
    const pairedName = res.deviceName || devName;
    showMsg('Paired as ' + pairedName + '.', true);
    const ready = await loadAuthMe();
    if (ready) await loadAll();
  } catch (err) {
    showMsg((err && err.message) || 'Pairing failed.', false);
  } finally {
    setAuthButtonLoading('pairForm', 'pairBtn', false, 'Pairing with TV…', 'Set Password & Pair');
  }
}
async function loginWithPassword() {
  const pwInp = document.getElementById('webPasswordInput');
  const password = pwInp ? pwInp.value : '';
  if (password.length < 8) { showMsg('Enter your 8+ character password.', false); return; }
  const preferredDeviceId = secState.deviceId || localStorage.getItem(LAST_DEVICE_ID_KEY) || '';
  setAuthButtonLoading('webPasswordLoginForm', 'loginBtn', true, 'Signing in…', 'Sign In');
  try {
    const res = await encryptedAuthCall('/api/v1/auth', { password, deviceId: preferredDeviceId });
    await saveActiveSession(res.sessionId, res.sessionKeyBase64, res.deviceId);
    if (pwInp) pwInp.value = '';
    showMsg('Signed in to SalatSign TV.', true);
    const ready = await loadAuthMe();
    if (ready) await loadAll();
  } catch (err) {
    showMsg((err && err.message) || 'Sign in failed.', false);
  } finally {
    setAuthButtonLoading('webPasswordLoginForm', 'loginBtn', false, 'Signing in…', 'Sign In');
  }
}
async function submitChangeWebPassword() {
  const cur = (document.getElementById('curWebPassword').value || '');
  const pw = (document.getElementById('newWebPassword').value || '');
  const confirmPw = (document.getElementById('confirmWebPassword').value || '');
  if (!cur) { showMsg('Enter your current password.', false); return; }
  if (pw.length < 8) { showMsg('New password must be at least 8 characters.', false); return; }
  if (pw !== confirmPw) { showMsg('New passwords do not match.', false); return; }
  const res = await api('/api/v1/auth/password', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ currentPassword: cur, newPassword: pw })
  });
  if (res.ok) {
    document.getElementById('curWebPassword').value = '';
    document.getElementById('newWebPassword').value = '';
    document.getElementById('confirmWebPassword').value = '';
    showMsg('Password updated and synced to linked TVs.', true);
  } else {
    showMsg(res.data.message || 'Could not update password.', false);
  }
}
async function logout() {
  await api('/api/v1/logout', { method: 'POST', _silentAuth: true });
  clearActiveSession();
  clearLegacyTokenSecrets();
  currentAuth = null;
  document.getElementById('app').classList.add('hidden');
  document.getElementById('logoutBtn').classList.add('hidden');
  setThemeControlVisible(false);
  applyControllerTheme('dark', false);
  setAuthState('unauthenticated');
  document.getElementById('loginCard').classList.remove('hidden');
  loadStatus();
  showMsg('Signed out.', true);
}
let controllerMeta = null;

function populateSelectOptions(id, options, preferredValue) {
  const el = document.getElementById(id);
  if (!el || !Array.isArray(options)) return;
  const current = el.value;
  el.innerHTML = '';
  options.forEach(opt => {
    const o = document.createElement('option');
    o.value = String(opt.value);
    o.textContent = resolveLocalized(opt.label) || String(opt.value);
    el.appendChild(o);
  });
  const candidate = (preferredValue !== undefined && preferredValue !== null && preferredValue !== '')
    ? String(preferredValue)
    : current;
  if (candidate && [...el.options].some(o => o.value === candidate)) {
    el.value = candidate;
  }
}

function applyControllerMeta(meta) {
  if (!meta) return;
  const def = meta.defaults || {};
  populateSelectOptions('locCalcMethod', meta.calculationMethods, def.calculationMethodName);
  populateSelectOptions('locMadhab', meta.madhabs, def.madhab);
  populateSelectOptions('locHighLatRule', meta.highLatitudeRules, def.highLatitudeRule);
  populateSelectOptions('jumuahMode', meta.jumuahModes, def.jumuahMode);
  populateSelectOptions('hijriOffset', meta.hijriOffsets, def.hijriOffsetDays);
  populateSelectOptions('silentJumuahLead', meta.silentJumuahLeads, def.silentJumuahLeadMinutes);
  populateSelectOptions('silentJumuahDur', meta.silentJumuahDurations, def.silentJumuahDurationMinutes);
  populateSelectOptions('noticeDuration', meta.noticeDurations, def.noticeDurationMinutes);
  populateSelectOptions('mosqueIconPreset', meta.mosqueIconPresets, def.mosqueIconPreset);
  populateSelectOptions('mosqueFontPreset', meta.mosqueFontPresets, def.mosqueFontPreset);
  populateSelectOptions('scheduleThemeId', meta.scheduleThemes, def.scheduleThemeId);
  populateSelectOptions('appLanguage', meta.appLanguages, def.appLanguage);
  populateSelectOptions('themeMode', meta.themeModes, def.themeMode);
  populateSelectOptions('is24Hour', meta.timeFormats, String(!!def.is24HourFormat));
  ['slideDuration', 'imgSlideDuration', 'tplSlideDuration', 'calSlideDuration', 'quranDur'].forEach(id => {
    populateSelectOptions(id, meta.slideDurations, def.slideDurationSeconds);
  });
  const b = meta.bounds || {};
  const setMaxLen = (id, val) => { const el = document.getElementById(id); if (el && val) el.maxLength = val; };
  setMaxLen('mosqueName', b.mosqueNameMaxLength);
  setMaxLen('mosqueSubtitle', b.mosqueSubtitleMaxLength);
  setMaxLen('locCityName', b.cityNameMaxLength);
  setMaxLen('locZoneId', b.zoneIdMaxLength);
  setMaxLen('imgSlideTitle', b.slideTitleMaxLength);
  setMaxLen('noticeTitle', b.noticeTitleMaxLength);
  setMaxLen('noticeMessage', b.noticeMessageMaxLength);
  const latEl = document.getElementById('locLatitude');
  if (latEl && b.latitudeMin !== undefined) { latEl.min = b.latitudeMin; latEl.max = b.latitudeMax; }
  const lonEl = document.getElementById('locLongitude');
  if (lonEl && b.longitudeMin !== undefined) { lonEl.min = b.longitudeMin; lonEl.max = b.longitudeMax; }
  const offsetHelp = document.getElementById('prayerOffsetsHelp');
  if (offsetHelp && b.prayerOffsetMinMinutes !== undefined && b.prayerOffsetMaxMinutes !== undefined) {
    offsetHelp.textContent = 'Fine-tune calculated times by ' +
      b.prayerOffsetMinMinutes + ' to +' + b.prayerOffsetMaxMinutes + ' minutes.';
  }
  renderSchedDurChips();
}

async function loadAll() {
  const metaRes = await api('/api/v1/meta');
  if (metaRes.ok && metaRes.data) {
    controllerMeta = metaRes.data;
    applyControllerMeta(controllerMeta);
  }
  const s = await api('/api/v1/settings');
  if (s.ok) {
    setOnlineStatus(true);
    dirtyPanes.clear();
    updateStickySaveBar();
    const d = s.data;
    document.getElementById('statusLine').textContent =
      (d.deviceName || d.mosqueName || 'SalatSign TV') + ' • Online' + (d.cityName ? ' · ' + d.cityName : '');
    const tvNameEl = document.getElementById('tvDeviceName');
    const tvRoomEl = document.getElementById('tvRoomGroup');
    const tvAutoBootEl = document.getElementById('tvAutoBoot');
    if (tvNameEl) tvNameEl.value = d.deviceName || '';
    if (tvRoomEl) tvRoomEl.value = d.roomGroup || '';
    if (tvAutoBootEl) tvAutoBootEl.value = String(!!d.autoBootEnabled);
    document.getElementById('mosqueName').value = d.mosqueName || '';
    document.getElementById('mosqueSubtitle').value = d.mosqueSubtitle || '';
    document.getElementById('mosqueIconPreset').value = d.mosqueIconPreset || 'DOME_CRESCENT';
    document.getElementById('mosqueFontPreset').value = d.mosqueFontPreset || 'MODERN_SANS';
    const schedThemeEl = document.getElementById('scheduleThemeId');
    if (schedThemeEl) schedThemeEl.value = d.scheduleThemeId || 'classic';
    const appLang = (d.appLanguage === 'ID') ? 'ID' : 'EN';
    document.documentElement.lang = (appLang === 'ID') ? 'id' : 'en';
    if (controllerMeta) applyControllerMeta(controllerMeta);
    document.getElementById('appLanguage').value = appLang;
    updateThemeToggleUi(document.documentElement.dataset.theme === 'light' ? 'light' : 'dark');
    document.getElementById('themeMode').value = d.themeMode || 'ALWAYS_DARK';
    document.getElementById('is24Hour').value = String(!!d.is24HourFormat);
    document.getElementById('showArabic').value = String(d.showArabicPrayerNames !== false);
    document.getElementById('showStrike').value = String(d.showStrikeHighlight !== false);
    currentSchedDur = d.scheduleDurationSeconds || 60;
    renderSchedDurChips();

    document.getElementById('jumuahMode').value = d.jumuahMode || 'FIXED';
    jumuahSittings = (d.jumuahTimes && d.jumuahTimes.length) ? d.jumuahTimes.slice(0, 3) : (d.jumuahMode === 'AFTER_ZUHR' ? ['45'] : ['13:00']);
    renderSittings();

    iqamahValues = {
      SUBUH: d.iqamahSubuh || 0,
      ZUHUR: d.iqamahZuhur || 0,
      ASHR: d.iqamahAshr || 0,
      MAGRIB: d.iqamahMagrib || 0,
      ISYA: d.iqamahIsya || 0
    };
    renderIqamah();

    const cityNameEl = document.getElementById('locCityName');
    const latEl = document.getElementById('locLatitude');
    const lonEl = document.getElementById('locLongitude');
    const zoneEl = document.getElementById('locZoneId');
    const calcEl = document.getElementById('locCalcMethod');
    const madhabEl = document.getElementById('locMadhab');
    const highLatEl = document.getElementById('locHighLatRule');
    if (cityNameEl) cityNameEl.value = d.cityName || '';
    if (latEl) latEl.value = d.latitude != null ? String(d.latitude) : '';
    if (lonEl) lonEl.value = d.longitude != null ? String(d.longitude) : '';
    if (zoneEl) zoneEl.value = d.zoneId || '';
    if (calcEl) calcEl.value = d.calculationMethodName || 'MUSLIM_WORLD_LEAGUE';
    if (madhabEl) madhabEl.value = d.madhab || 'SHAFI';
    if (highLatEl) highLatEl.value = d.highLatitudeRule || 'NONE';

    prayerOffsetValues = {
      SUBUH: d.offsetSubuh || 0,
      SUNRISE: d.offsetSunrise || 0,
      ZUHUR: d.offsetZuhur || 0,
      ASHR: d.offsetAshr || 0,
      MAGRIB: d.offsetMagrib || 0,
      ISYA: d.offsetIsya || 0
    };
    renderPrayerOffsets();
    syncCityPresetSelection();

    document.getElementById('hijriOffset').value = String(d.hijriOffsetDays || 0);
    document.getElementById('hijriMidnight').value = String(!!d.hijriChangeAtMidnight);

    document.getElementById('calSlideEnabled').value = String(!!d.islamicCalendarSlideEnabled);
    document.getElementById('calSlideDuration').value = String(d.islamicCalendarSlideDurationSeconds || 20);
    enabledIslamicEvents = new Set(Array.isArray(d.enabledIslamicEventIds) ? d.enabledIslamicEventIds : []);
    renderIslamicEvents();
    document.getElementById('quranEnabled').value = String(!!d.quranVerseEnabled);
    document.getElementById('quranTrans').value = String(d.quranShowTranslation !== false);
    document.getElementById('quranDur').value = String([10, 15, 20, 30, 45, 60].includes(d.quranVerseDurationSeconds) ? d.quranVerseDurationSeconds : 20);
    window.__cachedSettings = d;
    const retEl = document.getElementById('returnToScheduleSelect');
    if (retEl) retEl.value = String(!!d.returnToScheduleAfterEachSlide);

    document.getElementById('silentJumuahEnabled').value = String(d.silentJumuahEnabled !== false);
    syncAllSwitches();
    document.getElementById('silentJumuahLead').value = String(d.silentJumuahLeadMinutes ?? 5);
    document.getElementById('silentJumuahDur').value = String(d.silentJumuahDurationMinutes || 45);
    dailySilent = d.silentDailyPrayers || {};
    renderDailySilent();
    updateSilentUi(!!d.manualSilentActive, d.manualSilentRemainingMinutes || 0);
  }
  const sl = await api('/api/v1/slides');
  if (sl.ok) {
    cachedSlides = sl.data.slides || [];
    window.__recommendedMaxCycleSeconds = sl.data.recommendedMaxCycleSeconds || 180;
    renderSlides(cachedSlides);
    renderRotationOrder(cachedSlides, window.__cachedSettings || {});
  }
  const tplRes = await api('/api/v1/slide-templates');
  if (tplRes.ok && Array.isArray(tplRes.data.templates)) {
    slideTemplates = tplRes.data.templates;
    const tplTabBtn = document.getElementById('sheetModeTemplateBtn');
    if (tplTabBtn) tplTabBtn.classList.toggle('hidden', slideTemplates.length === 0);
    populateTemplateSelect();
  }
  const locRes = await api('/api/v1/location-presets');
  if (locRes.ok && Array.isArray(locRes.data.cities)) {
    locationPresets = locRes.data.cities;
    populateCityPresets();
  }
  const npRes = await api('/api/v1/notices/presets');
  if (npRes.ok && Array.isArray(npRes.data.presets)) {
    noticePresets = npRes.data.presets;
    renderNoticePresets();
  }
  await loadNoticeAndPeers();
}

async function loadNoticeAndPeers() {
  const n = await api('/api/v1/notices');
  if (n.ok) {
    const pill = document.getElementById('noticeStatusPill');
    if (n.data.active && n.data.notice) {
      liveNoticeState = { active: true, remaining: n.data.remainingMinutes || 1 };
      pill.textContent = 'Active • ' + liveNoticeState.remaining + 'm left';
      pill.className = 'pill active';
    } else {
      liveNoticeState = { active: false, remaining: 0 };
      pill.textContent = 'None active';
      pill.className = 'pill idle';
    }
    updateNowLiveHeadline();
  }
  const p = await api('/api/v1/peers');
  if (p.ok) {
    const peers = p.data.peers || [];
    const total = 1 + peers.length;
    document.getElementById('peerCountPill').textContent = total + (total === 1 ? ' TV' : ' TVs');
    const syncBtn = document.getElementById('syncTvsBtn');
    if (syncBtn) syncBtn.disabled = peers.length === 0;
    const sel = document.getElementById('noticeTargetScope');
    sel.innerHTML = '<option value="ALL">All TVs (' + total + ')</option>';
    (p.data.roomGroups || []).forEach(g => {
      sel.innerHTML += '<option value="ROOM:' + escapeHtml(g) + '">Room: ' + escapeHtml(g) + '</option>';
    });
    const listEl = document.getElementById('peersList');
    const healthById = {};
    (p.data.peerHealth || []).forEach(h => { healthById[h.deviceId] = h; });
    const mismatchById = {};
    (p.data.keyMismatches || []).forEach(m => { mismatchById[m.deviceId] = m; });
    const rotationById = {};
    (p.data.rotationStatuses || []).forEach(r => { rotationById[r.deviceId] = r; });
    const localVer = p.data.configVersion || 1;
    const leaveBtn = document.getElementById('leaveGroupBtn');
    if (leaveBtn) leaveBtn.classList.toggle('hidden', !p.data.groupLinked);

    listEl.innerHTML = '';
    const selfBox = document.createElement('div');
    selfBox.className = 'slide-item';
    selfBox.innerHTML = '<strong>' + escapeHtml(p.data.self.deviceName || 'This TV') + ' (This TV)</strong>' +
      '<div class="slide-meta">' + escapeHtml(p.data.self.lastKnownHost || '') +
      (p.data.self.roomGroup ? ' • ' + escapeHtml(p.data.self.roomGroup) : '') +
      ' • v' + localVer + '</div>';
    listEl.appendChild(selfBox);

    peers.forEach(peer => {
      const h = healthById[peer.deviceId];
      const mismatch = mismatchById[peer.deviceId];
      const rot = rotationById[peer.deviceId];
      let statusText = '';
      if (h) {
        if (!h.reachable) {
          statusText = ' • Offline';
        } else {
          statusText = ' • v' + (h.configVersion || '?') + (h.inSync ? ' (In sync)' : ' (Drift — push to sync)');
          if (typeof h.clockSkewSeconds === 'number' && Math.abs(h.clockSkewSeconds) > 2) {
            statusText += ' • Clock skew ' + h.clockSkewSeconds + 's';
          }
        }
      }
      if (rot) {
        if (rot.state === 'pending') {
          statusText += ' • Key rotation pending (' + rot.attempts + '/' + (rot.maxAttempts || 6) + ')';
        } else if (rot.state === 'gave_up') {
          statusText += ' • Key rotation failed — re-join this TV manually (retry notice clears on restart)';
        }
      }
      if (mismatch) {
        statusText += ' • Key changed (New key: ' + (mismatch.candidateFingerprint || '?') + ')';
      }
      const box = document.createElement('div');
      box.className = 'slide-item flex-between';
      const info = document.createElement('div');
      info.innerHTML = '<strong>' + escapeHtml(peer.deviceName || peer.deviceId) + '</strong>' +
        '<div class="slide-meta">' + escapeHtml(peer.lastKnownHost + ':' + peer.port) +
        (peer.roomGroup ? ' • ' + escapeHtml(peer.roomGroup) : '') + escapeHtml(statusText) + '</div>';
      const actions = document.createElement('div');
      actions.className = 'row gap-sm';
      if (mismatch) {
        const acceptBtn = document.createElement('button');
        acceptBtn.className = 'sm secondary';
        acceptBtn.textContent = 'Accept New Key';
        acceptBtn.onclick = () => acceptPeerKey(peer.deviceId, peer.deviceName || peer.deviceId, mismatch.candidateFingerprint || '');
        actions.appendChild(acceptBtn);
      }
      const rmBtn = document.createElement('button');
      rmBtn.className = 'sm danger';
      rmBtn.textContent = 'Remove';
      rmBtn.onclick = () => removePeerAndRotate(peer.deviceId, peer.deviceName || peer.deviceId);
      actions.appendChild(rmBtn);
      box.appendChild(info);
      box.appendChild(actions);
      listEl.appendChild(box);
    });
  }
}

let noticePresets = [];

function renderNoticePresets() {
  const container = document.getElementById('noticePresetsContainer');
  if (!container) return;
  container.innerHTML = '';
  noticePresets.forEach(p => {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'chip';
    btn.dataset.presetId = p.id;
    btn.textContent = resolveLocalized(p.chipLabel) || p.id;
    btn.addEventListener('click', () => {
      useNoticePreset(resolveLocalized(p.title), resolveLocalized(p.message));
    });
    container.appendChild(btn);
  });
}

function useNoticePreset(title, msg) {
  document.getElementById('noticeTitle').value = title;
  document.getElementById('noticeMessage').value = msg;
}

function formatDeliveries(deliveries) {
  if (!deliveries || !deliveries.length) return '';
  return deliveries.map(d => {
    const name = d.deviceName || d.deviceId;
    if (d.status === 'delivered') return name + ': Synced';
    if (d.status === 'missing_assets') {
      const count = Array.isArray(d.missingAssets) ? d.missingAssets.length : 0;
      return name + ': Settings synced, but ' + (count || 'some') + ' image(s) could not be copied';
    }
    if (d.status === 'not_adopted') {
      return name + ': Had newer settings — press Sync TVs now again';
    }
    return name + ': Offline or unreachable' + (d.message ? ' (' + d.message + ')' : '');
  }).join(' · ');
}

async function sendUrgentNotice() {
  const title = document.getElementById('noticeTitle').value.trim() || 'Urgent Notice';
  const message = document.getElementById('noticeMessage').value.trim();
  if (!message) { showMsg('Enter a notice message first.', false); return; }
  const durationMinutes = parseInt(document.getElementById('noticeDuration').value, 10) || 10;
  const scopeVal = document.getElementById('noticeTargetScope').value;
  const payload = { title, message, durationMinutes, targetScope: scopeVal.startsWith('ROOM:') ? 'ROOM' : 'ALL' };
  if (scopeVal.startsWith('ROOM:')) payload.targetRoomGroup = scopeVal.slice(5);
  const res = await api('/api/v1/notices', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  });
  showMsg(res.ok ? 'Urgent notice sent.' : (res.data.message || 'Send failed.'), res.ok);
  document.getElementById('noticeDeliveries').textContent = res.ok ? formatDeliveries(res.data.deliveries) : '';
  if (res.ok) await loadNoticeAndPeers();
}

async function clearUrgentNotice() {
  if (!confirm('Clear the active urgent notice from all target TVs?')) return;
  const res = await api('/api/v1/notices', { method: 'DELETE' });
  showMsg(res.ok ? 'Urgent notice cleared.' : (res.data.message || 'Clear failed.'), res.ok);
  document.getElementById('noticeDeliveries').textContent = res.ok ? formatDeliveries(res.data.deliveries) : '';
  if (res.ok) await loadNoticeAndPeers();
}

async function pushConfigToPeers() {
  const res = await api('/api/v1/peers/push', { method: 'POST' });
  const deliveries = (res.ok && Array.isArray(res.data.deliveries)) ? res.data.deliveries : [];
  const allOk = res.ok && deliveries.every(d => d.status === 'delivered');
  showMsg(
    res.ok
      ? (deliveries.length ? (allOk ? 'All linked TVs are now in sync.' : 'Sync finished with warnings — see details below.') : 'No other TVs linked yet.')
      : (res.data.message || 'Could not sync linked TVs.'),
    allOk
  );
  document.getElementById('pushDeliveries').textContent = res.ok ? (formatDeliveries(deliveries) || 'No other TVs linked yet.') : '';
  if (res.ok) await loadNoticeAndPeers();
}

function parseTvQrOrHost(raw) {
  const s = (raw || '').trim();
  const qrMatch = s.match(/^(?:https?:\/\/)?([^/:?#\s]+)(?::(\d{2,5}))?[^#]*#pair=(\d{6})/i);
  if (qrMatch) {
    return { host: qrMatch[1], port: parseInt(qrMatch[2], 10) || 8088, code: qrMatch[3] };
  }
  const hostPortMatch = s.match(/^(?:https?:\/\/)?([^/:?#\s]+)(?::(\d{2,5}))?/i);
  return {
    host: hostPortMatch ? hostPortMatch[1] : s,
    port: (hostPortMatch && hostPortMatch[2]) ? (parseInt(hostPortMatch[2], 10) || 8088) : 8088,
    code: ''
  };
}

async function joinPeerGroup() {
  const hostInput = document.getElementById('joinHostInput');
  const codeInput = document.getElementById('joinCodeInput');
  const parsed = parseTvQrOrHost(hostInput.value);
  const host = parsed.host;
  const code = (codeInput.value || parsed.code || '').replace(/\D+/g, '');
  if (!host || code.length !== 6) {
    showMsg('Enter the other TV IP address and the 6-digit code from its Pair Phone screen (or paste its QR link).', false);
    return;
  }
  showMsg('Linking and syncing TV…', true);
  const res = await api('/api/v1/peers/join', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ host, port: parsed.port || 8088, code })
  });
  showMsg(res.ok ? 'TV linked and synced!' : (res.data.message || 'Could not link TV.'), res.ok);
  if (res.ok) {
    hostInput.value = '';
    codeInput.value = '';
    if (Array.isArray(res.data.deliveries) && res.data.deliveries.length) {
      document.getElementById('pushDeliveries').textContent = formatDeliveries(res.data.deliveries);
    }
    await loadAll();
  }
}

async function acceptPeerKey(deviceId, label, expectedFingerprint) {
  const msg = 'Accept new identity key for "' + label + '"?\n\n' +
    'New Key Fingerprint: ' + (expectedFingerprint || '(unknown)') + '\n\n' +
    'Verify this matches Settings → Security & Remote on "' + label + '" before continuing. ' +
    'Note: you will also need to confirm this key change on any other linked TVs in the group.';
  if (!confirm(msg)) return;
  const res = await api('/api/v1/peers/accept-key', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ deviceId, expectedFingerprint })
  });
  showMsg(res.ok ? 'Accepted new key for ' + label + '.' : (res.data.message || 'Accept key failed.'), res.ok);
  if (res.ok) await loadNoticeAndPeers();
}

async function removePeerAndRotate(deviceId, label) {
  if (!confirm('Remove "' + label + '" from this TV group and rotate the group secret?')) return;
  const res = await api('/api/v1/peers/remove', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ deviceId })
  });
  showMsg(res.ok ? 'Removed TV and rotated group secret.' : (res.data.message || 'Remove failed.'), res.ok);
  const delEl = document.getElementById('pushDeliveries');
  if (delEl && res.ok && Array.isArray(res.data.deliveries) && res.data.deliveries.length) {
    const anyFailed = res.data.deliveries.some(d => d.status !== 'delivered');
    delEl.textContent = 'Key rotation: ' + formatDeliveries(res.data.deliveries) +
      (anyFailed ? ' — Unreachable TVs will be retried automatically, or re-join them manually.' : '');
  }
  if (res.ok) await loadNoticeAndPeers();
}

async function leavePeerGroup() {
  if (!confirm('Disconnect this TV from its TV group?')) return;
  const res = await api('/api/v1/peers/leave', { method: 'POST' });
  showMsg(res.ok ? 'This TV left the group.' : (res.data.message || 'Leave failed.'), res.ok);
  if (res.ok) await loadNoticeAndPeers();
}

function renderSchedDurChips() {
  const container = document.getElementById('schedDurChips');
  if (!container) return;
  const chipsList = (controllerMeta && Array.isArray(controllerMeta.scheduleDurationChips) && controllerMeta.scheduleDurationChips.length)
    ? controllerMeta.scheduleDurationChips
    : [30, 60, 90, 120];
  container.innerHTML = '';
  chipsList.forEach(val => {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'chip' + (currentSchedDur === val ? ' sel' : '');
    btn.dataset.durationSeconds = String(val);
    btn.textContent = val + 's';
    btn.addEventListener('click', () => { setSchedDur(val); });
    container.appendChild(btn);
  });
}
async function setSchedDur(sec) {
  currentSchedDur = sec;
  renderSchedDurChips();
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ scheduleDurationSeconds: sec })
  });
  showMsg(res.ok ? 'Schedule duration set to ' + sec + 's.' : (res.data.message || 'Save failed.'), res.ok);
}

function formatCycleDuration(totalSeconds) {
  const safe = Math.max(0, Math.round(totalSeconds || 0));
  const m = Math.floor(safe / 60);
  const s = safe % 60;
  if (m === 0) return s + 's';
  if (s === 0) return m + 'm';
  return m + 'm ' + s + 's';
}

function buildOrderedActiveRotation(slides, settings) {
  const candidates = [];
  (slides || []).filter(s => s.enabled).sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0)).forEach(s => {
    const dur = Math.max(1, Number(s.durationSeconds) || 15);
    candidates.push({
      slotKey: 'announcement:' + s.id,
      tag: s.type === 'IMAGE' ? 'IMG' : 'TXT',
      title: s.title || '(Untitled)',
      durationSeconds: dur,
      durationText: dur + 's'
    });
  });
  if (settings.islamicCalendarSlideEnabled) {
    const dur = Math.max(1, Number(settings.islamicCalendarSlideDurationSeconds) || 20);
    candidates.push({
      slotKey: 'builtin:ISLAMIC_CALENDAR',
      tag: 'CAL',
      title: 'Islamic Calendar',
      durationSeconds: dur,
      durationText: dur + 's'
    });
  }
  if (settings.quranVerseEnabled) {
    const qDur = (settings.quranVerseDurationSeconds || 0) <= 0 ? 25 : Math.min(90, Math.max(10, Number(settings.quranVerseDurationSeconds) || 25));
    candidates.push({
      slotKey: 'builtin:QURAN_VERSE',
      tag: 'QUR',
      title: 'Quran Verse',
      durationSeconds: qDur,
      durationText: qDur + 's'
    });
  }
  const customOrder = Array.isArray(settings.slideRotationOrder) ? settings.slideRotationOrder : [];
  if (customOrder.length) {
    const rank = new Map();
    customOrder.forEach((k, idx) => { if (!rank.has(k)) rank.set(k, idx); });
    candidates.sort((a, b) => {
      const ra = rank.has(a.slotKey) ? rank.get(a.slotKey) : Number.MAX_SAFE_INTEGER;
      const rb = rank.has(b.slotKey) ? rank.get(b.slotKey) : Number.MAX_SAFE_INTEGER;
      return ra - rb;
    });
  }
  return candidates;
}

const UP_SVG = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M18 15l-6-6-6 6"/></svg>';
const DOWN_SVG = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 9l6 6 6-6"/></svg>';
const MORE_SVG = '<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="5" cy="12" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="19" cy="12" r="2"/></svg>';

function renderRotationOrder(slides, settings) {
  const list = document.getElementById('rotationOrderList');
  const preview = document.getElementById('cyclePreview');
  if (!list) return;
  const schedDur = Math.max(10, Number(settings.scheduleDurationSeconds) || 60);
  const active = buildOrderedActiveRotation(slides, settings);

  let totalCycleSeconds = schedDur;
  if (active.length === 1) {
    totalCycleSeconds = schedDur + active[0].durationSeconds;
  } else if (active.length >= 2) {
    if (settings.returnToScheduleAfterEachSlide) {
      totalCycleSeconds = active.reduce((sum, item) => sum + schedDur + item.durationSeconds, 0);
    } else {
      totalCycleSeconds = schedDur + active.reduce((sum, item) => sum + item.durationSeconds, 0);
    }
  }
  const loopLabel = formatCycleDuration(totalCycleSeconds);
  const recMax = window.__recommendedMaxCycleSeconds || 180;
  const isLongCycle = totalCycleSeconds > recMax;
  const badge = document.getElementById('slideBudgetBadge');
  if (badge) {
    badge.textContent = active.length + ' active · ' + loopLabel + ' loop';
    badge.className = 'pill ' + (isLongCycle ? 'warn' : 'idle');
  }
  const warnEl = document.getElementById('longCycleWarning');
  if (warnEl) {
    warnEl.classList.toggle('hidden', !isLongCycle);
    warnEl.textContent = isLongCycle
      ? 'Long rotation (' + loopLabel + ') — worshipers may wait a while to see prayer times again. Consider shortening slide durations or pausing older slides.'
      : '';
  }

  if (preview) {
    const schedToken = 'Schedule (' + schedDur + 's)';
    const tokens = [];
    if (!active.length) {
      tokens.push(schedToken);
    } else if (settings.returnToScheduleAfterEachSlide && active.length >= 2) {
      active.forEach(item => {
        tokens.push(schedToken);
        tokens.push(item.title + ' (' + item.durationText + ')');
      });
    } else {
      tokens.push(schedToken);
      active.forEach(item => tokens.push(item.title + ' (' + item.durationText + ')'));
    }
    preview.textContent = 'Cycle: ' + tokens.join(' → ');
  }

  list.innerHTML = '';
  const slidesById = new Map((slides || []).map(s => [s.id, s]));
  const renderedAnnIds = new Set();

  // 1. Active slides in rotation order (announcements + built-ins)
  active.forEach((item, idx) => {
    const isBuiltIn = item.slotKey.startsWith('builtin:');
    const annId = isBuiltIn ? null : item.slotKey.slice('announcement:'.length);
    const slideObj = annId ? slidesById.get(annId) : null;
    if (annId) renderedAnnIds.add(annId);

    const row = document.createElement('div');
    row.className = 'inset-row';

    if (active.length >= 2) {
      const orderPair = document.createElement('div');
      orderPair.className = 'order-pair';
      const upBtn = document.createElement('button');
      upBtn.type = 'button';
      upBtn.className = 'order-mini';
      upBtn.setAttribute('aria-label', 'Move up');
      upBtn.innerHTML = UP_SVG;
      upBtn.disabled = idx === 0;
      upBtn.onclick = () => moveRotationSlide(item.slotKey, -1);

      const downBtn = document.createElement('button');
      downBtn.type = 'button';
      downBtn.className = 'order-mini';
      downBtn.setAttribute('aria-label', 'Move down');
      downBtn.innerHTML = DOWN_SVG;
      downBtn.disabled = idx === active.length - 1;
      downBtn.onclick = () => moveRotationSlide(item.slotKey, +1);

      orderPair.appendChild(upBtn);
      orderPair.appendChild(downBtn);
      row.appendChild(orderPair);
    }

    const main = document.createElement('div');
    main.className = 'row-main';
    const titleEl = document.createElement('div');
    titleEl.className = 'row-title';
    titleEl.textContent = item.title;
    const metaEl = document.createElement('div');
    metaEl.className = 'row-meta';
    const typeLabel = isBuiltIn ? 'Built-in' : (slideObj && slideObj.type === 'IMAGE' ? 'Image' : (slideObj && slideObj.type === 'TEMPLATE' ? 'Template' : 'Text'));
    metaEl.textContent = typeLabel + ' · ' + item.durationText;
    main.appendChild(titleEl);
    main.appendChild(metaEl);

    const actions = document.createElement('div');
    actions.className = 'row-actions';

    const hit = document.createElement('span');
    hit.className = 'switch-hit';
    const sw = document.createElement('button');
    sw.type = 'button';
    sw.className = 'switch-btn';
    sw.setAttribute('role', 'switch');
    sw.setAttribute('aria-checked', 'true');
    sw.setAttribute('aria-label', 'Toggle ' + item.title);
    sw.onclick = () => {
      if (isBuiltIn) toggleBuiltInSlot(item.slotKey, false);
      else if (slideObj) toggleSlide(slideObj);
    };
    hit.appendChild(sw);
    actions.appendChild(hit);

    const moreBtn = document.createElement('button');
    moreBtn.type = 'button';
    moreBtn.className = 'btn-icon more-icon';
    moreBtn.setAttribute('aria-label', 'Slide options for ' + item.title);
    moreBtn.innerHTML = MORE_SVG;
    moreBtn.onclick = () => {
      if (isBuiltIn) openBuiltInMenu(item.slotKey);
      else if (slideObj) openSlideMenu(slideObj);
    };
    actions.appendChild(moreBtn);

    row.appendChild(main);
    row.appendChild(actions);
    list.appendChild(row);
  });

  // 2. Disabled announcement slides (always visible so admin can re-enable, edit, or delete)
  (slides || []).filter(s => !renderedAnnIds.has(s.id)).forEach(s => {
    const row = document.createElement('div');
    row.className = 'inset-row';

    const main = document.createElement('div');
    main.className = 'row-main';
    const titleEl = document.createElement('div');
    titleEl.className = 'row-title';
    titleEl.textContent = s.title || '(Untitled)';
    const metaEl = document.createElement('div');
    metaEl.className = 'row-meta';
    metaEl.textContent = (s.type === 'IMAGE' ? 'Image' : (s.type === 'TEMPLATE' ? 'Template' : 'Text')) + ' · ' + (s.durationSeconds || 15) + 's · OFF';
    main.appendChild(titleEl);
    main.appendChild(metaEl);

    const actions = document.createElement('div');
    actions.className = 'row-actions';

    const hit = document.createElement('span');
    hit.className = 'switch-hit';
    const sw = document.createElement('button');
    sw.type = 'button';
    sw.className = 'switch-btn';
    sw.setAttribute('role', 'switch');
    sw.setAttribute('aria-checked', s.enabled ? 'true' : 'false');
    sw.setAttribute('aria-label', 'Enable ' + (s.title || 'slide'));
    sw.onclick = () => {
      if (!s.enabled && active.length >= 6) {
        showMsg('All 6 rotation slots are active. Disable another slide first.', false);
        return;
      }
      toggleSlide(s);
    };
    hit.appendChild(sw);
    actions.appendChild(hit);

    const moreBtn = document.createElement('button');
    moreBtn.type = 'button';
    moreBtn.className = 'btn-icon more-icon';
    moreBtn.setAttribute('aria-label', 'Slide options');
    moreBtn.innerHTML = MORE_SVG;
    moreBtn.onclick = () => openSlideMenu(s);
    actions.appendChild(moreBtn);

    row.appendChild(main);
    row.appendChild(actions);
    list.appendChild(row);
  });

  // 3. Disabled built-in slides (Islamic Calendar & Quran Verse) with consistent switch + ⋯ button
  const activeSlotKeys = new Set(active.map(i => i.slotKey));
  const disabledBuiltIns = [
    {
      slotKey: 'builtin:ISLAMIC_CALENDAR',
      title: 'Islamic Calendar',
      durText: (settings.islamicCalendarSlideDurationSeconds || 20) + 's'
    },
    {
      slotKey: 'builtin:QURAN_VERSE',
      title: 'Quran Verse',
      durText: ((settings.quranVerseDurationSeconds || 0) <= 0 ? 25 : settings.quranVerseDurationSeconds) + 's'
    }
  ].filter(b => !activeSlotKeys.has(b.slotKey));

  disabledBuiltIns.forEach(b => {
    const row = document.createElement('div');
    row.className = 'inset-row';

    const main = document.createElement('div');
    main.className = 'row-main';
    const titleEl = document.createElement('div');
    titleEl.className = 'row-title';
    titleEl.textContent = b.title;
    const metaEl = document.createElement('div');
    metaEl.className = 'row-meta';
    metaEl.textContent = 'Built-in · ' + b.durText + ' · OFF';
    main.appendChild(titleEl);
    main.appendChild(metaEl);

    const actions = document.createElement('div');
    actions.className = 'row-actions';

    const hit = document.createElement('span');
    hit.className = 'switch-hit';
    const sw = document.createElement('button');
    sw.type = 'button';
    sw.className = 'switch-btn';
    sw.setAttribute('role', 'switch');
    sw.setAttribute('aria-checked', 'false');
    sw.setAttribute('aria-label', 'Enable ' + b.title);
    sw.onclick = () => toggleBuiltInSlot(b.slotKey, true);
    hit.appendChild(sw);
    actions.appendChild(hit);

    const moreBtn = document.createElement('button');
    moreBtn.type = 'button';
    moreBtn.className = 'btn-icon more-icon';
    moreBtn.setAttribute('aria-label', 'Options for ' + b.title);
    moreBtn.innerHTML = MORE_SVG;
    moreBtn.onclick = () => openBuiltInMenu(b.slotKey);
    actions.appendChild(moreBtn);

    row.appendChild(main);
    row.appendChild(actions);
    list.appendChild(row);
  });
}

async function toggleBuiltInSlot(slotKey, nextEnabled) {
  const active = buildOrderedActiveRotation(cachedSlides, window.__cachedSettings || {});
  if (nextEnabled && active.length >= 6) {
    showMsg('All 6 rotation slots are active. Disable another slide first.', false);
    return;
  }
  const payload = slotKey === 'builtin:ISLAMIC_CALENDAR'
    ? { islamicCalendarSlideEnabled: nextEnabled }
    : { quranVerseEnabled: nextEnabled };
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  });
  showMsg(res.ok ? 'Built-in slide updated.' : (res.data.message || 'Update failed.'), res.ok);
  if (res.ok) await loadAll();
}

async function onReturnToScheduleChange() {
  const enabled = document.getElementById('returnToScheduleSelect').value === 'true';
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ returnToScheduleAfterEachSlide: enabled })
  });
  showMsg(res.ok ? 'Rotation mode updated.' : (res.data.message || 'Update failed.'), res.ok);
  if (res.ok) await loadAll();
}

async function moveRotationSlide(slotKey, delta) {
  const active = buildOrderedActiveRotation(cachedSlides, window.__cachedSettings || {});
  const keys = active.map(i => i.slotKey);
  const from = keys.indexOf(slotKey);
  if (from < 0) return;
  const to = Math.max(0, Math.min(keys.length - 1, from + delta));
  if (from === to) return;
  const [moved] = keys.splice(from, 1);
  keys.splice(to, 0, moved);
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ slideRotationOrder: keys })
  });
  showMsg(res.ok ? 'Slide order updated.' : (res.data.message || 'Reorder failed.'), res.ok);
  if (res.ok) await loadAll();
}

function renderSlides(slides) {
  // Unified list is rendered by renderRotationOrder; keep #slidesList cleared so nothing duplicates.
  const list = document.getElementById('slidesList');
  if (list) list.innerHTML = '';
}

let slideTemplates = [];
let activeTplId = '';
let activeTplData = { fields: {}, rows: {} };

function resolveLocalized(lt) {
  if (!lt) return '';
  if (typeof lt === 'string') return lt;
  return (getControllerLang() === 'id' && lt.id) ? lt.id : (lt.en || '');
}

function cloneDefaultTplData(tpl) {
  const def = tpl && tpl.defaultData ? tpl.defaultData : { fields: {}, rows: {} };
  const fields = Object.assign({}, def.fields || {});
  const rows = {};
  Object.keys(def.rows || {}).forEach(k => {
    rows[k] = (def.rows[k] || []).map(r => Object.assign({}, r));
  });
  return { fields, rows };
}

function populateTemplateSelect() {
  const sel = document.getElementById('tplSelect');
  if (!sel) return;
  sel.innerHTML = '';
  slideTemplates.forEach(t => {
    const opt = document.createElement('option');
    opt.value = t.id;
    opt.textContent = resolveLocalized(t.name) || t.id;
    sel.appendChild(opt);
  });
  if (activeTplId && slideTemplates.some(t => t.id === activeTplId)) {
    sel.value = activeTplId;
  } else if (slideTemplates.length) {
    activeTplId = slideTemplates[0].id;
    sel.value = activeTplId;
  }
}

function findTemplate(id) {
  return slideTemplates.find(t => t.id === id) || null;
}

function onTemplateSelectChange() {
  const sel = document.getElementById('tplSelect');
  const tpl = sel ? findTemplate(sel.value) : null;
  if (!tpl) return;
  activeTplId = tpl.id;
  activeTplData = cloneDefaultTplData(tpl);
  const durEl = document.getElementById('tplSlideDuration');
  const allowedDurs = (controllerMeta && Array.isArray(controllerMeta.slideDurations))
    ? controllerMeta.slideDurations.map(o => parseInt(o.value, 10))
    : [10, 15, 20, 30, 45, 60];
  if (durEl && allowedDurs.includes(tpl.defaultDurationSeconds)) {
    durEl.value = String(tpl.defaultDurationSeconds);
  }
  renderTemplateForm(tpl, activeTplData);
}

function renderTemplateForm(tpl, data) {
  const descEl = document.getElementById('tplDescription');
  const container = document.getElementById('tplFieldsContainer');
  if (!container) return;
  if (descEl) descEl.textContent = tpl ? resolveLocalized(tpl.description) : '';
  container.innerHTML = '';
  if (!tpl || !Array.isArray(tpl.fields)) return;

  tpl.fields.forEach(field => {
    const fieldType = field.type;
    const labelText = resolveLocalized(field.label) || field.key;

    if (fieldType === 'text' || fieldType === 'qr') {
      const wrap = document.createElement('div');
      wrap.className = 'tpl-field';
      const lbl = document.createElement('label');
      lbl.textContent = labelText;
      const input = field.multiline ? document.createElement('textarea') : document.createElement('input');
      if (!field.multiline) input.type = 'text';
      if (field.maxLength) input.maxLength = field.maxLength;
      if (field.placeholder) input.placeholder = resolveLocalized(field.placeholder);
      input.value = data.fields[field.key] != null ? data.fields[field.key] : (field.defaultValue || '');
      input.oninput = (e) => { data.fields[field.key] = e.target.value; };
      wrap.appendChild(lbl);
      wrap.appendChild(input);
      container.appendChild(wrap);
      return;
    }

    if (fieldType === 'toggle') {
      const wrap = document.createElement('div');
      wrap.className = 'tpl-field tpl-field-toggle';
      const main = document.createElement('div');
      const lbl = document.createElement('label');
      lbl.textContent = labelText;
      main.appendChild(lbl);
      const desc = resolveLocalized(field.description);
      if (desc) {
        const meta = document.createElement('div');
        meta.className = 'row-meta';
        meta.textContent = desc;
        main.appendChild(meta);
      }
      const checked = String(data.fields[field.key] != null ? data.fields[field.key] : field.defaultValue).toLowerCase() === 'true';
      const sw = document.createElement('button');
      sw.type = 'button';
      sw.className = 'switch-btn';
      sw.setAttribute('role', 'switch');
      sw.setAttribute('aria-checked', String(checked));
      sw.setAttribute('aria-label', labelText);
      sw.onclick = () => {
        const next = sw.getAttribute('aria-checked') !== 'true';
        data.fields[field.key] = String(next);
        sw.setAttribute('aria-checked', String(next));
      };
      wrap.appendChild(main);
      wrap.appendChild(sw);
      container.appendChild(wrap);
      return;
    }

    if (fieldType === 'choice') {
      const wrap = document.createElement('div');
      wrap.className = 'tpl-field';
      const lbl = document.createElement('label');
      lbl.textContent = labelText;
      const sel = document.createElement('select');
      (field.options || []).forEach(o => {
        const opt = document.createElement('option');
        opt.value = o.value;
        opt.textContent = resolveLocalized(o.label) || o.value;
        sel.appendChild(opt);
      });
      sel.value = data.fields[field.key] != null ? data.fields[field.key] : (field.defaultValue || '');
      sel.onchange = (e) => { data.fields[field.key] = e.target.value; };
      wrap.appendChild(lbl);
      wrap.appendChild(sel);
      container.appendChild(wrap);
      return;
    }

    if (fieldType === 'row_list') {
      const wrap = document.createElement('div');
      wrap.className = 'tpl-field';
      const rows = Array.isArray(data.rows[field.key]) ? data.rows[field.key] : [];
      data.rows[field.key] = rows;
      const minRows = field.minRows || 1;
      const maxRows = field.maxRows || 8;

      const header = document.createElement('div');
      header.className = 'tpl-row-header';
      const lbl = document.createElement('label');
      lbl.textContent = labelText + ' (' + rows.length + '/' + maxRows + ')';
      const addBtn = document.createElement('button');
      addBtn.type = 'button';
      addBtn.className = 'sm secondary';
      addBtn.textContent = '+ Add row';
      addBtn.disabled = rows.length >= maxRows;
      addBtn.onclick = () => {
        if (rows.length >= maxRows) return;
        const blank = {};
        (field.columns || []).forEach(col => { blank[col.key] = col.defaultValue || ''; });
        rows.push(blank);
        renderTemplateForm(tpl, data);
      };
      header.appendChild(lbl);
      header.appendChild(addBtn);
      wrap.appendChild(header);

      rows.forEach((rowObj, rIdx) => {
        const card = document.createElement('div');
        card.className = 'tpl-row-card';
        const rHead = document.createElement('div');
        rHead.className = 'tpl-row-head';
        const rTitle = document.createElement('span');
        rTitle.className = 'tpl-row-title';
        rTitle.textContent = 'Row ' + (rIdx + 1);
        const rActions = document.createElement('div');
        rActions.className = 'tpl-row-actions';

        if (rows.length > 1) {
          const up = document.createElement('button');
          up.type = 'button';
          up.className = 'order-mini';
          up.setAttribute('aria-label', 'Move row up');
          up.innerHTML = UP_SVG;
          up.disabled = rIdx === 0;
          up.onclick = () => {
            if (rIdx === 0) return;
            const moved = rows.splice(rIdx, 1)[0];
            rows.splice(rIdx - 1, 0, moved);
            renderTemplateForm(tpl, data);
          };
          const dn = document.createElement('button');
          dn.type = 'button';
          dn.className = 'order-mini';
          dn.setAttribute('aria-label', 'Move row down');
          dn.innerHTML = DOWN_SVG;
          dn.disabled = rIdx === rows.length - 1;
          dn.onclick = () => {
            if (rIdx >= rows.length - 1) return;
            const moved = rows.splice(rIdx, 1)[0];
            rows.splice(rIdx + 1, 0, moved);
            renderTemplateForm(tpl, data);
          };
          rActions.appendChild(up);
          rActions.appendChild(dn);
        }

        const del = document.createElement('button');
        del.type = 'button';
        del.className = 'row-del-btn';
        del.innerHTML = TRASH_SVG;
        del.title = 'Delete row';
        del.disabled = rows.length <= minRows;
        del.onclick = () => {
          if (rows.length <= minRows) return;
          rows.splice(rIdx, 1);
          renderTemplateForm(tpl, data);
        };
        rActions.appendChild(del);
        rHead.appendChild(rTitle);
        rHead.appendChild(rActions);
        card.appendChild(rHead);

        (field.columns || []).forEach(col => {
          const colWrap = document.createElement('div');
          colWrap.className = 'tpl-col-field';
          const cLbl = document.createElement('label');
          cLbl.textContent = resolveLocalized(col.label) || col.key;
          colWrap.appendChild(cLbl);

          if (col.kind === 'CHOICE') {
            const sel = document.createElement('select');
            (col.options || []).forEach(o => {
              const opt = document.createElement('option');
              opt.value = o.value;
              opt.textContent = resolveLocalized(o.label) || o.value;
              sel.appendChild(opt);
            });
            sel.value = rowObj[col.key] != null ? rowObj[col.key] : (col.defaultValue || '');
            sel.onchange = (e) => { rowObj[col.key] = e.target.value; };
            colWrap.appendChild(sel);
          } else if (col.kind === 'TOGGLE') {
            const checked = String(rowObj[col.key] != null ? rowObj[col.key] : col.defaultValue).toLowerCase() === 'true';
            const sw = document.createElement('button');
            sw.type = 'button';
            sw.className = 'switch-btn';
            sw.setAttribute('role', 'switch');
            sw.setAttribute('aria-checked', String(checked));
            sw.setAttribute('aria-label', resolveLocalized(col.label) || col.key);
            sw.onclick = () => {
              const next = sw.getAttribute('aria-checked') !== 'true';
              rowObj[col.key] = String(next);
              sw.setAttribute('aria-checked', String(next));
            };
            colWrap.appendChild(sw);
          } else {
            const inp = document.createElement('input');
            inp.type = 'text';
            if (col.maxLength) inp.maxLength = col.maxLength;
            if (col.placeholder) inp.placeholder = resolveLocalized(col.placeholder);
            inp.value = rowObj[col.key] != null ? rowObj[col.key] : (col.defaultValue || '');
            inp.oninput = (e) => { rowObj[col.key] = e.target.value; };
            colWrap.appendChild(inp);
          }
          card.appendChild(colWrap);
        });

        wrap.appendChild(card);
      });
      container.appendChild(wrap);
    }
  });
}

async function saveTemplateSlide() {
  const editId = document.getElementById('editingTplSlideId').value;
  const sel = document.getElementById('tplSelect');
  const templateId = activeTplId || (sel ? sel.value : '');
  const durationSeconds = parseInt(document.getElementById('tplSlideDuration').value, 10) || 20;
  if (!templateId) {
    showMsg('Select a template first.', false);
    return;
  }
  if (editId) {
    await patchSlide(editId, { templateData: activeTplData, durationSeconds });
    cancelEditSlide();
    return;
  }
  const res = await api('/api/v1/slides/template', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ templateId, templateData: activeTplData, durationSeconds })
  });
  showMsg(res.ok ? 'Template slide added.' : (res.data.message || 'Failed to add slide.'), res.ok);
  if (res.ok) { cancelEditSlide(); await loadAll(); }
}

function setSlideSheetMode(mode) {
  const isImg = mode === 'image';
  const isTpl = mode === 'template';
  document.getElementById('textSlideForm').classList.toggle('hidden', isImg || isTpl);
  document.getElementById('imageSlideForm').classList.toggle('hidden', !isImg);
  const tplForm = document.getElementById('templateSlideForm');
  if (tplForm) tplForm.classList.toggle('hidden', !isTpl);
  const textBtn = document.getElementById('sheetModeTextBtn');
  const imgBtn = document.getElementById('sheetModeImageBtn');
  const tplBtn = document.getElementById('sheetModeTemplateBtn');
  if (textBtn) {
    textBtn.classList.toggle('sel', !isImg && !isTpl);
    textBtn.setAttribute('aria-selected', String(!isImg && !isTpl));
  }
  imgBtn.classList.toggle('sel', isImg);
  if (tplBtn) tplBtn.classList.toggle('sel', isTpl);
  imgBtn.setAttribute('aria-selected', String(isImg));
  if (tplBtn) tplBtn.setAttribute('aria-selected', String(isTpl));
  if (isTpl && !document.getElementById('editingTplSlideId').value && slideTemplates.length) {
    populateTemplateSelect();
    const tpl = findTemplate(activeTplId) || slideTemplates[0];
    if (tpl) {
      activeTplId = tpl.id;
      if (!Object.keys(activeTplData.fields || {}).length && !Object.keys(activeTplData.rows || {}).length) {
        activeTplData = cloneDefaultTplData(tpl);
      }
      renderTemplateForm(tpl, activeTplData);
    }
  }
}

let lastSheetOpener = null;
function getFocusableIn(container) {
  return Array.from(
    container.querySelectorAll('button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])')
  ).filter(el => el.offsetParent !== null);
}
function showSheetBackdrop(backdropId) {
  lastSheetOpener = document.activeElement instanceof HTMLElement ? document.activeElement : null;
  const backdrop = document.getElementById(backdropId);
  if (!backdrop) return;
  backdrop.classList.remove('hidden');
  const sheet = backdrop.querySelector('.sheet') || backdrop;
  const focusables = getFocusableIn(sheet);
  if (focusables.length) focusables[0].focus();
}
function hideSheetBackdrop(backdropId) {
  const backdrop = document.getElementById(backdropId);
  if (!backdrop || backdrop.classList.contains('hidden')) return;
  backdrop.classList.add('hidden');
  if (lastSheetOpener && document.contains(lastSheetOpener)) {
    lastSheetOpener.focus();
  }
  lastSheetOpener = null;
}

function openAddSlideSheet(mode) {
  cancelEditSlide();
  document.getElementById('editingImgSlideId').value = '';
  document.getElementById('imgSlideTitle').value = '';
  document.getElementById('imgSlideDuration').value = '15';
  document.getElementById('slideImageFile').value = '';
  document.getElementById('slideImageFileWrap').classList.remove('hidden');
  const imgLbl = document.getElementById('slideImageFileLabel');
  if (imgLbl) imgLbl.textContent = 'Image file (JPG/PNG/WebP)';
  document.getElementById('saveImgSlideBtn').textContent = 'Upload image slide';
  document.getElementById('slideSheetModeToggle').classList.remove('hidden');
  document.getElementById('textFormHeading').textContent = 'Add slide';
  setSlideSheetMode(mode === 'image' ? 'image' : (slideTemplates.length > 0 ? 'template' : 'image'));
  showSheetBackdrop('slideSheetBackdrop');
}

function closeSlideSheet() {
  hideSheetBackdrop('slideSheetBackdrop');
}

function openSlideMenu(slideObj) {
  menuSlideTarget = slideObj;
  const titleEl = document.getElementById('slideMenuTitle');
  if (titleEl) titleEl.textContent = slideObj.title || '(Untitled)';
  document.getElementById('announcementMenuBody').classList.remove('hidden');
  document.getElementById('builtInMenuBody').classList.add('hidden');
  showSheetBackdrop('slideMenuBackdrop');
}

function renderIslamicEvents() {
  const container = document.getElementById('islamicEventsList');
  if (!container) return;
  container.innerHTML = '';
  ISLAMIC_EVENTS.forEach(ev => {
    const row = document.createElement('div');
    row.className = 'inset-row';
    const main = document.createElement('div');
    main.className = 'row-main';
    const title = document.createElement('div');
    title.className = 'row-title';
    title.textContent = ev.label;
    const meta = document.createElement('div');
    meta.className = 'row-meta';
    meta.textContent = ev.sub;
    main.appendChild(title);
    main.appendChild(meta);

    const hit = document.createElement('span');
    hit.className = 'switch-hit';
    const sw = document.createElement('button');
    sw.type = 'button';
    sw.className = 'switch-btn';
    sw.setAttribute('role', 'switch');
    const isOn = enabledIslamicEvents.has(ev.id);
    sw.setAttribute('aria-checked', isOn ? 'true' : 'false');
    sw.setAttribute('aria-label', ev.label);
    sw.onclick = () => {
      if (enabledIslamicEvents.has(ev.id)) enabledIslamicEvents.delete(ev.id);
      else enabledIslamicEvents.add(ev.id);
      sw.setAttribute('aria-checked', enabledIslamicEvents.has(ev.id) ? 'true' : 'false');
    };
    hit.appendChild(sw);

    row.appendChild(main);
    row.appendChild(hit);
    container.appendChild(row);
  });
}

function openBuiltInMenu(slotKey) {
  menuSlideTarget = null;
  const isCal = slotKey === 'builtin:ISLAMIC_CALENDAR';
  const titleEl = document.getElementById('slideMenuTitle');
  if (titleEl) titleEl.textContent = isCal ? 'Islamic Calendar' : 'Quran Verse';
  document.getElementById('announcementMenuBody').classList.add('hidden');
  document.getElementById('builtInMenuBody').classList.remove('hidden');
  document.getElementById('calOptionsGroup').classList.toggle('hidden', !isCal);
  document.getElementById('quranOptionsGroup').classList.toggle('hidden', isCal);
  if (isCal) renderIslamicEvents();
  syncAllSwitches();
  showSheetBackdrop('slideMenuBackdrop');
}

function closeSlideMenu() {
  menuSlideTarget = null;
  hideSheetBackdrop('slideMenuBackdrop');
}

let textRows = [{ text: '', align: 'CENTER', fontSize: 'MEDIUM' }];

const ALIGN_CYCLE = ['LEFT', 'CENTER', 'RIGHT'];
const ALIGN_ICON = {
  LEFT: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 5h18v2H3V5zm0 4h12v2H3V9zm0 4h18v2H3v-2zm0 4h12v2H3v-2z"/></svg>',
  CENTER: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 5h18v2H3V5zm3 4h12v2H6V9zm-3 4h18v2H3v-2zm3 4h12v2H6v-2z"/></svg>',
  RIGHT: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 5h18v2H3V5zm6 4h12v2H9V9zm-6 4h18v2H3v-2zm6 4h12v2H9v-2z"/></svg>'
};
const ALIGN_INPUT_CLASS = { LEFT: 'align-left', CENTER: 'align-center', RIGHT: 'align-right' };
const ALIGN_TITLE = { LEFT: 'Align: Left (tap to cycle)', CENTER: 'Align: Center (tap to cycle)', RIGHT: 'Align: Right (tap to cycle)' };
const SIZE_CYCLE = ['SMALL', 'MEDIUM', 'LARGE'];
const SIZE_CLASS = { SMALL: 'row-sz-sm', MEDIUM: 'row-sz-md', LARGE: 'row-sz-lg' };
const SIZE_TITLE = { SMALL: 'Size: Small (tap to cycle)', MEDIUM: 'Size: Medium (tap to cycle)', LARGE: 'Size: Large (tap to cycle)' };
const TRASH_SVG = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 7h12v13a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V7zm3 3v8h2v-8H9zm4 0v8h2v-8h-2zM9 4l1-1h4l1 1h4v2H5V4h4z"/></svg>';

function rowWeight(row) {
  if (!/^\s*qrc:/i.test(row.text || '')) return 1;
  const sz = row.fontSize || 'MEDIUM';
  if (sz === 'SMALL') return 3;
  if (sz === 'LARGE') return 5;
  return 4;
}
function usedTextRows() {
  return textRows.reduce((acc, r) => acc + rowWeight(r), 0);
}
function updateTextRowToolbar() {
  const used = usedTextRows();
  const rem = Math.max(0, 10 - used);
  const lastBlank = textRows.length > 0 && !(textRows[textRows.length - 1].text || '').trim();
  const lbl = document.getElementById('textRowsLabel');
  if (lbl) lbl.textContent = 'Message (' + used + ' out of 10 rows)';
  const rowBtn = document.querySelector('[data-action="addTextRow"]');
  const bulBtn = document.querySelector('[data-action="addBulletRow"]');
  const numBtn = document.querySelector('[data-action="addNumberedRow"]');
  const qrBtn = document.querySelector('[data-action="addQrRow"]');
  if (rowBtn) rowBtn.disabled = rem < 1;
  if (bulBtn) bulBtn.disabled = rem < 1 && !lastBlank;
  if (numBtn) numBtn.disabled = rem < 1 && !lastBlank;
  if (qrBtn) qrBtn.disabled = (rem + (lastBlank ? 1 : 0)) < 3;
}

function renderTextRows() {
  updateTextRowToolbar();
  const c = document.getElementById('textRowsContainer');
  if (!c) return;
  c.innerHTML = '';
  textRows.forEach((row, idx) => {
    const wrap = document.createElement('div');
    wrap.className = 'text-row-grid';

    const alignVal = ALIGN_CYCLE.includes(row.align) ? row.align : 'CENTER';
    const isQr = /^\s*qrc:/i.test(row.text || '');
    const inp = document.createElement('input');
    inp.type = 'text';
    inp.maxLength = 240;
    inp.className = 'text-row-input ' + ALIGN_INPUT_CLASS[alignVal] + (isQr ? ' qr-row-input' : '');
    inp.placeholder = isQr ? 'qrc:https://...' : ('Row ' + (idx + 1) + ' (or qrc:URL)...');
    inp.value = row.text;
    inp.oninput = (e) => {
      textRows[idx].text = e.target.value;
      const nowQr = /^\s*qrc:/i.test(e.target.value || '');
      inp.classList.toggle('qr-row-input', nowQr);
      updateTextRowToolbar();
    };

    const alignBtn = document.createElement('button');
    alignBtn.type = 'button';
    alignBtn.className = 'row-toggle-btn';
    alignBtn.innerHTML = ALIGN_ICON[alignVal];
    alignBtn.title = ALIGN_TITLE[alignVal];
    alignBtn.onclick = () => {
      const next = ALIGN_CYCLE[(ALIGN_CYCLE.indexOf(alignVal) + 1) % ALIGN_CYCLE.length];
      textRows[idx].align = next;
      renderTextRows();
    };

    const sizeVal = SIZE_CYCLE.includes(row.fontSize) ? row.fontSize : 'MEDIUM';
    const sizeBtn = document.createElement('button');
    sizeBtn.type = 'button';
    sizeBtn.className = 'row-toggle-btn ' + SIZE_CLASS[sizeVal];
    sizeBtn.textContent = 'Aa';
    sizeBtn.title = SIZE_TITLE[sizeVal];
    sizeBtn.onclick = () => {
      const rem = Math.max(0, 10 - usedTextRows());
      const curW = rowWeight(textRows[idx]);
      let chosen = sizeVal;
      for (let step = 1; step <= SIZE_CYCLE.length; step++) {
        const cand = SIZE_CYCLE[(SIZE_CYCLE.indexOf(sizeVal) + step) % SIZE_CYCLE.length];
        const candW = isQr ? (cand === 'SMALL' ? 3 : cand === 'LARGE' ? 5 : 4) : 1;
        if (candW - curW <= rem) { chosen = cand; break; }
      }
      textRows[idx].fontSize = chosen;
      renderTextRows();
    };

    const del = document.createElement('button');
    del.type = 'button';
    del.className = 'row-del-btn';
    del.innerHTML = TRASH_SVG;
    del.title = 'Delete row';
    del.disabled = textRows.length <= 1;
    del.onclick = () => {
      if (textRows.length > 1) { textRows.splice(idx, 1); renderTextRows(); }
    };

    wrap.appendChild(inp);
    wrap.appendChild(alignBtn);
    wrap.appendChild(sizeBtn);
    wrap.appendChild(del);
    c.appendChild(wrap);
  });
}

function addTextRow(prefix, align) {
  const targetAlign = align || (textRows.length ? textRows[textRows.length - 1].align : 'CENTER');
  const isQr = /^\s*qrc:/i.test(prefix || '');
  const rem = Math.max(0, 10 - usedTextRows());
  const lastBlank = textRows.length > 0 && !(textRows[textRows.length - 1].text || '').trim();
  const avail = rem + (lastBlank ? 1 : 0);
  if (isQr) {
    if (avail < 3) return;
    const qrSize = avail >= 4 ? 'MEDIUM' : 'SMALL';
    if (lastBlank) {
      textRows[textRows.length - 1] = { text: prefix, align: targetAlign, fontSize: qrSize };
    } else {
      textRows.push({ text: prefix, align: targetAlign, fontSize: qrSize });
    }
    renderTextRows();
    return;
  }
  if (prefix && lastBlank) {
    textRows[textRows.length - 1] = { text: prefix, align: targetAlign, fontSize: textRows[textRows.length - 1].fontSize || 'MEDIUM' };
    renderTextRows();
    return;
  }
  if (rem < 1) return;
  textRows.push({ text: prefix || '', align: targetAlign, fontSize: 'MEDIUM' });
  renderTextRows();
}

function addNumberedRow() {
  let maxN = 0;
  textRows.forEach(r => {
    const m = r.text.match(/^\s*(\d+)\./);
    if (m) maxN = Math.max(maxN, parseInt(m[1], 10));
  });
  addTextRow((maxN + 1) + '. ', 'LEFT');
}

function startEditSlide(s) {
  document.getElementById('slideSheetModeToggle').classList.add('hidden');
  if (s.type === 'IMAGE') {
    document.getElementById('editingSlideId').value = '';
    document.getElementById('editingImgSlideId').value = s.id;
    document.getElementById('textFormHeading').textContent = 'Edit image slide';
    document.getElementById('imgSlideTitle').value = s.title || 'Poster';
    document.getElementById('imgSlideDuration').value = String([10,15,20,30,45,60].includes(s.durationSeconds) ? s.durationSeconds : 15);
    document.getElementById('slideImageFile').value = '';
    document.getElementById('slideImageFileWrap').classList.remove('hidden');
    const imgLbl = document.getElementById('slideImageFileLabel');
    if (imgLbl) imgLbl.textContent = 'Replace image (optional, JPG/PNG/WebP)';
    document.getElementById('saveImgSlideBtn').textContent = 'Save changes';
    setSlideSheetMode('image');
    showSheetBackdrop('slideSheetBackdrop');
    return;
  }
  if (s.type === 'TEMPLATE') {
    const tpl = findTemplate(s.templateId);
    if (tpl) {
      document.getElementById('editingSlideId').value = '';
      document.getElementById('editingImgSlideId').value = '';
      document.getElementById('editingTplSlideId').value = s.id;
      document.getElementById('textFormHeading').textContent = 'Edit template slide';
      const sel = document.getElementById('tplSelect');
      populateTemplateSelect();
      if (sel) { sel.value = tpl.id; sel.disabled = true; }
      activeTplId = tpl.id;
      const incoming = s.templateData || {};
      activeTplData = {
        fields: Object.assign({}, (tpl.defaultData && tpl.defaultData.fields) || {}, incoming.fields || {}),
        rows: {}
      };
      const baseRows = (tpl.defaultData && tpl.defaultData.rows) || {};
      Object.keys(baseRows).forEach(k => {
        const src = (incoming.rows && Array.isArray(incoming.rows[k])) ? incoming.rows[k] : baseRows[k];
        activeTplData.rows[k] = src.map(r => Object.assign({}, r));
      });
      Object.keys(incoming.rows || {}).forEach(k => {
        if (!activeTplData.rows[k] && Array.isArray(incoming.rows[k])) {
          activeTplData.rows[k] = incoming.rows[k].map(r => Object.assign({}, r));
        }
      });
      renderTemplateForm(tpl, activeTplData);
      document.getElementById('tplSlideDuration').value = String([10,15,20,30,45,60].includes(s.durationSeconds) ? s.durationSeconds : tpl.defaultDurationSeconds || 20);
      document.getElementById('saveTplSlideBtn').textContent = 'Save changes';
      document.getElementById('cancelTplEditBtn').classList.remove('hidden');
      setSlideSheetMode('template');
      showSheetBackdrop('slideSheetBackdrop');
      return;
    }
  }
  document.getElementById('editingImgSlideId').value = '';
  document.getElementById('editingTplSlideId').value = '';
  document.getElementById('editingSlideId').value = s.id;
  document.getElementById('textFormHeading').textContent = 'Edit text slide';
  document.getElementById('saveTextSlideBtn').textContent = 'Save changes';
  document.getElementById('cancelEditBtn').classList.remove('hidden');
  document.getElementById('slideTitle').value = s.title || '';
  if (Array.isArray(s.lines) && s.lines.length) {
    textRows = s.lines.slice(0, 10).map(l => ({ text: l.text || '', align: l.align || 'CENTER', fontSize: l.fontSize || 'MEDIUM' }));
  } else if (s.body) {
    textRows = s.body.split('\n').slice(0, 10).map(t => ({ text: t, align: s.textAlign || 'CENTER', fontSize: 'MEDIUM' }));
  } else {
    textRows = [{ text: '', align: 'CENTER', fontSize: 'MEDIUM' }];
  }
  renderTextRows();
  document.getElementById('slideDuration').value = String([10,15,20,30,45,60].includes(s.durationSeconds) ? s.durationSeconds : 15);
  setSlideSheetMode('text');
  showSheetBackdrop('slideSheetBackdrop');
}

function cancelEditSlide() {
  document.getElementById('editingSlideId').value = '';
  document.getElementById('editingTplSlideId').value = '';
  const tplSel = document.getElementById('tplSelect');
  if (tplSel) tplSel.disabled = false;
  const tplSaveBtn = document.getElementById('saveTplSlideBtn');
  if (tplSaveBtn) tplSaveBtn.textContent = 'Add template slide';
  const tplCancelBtn = document.getElementById('cancelTplEditBtn');
  if (tplCancelBtn) tplCancelBtn.classList.add('hidden');
  activeTplData = { fields: {}, rows: {} };
  document.getElementById('textFormHeading').textContent = 'Add slide';
  document.getElementById('saveTextSlideBtn').textContent = 'Add text slide';
  document.getElementById('cancelEditBtn').classList.add('hidden');
  document.getElementById('slideTitle').value = '';
  textRows = [{ text: '', align: 'CENTER', fontSize: 'MEDIUM' }];
  renderTextRows();
  document.getElementById('slideDuration').value = '15';
  closeSlideSheet();
}

async function saveTextSlide() {
  const editId = document.getElementById('editingSlideId').value;
  const title = document.getElementById('slideTitle').value.trim();
  const cleanLines = textRows
    .map(r => ({ text: (r.text || '').replace(/\n/g, ' ').trimEnd(), align: r.align || 'CENTER', fontSize: r.fontSize || 'MEDIUM' }))
    .filter(r => r.text.trim().length > 0);
  const body = cleanLines.map(r => r.text).join('\n');
  const textAlign = cleanLines.length ? cleanLines[0].align : 'CENTER';
  const durationSeconds = parseInt(document.getElementById('slideDuration').value, 10) || 15;
  if (!title && !cleanLines.length) { showMsg('Enter a title or message first.', false); return; }
  if (editId) {
    await patchSlide(editId, { title, body, textAlign, lines: cleanLines, durationSeconds });
    cancelEditSlide();
    return;
  }
  const res = await api('/api/v1/slides/text', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ title, body, textAlign, lines: cleanLines, durationSeconds })
  });
  showMsg(res.ok ? 'Text slide added.' : (res.data.message || 'Failed to add slide.'), res.ok);
  if (res.ok) { cancelEditSlide(); await loadAll(); }
}

async function patchSlide(id, payload) {
  const res = await api('/api/v1/slides/' + encodeURIComponent(id), {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  });
  showMsg(res.ok ? 'Slide updated.' : (res.data.message || 'Update failed.'), res.ok);
  if (res.ok) await loadAll();
}

async function toggleSlide(s) {
  await patchSlide(s.id, { enabled: !s.enabled });
}

async function uploadImageSlide() {
  const editImgId = document.getElementById('editingImgSlideId').value;
  const rawTitle = document.getElementById('imgSlideTitle').value.trim();
  const dur = parseInt(document.getElementById('imgSlideDuration').value, 10) || 15;
  const file = document.getElementById('slideImageFile').files[0];
  if (editImgId) {
    if (file) {
      const title = encodeURIComponent(rawTitle || 'Poster');
      const res = await api('/api/v1/slides/image?id=' + encodeURIComponent(editImgId) + '&replace=true&title=' + title + '&duration=' + dur, {
        method: 'POST',
        headers: { 'Content-Type': file.type || 'application/octet-stream' },
        body: file
      });
      showMsg(res.ok ? 'Image slide updated.' : (res.data.message || 'Upload failed.'), res.ok);
      if (res.ok) {
        document.getElementById('slideImageFile').value = '';
        document.getElementById('editingImgSlideId').value = '';
        closeSlideSheet();
        await loadAll();
      }
      return;
    }
    await patchSlide(editImgId, { title: rawTitle || 'Poster', durationSeconds: dur });
    document.getElementById('editingImgSlideId').value = '';
    closeSlideSheet();
    return;
  }
  if (!file) { showMsg('Choose an image file first.', false); return; }
  if (!rawTitle) { showMsg('Please enter a slide title before uploading.', false); return; }
  const title = encodeURIComponent(rawTitle);
  const res = await api('/api/v1/slides/image?title=' + title + '&duration=' + dur, {
    method: 'POST',
    headers: { 'Content-Type': file.type || 'application/octet-stream' },
    body: file
  });
  showMsg(res.ok ? 'Image slide uploaded.' : (res.data.message || 'Upload failed.'), res.ok);
  if (res.ok) {
    document.getElementById('slideImageFile').value = '';
    document.getElementById('imgSlideTitle').value = '';
    closeSlideSheet();
    await loadAll();
  }
}

async function deleteSlide(id) {
  const res = await api('/api/v1/slides/' + encodeURIComponent(id), { method: 'DELETE' });
  showMsg(res.ok ? 'Slide deleted.' : (res.data.message || 'Delete failed.'), res.ok);
  if (res.ok) await loadAll();
}

async function saveBuiltInSlides() {
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      islamicCalendarSlideEnabled: document.getElementById('calSlideEnabled').value === 'true',
      islamicCalendarSlideDurationSeconds: parseInt(document.getElementById('calSlideDuration').value, 10) || 20,
      enabledIslamicEventIds: Array.from(enabledIslamicEvents),
      quranVerseEnabled: document.getElementById('quranEnabled').value === 'true',
      quranShowTranslation: document.getElementById('quranTrans').value === 'true',
      quranVerseDurationSeconds: parseInt(document.getElementById('quranDur').value, 10) || 0
    })
  });
  showMsg(res.ok ? 'Built-in slides saved.' : (res.data.message || 'Save failed.'), res.ok);
  if (res.ok) { clearPaneDirty('slides'); closeSlideMenu(); await loadAll(); }
}

// --- INTUITIVE JUMU'AH SITTINGS ---
function onJumuahModeChange() {
  const mode = document.getElementById('jumuahMode').value;
  jumuahSittings = mode === 'FIXED' ? ['13:00'] : ['45'];
  renderSittings();
}
function renderSittings() {
  const mode = document.getElementById('jumuahMode').value;
  const container = document.getElementById('sittingsContainer');
  container.innerHTML = '';
  jumuahSittings.forEach((val, idx) => {
    const row = document.createElement('div');
    row.className = 'sitting-row';
    const lbl = document.createElement('div');
    const lblStrong = document.createElement('strong');
    lblStrong.textContent = 'Sitting ' + (idx + 1);
    lbl.appendChild(lblStrong);
    const ctrl = document.createElement('div');
    if (mode === 'FIXED') {
      const inp = document.createElement('input');
      inp.type = 'time';
      inp.value = /^\d{2}:\d{2}$/.test(val) ? val : '13:00';
      inp.onchange = () => { jumuahSittings[idx] = inp.value || '13:00'; };
      ctrl.appendChild(inp);
    } else {
      ctrl.className = 'flex-gap';
      const minus = document.createElement('button');
      minus.className = 'sm secondary';
      minus.textContent = '-5m';
      const num = document.createElement('span');
      const mins = parseInt(val, 10) || 0;
      num.textContent = '+' + mins + ' min after Dhuhr';
      num.style.fontWeight = '700';
      const plus = document.createElement('button');
      plus.className = 'sm secondary';
      plus.textContent = '+5m';
      minus.onclick = () => { jumuahSittings[idx] = String(Math.max(0, (parseInt(jumuahSittings[idx], 10) || 0) - 5)); markPaneDirty('schedule'); renderSittings(); };
      plus.onclick = () => { jumuahSittings[idx] = String(Math.min(180, (parseInt(jumuahSittings[idx], 10) || 0) + 5)); markPaneDirty('schedule'); renderSittings(); };
      ctrl.appendChild(minus);
      ctrl.appendChild(num);
      ctrl.appendChild(plus);
    }
    row.appendChild(lbl);
    row.appendChild(ctrl);
    if (jumuahSittings.length > 1) {
      const rm = document.createElement('button');
      rm.className = 'sm danger';
      rm.textContent = 'Remove';
      rm.onclick = () => { jumuahSittings.splice(idx, 1); markPaneDirty('schedule'); renderSittings(); };
      row.appendChild(rm);
    } else {
      row.appendChild(document.createElement('div'));
    }
    container.appendChild(row);
  });
  document.getElementById('addSittingBtn').classList.toggle('hidden', jumuahSittings.length >= 3);
}
function addSitting() {
  if (jumuahSittings.length >= 3) return;
  const mode = document.getElementById('jumuahMode').value;
  jumuahSittings.push(mode === 'FIXED' ? (jumuahSittings.length === 1 ? '13:45' : '14:15') : String(45 * (jumuahSittings.length + 1)));
  renderSittings();
}

// --- INTUITIVE IQAMAH DELAYS (-5 / +5, 0..30m) ---
function renderIqamah() {
  const container = document.getElementById('iqamahContainer');
  container.innerHTML = '';
  PRAYERS.forEach(p => {
    const val = Math.max(0, Math.min(30, iqamahValues[p.key] || 0));
    const row = document.createElement('div');
    row.className = 'iq-row';
    const left = document.createElement('div');
    const leftStrong = document.createElement('strong');
    leftStrong.textContent = p.label;
    left.appendChild(leftStrong);
    const controls = document.createElement('div');
    controls.className = 'iq-chips';
    const minus = document.createElement('button');
    minus.className = 'chip';
    minus.textContent = '-5';
    minus.onclick = () => { iqamahValues[p.key] = Math.max(0, (iqamahValues[p.key] || 0) - 5); markPaneDirty('schedule'); renderIqamah(); };
    const valLabel = document.createElement('span');
    valLabel.className = 'iq-val' + (val > 0 ? ' active' : '');
    valLabel.textContent = val === 0 ? 'Off (0 min)' : '+' + val + ' min';
    const plus = document.createElement('button');
    plus.className = 'chip';
    plus.textContent = '+5';
    plus.onclick = () => { iqamahValues[p.key] = Math.min(30, (iqamahValues[p.key] || 0) + 5); markPaneDirty('schedule'); renderIqamah(); };
    controls.appendChild(minus);
    controls.appendChild(valLabel);
    controls.appendChild(plus);
    row.appendChild(left);
    row.appendChild(controls);
    container.appendChild(row);
  });
}

let locationPresets = [];
let prayerOffsetValues = { SUBUH: 0, SUNRISE: 0, ZUHUR: 0, ASHR: 0, MAGRIB: 0, ISYA: 0 };
const OFFSET_PRAYERS = [
  { key: 'SUBUH', label: 'Subuh / Fajr' },
  { key: 'SUNRISE', label: 'Sunrise' },
  { key: 'ZUHUR', label: 'Zuhur / Dhuhr' },
  { key: 'ASHR', label: 'Ashr / Asr' },
  { key: 'MAGRIB', label: 'Magrib / Maghrib' },
  { key: 'ISYA', label: 'Isya / Isha' }
];

function populateCityPresets() {
  const sel = document.getElementById('cityPresetSelect');
  if (!sel) return;
  sel.innerHTML = '';
  const customOpt = document.createElement('option');
  customOpt.value = '';
  customOpt.textContent = 'Custom location';
  sel.appendChild(customOpt);
  locationPresets.forEach((c, idx) => {
    const opt = document.createElement('option');
    opt.value = String(idx);
    opt.textContent = c.name;
    sel.appendChild(opt);
  });
  syncCityPresetSelection();
}

function syncCityPresetSelection() {
  const sel = document.getElementById('cityPresetSelect');
  const cityName = (document.getElementById('locCityName') || {}).value || '';
  if (!sel) return;
  const idx = locationPresets.findIndex(c => c.name === cityName);
  sel.value = idx >= 0 ? String(idx) : '';
}

function onCityPresetChange() {
  const sel = document.getElementById('cityPresetSelect');
  if (!sel || sel.value === '') return;
  const preset = locationPresets[parseInt(sel.value, 10)];
  if (!preset) return;
  document.getElementById('locCityName').value = preset.name;
  document.getElementById('locLatitude').value = String(preset.latitude);
  document.getElementById('locLongitude').value = String(preset.longitude);
  document.getElementById('locZoneId').value = preset.zoneId;
  document.getElementById('locCalcMethod').value = preset.calculationMethod;
  markPaneDirty('schedule');
}

function renderPrayerOffsets() {
  const container = document.getElementById('prayerOffsetsContainer');
  if (!container) return;
  const b = (controllerMeta && controllerMeta.bounds) || {};
  const minOff = (b.prayerOffsetMinMinutes !== undefined) ? b.prayerOffsetMinMinutes : -30;
  const maxOff = (b.prayerOffsetMaxMinutes !== undefined) ? b.prayerOffsetMaxMinutes : 30;
  container.innerHTML = '';
  OFFSET_PRAYERS.forEach(p => {
    const val = Math.max(minOff, Math.min(maxOff, prayerOffsetValues[p.key] || 0));
    const row = document.createElement('div');
    row.className = 'iq-row';
    const left = document.createElement('div');
    const leftStrong = document.createElement('strong');
    leftStrong.textContent = p.label;
    left.appendChild(leftStrong);
    const controls = document.createElement('div');
    controls.className = 'iq-chips';
    const minus = document.createElement('button');
    minus.type = 'button';
    minus.className = 'chip';
    minus.textContent = '-1';
    minus.onclick = () => {
      prayerOffsetValues[p.key] = Math.max(minOff, (prayerOffsetValues[p.key] || 0) - 1);
      markPaneDirty('schedule');
      renderPrayerOffsets();
    };
    const valLabel = document.createElement('span');
    valLabel.className = 'iq-val' + (val !== 0 ? ' active' : '');
    valLabel.textContent = (val > 0 ? '+' : '') + val + ' min';
    const plus = document.createElement('button');
    plus.type = 'button';
    plus.className = 'chip';
    plus.textContent = '+1';
    plus.onclick = () => {
      prayerOffsetValues[p.key] = Math.min(maxOff, (prayerOffsetValues[p.key] || 0) + 1);
      markPaneDirty('schedule');
      renderPrayerOffsets();
    };
    controls.appendChild(minus);
    controls.appendChild(valLabel);
    controls.appendChild(plus);
    row.appendChild(left);
    row.appendChild(controls);
    container.appendChild(row);
  });
}

async function saveSchedule(suppressToast) {
  const latRaw = Number(document.getElementById('locLatitude').value);
  const lonRaw = Number(document.getElementById('locLongitude').value);
  const payload = {
    cityName: document.getElementById('locCityName').value.trim(),
    zoneId: document.getElementById('locZoneId').value.trim(),
    calculationMethodName: document.getElementById('locCalcMethod').value,
    madhab: document.getElementById('locMadhab').value,
    highLatitudeRule: document.getElementById('locHighLatRule').value,
    offsetSubuh: prayerOffsetValues.SUBUH || 0,
    offsetSunrise: prayerOffsetValues.SUNRISE || 0,
    offsetZuhur: prayerOffsetValues.ZUHUR || 0,
    offsetAshr: prayerOffsetValues.ASHR || 0,
    offsetMagrib: prayerOffsetValues.MAGRIB || 0,
    offsetIsya: prayerOffsetValues.ISYA || 0,
    jumuahMode: document.getElementById('jumuahMode').value,
    jumuahTimes: jumuahSittings,
    iqamahSubuh: iqamahValues.SUBUH,
    iqamahZuhur: iqamahValues.ZUHUR,
    iqamahAshr: iqamahValues.ASHR,
    iqamahMagrib: iqamahValues.MAGRIB,
    iqamahIsya: iqamahValues.ISYA,
    hijriOffsetDays: parseInt(document.getElementById('hijriOffset').value, 10) || 0,
    hijriChangeAtMidnight: document.getElementById('hijriMidnight').value === 'true'
  };
  if (Number.isFinite(latRaw) && latRaw >= -90 && latRaw <= 90) payload.latitude = latRaw;
  if (Number.isFinite(lonRaw) && lonRaw >= -180 && lonRaw <= 180) payload.longitude = lonRaw;
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  });
  if (!suppressToast || !res.ok) {
    showMsg(res.ok ? 'Location & schedule saved.' : (res.data.message || 'Save failed.'), res.ok);
  }
  if (res.ok) clearPaneDirty('schedule');
  return res.ok;
}

// --- SILENT SCREEN ---
function updateSilentUi(active, remainingMinutes) {
  liveSilentState = { active: !!active, remaining: remainingMinutes || 0 };
  const badge = document.getElementById('silentStatus');
  const stopBtn = document.getElementById('stopSilentBtn');
  if (active) {
    badge.className = 'pill active';
    badge.textContent = 'Live • ' + remainingMinutes + 'm left';
    stopBtn.classList.remove('hidden');
  } else {
    badge.className = 'pill idle';
    badge.textContent = 'Normal';
    stopBtn.classList.add('hidden');
  }
  updateNowLiveHeadline();
}
function renderDailySilent() {
  const container = document.getElementById('dailySilentContainer');
  container.innerHTML = '';
  PRAYERS.forEach(p => {
    const cfg = dailySilent[p.key] || { enabled: false, anchor: 'IQAMAH', leadMinutes: 0, durationMinutes: 15 };
    dailySilent[p.key] = cfg;
    const row = document.createElement('div');
    row.className = 'iq-row';
    const left = document.createElement('div');
    const leftStrong = document.createElement('strong');
    leftStrong.textContent = p.label;
    const leftMeta = document.createElement('div');
    leftMeta.className = 'meta';
    leftMeta.textContent = cfg.enabled ? (cfg.anchor + ' • ' + cfg.durationMinutes + 'm') : 'Off';
    left.appendChild(leftStrong);
    left.appendChild(leftMeta);
    const ctrls = document.createElement('div');
    ctrls.className = 'flex-gap';

    const toggle = document.createElement('button');
    toggle.className = 'chip' + (cfg.enabled ? ' sel' : '');
    toggle.textContent = cfg.enabled ? 'On' : 'Off';
    toggle.onclick = () => { cfg.enabled = !cfg.enabled; markPaneDirty('silentSchedule'); renderDailySilent(); };
    ctrls.appendChild(toggle);

    if (cfg.enabled) {
      const anc = document.createElement('button');
      anc.className = 'chip';
      anc.textContent = cfg.anchor === 'IQAMAH' ? 'Iqamah' : 'Adhan';
      anc.onclick = () => { cfg.anchor = cfg.anchor === 'IQAMAH' ? 'ADHAN' : 'IQAMAH'; markPaneDirty('silentSchedule'); renderDailySilent(); };
      const dur = document.createElement('button');
      dur.className = 'chip';
      dur.textContent = cfg.durationMinutes + 'm';
      dur.onclick = () => {
        const opts = (controllerMeta && Array.isArray(controllerMeta.dailySilentDurationOptions) && controllerMeta.dailySilentDurationOptions.length)
          ? controllerMeta.dailySilentDurationOptions
          : [10, 15, 20, 30];
        const i = opts.indexOf(cfg.durationMinutes);
        cfg.durationMinutes = opts[(i + 1) % opts.length];
        markPaneDirty('silentSchedule');
        renderDailySilent();
      };
      ctrls.appendChild(anc);
      ctrls.appendChild(dur);
    }
    row.appendChild(left);
    row.appendChild(ctrls);
    container.appendChild(row);
  });
}
async function startSilent(minutes) {
  const res = await api('/api/v1/silent/start', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ durationMinutes: minutes })
  });
  if (res.ok) {
    updateSilentUi(true, res.data.manualSilentRemainingMinutes || minutes);
    showMsg('Silent screen started for ' + minutes + ' minutes.', true);
  } else {
    showMsg(res.data.message || 'Failed to start silent screen.', false);
  }
}
async function stopSilent() {
  const res = await api('/api/v1/silent/stop', { method: 'POST' });
  if (res.ok) {
    updateSilentUi(false, 0);
    showMsg('Silent screen stopped.', true);
  } else {
    showMsg(res.data.message || 'Failed to stop silent screen.', false);
  }
}
async function saveSilentSettings(suppressToast) {
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      silentJumuahEnabled: document.getElementById('silentJumuahEnabled').value === 'true',
      silentJumuahLeadMinutes: parseInt(document.getElementById('silentJumuahLead').value, 10) || 0,
      silentJumuahDurationMinutes: parseInt(document.getElementById('silentJumuahDur').value, 10) || 45,
      silentDailyPrayers: dailySilent
    })
  });
  if (!suppressToast || !res.ok) {
    showMsg(res.ok ? 'Silent screen schedule saved.' : (res.data.message || 'Save failed.'), res.ok);
  }
  if (res.ok) clearPaneDirty('silentSchedule');
  return res.ok;
}

// --- BRANDING & DISPLAY ---
async function saveBranding() {
  const mosqueName = document.getElementById('mosqueName').value.trim();
  if (!mosqueName) { showMsg('Please enter your mosque name before saving.', false); return; }
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      mosqueName,
      mosqueSubtitle: document.getElementById('mosqueSubtitle').value.trim(),
      mosqueIconPreset: document.getElementById('mosqueIconPreset').value,
      mosqueFontPreset: document.getElementById('mosqueFontPreset').value,
      scheduleThemeId: document.getElementById('scheduleThemeId').value,
      appLanguage: document.getElementById('appLanguage').value,
      themeMode: document.getElementById('themeMode').value,
      is24HourFormat: document.getElementById('is24Hour').value === 'true',
      showArabicPrayerNames: document.getElementById('showArabic').value === 'true',
      showStrikeHighlight: document.getElementById('showStrike').value === 'true'
    })
  });
  showMsg(res.ok ? 'Branding & display saved.' : (res.data.message || 'Save failed.'), res.ok);
  if (res.ok) { clearPaneDirty('branding'); await loadAll(); }
}
async function uploadLogo() {
  const file = document.getElementById('logoFile').files[0];
  if (!file) { showMsg('Choose a logo image first.', false); return; }
  const res = await api('/api/v1/logo', {
    method: 'POST',
    headers: { 'Content-Type': file.type || 'application/octet-stream' },
    body: file
  });
  showMsg(res.ok ? 'Custom mosque logo updated.' : (res.data.message || 'Logo upload failed.'), res.ok);
  if (res.ok) { document.getElementById('logoFile').value = ''; await loadAll(); }
}

async function loadAuthMe() {
  const me = await api('/api/v1/auth/me');
  if (!me.ok) return false;
  currentAuth = me.data;
  if (me.data.deviceId) {
    localStorage.setItem('salatsign_last_device_id', me.data.deviceId);
  }
  const hasPairedDevice = !!me.data.deviceId;
  setAuthState('authenticated');
  document.getElementById('loginCard').classList.add('hidden');
  document.getElementById('logoutBtn').classList.remove('hidden');
  setThemeControlVisible(true);
  applyControllerTheme(getStoredControllerTheme(), false);
  document.getElementById('app').classList.remove('hidden');

  const sec = document.getElementById('pairedPhoneNameSection');
  const inp = document.getElementById('pairedPhoneNameInput');
  if (hasPairedDevice) {
    if (sec) sec.classList.remove('hidden');
    if (inp && me.data.deviceName) inp.value = me.data.deviceName;
  } else if (sec) {
    sec.classList.add('hidden');
  }

  const devSec = document.getElementById('pairedDevicesSection');
  const pwSec = document.getElementById('webPasswordSection');
  if (devSec) devSec.classList.remove('hidden');
  if (pwSec) pwSec.classList.toggle('hidden', !hasPairedDevice);

  loadPairedDevices();
  return true;
}

async function loadPairedDevices() {
  const res = await api('/api/v1/devices');
  if (!res.ok) return;
  const devices = res.data.devices || [];
  const pill = document.getElementById('pairedCountPill');
  if (pill) pill.textContent = String(devices.length);
  const listEl = document.getElementById('pairedDevicesList');
  if (!listEl) return;
  listEl.innerHTML = '';
  if (devices.length === 0) {
    const empty = document.createElement('div');
    empty.className = 'sub';
    empty.textContent = 'No paired phones yet.';
    listEl.appendChild(empty);
    return;
  }
  const myId = currentAuth && currentAuth.deviceId ? currentAuth.deviceId : null;
  devices.forEach(dev => {
    const isSelf = myId && dev.deviceId === myId;
    const row = document.createElement('div');
    row.className = 'slide-item flex-between';
    const info = document.createElement('div');
    const title = document.createElement('strong');
    title.textContent = (dev.deviceName || 'Paired Phone') + (isSelf ? ' (This phone)' : '');
    info.appendChild(title);

    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'sm danger-outline';
    btn.textContent = 'Revoke';
    btn.onclick = () => revokePairedDevice(dev.deviceId, dev.deviceName || 'this phone', isSelf);
    row.appendChild(info);
    row.appendChild(btn);
    listEl.appendChild(row);
  });
}

async function revokePairedDevice(deviceId, deviceName, isSelf) {
  const promptText = isSelf
    ? 'Revoke this phone? It will remove this phone and its password immediately until paired again from TV Settings.'
    : 'Revoke "' + deviceName + '"? This removes the phone and its password across all linked TVs.';
  if (!confirm(promptText)) return;
  const res = await api('/api/v1/devices/' + encodeURIComponent(deviceId), { method: 'DELETE' });
  if (!res.ok) {
    showMsg(res.data.message || 'Could not revoke phone.', false);
    return;
  }
  if (isSelf) {
    clearActiveSession();
    clearLegacyTokenSecrets();
    currentAuth = null;
    localStorage.removeItem(LAST_DEVICE_ID_KEY);
    localStorage.removeItem(CONTROLLER_THEME_KEY);
    document.getElementById('app').classList.add('hidden');
    document.getElementById('logoutBtn').classList.add('hidden');
    setThemeControlVisible(false);
    applyControllerTheme('dark', false);
    setAuthState('unauthenticated');
    document.getElementById('loginCard').classList.remove('hidden');
    loadStatus();
    showMsg('This phone and its password have been revoked.', true);
  } else {
    showMsg('Revoked "' + deviceName + '".', true);
    loadPairedDevices();
  }
}

async function saveTvIdentity() {
  const deviceName = (document.getElementById('tvDeviceName').value || '').trim();
  const roomGroup = (document.getElementById('tvRoomGroup').value || '').trim();
  const autoBootEl = document.getElementById('tvAutoBoot');
  const autoBootEnabled = autoBootEl ? autoBootEl.value === 'true' : undefined;
  if (!deviceName) { showMsg('Enter a TV name first.', false); return; }
  const payload = { deviceName, roomGroup };
  if (autoBootEnabled !== undefined) payload.autoBootEnabled = autoBootEnabled;
  const res = await api('/api/v1/settings', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  });
  showMsg(res.ok ? 'TV settings saved.' : (res.data.message || 'Save failed.'), res.ok);
  if (res.ok) { clearPaneDirty('notice'); await loadAll(); }
}

async function renameThisPhone(inputId) {
  const inp = document.getElementById(inputId);
  const name = (inp ? inp.value : '').trim();
  if (!name) { showMsg('Enter a name for this phone.', false); return; }
  const res = await api('/api/v1/auth/me', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ deviceName: name })
  });
  showMsg(res.ok ? 'Phone renamed to "' + name + '".' : (res.data.message || 'Rename failed.'), res.ok);
  if (res.ok) {
    const mainInp = document.getElementById('pairedPhoneNameInput');
    if (mainInp) mainInp.value = name;
    if (currentAuth && currentAuth.role === 'MANAGE') loadPairedDevices();
  }
}

renderTextRows();
updateThemeToggleUi(document.documentElement.dataset.theme === 'light' ? 'light' : 'dark');
window.addEventListener('storage', (e) => {
  if (e.key === CONTROLLER_THEME_KEY && currentAuth) {
    applyControllerTheme(e.newValue === 'light' ? 'light' : 'dark', false);
  }
});
document.getElementById('deviceNameInput').placeholder = defaultDeviceName();
loadStatus();
// Clear QR hash fragment (#tvfp=...) after parsing; pairing code is entered manually from the TV screen
if (location.hash && typeof history.replaceState === 'function') {
  try { history.replaceState(null, '', location.pathname + location.search); } catch (_) {}
}
resumeSessionIfPossible().then(async (ok) => {
  if (ok) {
    const ready = await loadAuthMe();
    if (ready) {
      await loadAll();
      return;
    }
  }
  setAuthState('unauthenticated');
}).catch(() => {
  setAuthState('unauthenticated');
});

document.addEventListener('submit', (e) => {
  if (e.target && e.target.id === 'pairForm') {
    e.preventDefault();
    pairWithCode();
  } else if (e.target && e.target.id === 'webPasswordLoginForm') {
    e.preventDefault();
    loginWithPassword();
  } else if (e.target && e.target.id === 'changePasswordForm') {
    e.preventDefault();
    submitChangeWebPassword();
  }
});

// Strict CSP event delegation (zero inline handlers, semantic action names)
const CLICK_ACTIONS = {
  confirmTvSwitch: () => {
    if (secState.pendingTvSwitchFingerprint) {
      secState.trustedTvFingerprint = secState.pendingTvSwitchFingerprint;
      localStorage.setItem(TRUSTED_TV_FP_KEY, secState.trustedTvFingerprint);
      clearActiveSession();
      clearLegacyTokenSecrets();
      localStorage.removeItem(LAST_DEVICE_ID_KEY);
      secState.deviceId = '';
    }
    hideTvSwitchPrompt();
    showMsg('Switched to new TV identity. Please pair or sign in.', true);
  },
  cancelTvSwitch: () => {
    hideTvSwitchPrompt();
  },
  toggleControllerTheme: () => { toggleControllerTheme(); },
  logout: () => { logout(); },
  tabSlides: () => { openTab('slides'); },
  tabSchedule: () => { openTab('schedule'); },
  tabSilent: () => { openTab('silent'); },
  tabTvs: () => { openTab('notice'); },
  tabBranding: () => { openTab('branding'); },
  addTextRow: () => { addTextRow('', ''); },
  addBulletRow: () => { addTextRow('• ', 'LEFT'); },
  addNumberedRow: () => { addNumberedRow(); },
  addQrRow: () => { addTextRow('qrc:', 'CENTER'); },
  saveTextSlide: () => { saveTextSlide(); },
  cancelEditSlide: () => { cancelEditSlide(); },
  uploadImageSlide: () => { uploadImageSlide(); },
  saveBuiltInSlides: () => { saveBuiltInSlides(); },
  addSitting: () => { addSitting(); markPaneDirty('schedule'); },
  saveSchedule: () => { saveSchedule(); },
  startSilent15: () => { startSilent(15); },
  startSilent30: () => { startSilent(30); },
  startSilent45: () => { startSilent(45); },
  stopSilent: () => { stopSilent(); },
  saveSilentSettings: () => { saveSilentSettings(); },
  saveBranding: () => { saveBranding(); },
  uploadLogo: () => { uploadLogo(); },
  sendUrgentNotice: () => { sendUrgentNotice(); },
  clearUrgentNotice: () => { clearUrgentNotice(); },
  pushConfigToPeers: () => { pushConfigToPeers(); },
  leavePeerGroup: () => { leavePeerGroup(); },
  joinPeerGroup: () => { joinPeerGroup(); },
  saveTvIdentity: () => { saveTvIdentity(); },
  renamePhone: () => { renameThisPhone('pairedPhoneNameInput'); },
  saveDirtyPane: () => { saveActiveDirtyPane(); },
  openAddSlide: () => { openAddSlideSheet('template'); },
  sheetModeText: () => { setSlideSheetMode('text'); },
  sheetModeImage: () => { setSlideSheetMode('image'); },
  sheetModeTemplate: () => { setSlideSheetMode('template'); },
  saveTemplateSlide: () => { saveTemplateSlide(); },
  closeSlideSheet: () => { closeSlideSheet(); },
  editMenuSlide: () => { const s = menuSlideTarget; closeSlideMenu(); if (s) startEditSlide(s); },
  deleteMenuSlide: () => { const s = menuSlideTarget; closeSlideMenu(); if (s) deleteSlide(s.id); },
  closeSlideMenu: () => { closeSlideMenu(); },
};
const CHANGE_ACTIONS = {
  jumuahMode: () => { onJumuahModeChange(); markPaneDirty('schedule'); },
  tplSelectChange: () => { onTemplateSelectChange(); },
  cityPresetChange: () => { onCityPresetChange(); },
};
document.addEventListener('click', (e) => {
  const sw = e.target.closest('[data-switch-for]');
  if (sw) {
    const id = sw.getAttribute('data-switch-for');
    const inp = document.getElementById(id);
    if (inp) {
      const next = inp.value !== 'true';
      inp.value = String(next);
      sw.setAttribute('aria-checked', String(next));
      const instant = sw.getAttribute('data-switch-instant');
      if (instant === 'returnToSchedule') {
        onReturnToScheduleChange();
      } else if (sw.closest('#builtInSlidesCard')) {
        markPaneDirty('slides');
      } else if (sw.closest('#scheduledSilentCard')) {
        markPaneDirty('silentSchedule');
      } else if (sw.closest('#pane-schedule')) {
        markPaneDirty('schedule');
      } else if (sw.closest('#pane-branding')) {
        markPaneDirty('branding');
      }
    }
    return;
  }
  const el = e.target.closest('[data-action]');
  if (!el) return;
  if (el.classList.contains('sheet-backdrop') && e.target !== el) return;
  const action = el.getAttribute('data-action');
  const fn = CLICK_ACTIONS[action];
  if (fn) fn();
});
document.addEventListener('change', (e) => {
  const el = e.target.closest('[data-change]');
  if (el) {
    const fn = CHANGE_ACTIONS[el.getAttribute('data-change')];
    if (fn) fn();
  }
  const target = e.target;
  if (target.closest('#builtInSlidesCard')) markPaneDirty('slides');
  else if (target.closest('#scheduledSilentCard')) markPaneDirty('silentSchedule');
  else if (target.closest('#pane-schedule')) markPaneDirty('schedule');
  else if (target.closest('#pane-branding') && target.id !== 'logoFile') markPaneDirty('branding');
  else if (target.closest('#tvIdentityCard') && (target.id === 'tvDeviceName' || target.id === 'tvRoomGroup' || target.id === 'tvAutoBoot')) markPaneDirty('notice');
});
document.addEventListener('keydown', (e) => {
  const openBackdrops = Array.from(document.querySelectorAll('.sheet-backdrop:not(.hidden)'));
  if (e.key === 'Escape' && openBackdrops.length) {
    openBackdrops.forEach(b => hideSheetBackdrop(b.id));
    menuSlideTarget = null;
    return;
  }
  if (e.key === 'Tab' && openBackdrops.length) {
    const activeBackdrop = openBackdrops[openBackdrops.length - 1];
    const sheet = activeBackdrop.querySelector('.sheet') || activeBackdrop;
    const focusables = getFocusableIn(sheet);
    if (!focusables.length) return;
    const first = focusables[0];
    const last = focusables[focusables.length - 1];
    if (e.shiftKey && document.activeElement === first) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && document.activeElement === last) {
      e.preventDefault();
      first.focus();
    }
  }
});
window.addEventListener('beforeunload', (e) => {
  if (dirtyPanes.size > 0) {
    e.preventDefault();
    e.returnValue = '';
  }
});
document.addEventListener('input', (e) => {
  const target = e.target;
  if (target && target.id === 'joinHostInput') {
    const parsed = parseTvQrOrHost(target.value);
    if (parsed.code) {
      target.value = parsed.port && parsed.port !== 8088 ? (parsed.host + ':' + parsed.port) : parsed.host;
      const codeEl = document.getElementById('joinCodeInput');
      if (codeEl) codeEl.value = parsed.code;
    }
    return;
  }
  if (target.closest('#pane-branding') && target.id !== 'logoFile') markPaneDirty('branding');
  else if (target.closest('#scheduledSilentCard')) markPaneDirty('silentSchedule');
  else if (target.closest('#pane-schedule')) markPaneDirty('schedule');
  else if (target.closest('#tvIdentityCard') && (target.id === 'tvDeviceName' || target.id === 'tvRoomGroup' || target.id === 'tvAutoBoot')) markPaneDirty('notice');
});
