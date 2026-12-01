package com.sakina.app

import org.junit.Assert.*
import androidx.compose.ui.graphics.luminance
import org.junit.Test
import java.io.File
import java.time.LocalDate

class V11Test {
    @Test fun khatmaOnTrack() { val p = khatmaPlan(100, 30, 100, 0); assertEquals(0, p.dayIndex); assertEquals(21, p.targetEnd); assertEquals(21, p.behindBy) }
    @Test fun khatmaLastDayReaches604() { val p = khatmaPlan(100, 30, 129, 580); assertEquals(604, p.targetEnd); assertEquals(24, p.remaining); assertEquals(1, p.daysLeft) }
    @Test fun khatmaAheadAndFinished() { val a = khatmaPlan(100, 30, 100, 100); assertEquals(79, a.aheadBy); assertTrue(khatmaPlan(100, 30, 110, 604).finished) }
    @Test fun khatmaOverdueIsGentle() { val p = khatmaPlan(100, 30, 200, 300); assertTrue(p.overdue); assertEquals(304, p.remaining) }
    @Test fun khatmaCatchUp() { val p = khatmaPlan(0, 30, 14, 100); assertEquals(16, p.daysLeft); assertEquals(Math.ceil(504 / 16.0).toInt(), p.catchUpPerDay) }
    @Test fun pointsAndLevels() {
        assertEquals(0, pointsOf(PointsIn())); assertEquals(5 + 3 + 2 + 1 + 1 + 1, pointsOf(PointsIn(1, 1, 1, 10, 1, 100)))
        assertEquals(1, levelOf(0).first); assertEquals(1, levelOf(99).first); assertEquals(2, levelOf(100).first); assertEquals(3, levelOf(300).first)
        val (l, lo, hi) = levelOf(250); assertEquals(2, l); assertEquals(100, lo); assertEquals(300, hi)
    }
    @Test fun pointsNeverDecreaseWithMoreActivity() { assertTrue(pointsOf(PointsIn(2, 2, 2, 20, 2, 200)) > pointsOf(PointsIn(1, 1, 1, 10, 1, 100))) }
    @Test fun badgesUnlock() { val b = badgesOf(PointsIn(adhkarDone = 30)); assertTrue(b.first { it.id == "a1" }.unlocked); assertTrue(b.first { it.id == "a2" }.unlocked); assertFalse(b.first { it.id == "a3" }.unlocked); assertEquals(18, b.size) }
    @Test fun ramadan2027() {
        val r = ramadanInfo(LocalDate.of(2027, 1, 1)); assertTrue("until ${r.daysUntil} on ${r.startsOn}", r.daysUntil in 36..40); assertEquals(0, r.ramadanDay)
        val m = ramadanInfo(LocalDate.of(2027, 2, 12)); assertEquals(0, m.daysUntil); assertTrue(m.ramadanDay in 3..6); assertTrue(m.ramadanLength in 29..30)
    }
    private val base = SugIn(600, "الظهر", "Dhuhr", 120, false, false, false, null, 0, 360, 1380, 0, 0, 2, 0)
    @Test fun suggestMorningAdhkar() { val o = suggest(base); assertTrue(o.doNow.any { it.route == "adhkar/morning" }); assertTrue(o.avoid.isNotEmpty()) }
    @Test fun suggestNearPrayer() { val o = suggest(base.copy(minsToPrayer = 10)); assertEquals("prayer", o.doNow.first().route); assertTrue(o.avoid.any { it.ar.contains("الصلاة") }) }
    @Test fun suggestLateNight() { val o = suggest(base.copy(minNow = 1340, minsToPrayer = 500)); assertTrue(o.avoid.any { it.ar.contains("النوم") }) }
    @Test fun suggestNeverEmptyAndCapped() { val o = suggest(base.copy(morningDone = true, pagesToday = 2)); assertTrue(o.doNow.isNotEmpty()); val big = suggest(base.copy(nextTask = "x", tasksLeft = 9, habitsLeft = 3, minsToPrayer = 5)); assertTrue(big.doNow.size <= 3 && big.avoid.size <= 2) }
    @Test fun nawawiAsset() {
        val h = Nawawi.parse(File("src/main/assets/nawawi.json").readText()); assertEquals(42, h.size); assertTrue(h.all { it.ar.isNotBlank() && it.en.isNotBlank() })
        assertTrue(h[0].ar.contains("إنَّمَا الْأَعْمَالُ"))
    }
}

