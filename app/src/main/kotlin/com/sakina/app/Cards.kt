package com.sakina.app

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Developer announcement, a message for this install, and the "please update" card. All come from saved values, so they show offline. */
@Composable fun DevNotices() {
    val c = LocalContext.current
    Settings.tick.intValue
    val sp = Settings.sp
    var dismissed by remember { mutableStateOf(sp.getString("dev_dismissed", "") ?: "") }
    fun dismiss(id: String) { sp.edit().putString("dev_dismissed", "$dismissed,$id").apply(); dismissed = "$dismissed,$id" }
    val annId = sp.getString("cfg_ann_id", "") ?: ""; val ann = tr(sp.getString("cfg_ann_ar", "") ?: "", sp.getString("cfg_ann_en", "") ?: "").ifBlank { sp.getString("cfg_ann_ar", "") ?: "" }
    if (ann.isNotBlank() && annId.isNotBlank() && !dismissed.split(",").contains("a$annId"))
        Glass(Modifier.fillMaxWidth()) { Text(tr("إعلان من المطوّر", "From the developer"), style = MaterialTheme.typography.titleSmall, color = GoldT); Body(ann); TextButton({ dismiss("a$annId") }) { Text(tr("إخفاء", "Dismiss")) } }
    val mid = sp.getString("dev_msg_id", "") ?: ""; val msg = sp.getString("dev_msg", "") ?: ""
    if (Remote.consented() && Settings.bool(Stats.PREF_ON, false) && msg.isNotBlank() && mid.isNotBlank() && !dismissed.split(",").contains("m$mid"))
        Glass(Modifier.fillMaxWidth()) { Text(tr("رسالة لك", "A message for you"), style = MaterialTheme.typography.titleSmall, color = GoldT); Body(msg); TextButton({ dismiss("m$mid") }) { Text(tr("إخفاء", "Dismiss")) } }
    val minV = sp.getString("cfg_min", "") ?: ""
    if (minV.isNotBlank() && Updater.newer(minV, Updater.current(c))) {
        val url = sp.getString("upd_url", "") ?: ""
        Glass(Modifier.fillMaxWidth()) {
            Text(tr("يُنصح بتحديث التطبيق", "Please update the app"), style = MaterialTheme.typography.titleSmall, color = GoldT)
            Body(tr("نسخة جديدة ($minV أو أحدث) فيها تحسينات مهمة. التطبيق يعمل كالمعتاد حتى تحدّث.", "A newer version ($minV or later) has important improvements. The app keeps working until you update."))
            if (url.isNotEmpty()) InstallButton(minV, url)
        }
    }
}

/** Full-screen lock shown when the developer has disabled this install. The user can always switch anonymous stats off, which removes the id and unlocks. */
@Composable fun LockScreen() {
    val c = LocalContext.current
    Settings.tick.intValue
    val reason = Settings.sp.getString("dev_reason", "") ?: ""
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(104.dp).clip(CircleShape).background(GoldT.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Lock, null, Modifier.size(52.dp), tint = GoldT) }
        Spacer(Modifier.height(22.dp))
        Text(tr("هذه النسخة معطّلة", "This install is disabled"), style = MaterialTheme.typography.headlineMedium, color = GoldT, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(if (reason.isNotBlank()) reason else tr("عطّل المطوّر هذه النسخة. تواصل معه إن كان ذلك خطأ.", "The developer disabled this install. Contact them if this is a mistake."), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        Btn(tr("تواصل مع المطوّر (واتساب)", "Contact the developer (WhatsApp)"), { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/201556969591"))) } }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Btn(tr("إيقاف الإحصاءات المجهولة وفتح التطبيق", "Turn off anonymous stats and unlock"), { Settings.put(Stats.PREF_ON, false); Stats.onChanged(false); Remote.forgetDevice() }, Modifier.fillMaxWidth(), outlined = true)
        Spacer(Modifier.height(10.dp))
        Text(tr("التعطيل يعمل فقط على من فعّل الإحصاءات المجهولة. بياناتك ما زالت على جهازك.", "Disabling only applies to installs with anonymous stats on. Your data is still on your device."), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One-time question for people who turned anonymous stats on before 1.6, when the text only mentioned a count. */
@Composable fun ReconsentDialog() {
    Settings.tick.intValue
    if (!Settings.bool(Stats.PREF_ON, false) || Remote.consented()) return
    AlertDialog(onDismissRequest = {}, title = { Text(tr("تحديث في الإحصاءات المجهولة", "Update to anonymous stats")) },
        text = { Text(tr("أنت فعّلت الإحصاءات المجهولة سابقًا. من هذه النسخة يمكن للمطوّر، بالرقم العشوائي فقط، أن يرسل لهذه النسخة رسالة أو يعطّلها (تظهر شاشة قفل). لا أسماء ولا موقع ولا محتوى. هل تريد إبقاءها مفعّلة؟ يمكنك إيقافها في أي وقت من الإعدادات.",
            "You turned on anonymous stats earlier. From this version the developer can, using only the random ID, send this install a message or disable it (a lock screen appears). No names, location or content. Keep it on? You can turn it off any time in Settings.")) },
        confirmButton = { TextButton({ Settings.put("stats_consent", 16) }) { Text(tr("إبقاؤها مفعّلة", "Keep on")) } },
        dismissButton = { TextButton({ Settings.put(Stats.PREF_ON, false); Stats.onChanged(false); Remote.forgetDevice() }) { Text(tr("إيقافها", "Turn off")) } })
}
