package id.my.infiapp.semogamakmur

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

class NativeScannerActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CONTINUOUS = "continuous"
        const val EXTRA_TITLE = "title"

        var onBarcodeResult: ((String, Boolean) -> Unit)? = null
        var onScannerClosed: (() -> Unit)? = null
        var activeInstance: NativeScannerActivity? = null
    }

    private var continuousMode = false
    private var resultDelivered = false
    private var lastCode = ""
    private var lastScanTime = 0L
    private var camera: Camera? = null
    private val feedbackState = mutableStateOf<Triple<String, String, String>?>(null)

    fun showFeedback(style: String, title: String, detail: String) {
        runOnUiThread {
            feedbackState.value = Triple(style, title, detail)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeInstance = this
        continuousMode = intent.getBooleanExtra(EXTRA_CONTINUOUS, false)
        val titleText = intent.getStringExtra(EXTRA_TITLE) ?: "Scan Barcode / QR"

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            onScannerClosed?.invoke()
            finish()
            return
        }

        setContent {
            var torchOn by remember { mutableStateOf(false) }
            val feedback by feedbackState

            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        startCamera(previewView)
                        previewView
                    }
                )

                // Top controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (!resultDelivered) {
                                resultDelivered = true
                                onScannerClosed?.invoke()
                            }
                            finish()
                        },
                        modifier = Modifier.size(42.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                    }

                    Text(
                        text = titleText,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )

                    IconButton(
                        onClick = {
                            torchOn = !torchOn
                            camera?.cameraControl?.enableTorch(torchOn)
                        },
                        modifier = Modifier.size(42.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(
                            if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = "Flash",
                            tint = if (torchOn) Color(0xFFFACC15) else Color.White
                        )
                    }
                }

                // Reticle box
                Box(
                    modifier = Modifier
                        .size(260.dp)
                        .align(Alignment.Center)
                        .border(2.5.dp, Color(0xFF38BDF8), RoundedCornerShape(20.dp))
                )

                // Continuous mode feedback banner
                if (feedback != null) {
                    val (style, fbTitle, fbDetail) = feedback!!
                    val bg = when (style) {
                        "error" -> Color(0xFFDC2626)
                        "warn", "warning" -> Color(0xFFD97706)
                        else -> Color(0xFF10B981)
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(20.dp)
                            .fillMaxWidth()
                            .background(bg.copy(alpha = 0.94f), RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text(fbTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (fbDetail.isNotBlank()) {
                            Text(fbDetail, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
    private fun startCamera(previewView: PreviewView) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        val executor = Executors.newSingleThreadExecutor()
        val scanner = BarcodeScanning.getClient()

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysis.setAnalyzer(executor) { imageProxy ->
                val mediaImage = imageProxy.image
                if (mediaImage != null) {
                    val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                    scanner.process(input)
                        .addOnSuccessListener { barcodes ->
                            val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                            if (!raw.isNullOrBlank()) {
                                val now = System.currentTimeMillis()
                                if (raw != lastCode || (now - lastScanTime) > 1500L) {
                                    lastCode = raw
                                    lastScanTime = now
                                    vibrateTap()
                                    runOnUiThread {
                                        resultDelivered = true
                                        onBarcodeResult?.invoke(raw, continuousMode)
                                        if (!continuousMode) {
                                            finish()
                                        }
                                    }
                                }
                            }
                        }
                        .addOnCompleteListener { imageProxy.close() }
                } else {
                    imageProxy.close()
                }
            }

            try {
                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(this))
    }

    @Suppress("DEPRECATION")
    private fun vibrateTap() {
        val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            v.vibrate(45)
        }
    }

    override fun onDestroy() {
        if (!resultDelivered) {
            resultDelivered = true
            onScannerClosed?.invoke()
        }
        if (activeInstance === this) activeInstance = null
        super.onDestroy()
    }
}