class BackupPrivacyTest {
    @Test fun locationExcludedByDefault() { assertFalse(Backup.includePref("lat", false)); assertFalse(Backup.includePref("lng", false)); assertFalse(Backup.includePref("city", false)); assertTrue(Backup.includePref("lat", true)); assertTrue(Backup.includePref("theme", false)) }
    @Test fun folderAndTimerNeverExported() { for (k in listOf("ab_uri", "alarm_keys", "focus_end")) assertFalse(Backup.includePref(k, true)) }
}

class V12Test {
    private fun lum(c: androidx.compose.ui.graphics.Color) = c.luminance()
    private fun ratio(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double { val x = lum(a).toDouble(); val y = lum(b).toDouble(); return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05) }
    @Test fun textContrastInBothThemes() {
        for ((n, s) in listOf("dark" to DarkScheme, "light" to LightScheme)) {
            assertTrue("$n onBackground", ratio(s.onBackground, s.background) >= 7.0)
            assertTrue("$n onSurface", ratio(s.onSurface, s.surface) >= 7.0)
            assertTrue("$n onSurfaceVariant/surface", ratio(s.onSurfaceVariant, s.surface) >= 4.5)
            assertTrue("$n onSurfaceVariant/background", ratio(s.onSurfaceVariant, s.background) >= 4.5)
            assertTrue("$n onPrimary", ratio(s.onPrimary, s.primary) >= 4.5)
        }
        assertTrue("gold dark", ratio(Gold, DarkScheme.background) >= 4.5); assertTrue("gold light", ratio(GoldInk, LightScheme.background) >= 4.5)
        assertTrue("emerald dark", ratio(Emerald, DarkScheme.surface) >= 4.5); assertTrue("emerald light", ratio(EmeraldInk, LightScheme.surface) >= 4.5)
        assertTrue("danger dark", ratio(Danger, DarkScheme.surface) >= 4.5); assertTrue("danger light", ratio(DangerInk, LightScheme.surface) >= 4.5)
        assertTrue("white on emerald button", ratio(androidx.compose.ui.graphics.Color.White, EmeraldDeep) >= 4.5)
    }
    @Test fun occasions2027() {
        val o = occasions(LocalDate.of(2027, 2, 12)).associateBy { it.key }
        assertTrue(o["fitr"]!!.date in LocalDate.of(2027, 3, 9)..LocalDate.of(2027, 3, 11))
        assertTrue(o["adha"]!!.date in LocalDate.of(2027, 5, 15)..LocalDate.of(2027, 5, 18))
        assertEquals(o["adha"]!!.date.minusDays(1), o["arafah"]!!.date)
        assertEquals(5, o.size); assertEquals(0, occasions(LocalDate.of(2027, 2, 8)).first { it.key == "ramadan" }.daysUntil)
    }
    @Test fun prayerLog() {
        var s = ""; s = togglePrayerLog(s, "asr"); s = togglePrayerLog(s, "fajr"); assertEquals(setOf("fajr", "asr"), parsePrayerLog(s)); assertEquals("fajr,asr", s)
        s = togglePrayerLog(s, "asr"); assertEquals("fajr", s); assertEquals(emptySet<String>(), parsePrayerLog("junk,,x"))
        assertEquals(10, pointsOf(PointsIn(prayers = 5)))
    }
}

class SurahTypeTest {
    @Test fun meccanMedinanLabels() {
        val arr = org.json.JSONArray(java.io.File("src/main/assets/quran.json").readText())
        val t = (0 until arr.length()).associate { arr.getJSONObject(it).getInt("n") to arr.getJSONObject(it).getString("t") }
        assertEquals(86, t.values.count { it == "M" }); assertEquals(28, t.values.count { it == "D" })
        listOf(2, 3, 4, 5, 8, 9, 24, 33, 110).forEach { assertEquals("surah $it Medinan", "D", t[it]) }
        listOf(1, 6, 7, 36, 112, 113, 114).forEach { assertEquals("surah $it Meccan", "M", t[it]) }
    }
}

class StatsTest {
    @Test fun bodyHasOnlyAnonymousFields() {
        val id = Stats.randomId()
        assertEquals(32, id.length); assertTrue(id.matches(Regex("[0-9a-f]{32}")))
        assertNotEquals(id, Stats.randomId())
        val b = Stats.body(id, "1.4", 34, "2026-11-26")
        assertTrue(b.contains("\"v\"") && b.contains("\"sdk\"") && b.contains("\"day\""))
        assertFalse(b.contains("lat", ignoreCase = true)); assertFalse(b.contains("name\":\"x"))
        org.json.JSONObject(b)
    }
}

