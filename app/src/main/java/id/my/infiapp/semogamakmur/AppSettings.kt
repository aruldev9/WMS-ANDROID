package id.my.infiapp.semogamakmur

import android.content.Context
import android.content.SharedPreferences

object AppSettings {
    private const val PREF_NAME = "semoga_makmur_prefs"
    private const val KEY_SERVER_URL = "server_url"
    private const val KEY_PRINTER_MAC = "printer_mac"
    private const val KEY_PRINTER_NAME = "printer_name"

    const val DEFAULT_SERVER_URL = "https://app.infiapp.my.id"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getServerUrl(ctx: Context): String {
        val raw = prefs(ctx).getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
        return normalizeUrl(raw)
    }

    fun setServerUrl(ctx: Context, url: String) {
        prefs(ctx).edit().putString(KEY_SERVER_URL, normalizeUrl(url)).apply()
    }

    fun getPrinterMac(ctx: Context): String? = prefs(ctx).getString(KEY_PRINTER_MAC, null)
    fun getPrinterName(ctx: Context): String? = prefs(ctx).getString(KEY_PRINTER_NAME, null)

    fun setPrinter(ctx: Context, mac: String?, name: String?) {
        prefs(ctx).edit()
            .putString(KEY_PRINTER_MAC, mac)
            .putString(KEY_PRINTER_NAME, name)
            .apply()
    }

    fun normalizeUrl(input: String): String {
        var s = input.trim()
        if (s.isEmpty()) return DEFAULT_SERVER_URL
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = "https://$s"
        }
        return s.trimEnd('/')
    }
}
