package com.sakina.app

/** Short, kind wording for reminders, shown as a chat message from Rafiq. Fixed local phrases: no hadith or rulings are invented here. */
object Friendly {
    private fun pick(l: List<String>, key: String, day: Long) = l[((key.hashCode() + day.toInt()) and 0x7fffffff) % l.size]
    fun line(key: String, name: String, text: String, day: Long = today()): String {
        val n = name.trim()
        val ar = Settings.isAr
        val lead = when {
            key.startsWith("p_") -> if (ar) listOf("يا $n،", "$n،", "أهلًا يا $n،") else listOf("Hey $n,", "$n,", "Hi $n,")
            key.startsWith("pb_") -> if (ar) listOf("استعد يا $n،", "$n، خطوة صغيرة،") else listOf("Get ready, $n,", "$n, a gentle heads-up:")
            key.startsWith("a_") -> if (ar) listOf("يا $n،", "$n، وقت هادئ،") else listOf("$n,", "A quiet moment, $n:")
            key.startsWith("t_") -> if (ar) listOf("تذكير لطيف يا $n:", "$n، مهمتك:") else listOf("Friendly reminder, $n:", "$n, your task:")
            key.startsWith("h_") -> if (ar) listOf("عادتك اليومية يا $n:", "$n، خطوة صغيرة:") else listOf("Your daily habit, $n:", "$n, a small step:")
            else -> if (ar) listOf("يا $n،", "$n،") else listOf("Hey $n,", "$n,")
        }
        val tail = if (ar) listOf(" 🤍", " 🌿", " ✨") else listOf(" 🤍", " 🌿", " ✨")
        val who = if (n.isBlank()) "" else pick(lead, key, day) + " "
        return who + text + pick(tail, key + "x", day)
    }
}