class AdhanVoicesTest {
    @Test fun voicesHaveFilesAndCredits() {
        val ids = AdhanVoices.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size); assertTrue(AdhanVoices.all.size >= 6)
        AdhanVoices.all.forEach { v ->
            assertTrue("missing ${v.raw}", File("src/main/res/raw/${v.raw}.ogg").exists())
            assertTrue(v.credit.contains("CC")); assertTrue(v.url.startsWith("https://commons.wikimedia.org/"))
        }
    }
}

class UpdaterTest {
    @Test fun versions() {
        assertTrue(Updater.newer("1.6", "1.5")); assertTrue(Updater.newer("v1.10", "1.9")); assertTrue(Updater.newer("2.0", "1.9.9"))
        assertFalse(Updater.newer("1.5", "1.5")); assertFalse(Updater.newer("1.4", "1.5")); assertFalse(Updater.newer("1.5.0", "1.5"))
    }
    @Test fun parsesOnlyOwnApk() {
        val ok = """{"tag_name":"v1.6","assets":[{"browser_download_url":"https://github.com/Kaiox1290/sakina-app/releases/download/v1.6/SAKINA-1.6.apk"}]}"""
        assertEquals("1.6" to "https://github.com/Kaiox1290/sakina-app/releases/download/v1.6/SAKINA-1.6.apk", Updater.parse(ok))
        val bad = """{"tag_name":"v9","assets":[{"browser_download_url":"https://evil.example/x.apk"}]}"""
        assertNull(Updater.parse(bad)); assertNull(Updater.parse("not json"))
    }
}

class RemoteTest {
    @Test fun parseCfg() {
        val j = """{"fields":{"minVersion":{"stringValue":"1.6"},"annId":{"stringValue":"7"},"annAr":{"stringValue":"مرحبا"},"annEn":{"stringValue":"hi"}}}"""
        assertEquals(Remote.Cfg("1.6", "7", "مرحبا", "hi"), Remote.parseCfg(j)); assertNull(Remote.parseCfg("x"))
    }
    @Test fun parseDev() {
        val j = """{"fields":{"banned":{"booleanValue":true},"reason":{"stringValue":"r"}}}"""
        assertEquals(Remote.Dev(true, "r", "", ""), Remote.parseDev(j)); assertFalse(Remote.parseDev("{}")!!.banned)
    }
}

class StatsNickTest {
    @Test fun nick() {
        assertEquals("abc", Stats.cleanNick("  abc\n")); assertEquals(24, Stats.cleanNick("x".repeat(40)).length)
        assertFalse(Stats.body("a".repeat(32), "1.8", 34, "2026-01-01").contains("nick"))
        val b = Stats.body("a".repeat(32), "1.8", 34, "2026-01-01", "Tab \"A7\"")
        assertTrue(b.contains("\"nick\":{\"stringValue\":\"Tab \\\"A7\\\"\"}"))
    }
}

class InstallerTest {
    @Test fun urls() {
        assertTrue(Installer.allowedUrl("https://github.com/Kaiox1290/sakina-app/releases/download/v1.8/SAKINA-1.8.apk"))
        assertFalse(Installer.allowedUrl("http://github.com/Kaiox1290/sakina-app/releases/download/v1.8/SAKINA-1.8.apk"))
        assertFalse(Installer.allowedUrl("https://github.com.evil.com/Kaiox1290/sakina-app/releases/download/v1/a.apk"))
        assertFalse(Installer.allowedUrl("https://github.com/Other/sakina-app/releases/download/v1/a.apk"))
        assertTrue(Installer.allowedRedirect("https://objects.githubusercontent.com/x"))
        assertFalse(Installer.allowedRedirect("https://evil.com/x")); assertFalse(Installer.allowedRedirect("http://github.com/x"))
        val d = "a".repeat(64)
        assertEquals(d, Updater.parseSha("""{"assets":[{"browser_download_url":"https://x/a.apk","digest":"sha256:$d"}]}"""))
        assertEquals("", Updater.parseSha("""{"assets":[{"browser_download_url":"https://x/a.apk"}]}"""))
    }
}
