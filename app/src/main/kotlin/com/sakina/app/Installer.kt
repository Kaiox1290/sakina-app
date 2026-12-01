package com.sakina.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Downloads the new SAKINA APK from our own GitHub release, checks it, then hands it to Android's installer.
 *  Android still shows its own "Install" confirmation: the app cannot install silently. */
object Installer {
    const val PREFIX = "https://github.com/Kaiox1290/sakina-app/releases/download/"
    val progress = mutableIntStateOf(-1)          // -1 idle, 0..100 downloading, 101 verifying
    val message = mutableStateOf("")
    @Volatile private var running = false

    /** Only our own GitHub release downloads over https are allowed. */
    fun allowedUrl(u: String) = u.startsWith(PREFIX) && u.endsWith(".apk") && !u.contains("..") && !u.contains('@')
    /** Redirects may only go to GitHub's own https hosts. */
    fun allowedRedirect(u: String): Boolean = try { val x = URL(u); x.protocol == "https" && (x.host == "github.com" || x.host.endsWith(".githubusercontent.com")) } catch (e: Exception) { false }
    fun sha256(f: File): String { val md = MessageDigest.getInstance("SHA-256"); f.inputStream().use { i -> val b = ByteArray(65536); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }; return md.digest().joinToString("") { "%02x".format(it) } }

    private fun certs(pi: android.content.pm.PackageInfo): Set<String> {
        val md = { b: ByteArray -> MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) } }
        return if (Build.VERSION.SDK_INT >= 28) (pi.signingInfo?.apkContentsSigners ?: emptyArray()).map { md(it.toByteArray()) }.toSet()
        else @Suppress("DEPRECATION") (pi.signatures ?: emptyArray()).map { md(it.toByteArray()) }.toSet()
    }
    /** The file must be SAKINA itself, newer than the installed version, and signed with the same key as the installed app. */
    fun verifyApk(c: Context, f: File): String? {
        val pm = c.packageManager
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val a = pm.getPackageArchiveInfo(f.path, flag) ?: return tr("الملف ليس تطبيقًا صالحًا", "The file is not a valid app")
        if (a.packageName != c.packageName) return tr("الملف ليس سَكِينَة", "The file is not SAKINA")
        val mine = pm.getPackageInfo(c.packageName, flag)
        @Suppress("DEPRECATION") val newCode = if (Build.VERSION.SDK_INT >= 28) a.longVersionCode else a.versionCode.toLong()
        @Suppress("DEPRECATION") val oldCode = if (Build.VERSION.SDK_INT >= 28) mine.longVersionCode else mine.versionCode.toLong()
        if (newCode <= oldCode) return tr("الملف ليس أحدث من نسختك", "The file is not newer than your version")
        val x = certs(a); if (x.isEmpty() || x != certs(mine)) return tr("توقيع الملف لا يطابق توقيع التطبيق. لن يُثبَّت.", "The file signature does not match the app. It will not be installed.")
        return null
    }

    fun start(c0: Context) {
        val c = c0.applicationContext
        if (running) return
        val url = Settings.sp.getString("upd_url", "") ?: ""; val sha = (Settings.sp.getString("upd_sha", "") ?: "").lowercase()
        if (!allowedUrl(url)) { message.value = tr("رابط التحديث غير مسموح", "Update link not allowed"); return }
        running = true; progress.intValue = 0; message.value = ""
        Thread {
            var err: String? = null; var out: File? = null
            try {
                val dir = File(c.cacheDir, "update"); dir.mkdirs(); dir.listFiles()?.forEach { it.delete() }
                out = File(dir, "SAKINA-update.apk")
                var u = url; var h: HttpURLConnection
                var hops = 0
                while (true) {
                    h = URL(u).openConnection() as HttpURLConnection
                    h.instanceFollowRedirects = false; h.connectTimeout = 15000; h.readTimeout = 20000; h.setRequestProperty("User-Agent", "SAKINA-update")
                    val rc = h.responseCode
                    if (rc in 301..308 && rc != 304) { val l = h.getHeaderField("Location") ?: throw Exception("redirect"); h.disconnect(); u = URL(URL(u), l).toString(); if (!allowedRedirect(u) || ++hops > 5) throw Exception("blocked"); continue }
                    if (rc != 200) throw Exception("http $rc")
                    break
                }
                val total = h.contentLengthLong
                h.inputStream.use { i -> out.outputStream().use { o -> val b = ByteArray(32768); var got = 0L; while (true) { val n = i.read(b); if (n < 0) break; o.write(b, 0, n); got += n; if (total > 0) progress.intValue = (got * 100 / total).toInt().coerceIn(0, 99) } } }
                h.disconnect()
                progress.intValue = 101
                if (out.length() < 100_000) throw Exception("small")
                if (sha.length == 64 && sha256(out) != sha) err = tr("بصمة الملف لا تطابق بصمة الإصدار. حُذف الملف.", "The file hash does not match the release hash. The file was deleted.")
                if (err == null) err = verifyApk(c, out)
            } catch (e: Exception) { err = tr("تعذّر التحميل. تأكد من الإنترنت وحاول مجددًا.", "Download failed. Check your internet and try again.") }
            running = false; progress.intValue = -1
            if (err != null) { out?.delete(); message.value = err } else { message.value = tr("تم التحميل والتحقق. وافق على التثبيت في نافذة أندرويد.", "Downloaded and verified. Confirm the install in the Android window."); install(c, out!!) }
        }.start()
    }

    /** Opens Android's install confirmation. If installs from this app are not allowed yet, opens that setting first. */
    fun install(c: Context, f: File) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !c.packageManager.canRequestPackageInstalls()) {
                message.value = tr("اسمح لسَكِينَة بتثبيت التحديثات ثم ارجع واضغط تثبيت مرة أخرى.", "Allow SAKINA to install updates, then come back and tap Install again.")
                c.startActivity(Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return
            }
            val uri = FileProvider.getUriForFile(c, c.packageName + ".updates", f)
            c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { message.value = tr("تعذّر فتح المثبّت", "Could not open the installer") }
    }
    fun ready(c: Context): File? = File(File(c.cacheDir, "update"), "SAKINA-update.apk").takeIf { it.exists() }
}
