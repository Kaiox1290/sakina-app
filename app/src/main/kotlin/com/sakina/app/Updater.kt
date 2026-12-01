package com.sakina.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import java.net.HttpURLConnection
import java.net.URL

/** Checks the public GitHub releases page for a newer SAKINA. No personal data is sent.
 *  The result is stored on the device, so the "update available" card still shows offline.
 *  Android always asks for confirmation to install: the app cannot update itself silently. */
object Updater {
    const val PREF_ON = "update_check"
    private const val API = "https://api.github.com/repos/Kaiox1290/sakina-app/releases/latest"
    private const val MIN_GAP_MS = 6 * 3600 * 1000L
    @Volatile private var running = false
    private var cb: ConnectivityManager.NetworkCallback? = null

    fun enabled() = Settings.sp.getBoolean(PREF_ON, true)
    fun current(c: Context): String = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "0" } catch (e: Exception) { "0" }

    fun parts(v: String): List<Int> = v.trim().removePrefix("v").removePrefix("V").split('.').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    /** True when [latest] is a higher version than [cur]. */
    fun newer(latest: String, cur: String): Boolean {
        val a = parts(latest); val b = parts(cur)
        for (i in 0 until maxOf(a.size, b.size)) { val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }; if (x != y) return x > y }
        return false
    }
    /** Returns (version, apk url) from a GitHub "latest release" response, or null. Only https GitHub download links are accepted. */
    fun parse(json: String): Pair<String, String>? = try {
        val o = org.json.JSONObject(json)
        val tag = o.getString("tag_name"); val arr = o.getJSONArray("assets")
        var url: String? = null
        for (i in 0 until arr.length()) { val u = arr.getJSONObject(i).getString("browser_download_url"); if (u.endsWith(".apk") && u.startsWith("https://github.com/Kaiox1290/sakina-app/releases/download/")) { url = u; break } }
        if (url == null) null else tag.removePrefix("v") to url
    } catch (e: Exception) { null }

    /** SHA-256 GitHub reports for the APK asset ("digest": "sha256:..."), or "" when absent. */
    fun parseSha(json: String): String = try {
        val arr = org.json.JSONObject(json).getJSONArray("assets"); var r = ""
        for (i in 0 until arr.length()) { val a = arr.getJSONObject(i); if (a.getString("browser_download_url").endsWith(".apk")) { val d = a.optString("digest", ""); if (d.startsWith("sha256:") && d.length == 71) r = d.substring(7).lowercase(); break } }
        r
    } catch (e: Exception) { "" }

    fun available(c: Context): Boolean { val v = Settings.sp.getString("upd_ver", "") ?: ""; return v.isNotEmpty() && newer(v, current(c)) }

    /** Runs in the background. [force] skips the 6-hour gap (used by the "Check now" button). */
    fun check(c: Context, force: Boolean = false, done: ((Boolean) -> Unit)? = null) {
        if (!force && !enabled()) return
        val now = System.currentTimeMillis()
        if (!force && now - Settings.sp.getLong("upd_checked", 0L) < MIN_GAP_MS) return
        if (running) return
        running = true
        Thread {
            var ok = false
            try {
                val h = URL(API).openConnection() as HttpURLConnection
                h.connectTimeout = 8000; h.readTimeout = 8000
                h.setRequestProperty("Accept", "application/vnd.github+json"); h.setRequestProperty("User-Agent", "SAKINA-update-check")
                if (h.responseCode == 200) {
                    val txt = h.inputStream.bufferedReader().use { it.readText() }
                    val r = parse(txt)
                    if (r != null) { Settings.sp.edit().putString("upd_ver", r.first).putString("upd_url", r.second).putString("upd_sha", parseSha(txt)).putLong("upd_checked", now).apply(); ok = true }
                }
                h.disconnect()
            } catch (e: Exception) { /* offline: keep the last saved result */ }
            running = false
            Settings.tick.intValue++
            done?.invoke(ok)
        }.start()
    }

    /** Checks again as soon as the device gets an internet connection while the app is open. */
    fun watch(c: Context) {
        if (cb != null) return
        val cm = c.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val k = object : ConnectivityManager.NetworkCallback() { override fun onAvailable(network: Network) { check(c.applicationContext); Remote.refresh(c.applicationContext) } }
        try { cm.registerDefaultNetworkCallback(k); cb = k } catch (e: Exception) { }
    }
    fun online(c: Context): Boolean = try {
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    } catch (e: Exception) { false }
}
