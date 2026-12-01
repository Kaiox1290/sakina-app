package com.sakina.app

import android.content.Context
import android.media.MediaPlayer

/** Adhan recordings under free licences. Reciters are not named on the source pages, so we credit the uploader. */
class AdhanVoice(val id: String, val raw: String, val ar: String, val en: String, val credit: String, val url: String)

object AdhanVoices {
    val all = listOf(
        AdhanVoice("a", "adhan", "الصوت ١", "Voice 1", "\"Beautiful adhan\" by Adam-synagda, CC0", "https://commons.wikimedia.org/wiki/File:Beautiful_adhan.ogg"),
        AdhanVoice("b", "adhan_b", "الصوت ٢", "Voice 2", "\"Adhan\" by Aishatu98, CC0", "https://commons.wikimedia.org/wiki/File:Adhan.ogg"),
        AdhanVoice("c", "adhan_c", "الصوت ٣", "Voice 3", "\"Azan\" by Andrewler, CC BY-SA 4.0", "https://commons.wikimedia.org/wiki/File:Azan.ogg"),
        AdhanVoice("d", "adhan_d", "الصوت ٤", "Voice 4", "\"The Adhan - Muslim Call to Prayer\" by Atcovi (Aaqib Azeez), CC BY-SA 4.0", "https://commons.wikimedia.org/wiki/File:The_Adhan_-_Muslim_Call_to_Prayer_-_Aaqib_Azeez.mp3"),
        AdhanVoice("e", "adhan_e", "الصوت ٥ (المسجد النبوي)", "Voice 5 (Prophet's Mosque)", "\"call-to-prayer from the prophet's mosque\" by ejaz215 (Freesound), CC BY 3.0", "https://commons.wikimedia.org/wiki/File:33937_ejaz215_call-to-prayer-from-the-prophet-s-mo.ogg"),
        AdhanVoice("f", "adhan_f", "الصوت ٦", "Voice 6", "\"Athan in Ramadan\" by daSupremo, CC BY-SA 4.0", "https://commons.wikimedia.org/wiki/File:Athan_in_Ramadan.wav"),
    )
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all[0]
    fun voiceFor(prayer: String) = byId(Settings.sp.getString("adhan_voice_$prayer", "a") ?: "a")
    fun channelFor(prayer: String) = "adhan_" + voiceFor(prayer).id
    fun rawId(c: Context, v: AdhanVoice): Int = c.resources.getIdentifier(v.raw, "raw", c.packageName)

    private var mp: MediaPlayer? = null
    var playing: String? = null
        private set
    fun stop() { try { mp?.stop() } catch (e: Exception) { }; try { mp?.release() } catch (e: Exception) { }; mp = null; playing = null }
    /** Preview the first seconds so a test does not play three minutes. Tap again to stop. */
    fun preview(c: Context, v: AdhanVoice, onDone: () -> Unit) {
        val was = playing; stop()
        if (was == v.id) { onDone(); return }
        try {
            val p = MediaPlayer.create(c.applicationContext, rawId(c, v)) ?: return
            mp = p; playing = v.id
            p.setOnCompletionListener { stop(); onDone() }
            p.start()
        } catch (e: Exception) { stop(); onDone() }
    }
}
