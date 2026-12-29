package id.my.infiapp.semogamakmur

object WebBridgeScripts {
    val bootstrapScript: String = """
        (function() {
            if (window.__semogaAndroidBridgeInit) return;
            window.__semogaAndroidBridgeInit = true;

            // 1. Kompatibilitas window.webkit.messageHandlers -> Android SemogaNativeBridge
            window.webkit = window.webkit || {};
            window.webkit.messageHandlers = window.webkit.messageHandlers || {};
            var channels = [
                'geolocation', 'scanner', 'photoCamera', 'videoPacking',
                'sound', 'theme', 'header', 'bottomBar', 'bluetooth',
                'passkey', 'notification'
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

            // 4. Sinkronisasi Header & Bottom Bar Web -> Native Android
            function syncNativeChrome() {
                try {
                    var isDark = document.documentElement.classList.contains('dark-mode') ||
                        (document.body && document.body.classList.contains('dark-mode'));
                    window.webkit.messageHandlers.theme.postMessage({ isDark: isDark });

                    var h1 = document.querySelector('header.mpos-header h1, .header-title h1, .mpos-header-title');
                    var title = h1 ? h1.textContent.trim() : (document.title || 'Semoga Makmur');
                    var hasBack = !!document.querySelector('header.mpos-header .btn-back, .mobile-standard-back');
                    var hasCustomMposHeader = !!document.querySelector('.mobile-pos-wrapper > header.mpos-header');
                    window.webkit.messageHandlers.header.postMessage({
                        visible: !hasCustomMposHeader,
                        title: title,
                        showBack: hasBack
                    });

                    var navLinks = document.querySelectorAll('nav.mobile-bottom-nav a.mobile-nav-item');
                    if (navLinks && navLinks.length > 0) {
                        var items = [];
                        for (var i = 0; i < navLinks.length; i++) {
                            var a = navLinks[i];
                            var span = a.querySelector('span:not(.nav-ico)');
                            items.push({
                                label: span ? span.textContent.trim() : a.textContent.trim(),
                                href: a.getAttribute('href') || '',
                                active: a.classList.contains('active')
                            });
                        }
                        window.webkit.messageHandlers.bottomBar.postMessage({ visible: true, items: items });
                        document.documentElement.classList.add('semoga-native-bottom-bar');
                    } else {
                        window.webkit.messageHandlers.bottomBar.postMessage({ visible: false, items: [] });
                    }
                } catch (e) {}
            }

            if (document.readyState === 'loading') {
                document.addEventListener('DOMContentLoaded', syncNativeChrome);
            } else {
                syncNativeChrome();
            }
            window.addEventListener('load', syncNativeChrome);
        })();
    """.trimIndent()
}
