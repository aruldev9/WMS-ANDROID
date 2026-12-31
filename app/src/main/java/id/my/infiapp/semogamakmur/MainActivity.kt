package id.my.infiapp.semogamakmur

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private var webView: WebView? = null
    private lateinit var geoHelper: NativeGeolocationHelper
    private lateinit var bluetoothPrinter: NativeBluetoothPrinter

    private val isDarkState = mutableStateOf(false)
    private val statusBarHexState = mutableStateOf<String?>(null)
    private val showSettingsDialog = mutableStateOf(false)

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private val pendingResumeJs = mutableListOf<String>()
    private var isActivityResumed = false

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        fileUploadCallback?.onReceiveValue(uris)
        fileUploadCallback = null
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Permissions handled gracefully on next native call */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(true)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        NativeNotificationHelper.ensureChannel(this)

        val evalJs: (String) -> Unit = { script ->
            runOnUiThread {
                webView?.evaluateJavascript(script, null)
            }
        }
        geoHelper = NativeGeolocationHelper(this, evalJs)
        bluetoothPrinter = NativeBluetoothPrinter(this, evalJs)

        requestInitialPermissions()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val wv = webView
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                } else {
                    finish()
                }
            }
        })

        setContent {
            val isDark by isDarkState
            val statusBarHex by statusBarHexState
            val settingsOpen by showSettingsDialog

            LaunchedEffect(isDark, statusBarHex) {
                val parsedStatus = statusBarHex?.let {
                    try { android.graphics.Color.parseColor(it) } catch (_: Exception) { null }
                }
                val finalStatusColor = parsedStatus ?: (if (isDark) 0xFF0F1D3A else 0xFFFFFFFF).toInt()
                val isLightStatusBg = androidx.core.graphics.ColorUtils.calculateLuminance(finalStatusColor) > 0.5

                @Suppress("DEPRECATION")
                window.statusBarColor = finalStatusColor
                @Suppress("DEPRECATION")
                window.navigationBarColor = (if (isDark) 0xFF08152F else 0xFFF8FAFC).toInt()
                val ctrl = WindowCompat.getInsetsController(window, window.decorView)
                ctrl.isAppearanceLightStatusBars = isLightStatusBg
                ctrl.isAppearanceLightNavigationBars = !isDark
            }

            MaterialTheme(
                colorScheme = if (isDark) darkColorScheme() else lightColorScheme()
            ) {
                Scaffold(
                    containerColor = if (isDark) Color(0xFF08152F) else Color(0xFFF8FAFC)
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                createWebView(ctx).also {
                                    webView = it
                                    val startUrl = intent?.getStringExtra("target_url")
                                        ?.takeIf { u -> u.isNotBlank() }
                                        ?: AppSettings.getServerUrl(ctx)
                                    it.loadUrl(startUrl)
                                }
                            }
                        )
                    }
                }

                if (settingsOpen) {
                    SettingsDialog(
                        onDismiss = { showSettingsDialog.value = false },
                        onSaveUrl = { newUrl ->
                            AppSettings.setServerUrl(this, newUrl)
                            showSettingsDialog.value = false
                            webView?.loadUrl(AppSettings.getServerUrl(this))
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        flushPendingResumeJs()
    }

    override fun onPause() {
        isActivityResumed = false
        super.onPause()
    }

    private fun runOrQueueJs(script: String) {
        runOnUiThread {
            if (isActivityResumed && webView != null) {
                webView?.postDelayed({ webView?.evaluateJavascript(script, null) }, 120)
            } else {
                pendingResumeJs.add(script)
            }
        }
    }

    private fun flushPendingResumeJs() {
        if (pendingResumeJs.isEmpty()) return
        val copy = pendingResumeJs.toList()
        pendingResumeJs.clear()
        webView?.postDelayed({
            copy.forEach { js -> webView?.evaluateJavascript(js, null) }
        }, 180)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val url = intent.getStringExtra("target_url")
        if (!url.isNullOrBlank()) {
            webView?.loadUrl(url)
        }
    }

    private fun requestInitialPermissions() {
        val perms = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(ctx: android.content.Context): WebView {
        val wv = WebView(ctx)
        val prefs = ctx.getSharedPreferences("semoga_makmur_prefs", MODE_PRIVATE)
        if (prefs.getInt("cache_cleared_ver", 0) < 7) {
            wv.clearCache(true)
            prefs.edit().putInt("cache_cleared_ver", 7).apply()
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            loadsImagesAutomatically = true
            blockNetworkImage = false
            blockNetworkLoads = false
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            userAgentString = userAgentString.replace("; wv)", ")").plus(" SemogaMakmurAndroid/1.0")
        }

        wv.addJavascriptInterface(JsBridge(), "SemogaNativeBridge")

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("whatsapp:") || url.startsWith("tel:") || url.startsWith("mailto:") || url.contains("wa.me/")) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (_: Exception) {}
                    return true
                }
                return false
            }

            private val appInfoScript: String =
                "window.__NATIVE_APP_INFO={platform:'android',label:'Aplikasi Android (APK)',version:'${BuildConfig.VERSION_NAME}',build:'${BuildConfig.VERSION_CODE}'};try{window.dispatchEvent(new Event('nativeAppInfoReady'));}catch(e){}"

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                view?.evaluateJavascript(appInfoScript, null)
                view?.evaluateJavascript(WebBridgeScripts.bootstrapScript, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript(appInfoScript, null)
                view?.evaluateJavascript(WebBridgeScripts.bootstrapScript, null)
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest?) {
                runOnUiThread {
                    request?.grant(request.resources)
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                return try {
                    val intent = fileChooserParams?.createIntent()
                    if (intent != null) {
                        fileChooserLauncher.launch(intent)
                        true
                    } else false
                } catch (_: Exception) {
                    fileUploadCallback = null
                    false
                }
            }
        }
        return wv
    }

    inner class JsBridge {
        @JavascriptInterface
        fun postMessage(channel: String, jsonPayload: String) {
            val body = try { JSONObject(jsonPayload) } catch (_: Exception) { JSONObject() }
            runOnUiThread {
                when (channel) {
                    "geolocation" -> {
                        val id = body.optString("id", "")
                        if (id.isNotBlank()) geoHelper.requestCurrentPosition(id)
                    }

                    "bluetooth" -> bluetoothPrinter.handle(body)

                    "scanner" -> handleScanner(body)

                    "photoCamera" -> handlePhotoCamera(body)

                    "notification" -> {
                        val title = body.optString("title", "Semoga Makmur")
                        val msg = body.optString("body", body.optString("message", ""))
                        val url = body.optString("url", "")
                        if (msg.isNotBlank()) {
                            NativeNotificationHelper.showNotification(this@MainActivity, title, msg, url)
                        }
                    }

                    "settings" -> showSettingsDialog.value = true

                    "theme" -> {
                        isDarkState.value = body.optBoolean("isDark", false)
                        val hex = body.optString("statusBarColor", "").trim()
                        statusBarHexState.value = if (hex.startsWith("#")) hex else null
                    }
                }
            }
        }
    }

    private fun handleScanner(body: JSONObject) {
        val action = body.optString("action", "open")
        if (action == "feedback") {
            NativeScannerActivity.activeInstance?.showFeedback(
                body.optString("style", "info"),
                body.optString("title", ""),
                body.optString("detail", "")
            )
            return
        }
        if (action == "close") {
            NativeScannerActivity.activeInstance?.finish()
            return
        }

        val continuous = body.optBoolean("continuous", false)
        val title = body.optString("title", "Scan Barcode / QR")

        NativeScannerActivity.onBarcodeResult = { code, isContinuous ->
            val safe = JSONObject.quote(code)
            val js = if (isContinuous) {
                "window.__semogaScanContinuousResult && window.__semogaScanContinuousResult($safe);"
            } else {
                "window.__semogaScanResult && window.__semogaScanResult($safe);"
            }
            if (isContinuous) {
                runOnUiThread { webView?.evaluateJavascript(js, null) }
            } else {
                runOrQueueJs(js)
            }
        }
        NativeScannerActivity.onScannerClosed = {
            runOrQueueJs("window.__semogaScanCancel && window.__semogaScanCancel();")
        }

        startActivity(Intent(this, NativeScannerActivity::class.java).apply {
            putExtra(NativeScannerActivity.EXTRA_CONTINUOUS, continuous)
            putExtra(NativeScannerActivity.EXTRA_TITLE, title)
        })
    }

    private fun handlePhotoCamera(body: JSONObject) {
        val action = body.optString("action", "open")
        if (action == "prewarm") return
        val isDropship = body.optBoolean("dropship", false)

        NativePhotoCameraActivity.onPhotoCaptured = { dataUrl ->
            val safe = JSONObject.quote(dataUrl)
            val js = if (isDropship) {
                "window.__semogaDropshipPhotoResult && window.__semogaDropshipPhotoResult($safe);"
            } else {
                "window.__semogaPhotoResult && window.__semogaPhotoResult($safe);"
            }
            runOrQueueJs(js)
        }
        NativePhotoCameraActivity.onPhotoCancelled = {
            val js = if (isDropship) {
                "window.__semogaDropshipPhotoCancel && window.__semogaDropshipPhotoCancel();"
            } else {
                "window.__semogaPhotoCancel && window.__semogaPhotoCancel();"
            }
            runOrQueueJs(js)
        }
        startActivity(Intent(this, NativePhotoCameraActivity::class.java))
    }

    @Composable
    private fun SettingsDialog(
        onDismiss: () -> Unit,
        onSaveUrl: (String) -> Unit
    ) {
        var urlDraft by remember { mutableStateOf(AppSettings.getServerUrl(this)) }
        val pairedPrinters = remember { bluetoothPrinter.getPairedDevices() }
        var selectedMac by remember { mutableStateOf(AppSettings.getPrinterMac(this) ?: "") }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Pengaturan Aplikasi", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        label = { Text("URL Server") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Printer Bluetooth (Paired):", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    if (pairedPrinters.isEmpty()) {
                        Text(
                            "Belum ada printer Bluetooth ter-pair (atau Bluetooth nonaktif).",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 140.dp)) {
                            items(pairedPrinters) { (name, mac) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedMac = mac
                                            AppSettings.setPrinter(this@MainActivity, mac, name)
                                            bluetoothPrinter.connectToMac(mac)
                                        }
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(name, fontSize = 13.sp)
                                    if (selectedMac == mac) {
                                        Text("Aktif", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Versi Aplikasi (APK)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onSaveUrl(urlDraft) }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Tutup")
                }
            }
        )
    }
}
