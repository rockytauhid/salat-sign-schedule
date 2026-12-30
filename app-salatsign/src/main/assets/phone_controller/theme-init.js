(function () {
  var theme = 'dark';
  var hasPairedSession = false;
  try {
    hasPairedSession = !!(localStorage.getItem('salatsign_last_device_id') || localStorage.getItem('salatsign_token'));
    if (hasPairedSession && localStorage.getItem('salatsign_controller_theme') === 'light') {
      theme = 'light';
    }
  } catch (_) {}
  document.documentElement.dataset.theme = theme;
  document.documentElement.dataset.authState = hasPairedSession ? 'checking' : 'unauthenticated';
  var meta = document.querySelector('meta[name="color-scheme"]');
  if (meta) meta.setAttribute('content', theme);
})();
