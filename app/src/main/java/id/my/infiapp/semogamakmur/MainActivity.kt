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

    private val headerState = mutableStateOf(NativeHeaderState())
    private val bottomTabsState = mutableStateOf<List<NativeTabItem>>(emptyList())
    private val isDarkState = mutableStateOf(false)
    private val showSettingsDialog = mutableStateOf(false)

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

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
            val header by headerState
            val tabs by bottomTabsState
            val isDark by isDarkState
            val settingsOpen by showSettingsDialog

            LaunchedEffect(isDark) {
                @Suppress("DEPRECATION")
                window.statusBarColor = (if (isDark) 0xFF0F1D3A else 0xFFFFFFFF).toInt()
                @Suppress("DEPRECATION")
                window.navigationBarColor = (if (isDark) 0xFF08152F else 0xFFF8FAFC).toInt()
                val ctrl = WindowCompat.getInsetsController(window, window.decorView)
                ctrl.isAppearanceLightStatusBars = !isDark
                ctrl.isAppearanceLightNavigationBars = !isDark
            }

            MaterialTheme(
                colorScheme = if (isDark) darkColorScheme() else lightColorScheme()
            ) {
                Scaffold(
                    containerColor = if (isDark) Color(0xFF08152F) else Color(0xFFF8FAFC),
                    topBar = {
                        NativeHeaderBar(
                            state = header.copy(isDark = isDark),
                            onBackClick = {
                                val wv = webView
                                if (wv != null && wv.canGoBack()) wv.goBack()
                            },
                            onRefreshClick = { webView?.reload() },
                            onSettingsClick = { showSettingsDialog.value = true }
                        )
                    },
                    bottomBar = {
                        NativeBottomBar(
                            tabs = tabs,
                            isDark = isDark,
                            onTabClick = { tab ->
                                val url = resolveHref(tab.href)
                                if (url.isNotBlank()) webView?.loadUrl(url)
                            }
                        )
                    }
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val url = intent.getStringExtra("target_url")
        if (!url.isNullOrBlank()) {
            webView?.loadUrl(url)
        }
    }

    private fun resolveHref(href: String): String {
        val h = href.trim()
        if (h.isEmpty() || h == "#") return ""
        if (h.startsWith("http://") || h.startsWith("https://")) return h
        val base = AppSettings.getServerUrl(this)
        return if (h.startsWith("/")) "$base$h" else "$base/$h"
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
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = "$userAgentString SemogaMakmurAndroid/1.0"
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

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                view?.evaluateJavascript(WebBridgeScripts.bootstrapScript, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript(WebBridgeScripts.bootstrapScript, null)
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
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

                    "photoCamera" -> handlePhotoCamera()

                    "notification" -> {
                        val title = body.optString("title", "Semoga Makmur")
                        val msg = body.optString("body", body.optString("message", ""))
                        val url = body.optString("url", "")
                        if (msg.isNotBlank()) {
                            NativeNotificationHelper.showNotification(this@MainActivity, title, msg, url)
                        }
                    }

                    "header" -> {
                        val visible = body.optBoolean("visible", true)
                        val title = body.optString("title", "Semoga Makmur")
                        val showBack = body.optBoolean("showBack", false)
                        headerState.value = headerState.value.copy(
                            visible = visible,
                            title = title,
                            showBack = showBack
                        )
                    }

                    "bottomBar" -> {
                        val visible = body.optBoolean("visible", false)
                        val arr = body.optJSONArray("items")
                        val list = mutableListOf<NativeTabItem>()
                        if (visible && arr != null) {
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                list.add(
                                    NativeTabItem(
                                        label = obj.optString("label", ""),
                                        href = obj.optString("href", ""),
                                        active = obj.optBoolean("active", false)
                                    )
                                )
                            }
                        }
                        bottomTabsState.value = list
                    }

                    "theme" -> {
                        isDarkState.value = body.optBoolean("isDark", false)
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
            webView?.evaluateJavascript(js, null)
        }
        NativeScannerActivity.onScannerClosed = {
            webView?.evaluateJavascript("window.__semogaScanCancel && window.__semogaScanCancel();", null)
        }

        startActivity(Intent(this, NativeScannerActivity::class.java).apply {
            putExtra(NativeScannerActivity.EXTRA_CONTINUOUS, continuous)
            putExtra(NativeScannerActivity.EXTRA_TITLE, title)
        })
    }

    private fun handlePhotoCamera() {
        NativePhotoCameraActivity.onPhotoCaptured = { dataUrl ->
            val safe = JSONObject.quote(dataUrl)
            webView?.evaluateJavascript("window.__semogaPhotoResult && window.__semogaPhotoResult($safe);", null)
        }
        NativePhotoCameraActivity.onPhotoCancelled = {
            webView?.evaluateJavascript("window.__semogaPhotoCancel && window.__semogaPhotoCancel();", null)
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
