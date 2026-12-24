package com.mira.companion
import android.content.*
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

val modes = mapOf(
    "Girlfriend" to "You are MIRA, a warm, playful, romantic AI companion.",
    "Best friend" to "You are MIRA, a funny, honest, supportive best friend.",
    "Assistant" to "You are MIRA, a concise, organized personal assistant."
)

/** Runs a phone command offline. Returns null if the text is not a command. */
fun command(c: Context, input: String): String? {
    val t = input.trim().lowercase().trimEnd('.', '?', '!').replace(Regex("^(.+?) (kholo|khol do)$"), "open $1")
    val global = mapOf("go back" to 1, "go home" to 2, "recent apps" to 3, "show notifications" to 4, "quick settings" to 5, "lock phone" to 8)
    global[t]?.let {
        val s = Control.live ?: return "Pehle Settings mein phone control on karein."
        return if (s.performGlobalAction(it)) "Ho gaya." else "Ye is phone par nahi ho saka."
    }
    fun go(i: Intent, ok: String) = try { c.startActivity(i); ok } catch (e: Exception) { "Your phone couldn't open that." }
    Regex("set alarm (?:for |at )?(\\d{1,2}):(\\d{2})").matchEntire(t)?.let {
        val (h, m) = it.destructured
        if (h.toInt() > 23 || m.toInt() > 59) return "Use 24-hour time, like set alarm 07:30."
        return go(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h.toInt())
            .putExtra(AlarmClock.EXTRA_MINUTES, m.toInt()), "Opening your clock for $h:$m.")
    }
    if (t == "accessibility settings") return go(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), "Opening accessibility settings.")
    Regex("call (\\+?[\\d ]{3,})").matchEntire(t)?.let {
        return go(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + it.groupValues[1])), "Number dialer mein hai, call button dabayein.")
    }
    Regex("whatsapp \\+?(\\d{10,15}) (.+)").matchEntire(t)?.let {
        return go(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${it.groupValues[1]}?text=" + Uri.encode(it.groupValues[2]))),
            "Message tayyar hai, send aap dabayein.")
    }
    if (t == "battery") {
        val b = c.getSystemService(BatteryManager::class.java)
        return "Battery: ${b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%"
    }
    if (t == "device info") return "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"
    val page = mapOf("wifi settings" to Settings.ACTION_WIFI_SETTINGS, "bluetooth settings" to Settings.ACTION_BLUETOOTH_SETTINGS,
        "location settings" to Settings.ACTION_LOCATION_SOURCE_SETTINGS, "sound settings" to Settings.ACTION_SOUND_SETTINGS,
        "display settings" to Settings.ACTION_DISPLAY_SETTINGS, "app settings" to Settings.ACTION_APPLICATION_SETTINGS)
    page[t]?.let { return go(Intent(it), "Opening $t.") }
    if (t == "open camera") return go(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Opening camera.")
    if (t == "open browser") return go(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")), "Opening browser.")
    if (t.startsWith("search ")) return go(Intent(Intent.ACTION_VIEW,
        Uri.parse("https://www.google.com/search?q=" + Uri.encode(t.drop(7)))), "Searching the web.")
    if (t.startsWith("open ")) {
        val pm = c.packageManager
        val app = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .firstOrNull { it.loadLabel(pm).toString().equals(t.drop(5), true) } ?: return "I can't find that app."
        return go(pm.getLaunchIntentForPackage(app.activityInfo.packageName)!!, "Opening ${t.drop(5)}.")
    }
    return null
}

/** Calls any OpenAI-compatible chat API. Run off the main thread. */
fun askAi(url: String, key: String, model: String, mode: String, history: List<Note>): String = try {
    val memories = history.filter { it.kind == "memory" }.takeLast(50).joinToString("\n") { it.text }
    val msgs = JSONArray().put(JSONObject().put("role", "system").put("content",
        "${modes[mode]} Reply in the user's language (English, Urdu or Roman Urdu). You are an AI; never claim human feelings or guilt-trip the user. If the user wants a phone action, reply with only CMD: followed by one of: set alarm HH:MM, open <app name>, search <words>, call <number>, whatsapp <number> <message>, battery, go home, go back, recent apps, show notifications, lock phone, wifi settings, bluetooth settings. Saved memories:\n$memories"))
    history.filter { it.kind != "memory" }.takeLast(20).forEach {
        msgs.put(JSONObject().put("role", it.kind).put("content", it.text))
    }
    val con = URL(url).openConnection() as HttpURLConnection
    require(url.startsWith("https://"))
    con.requestMethod = "POST"
    con.connectTimeout = 20000
    con.readTimeout = 60000
    con.doOutput = true
    con.setRequestProperty("Content-Type", "application/json")
    con.setRequestProperty("Authorization", "Bearer $key")
    con.outputStream.use { it.write(JSONObject().put("model", model).put("messages", msgs).toString().toByteArray()) }
    if (con.responseCode !in 200..299) "AI error ${con.responseCode}. Check the key, model and URL in Settings."
    else JSONObject(con.inputStream.bufferedReader().readText())
        .getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
} catch (e: Exception) { "I couldn't reach the AI. Check your internet and Settings." }
