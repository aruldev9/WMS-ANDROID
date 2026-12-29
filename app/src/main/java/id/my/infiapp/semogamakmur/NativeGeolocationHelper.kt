package id.my.infiapp.semogamakmur

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import org.json.JSONObject

class NativeGeolocationHelper(
    private val context: Context,
    private val evaluateJs: (String) -> Unit
) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun requestCurrentPosition(callbackId: String) {
        if (!hasLocationPermission()) {
            reject(callbackId, 1, "Izin lokasi belum diberikan.")
            return
        }

        val cts = CancellationTokenSource()
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { location ->
                if (location != null) {
                    resolve(callbackId, location.latitude, location.longitude, location.accuracy.toDouble(), location.time)
                } else {
                    fusedClient.lastLocation.addOnSuccessListener { last ->
                        if (last != null) {
                            resolve(callbackId, last.latitude, last.longitude, last.accuracy.toDouble(), last.time)
                        } else {
                            reject(callbackId, 2, "Lokasi GPS tidak tersedia. Pastikan GPS aktif.")
                        }
                    }.addOnFailureListener { e ->
                        reject(callbackId, 2, e.message ?: "Gagal mengambil lokasi.")
                    }
                }
            }
            .addOnFailureListener { e ->
                reject(callbackId, 2, e.message ?: "Gagal mengambil lokasi.")
            }
    }

    private fun resolve(callbackId: String, lat: Double, lng: Double, acc: Double, timestamp: Long) {
        val coords = JSONObject().apply {
            put("latitude", lat)
            put("longitude", lng)
            put("accuracy", acc)
        }
        val payload = JSONObject().apply {
            put("coords", coords)
            put("timestamp", timestamp)
        }
        val safeId = JSONObject.quote(callbackId)
        evaluateJs("window.__semogaGeoResolve && window.__semogaGeoResolve($safeId, $payload);")
    }

    private fun reject(callbackId: String, code: Int, message: String) {
        val safeId = JSONObject.quote(callbackId)
        val safeMsg = JSONObject.quote(message)
        evaluateJs("window.__semogaGeoReject && window.__semogaGeoReject($safeId, $code, $safeMsg);")
    }
}
