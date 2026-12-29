package id.my.infiapp.semogamakmur

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors

class NativeBluetoothPrinter(
    private val context: Context,
    private val evaluateJs: (String) -> Unit
) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val executor = Executors.newSingleThreadExecutor()
    private var socket: BluetoothSocket? = null
    private var outStream: OutputStream? = null
    private var connectedAddress: String? = null
    private var connectedName: String? = null

    private fun adapter(): BluetoothAdapter? {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return mgr?.adapter
    }

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<Pair<String, String>> {
        if (!hasBluetoothPermission()) return emptyList()
        val bt = adapter() ?: return emptyList()
        if (!bt.isEnabled) return emptyList()
        return bt.bondedDevices.map { (it.name ?: "Printer") to it.address }
    }

    @SuppressLint("MissingPermission")
    fun handle(body: JSONObject) {
        val id = body.optString("id", "")
        val action = body.optString("action", "")

        when (action) {
            "scan", "list", "getPaired" -> {
                if (!hasBluetoothPermission()) {
                    reject(id, "Izin Bluetooth belum diberikan.")
                    return
                }
                val list = getPairedDevices()
                val arr = JSONArray()
                for ((name, mac) in list) {
                    arr.put(JSONObject().apply {
                        put("id", mac)
                        put("address", mac)
                        put("name", name)
                    })
                }
                resolve(id, JSONObject().apply { put("devices", arr) })
            }

            "connect" -> {
                val targetMac = body.optString("address", "")
                    .ifBlank { body.optString("id", "") }
                    .ifBlank { AppSettings.getPrinterMac(context).orEmpty() }
                if (targetMac.isBlank()) {
                    reject(id, "Pilih printer Bluetooth terlebih dahulu di Pengaturan.")
                    return
                }
                connectToMac(targetMac, id)
            }

            "write", "print" -> {
                val base64 = body.optString("base64", "")
                val text = body.optString("text", "")
                val bytes = when {
                    base64.isNotBlank() -> Base64.decode(base64, Base64.DEFAULT)
                    text.isNotBlank() -> text.toByteArray(Charsets.UTF_8)
                    else -> ByteArray(0)
                }
                if (bytes.isEmpty()) {
                    reject(id, "Data cetak kosong.")
                    return
                }
                writeBytes(bytes, id)
            }

            "disconnect" -> {
                disconnect()
                resolve(id, JSONObject().apply { put("disconnected", true) })
            }

            "status" -> {
                resolve(id, JSONObject().apply {
                    put("connected", socket?.isConnected == true)
                    put("address", connectedAddress ?: "")
                    put("name", connectedName ?: "")
                })
            }

            else -> reject(id, "Aksi Bluetooth tidak dikenal: $action")
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToMac(mac: String, callbackId: String = "") {
        if (!hasBluetoothPermission()) {
            if (callbackId.isNotBlank()) reject(callbackId, "Izin Bluetooth belum diberikan.")
            return
        }
        executor.execute {
            try {
                val bt = adapter() ?: throw IllegalStateException("Perangkat tidak mendukung Bluetooth.")
                if (!bt.isEnabled) throw IllegalStateException("Bluetooth belum aktif.")
                disconnectInternal()

                val device: BluetoothDevice = bt.getRemoteDevice(mac)
                val sock = device.createRfcommSocketToServiceRecord(sppUuid)
                bt.cancelDiscovery()
                sock.connect()
                socket = sock
                outStream = sock.outputStream
                connectedAddress = mac
                connectedName = device.name ?: "Printer"
                AppSettings.setPrinter(context, mac, connectedName)

                if (callbackId.isNotBlank()) {
                    resolve(callbackId, JSONObject().apply {
                        put("connected", true)
                        put("address", mac)
                        put("name", connectedName)
                    })
                }
            } catch (e: Exception) {
                disconnectInternal()
                if (callbackId.isNotBlank()) {
                    reject(callbackId, e.message ?: "Gagal terhubung ke printer Bluetooth.")
                }
            }
        }
    }

    private fun writeBytes(bytes: ByteArray, callbackId: String) {
        executor.execute {
            try {
                if (socket?.isConnected != true) {
                    val savedMac = AppSettings.getPrinterMac(context)
                    if (!savedMac.isNullOrBlank() && hasBluetoothPermission()) {
                        val bt = adapter()
                        val device = bt?.getRemoteDevice(savedMac)
                        if (device != null) {
                            @SuppressLint("MissingPermission")
                            val sock = device.createRfcommSocketToServiceRecord(sppUuid)
                            @SuppressLint("MissingPermission")
                            val unused = bt.cancelDiscovery()
                            @SuppressLint("MissingPermission")
                            val conn = sock.connect()
                            socket = sock
                            outStream = sock.outputStream
                            connectedAddress = savedMac
                        }
                    }
                }
                val stream = outStream ?: throw IllegalStateException("Printer Bluetooth belum terhubung.")
                stream.write(bytes)
                stream.flush()
                resolve(callbackId, JSONObject().apply { put("written", bytes.size) })
            } catch (e: Exception) {
                disconnectInternal()
                reject(callbackId, e.message ?: "Gagal mengirim data ke printer.")
            }
        }
    }

    fun disconnect() {
        executor.execute { disconnectInternal() }
    }

    private fun disconnectInternal() {
        try { outStream?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        outStream = null
        socket = null
        if (connectedAddress != null) {
            val addr = connectedAddress
            connectedAddress = null
            connectedName = null
            evaluateJs("window.__semogaBtDisconnected && window.__semogaBtDisconnected({address:${JSONObject.quote(addr)}});")
        }
    }

    private fun resolve(callbackId: String, result: JSONObject) {
        if (callbackId.isBlank()) return
        evaluateJs("window.__semogaBtResolve && window.__semogaBtResolve(${JSONObject.quote(callbackId)}, $result);")
    }

    private fun reject(callbackId: String, message: String) {
        if (callbackId.isBlank()) return
        val err = JSONObject().apply { put("message", message) }
        evaluateJs("window.__semogaBtReject && window.__semogaBtReject(${JSONObject.quote(callbackId)}, $err);")
    }
}
