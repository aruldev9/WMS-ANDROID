package id.my.infiapp.semogamakmur

object WebBridgeScripts {
    val bootstrapScript: String = """
        (function() {
            if (window.__semogaAndroidBridgeInit) {
                if (typeof window.__semogaSyncAndroidTheme === 'function') {
                    window.__semogaSyncAndroidTheme();
                }
                return;
            }
            window.__semogaAndroidBridgeInit = true;

            // 1. Kompatibilitas window.webkit.messageHandlers -> Android SemogaNativeBridge
            window.webkit = window.webkit || {};
            window.webkit.messageHandlers = window.webkit.messageHandlers || {};
            var channels = [
                'geolocation', 'scanner', 'photoCamera', 'videoPacking',
                'sound', 'theme', 'bluetooth', 'passkey', 'notification', 'settings'
            ];
            channels.forEach(function(ch) {
                window.webkit.messageHandlers[ch] = {
                    postMessage: function(payload) {
                        if (window.SemogaNativeBridge && typeof window.SemogaNativeBridge.postMessage === 'function') {
                            window.SemogaNativeBridge.postMessage(ch, JSON.stringify(payload || {}));
                        }
                    }
                };
            });

            // 2. Polyfill navigator.geolocation -> Native FusedLocationProviderClient
            if (!window.__semogaGeoInstalled) {
                window.__semogaGeoInstalled = true;
                var geoCallbacks = {};
                var geoSeq = 0;
                window.__semogaGeoResolve = function(id, data) {
                    var cb = geoCallbacks[id];
                    if (!cb) return;
                    delete geoCallbacks[id];
                    if (cb.ok) cb.ok(data);
                };
                window.__semogaGeoReject = function(id, code, message) {
                    var cb = geoCallbacks[id];
                    if (!cb) return;
                    delete geoCallbacks[id];
                    if (cb.err) cb.err({ code: code || 2, message: message || 'Lokasi gagal diambil' });
                };
                if (navigator.geolocation) {
                    navigator.geolocation.getCurrentPosition = function(ok, err, opts) {
                        var id = 'g_' + (++geoSeq);
                        geoCallbacks[id] = { ok: ok, err: err };
                        window.webkit.messageHandlers.geolocation.postMessage({ id: id, action: 'getCurrentPosition', options: opts || {} });
                    };
                }
            }

            // 3. Polyfill window.SemogaBluetooth -> Native Android Bluetooth SPP
            if (!window.__semogaBluetoothInstalled) {
                window.__semogaBluetoothInstalled = true;
                var btCallbacks = {};
                var btSeq = 0;
                window.__semogaBtResolve = function(id, res) {
                    var cb = btCallbacks[id];
                    if (!cb) return;
                    delete btCallbacks[id];
                    cb.resolve(res);
                };
                window.__semogaBtReject = function(id, err) {
                    var cb = btCallbacks[id];
                    if (!cb) return;
                    delete btCallbacks[id];
                    cb.reject(new Error((err && err.message) || 'Bluetooth error'));
                };
                window.SemogaBluetooth = {
                    call: function(action, payload) {
                        return new Promise(function(resolve, reject) {
                            var id = 'bt_' + (++btSeq);
                            btCallbacks[id] = { resolve: resolve, reject: reject };
                            var msg = Object.assign({ id: id, action: action }, payload || {});
                            window.webkit.messageHandlers.bluetooth.postMessage(msg);
                        });
                    }
                };
            }

            // 4. Sinkronisasi Tema (Light / Dark) & warna Status Bar ke Android
            function syncAndroidTheme() {
                try {
                    var isDark = document.documentElement.classList.contains('dark-mode') ||
                        (document.body && document.body.classList.contains('dark-mode'));
                    var metaTheme = document.querySelector('meta[name="theme-color"]');
                    var statusBarColor = metaTheme ? (metaTheme.getAttribute('content') || '').trim() : '';
                    if (!statusBarColor && document.querySelector('#login-form, .login-container, body.login-page')) {
                        statusBarColor = '#1261DB';
                    }
                    window.webkit.messageHandlers.theme.postMessage({
                        isDark: isDark,
                        statusBarColor: statusBarColor
                    });
                } catch (e) {}
            }

            window.__semogaSyncAndroidTheme = syncAndroidTheme;

            if (document.readyState === 'loading') {
                document.addEventListener('DOMContentLoaded', syncAndroidTheme);
            } else {
                syncAndroidTheme();
            }
            window.addEventListener('load', syncAndroidTheme);
        })();
    """.trimIndent()
}
