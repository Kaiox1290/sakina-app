package com.sakina.app

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant

/** Local control center. Everything here is read from the device, so it works offline.
 *  Only the update card uses the internet, and it keeps its last result when offline. */
@Composable fun ControlCenterScreen(go: Go, back: () -> Unit) {
    val c = LocalContext.current; val dao = rememberDao(); val td = today(); val from = td - 13
    var tab by remember { mutableStateOf("home") }
    val done by dao.taskDone(from, td).collectAsState(emptyList())
    val adh by dao.adhkarRange(from, td).collectAsState(emptyList())
    val pages by dao.pagesRead(from, td).collectAsState(emptyList())
    val hab by dao.habitLogs(from, td).collectAsState(emptyList())
    val tas by dao.tasbihRange(from, td).collectAsState(emptyList())
    val totals by produceState(listOf(0, 0, 0, 0, 0, 0)) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { listOf(dao.cntAdhkar(), dao.cntTasks(), dao.cntHabits(), dao.sumStudy() / 60, dao.cntPages(), dao.sumTasbih()) }
    }
    fun active(d: Long) = done.count { it.day == d } + adh.count { it.day == d && it.done } + pages.count { it.day == d } + hab.count { it.day == d } + tas.count { it.day == d && it.count > 0 }
    val days = (from..td).toList()
    val activeSet = days.filter { active(it) > 0 }.toSet()
    val name = Settings.str("name")
    val cur = Updater.current(c)
    Screen(tr("لوحة التحكم", "Control center"), back) {
        Glass(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Ring(minOf(1f, activeSet.size / 14f), 72, 8, color = GoldT, label = numS(activeSet.size.toString()))
                Column(Modifier.weight(1f)) {
                    Text(if (name.isBlank()) tr("أهلًا بك", "Welcome") else tr("أهلًا يا $name", "Welcome, $name"), style = MaterialTheme.typography.titleLarge)
                    Sub(tr("الإصدار $cur · البيانات محفوظة على جهازك", "Version $cur · data saved on this device"))
                    Sub(tr("${num(activeSet.size)} يومًا نشطًا من آخر ١٤ · سلسلة ${num(streak(activeSet, td))}", "${activeSet.size} active days of the last 14 · streak ${streak(activeSet, td)}"))
                }
            }
        }
        ChipRow(listOf("home" to tr("الرئيسية", "Home"), "stats" to tr("الإحصاءات", "Stats"), "control" to tr("التحكم", "Control")), tab) { tab = it }
        when (tab) {
            "home" -> {
                DevNotices()
                UpdateCard(cur)
                val tiles = listOf(
                    tr("أذكار مكتملة", "Adhkar done") to totals[0], tr("مهام منجزة", "Tasks done") to totals[1], tr("عادات مسجلة", "Habit logs") to totals[2],
                    tr("ساعات الدراسة", "Study hours") to totals[3], tr("صفحات قرآن", "Quran pages") to totals[4], tr("تسبيحات", "Tasbih") to totals[5]
                )
                tiles.chunked(2).forEach { r -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    r.forEach { (l, v) -> Glass(Modifier.weight(1f), pad = 14) { Text(num(v), style = MaterialTheme.typography.headlineSmall, color = GoldT, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()); Sub(l, Modifier.fillMaxWidth()) } }
                } }
                Sub(tr("الأرقام من جهازك فقط. اليوم الفائت ليس فشلًا.", "Numbers come from this device only. A missed day is not a failure."))
            }
            "stats" -> {
                val lbl = days.map { numS(dayOf(it).dayOfMonth.toString()) }
                SectionLabel(tr("نشاطك آخر ١٤ يومًا", "Your activity, last 14 days"))
                Glass(Modifier.fillMaxWidth()) { BarChart(days.map { active(it).toFloat() }, lbl) }
                Sub(tr("النشاط = مهام وأذكار وقرآن وعادات وتسبيح مسجّلة في اليوم.", "Activity = tasks, adhkar, Quran pages, habits and tasbih logged that day."))
                Btn(tr("الإحصائيات الكاملة", "Full statistics"), { go("stats") }, Modifier.fillMaxWidth())
            }
            else -> {
                var nm by remember { mutableStateOf(name) }
                Glass(Modifier.fillMaxWidth()) {
                    Field(nm, { nm = it; Settings.put("name", it.trim()) }, tr("الاسم (يُحفظ على الجهاز)", "Name (saved on this device)"))
                    var upd by remember { mutableStateOf(Settings.bool(Updater.PREF_ON, true)) }
                    RowSwitch(tr("فحص التحديثات تلقائيًا", "Check for updates automatically"), upd, { upd = it; Settings.put(Updater.PREF_ON, it); if (it) Updater.check(c.applicationContext, true) },
                        tr("يسأل صفحة الإصدارات العامة على GitHub فقط. لا يُرسل أي بيانات عنك.", "Only asks the public GitHub releases page. Sends no data about you."))
                }
                Btn(tr("الإعدادات", "Settings"), { go("settings") }, Modifier.fillMaxWidth(), outlined = true)
                Btn(tr("الإشعارات", "Notifications"), { go("notifications") }, Modifier.fillMaxWidth(), outlined = true)
                Btn(tr("سياسة الخصوصية", "Privacy policy"), { go("privacy") }, Modifier.fillMaxWidth(), outlined = true)
            }
        }
    }
}

