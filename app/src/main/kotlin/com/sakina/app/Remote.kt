package com.sakina.app

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

/** Developer announcements and per-install status, read from the developer's Firestore (read-only for the app).
 *  - Public config (announcement, minimum version): fetched with the update check; no id is sent.
 *  - Per-install status (disable notice, a message to this install): fetched only if the user turned on anonymous stats,
 *    using that install's random id. Results are cached on the device so everything also shows offline. */
object Remote {
    private const val BASE = "https://firestore.googleapis.com/v1/projects/sakina-stats-ky/databases/(default)/documents"
    private const val KEY = "AIzaSyAhh2FLJZULTp_AeCEGAtQAEFuhpBpTxZo"
    private const val GAP_MS = 5 * 60 * 1000L
    @Volatile private var running = false

    data class Cfg(val min: String, val annId: String, val annAr: String, val annEn: String)
    data class Dev(val banned: Boolean, val reason: String, val msgId: String, val msg: String)

    private fun f(o: org.json.JSONObject, k: String): String = o.optJSONObject("fields")?.optJSONObject(k)?.optString("stringValue", "") ?: ""
    private fun b(o: org.json.JSONObject, k: String): Boolean = o.optJSONObject("fields")?.optJSONObject(k)?.optBoolean("booleanValue", false) ?: false
    fun parseCfg(json: String): Cfg? = try { val o = org.json.JSONObject(json); Cfg(f(o, "minVersion").take(12), f(o, "annId").take(40), f(o, "annAr").take(600), f(o, "annEn").take(600)) } catch (e: Exception) { null }
    fun parseDev(json: String): Dev? = try { val o = org.json.JSONObject(json); Dev(b(o, "banned"), f(o, "reason").take(400), f(o, "msgId").take(40), f(o, "msg").take(600)) } catch (e: Exception) { null }

    private fun get(path: String): Pair<Int, String> {
        val h = URL("$BASE/$path?key=$KEY").openConnection() as HttpURLConnection
        h.connectTimeout = 8000; h.readTimeout = 8000
        val code = h.responseCode
        val txt = if (code == 200) h.inputStream.bufferedReader().use { it.readText() } else ""
        h.disconnect(); return code to txt
    }

    fun consented() = Settings.sp.getInt("stats_consent", 0) >= 16
    fun banned(): Boolean = consented() && Settings.sp.getBoolean(Stats.PREF_ON, false) && Settings.sp.getBoolean("dev_banned", false)

    fun refresh(c: Context, force: Boolean = false, done: ((Boolean) -> Unit)? = null) {
        val sp = Settings.sp; val now = System.currentTimeMillis()
        if (!force && now - sp.getLong("rem_checked", 0L) < GAP_MS) return
        if (running) { done?.invoke(false); return }
        val wantCfg = sp.getBoolean(Updater.PREF_ON, true); val id = sp.getString("stats_id", "") ?: ""; val wantDev = consented() && sp.getBoolean(Stats.PREF_ON, false) && id.length == 32
        if (!wantCfg && !wantDev) { done?.invoke(false); return }
        running = true
        Thread {
            var ok = false
            try {
                if (wantCfg) { val (code, txt) = get("config/app")
                    if (code == 200) parseCfg(txt)?.let { sp.edit().putString("cfg_min", it.min).putString("cfg_ann_id", it.annId).putString("cfg_ann_ar", it.annAr).putString("cfg_ann_en", it.annEn).apply() }
                    else if (code == 404) sp.edit().remove("cfg_min").remove("cfg_ann_id").remove("cfg_ann_ar").remove("cfg_ann_en").apply() }
                if (wantDev) { val (code, txt) = get("devices/$id")
                    if (code == 200) parseDev(txt)?.let { sp.edit().putBoolean("dev_banned", it.banned).putString("dev_reason", it.reason).putString("dev_msg_id", it.msgId).putString("dev_msg", it.msg).apply() }
                    else if (code == 404) sp.edit().putBoolean("dev_banned", false).remove("dev_reason").remove("dev_msg_id").remove("dev_msg").apply() }
                sp.edit().putLong("rem_checked", now).apply(); ok = true
            } catch (e: Exception) { /* offline: keep what is saved */ }
            running = false
            Settings.tick.intValue++
            done?.invoke(ok)
        }.start()
    }

    /** Called when the user turns anonymous stats off: forget everything tied to the install id. */
    fun forgetDevice() { Settings.sp.edit().remove("dev_banned").remove("dev_reason").remove("dev_msg_id").remove("dev_msg").remove("dev_dismissed").apply(); Settings.tick.intValue++ }
}
