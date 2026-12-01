package com.sakina.app

import android.content.Context
import android.os.Build
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.time.LocalDate

/** Opt-in anonymous usage count. OFF by default. Sends at most once a day:
 *  a random install id, the app version and the Android API level. Nothing else. */
object Stats {
    private const val PROJECT = "sakina-stats-ky"
    private const val KEY = "AIzaSyAhh2FLJZULTp_AeCEGAtQAEFuhpBpTxZo" // Firebase web key: public by design, access is limited by Firestore rules
    const val PREF_ON = "stats_on"

    fun randomId(): String { val b = ByteArray(16); SecureRandom().nextBytes(b); return b.joinToString("") { "%02x".format(it) } }

    /** Optional nickname the user typed: at most 24 characters, no control characters. Empty means none is sent. */
    fun cleanNick(s: String): String = s.filter { !it.isISOControl() }.trim().take(24)

    fun body(id: String, version: String, sdk: Int, day: String, nick: String = ""): String {
        val n = cleanNick(nick)
        val nf = if (n.isEmpty()) "" else ""","nick":{"stringValue":${org.json.JSONObject.quote(n)}}"""
        return """{"writes":[{"update":{"name":"projects/$PROJECT/databases/(default)/documents/installs/$id","fields":{"v":{"stringValue":"$version"},"sdk":{"integerValue":"$sdk"},"day":{"stringValue":"$day"}$nf}}}]}"""
    }

    /** Call on app start. Does nothing unless the user turned stats on. */
    fun maybeSend(c: Context, force: Boolean = false, done: ((Boolean) -> Unit)? = null) {
        val sp = Settings.sp
        if (!sp.getBoolean(PREF_ON, false)) { done?.invoke(false); return }
        val today = LocalDate.now().toString()
        val nick = cleanNick(sp.getString("stats_nick", "") ?: "")
        if (!force && sp.getString("stats_last", "") == today && sp.getString("stats_nick_sent", "") == nick) { done?.invoke(true); return }
        var id = sp.getString("stats_id", "") ?: ""
        if (id.length != 32) { id = randomId(); sp.edit().putString("stats_id", id).apply() }
        val ver = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
        Thread {
            var ok = false
            try {
                val u = URL("https://firestore.googleapis.com/v1/projects/$PROJECT/databases/(default)/documents:commit?key=$KEY")
                val h = u.openConnection() as HttpURLConnection
                h.requestMethod = "POST"; h.connectTimeout = 8000; h.readTimeout = 8000; h.doOutput = true
                h.setRequestProperty("Content-Type", "application/json")
                h.outputStream.use { it.write(body(id, ver.take(12), Build.VERSION.SDK_INT, today, nick).toByteArray()) }
                if (h.responseCode == 200) { sp.edit().putString("stats_last", today).putString("stats_nick_sent", nick).apply(); ok = true }
                h.disconnect()
            } catch (e: Exception) { /* try again next launch */ }
            Settings.tick.intValue++; done?.invoke(ok)
        }.start()
    }

    /** Turning it off forgets the id on this device. */
    fun onChanged(on: Boolean) { if (!on) Settings.sp.edit().remove("stats_id").remove("stats_last").remove("stats_nick").remove("stats_nick_sent").apply() }
}
