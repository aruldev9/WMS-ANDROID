package id.my.infiapp.semogamakmur

object WebBridgeScripts {
    val bootstrapScript: String = """
        (function() {
            // 0. Inject CSS agar header & bottom navbar web disembunyikan saat memakai Native Shell
            if (!document.getElementById('semoga-android-native-css')) {
                var st = document.createElement('style');
                st.id = 'semoga-android-native-css';
                st.textContent = [
                    'html.semoga-native-bottom-bar nav.mobile-bottom-nav,',
                    'html.semoga-native-bottom-bar .mobile-bottom-nav { display: none !important; }',
                    'html.semoga-native-header header.mpos-header:not(.semoga-keep-web-header) { display: none !important; }',
                    'html.semoga-native-header body { padding-top: 0 !important; }',
                    'html.semoga-native-bottom-bar body { padding-bottom: 12px !important; }'
                ].join('\n');
                (document.head || document.documentElement).appendChild(st);
            }

            if (window.__semogaAndroidBridgeInit) {
                if (typeof window.__semogaSyncAndroidChrome === 'function') {
                    window.__semogaSyncAndroidChrome();
                }
                return;
            }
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

                    var customMposHeader = document.querySelector('.mobile-pos-wrapper > header.mpos-header');
                    if (customMposHeader) {
                        customMposHeader.classList.add('semoga-keep-web-header');
                        document.documentElement.classList.remove('semoga-native-header');
                        window.webkit.messageHandlers.header.postMessage({ visible: false, title: '', showBack: false });
                    } else {
                        var webHeader = document.querySelector('header.mpos-header');
                        var isLogin = !!document.querySelector('#login-form, .login-container, body.login-page');
                        if (webHeader && !isLogin) {
                            document.documentElement.classList.add('semoga-native-header');
                            var h1 = webHeader.querySelector('h1, .header-title h1, .mpos-header-title');
                            var title = h1 ? h1.textContent.trim() : (document.title || 'Semoga Makmur');
                            var backEl = webHeader.querySelector('.btn-back, .mobile-standard-back, a[aria-label*="Kembali"]');
                            var showBack = false;
                            if (backEl) {
                                var bcs = window.getComputedStyle(backEl);
                                showBack = (bcs.display !== 'none' && bcs.visibility !== 'hidden');
                            }
                            window.webkit.messageHandlers.header.postMessage({
                                visible: true,
                                title: title,
                                showBack: showBack
                            });
                        } else {
                            document.documentElement.classList.remove('semoga-native-header');
                            window.webkit.messageHandlers.header.postMessage({ visible: false, title: '', showBack: false });
                        }
                    }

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
                        document.documentElement.classList.add('semoga-native-bottom-bar');
                        window.webkit.messageHandlers.bottomBar.postMessage({ visible: true, items: items });
                    } else {
                        document.documentElement.classList.remove('semoga-native-bottom-bar');
                        window.webkit.messageHandlers.bottomBar.postMessage({ visible: false, items: [] });
                    }
                } catch (e) {}
            }

            window.__semogaSyncAndroidChrome = syncNativeChrome;

            if (document.readyState === 'loading') {
                document.addEventListener('DOMContentLoaded', syncNativeChrome);
            } else {
                syncNativeChrome();
            }
            window.addEventListener('load', syncNativeChrome);
            setTimeout(syncNativeChrome, 150);
            setTimeout(syncNativeChrome, 450);
        })();
    """.trimIndent()
}