@Composable private fun UpdateCard(cur: String) {
    val c = LocalContext.current
    Settings.tick.intValue
    val ver = Settings.sp.getString("upd_ver", "") ?: ""; val url = Settings.sp.getString("upd_url", "") ?: ""
    val at = Settings.sp.getLong("upd_checked", 0L)
    val avail = Updater.available(c)
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val online = Updater.online(c)
    Glass(Modifier.fillMaxWidth()) {
        Text(if (avail) tr("يوجد تحديث: $ver", "Update available: $ver") else tr("التطبيق محدّث", "You are up to date"), style = MaterialTheme.typography.titleMedium, color = if (avail) GoldT else EmeraldT)
        Sub(if (at == 0L) tr("لم يُفحص بعد. اتصل بالإنترنت وسيفحص التطبيق تلقائيًا.", "Not checked yet. Connect to the internet and the app will check automatically.")
            else tr("آخر فحص: ${numS(java.time.LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone()).toString().replace('T', ' ').take(16))}", "Last checked: ${java.time.LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone()).toString().replace('T', ' ').take(16)}"))
        Sub(if (online) tr("متصل بالإنترنت", "Online") else tr("بدون إنترنت. التطبيق يعمل عادي وسيفحص عند الاتصال.", "Offline. The app works normally and will check when you connect."))
        if (avail && url.isNotEmpty()) {
            InstallButton(ver, url)
            Sub(tr("يُحمَّل من صفحة إصدارات سَكِينَة على GitHub فقط ويُتحقق من الملف قبل التثبيت، ثم تؤكد التثبيت في نافذة أندرويد. بياناتك تبقى.", "Downloaded only from SAKINA's GitHub releases and checked before install; then you confirm in the Android window. Your data stays."))
        }
        Btn(if (busy) tr("جارٍ الفحص…", "Checking…") else tr("افحص الآن", "Check now"), {
            busy = true; msg = ""
            Updater.check(c.applicationContext, true) { ok -> busy = false; msg = if (ok) "" else tr("تعذّر الفحص. تأكد من الإنترنت.", "Could not check. Check your internet.") }
        }, Modifier.fillMaxWidth(), enabled = !busy, outlined = true)
        if (msg.isNotEmpty()) Sub(msg)
    }
}

@Composable fun InstallButton(ver: String, url: String) {
    val c = LocalContext.current
    val p = Installer.progress.intValue; val m = Installer.message.value
    if (p >= 0) {
        if (p <= 100) LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth(), color = EmeraldT)
        Sub(if (p <= 100) tr("جارٍ التحميل… $p٪", "Downloading… $p%") else tr("جارٍ التحقق من الملف…", "Verifying the file…"))
    } else Btn(tr("تحميل وتثبيت $ver", "Download and install $ver"), { Installer.start(c) }, Modifier.fillMaxWidth())
    if (m.isNotEmpty()) Sub(m)
    if (p < 0 && Installer.ready(c) != null && m.isNotEmpty()) Btn(tr("افتح نافذة التثبيت", "Open the install window"), { Installer.ready(c)?.let { Installer.install(c.applicationContext, it) } }, Modifier.fillMaxWidth(), outlined = true)
}
