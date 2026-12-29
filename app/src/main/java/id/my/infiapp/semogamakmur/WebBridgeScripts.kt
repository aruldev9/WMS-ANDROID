package id.my.infiapp.semogamakmur

object WebBridgeScripts {
    val bootstrapScript: String = """
        (function() {
            // 0. Pastikan semua modal POS (Bluetooth, Hold, Payment, dll) berada di atas blur #mposOverlay & .mob-popup-layer (90000)
            //    serta fix -webkit-mask-image Android WebView yang bisa membuat ilustrasi login transparan
            if (!document.getElementById('semoga-android-modal-fix')) {
                var st = document.createElement('style');
                st.id = 'semoga-android-modal-fix';
                st.textContent = [
                    'html body #mposOverlay, html body .mpos-overlay { z-index: 94000 !important; }',
                    'html body #mposPrinterModal, html body #mposCustomerModal, html body #mposHoldModal, html body #mposOfflineOrdersModal, html body #mposPaymentModal, html body .mpos-dialog-modal, html body .mpos-checkout-modal { z-index: 99990 !important; }',
                    'html body #mposPrinterModal.active, html body #mposCustomerModal.active, html body #mposHoldModal.active, html body #mposOfflineOrdersModal.active, html body #mposPaymentModal.active, html body .mpos-dialog-modal.active, html body .mpos-checkout-modal.active { display: flex !important; opacity: 1 !important; visibility: visible !important; pointer-events: auto !important; position: fixed !important; inset: 0 !important; }',
                    'html body .mobile-app-screen:not(.is-kb) .bm-hero-img { opacity: 1 !important; visibility: visible !important; -webkit-mask-image: none !important; mask-image: none !important; }'
                ].join('\n');
                (document.head || document.documentElement).appendChild(st);
            }

            // Lepas Service Worker lama di Android WebView agar gambar tidak pernah tersangkut cache rusak
            if (!window.__semogaSwCleaned && navigator.serviceWorker && navigator.serviceWorker.getRegistrations) {
                window.__semogaSwCleaned = true;
                navigator.serviceWorker.getRegistrations().then(function(regs) {
                    if (regs && regs.length > 0) {
                        regs.forEach(function(r) { try { r.unregister(); } catch (e) {} });
                    }
                }).catch(function() {});
            }

            // Paksa modal POS aktif selalu di atas #mposOverlay (termasuk bila mobile-popup.js mengubah class)
            if (!window.__semogaPosModalWatcher) {
                window.__semogaPosModalWatcher = true;
                var modalIds = ['mposPrinterModal', 'mposCustomerModal', 'mposHoldModal', 'mposOfflineOrdersModal', 'mposPaymentModal'];
                function elevateActivePosModals() {
                    try {
                        var ov = document.getElementById('mposOverlay');
                        if (ov) ov.style.setProperty('z-index', '94000', 'important');
                        for (var i = 0; i < modalIds.length; i++) {
                            var m = document.getElementById(modalIds[i]);
                            if (!m) continue;
                            if (m.classList.contains('active')) {
                                if (m.parentNode !== document.body && document.body) {
                                    document.body.appendChild(m);
                                }
                                m.style.setProperty('z-index', '99990', 'important');
                                m.style.setProperty('display', 'flex', 'important');
                                m.style.setProperty('opacity', '1', 'important');
                                m.style.setProperty('visibility', 'visible', 'important');
                            } else {
                                m.style.removeProperty('display');
                            }
                        }
                    } catch (e) {}
                }
                try {
                    new MutationObserver(elevateActivePosModals).observe(document.documentElement, {
                        attributes: true,
                        attributeFilter: ['class'],
                        subtree: true
                    });
                } catch (e) {}
            }

            // Fix gambar protocol-relative (//app.infiapp.my.id/...) di WebView Android
            function fixProtocolRelativeImages() {
                try {
                    var imgs = document.querySelectorAll('img');
                    for (var i = 0; i < imgs.length; i++) {
                        var img = imgs[i];
                        var raw = img.getAttribute('src') || '';
                        if (raw.indexOf('//') === 0) {
                            img.setAttribute('src', 'https:' + raw);
                        } else if (img.complete && img.naturalWidth === 0 && raw && raw.indexOf('data:') !== 0 && !img.getAttribute('data-android-retried')) {
                            img.setAttribute('data-android-retried', '1');
                            var sep = raw.indexOf('?') === -1 ? '?' : '&';
                            img.setAttribute('src', raw + sep + '_awv=' + Date.now());
                        }
                    }
                } catch (e) {}
            }
            fixProtocolRelativeImages();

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

            // 2. Native Barcode / QR Scanner Bridge (window.InfiNativeScanner)
            // Dipasang ulang setiap kali script berjalan agar tidak tertimpa native-scanner-bridge.js (defer)
            var scanPending = window.__semogaScanPending || null;
            var gumScanPending = window.__semogaGumScanPending || null;
            var lastScanTapAt = window.__semogaLastScanTapAt || 0;

            function installNativeScannerApi() {
                var api = Object.freeze({
                    isAvailable: function() { return true; },
                    scan: function(opts) {
                        if (window.__semogaScanPending && window.__semogaScanPending.promise) {
                            return window.__semogaScanPending.promise;
                        }
                        var p = new Promise(function(resolve) {
                            window.__semogaScanPending = { resolve: resolve, promise: null };
                            try {
                                window.webkit.messageHandlers.scanner.postMessage({
                                    action: 'open',
                                    continuous: !!(opts && opts.continuous),
                                    title: (opts && opts.title) || 'Scan Barcode / QR'
                                });
                            } catch (e) {
                                window.__semogaScanPending = null;
                                resolve(null);
                            }
                        });
                        if (window.__semogaScanPending) window.__semogaScanPending.promise = p;
                        return p;
                    }
                });
                try {
                    Object.defineProperty(window, 'InfiNativeScanner', {
                        value: api,
                        writable: true,
                        configurable: true
                    });
                } catch (e) {
                    window.InfiNativeScanner = api;
                }
            }
            installNativeScannerApi();

            window.__semogaScanResult = function(code) {
                var val = String(code || '').trim();
                if (window.__semogaScanPending) {
                    var sp = window.__semogaScanPending;
                    window.__semogaScanPending = null;
                    sp.resolve(val || null);
                    return;
                }
                if (window.__semogaGumScanPending) {
                    var gp = window.__semogaGumScanPending;
                    window.__semogaGumScanPending = null;
                    if (val) {
                        deliverBarcodeToDom(val);
                    }
                    setTimeout(function() {
                        closeWebScannerModals();
                        try { gp.reject(new DOMException('Scanned via native', 'AbortError')); } catch (e) { gp.reject(new Error('Scanned via native')); }
                    }, 150);
                } else if (val) {
                    deliverBarcodeToDom(val);
                    setTimeout(closeWebScannerModals, 150);
                }
            };

            window.__semogaScanCancel = function() {
                if (window.__semogaScanPending) {
                    var sp = window.__semogaScanPending;
                    window.__semogaScanPending = null;
                    sp.resolve(null);
                }
                if (window.__semogaGumScanPending) {
                    var gp = window.__semogaGumScanPending;
                    window.__semogaGumScanPending = null;
                    closeWebScannerModals();
                    try { gp.reject(new DOMException('Cancelled', 'AbortError')); } catch (e) { gp.reject(new Error('Cancelled')); }
                }
            };

            var MANUAL_PLACEHOLDERS = [
                'ketik nomor resi', 'ketik barcode', 'ketik barcode / resi',
                'ketik kode barang', 'masukkan barcode', 'scan / ketik',
                'ketik sku', 'ketik no. resi', 'ketik no resi'
            ];

            function setNativeInputValue(el, value) {
                try {
                    var proto = window.HTMLInputElement && window.HTMLInputElement.prototype;
                    var desc = proto && Object.getOwnPropertyDescriptor(proto, 'value');
                    if (desc && desc.set) { desc.set.call(el, value); } else { el.value = value; }
                } catch (e) { el.value = value; }
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
            }

            function pressEnterKey(el) {
                ['keydown', 'keypress', 'keyup'].forEach(function(type) {
                    var ev = new KeyboardEvent(type, { key: 'Enter', code: 'Enter', bubbles: true, cancelable: true });
                    try { Object.defineProperty(ev, 'keyCode', { value: 13 }); } catch (e) {}
                    try { Object.defineProperty(ev, 'which', { value: 13 }); } catch (e) {}
                    el.dispatchEvent(ev);
                });
            }

            function findManualTextbox() {
                var inputs = document.querySelectorAll('input');
                for (var i = 0; i < inputs.length; i++) {
                    var ph = (inputs[i].getAttribute('placeholder') || '').toLowerCase();
                    for (var j = 0; j < MANUAL_PLACEHOLDERS.length; j++) {
                        if (ph.indexOf(MANUAL_PLACEHOLDERS[j]) !== -1) return inputs[i];
                    }
                }
                return null;
            }

            function findModalScope(el) {
                if (!el || !el.closest) return null;
                return el.closest('.modal, [role="dialog"], .mpos-dialog-modal, [id*="scanner" i], [class*="scanner" i], [id*="scan-modal" i], [class*="scan-modal" i]');
            }

            function findOkButton(nearEl) {
                var scope = findModalScope(nearEl);
                var roots = scope ? [scope, document] : [document];
                for (var r = 0; r < roots.length; r++) {
                    var buttons = roots[r].querySelectorAll('button, input[type="button"], input[type="submit"]');
                    for (var i = 0; i < buttons.length; i++) {
                        var label = (buttons[i].textContent || buttons[i].value || '').trim();
                        if (label === 'OK' || label === 'Ok' || label === 'Cari' || label === 'Proses') {
                            return buttons[i];
                        }
                    }
                }
                return null;
            }

            function closeWebScannerModals() {
                try {
                    var modals = document.querySelectorAll('.modal.in, .modal.show, [id*="scanner" i], [class*="scanner-modal" i], #mposScannerModal.active');
                    for (var i = 0; i < modals.length; i++) {
                        var m = modals[i];
                        var txt = (m.textContent || '').toLowerCase();
                        if (txt.indexOf('video packing') !== -1) continue;
                        var closeBtn = m.querySelector('[data-dismiss="modal"], [data-bs-dismiss="modal"], .close, .btn-close, button[aria-label*="tutup" i], button[aria-label*="close" i]');
                        if (closeBtn) {
                            try { closeBtn.click(); } catch (e) {}
                        }
                    }
                } catch (e) {}
            }

            function deliverBarcodeToDom(code) {
                try {
                    // 1. Jalur utama (persis iOS): textbox input manual di modal scanner + klik tombol OK
                    var manual = findManualTextbox();
                    if (manual) {
                        try { manual.focus(); } catch (e) {}
                        setNativeInputValue(manual, code);
                        var ok = findOkButton(manual);
                        if (ok) {
                            try { ok.click(); } catch (e) { pressEnterKey(manual); }
                        } else {
                            pressEnterKey(manual);
                        }
                        return true;
                    }

                    // 2. Fallback: textbox readonly "Arahkan pemindai..." (picking), input barcode/kode/cari barang
                    var inputs = document.querySelectorAll('input');
                    for (var i = 0; i < inputs.length; i++) {
                        var el = inputs[i];
                        if (el.disabled || el.type === 'hidden') continue;
                        var ph = el.getAttribute('placeholder') || '';
                        var phLower = ph.toLowerCase();
                        if (ph.indexOf('Arahkan pemindai') !== -1 ||
                            phLower.indexOf('barcode') !== -1 ||
                            phLower.indexOf('kode barang') !== -1 ||
                            phLower.indexOf('cari barang') !== -1 ||
                            phLower.indexOf('scan') !== -1 ||
                            phLower.indexOf('resi') !== -1) {
                            var wasRo = el.readOnly;
                            el.readOnly = false;
                            try { el.focus(); } catch (e) {}
                            setNativeInputValue(el, code);
                            pressEnterKey(el);
                            el.readOnly = wasRo;
                            return true;
                        }
                    }

                    // 3. Fallback terakhir: input pencarian POS / Daftar Barang
                    var fallback = document.querySelector('#mposSearchInput, #item_search');
                    if (fallback) {
                        try { fallback.focus(); } catch (e) {}
                        setNativeInputValue(fallback, code);
                        pressEnterKey(fallback);
                        return true;
                    }
                } catch (e) {}
                return false;
            }

            // 3. Native Photo Camera Bridge (window.InfiNativeDropshipCamera)
            if (!window.__semogaDropshipCamInstalled) {
                window.__semogaDropshipCamInstalled = true;
                var dsPending = null;
                window.__semogaDropshipPhotoResult = function(dataURL) {
                    if (!dsPending) return;
                    var p = dsPending; dsPending = null;
                    p.resolve({ webPath: dataURL });
                };
                window.__semogaDropshipPhotoCancel = function() {
                    if (!dsPending) return;
                    var p = dsPending; dsPending = null;
                    p.reject(new Error('User cancelled'));
                };
                window.InfiNativeDropshipCamera = Object.freeze({
                    isAvailable: function() { return true; },
                    takePhoto: function() {
                        if (dsPending && dsPending.promise) return dsPending.promise;
                        var p = new Promise(function(resolve, reject) {
                            dsPending = { resolve: resolve, reject: reject, promise: null };
                            try {
                                window.webkit.messageHandlers.photoCamera.postMessage({
                                    action: 'open',
                                    facing: 'environment',
                                    dropship: true
                                });
                            } catch (e) {
                                dsPending = null;
                                reject(e);
                            }
                        });
                        if (dsPending) dsPending.promise = p;
                        return p;
                    }
                });
            }

            if (window.__semogaAndroidBridgeInit) {
                if (typeof window.__semogaSyncAndroidTheme === 'function') {
                    window.__semogaSyncAndroidTheme();
                }
                return;
            }
            window.__semogaAndroidBridgeInit = true;

            // Lacak ketukan tombol Scan untuk konteks getUserMedia
            document.addEventListener('click', function(ev) {
                try {
                    var el = ev.target && ev.target.closest ? ev.target.closest('button, a, [onclick], .scan-btn') : null;
                    if (!el) return;
                    var txt = ((el.textContent || '') + ' ' + (el.className || '') + ' ' + (el.id || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();
                    if (/scan|barcode|qr|resi/.test(txt)) {
                        window.__semogaLastScanTapAt = Date.now();
                    }
                } catch (e) {}
            }, true);

            // 4. Intercept navigator.mediaDevices.getUserMedia untuk modul scanner web (Html5Qrcode)
            if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia && !navigator.mediaDevices.__semogaAndroidGum) {
                var origGum = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
                navigator.mediaDevices.__semogaAndroidGum = true;
                navigator.mediaDevices.getUserMedia = function(constraints) {
                    try {
                        var wantsVideo = !!(constraints && constraints.video);
                        if (!wantsVideo) return origGum(constraints);

                        // Kecualikan Video Packing / CCTV, WhatsApp Scan QR, dan modul kamera foto (Dropship/Kunjungan/Absen)
                        var path = (window.location.pathname || '').toLowerCase();
                        if (path.indexOf('whatsapp') !== -1 && path.indexOf('scan') !== -1) return origGum(constraints);
                        if (/dropship|sales_visits|attendance|absen|presensi|courier_trips/.test(path)) return origGum(constraints);
                        var bodyTxt = (document.body && document.body.textContent) || '';
                        var isVideoPacking = !!document.querySelector('#videoPackingModal.in, #videoPackingModal.show, .video-packing-active') ||
                            (bodyTxt.indexOf('Scanner otomatis merekam') !== -1 && !!document.querySelector('#videoPackingOverlay, .video-packing-overlay'));
                        if (isVideoPacking) return origGum(constraints);

                        var isScannerContext =
                            /scanout|picking|scan|pos|items|products|daftar[-_]barang|customer[-_]item[-_]check|wave[-_]?picking|tugas[-_]?packing|packing[-_]?task|susun|pindah[-_]?rak|rak|opname|stock|quotation/.test(path) ||
                            (Date.now() - (window.__semogaLastScanTapAt || 0) < 10000) ||
                            !!findManualTextbox() ||
                            !!document.querySelector('#reader, #qr-reader, #mposScannerModal.active, [id*="scanner" i].in, [id*="scanner" i].show');

                        if (isScannerContext) {
                            return new Promise(function(resolve, reject) {
                                window.__semogaGumScanPending = { resolve: resolve, reject: reject };
                                window.webkit.messageHandlers.scanner.postMessage({
                                    action: 'open',
                                    continuous: false,
                                    title: 'Scan Barcode / QR'
                                });
                            });
                        }
                    } catch (e) {}
                    return origGum(constraints);
                };
            }

            // 5. Polyfill navigator.geolocation -> Native FusedLocationProviderClient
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

            // 6. Polyfill window.SemogaBluetooth -> Native Android Bluetooth SPP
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

            // 7. Sinkronisasi Tema (Light / Dark) & warna Status Bar ke Android
            function syncAndroidTheme() {
                try {
                    installNativeScannerApi();
                    fixProtocolRelativeImages();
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
            setTimeout(installNativeScannerApi, 250);
            setTimeout(installNativeScannerApi, 800);
        })();
    """.trimIndent()
}
