(function () {
  var reported = false;

  function notifyError(reason) {
    if (reported) return;
    reported = true;
    try {
      if (window.AndroidAvatar && typeof window.AndroidAvatar.onWebGLError === 'function') {
        window.AndroidAvatar.onWebGLError(String(reason || 'js_error'));
      }
    } catch (_) {}
  }

  window.__notifyAvatarError = notifyError;

  window.addEventListener('error', function (e) {
    notifyError('win_err: ' + (e && e.message ? e.message : 'unknown'));
  });

  window.addEventListener('unhandledrejection', function (e) {
    notifyError('promise_err: ' + (e && e.reason ? e.reason : 'unknown'));
  });
})();
