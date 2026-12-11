package dev.viberbridge.logger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Debug builds only. Fills the app with made-up chats, settings and log lines so the README
 * screenshots show a realistic screen without anyone's real messages:
 *
 *   adb shell am broadcast -n dev.viberbridge.logger/.DemoSeeder
 *
 * Every name and message here is invented.
 */
class DemoSeeder : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        val now = System.currentTimeMillis()
        val min = 60_000L

        c.getSharedPreferences("bridge", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", true)
            .putBoolean("dry_run", intent.getBooleanExtra("dry_run", false))
            .putBoolean("all_chats", false)
            .putString("webhook_url", "https://relay.example.com/viber")
            .putString("secret", "demo-secret-not-real")
            .putString("self_name", "Me")
            .apply()

        // Written straight to storage: run this right after `am force-stop`, before the screen
        // opens, so ChatRegistry reads it fresh.
        val chats = org.json.JSONArray()
        listOf(
            ChatRegistry.Chat("118;demo-hikers;1;;3", "Weekend Hikers", true, now - 2 * min, true),
            ChatRegistry.Chat("56;0;0;demo-sam;3", "Sam Rivera", false, now - 9 * min, true),
            ChatRegistry.Chat("118;demo-bookclub;1;;3", "Book Club", true, now - 41 * min, false),
            ChatRegistry.Chat("56;0;0;demo-mika;3", "Mika Santos", false, now - 3 * 60 * min, true),
            ChatRegistry.Chat("118;demo-office;1;;3", "Office Lunch", true, now - 26 * 60 * min, false),
        ).forEach { ch ->
            chats.put(
                org.json.JSONObject().put("id", ch.id).put("name", ch.name).put("group", ch.isGroup)
                    .put("lastSeen", ch.lastSeen).put("allowed", ch.allowed)
            )
        }
        c.getSharedPreferences("chats", Context.MODE_PRIVATE).edit().putString("list", chats.toString()).commit()

        c.getSharedPreferences("health", Context.MODE_PRIVATE).edit()
            .putInt("state", ServerHealth.State.OK.ordinal)
            .putLong("at", now - 2 * min)
            .putLong("ms", 412)
            .putString("why", "")
            .putString("day", SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()))
            .putInt("replies", 14)
            .apply()

        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        fun at(minsAgo: Double, msg: String) = LogStore.add("[${fmt.format(Date(now - (minsAgo * min).toLong()))}] $msg")
        LogStore.init(c)
        LogStore.clear()
        at(48.0, "TEST OK in 386 ms, server would reply: \"Thanks for your message! I'll get back to you soon.\"")
        at(41.2, "group \"Book Club\": not ticked in Chats, not forwarded")
        at(18.5, "\"Mika Santos\" ← Mika Santos: \"Are you free on Saturday?\" (Viber was 0.4s, listener 120ms)")
        at(18.4, "\"Mika Santos\": DRY RUN, would reply \"Thanks for your message! I'll get back to you soon.\" (server 523 ms)")
        at(9.3, "\"Sam Rivera\" ← Sam Rivera: \"Did the package arrive?\" (Viber was 0.6s, listener 95ms)")
        at(9.2, "\"Sam Rivera\" → replied \"Thanks for your message! I'll get back to you soon.\" (server 1180 ms)")
        at(5.0, "\"Sam Rivera\" ← Sam Rivera: \"ok thanks\" (Viber was 0.3s, listener 88ms)")
        at(4.9, "\"Sam Rivera\": server chose not to reply (302 ms)")
        at(3.1, "group \"Weekend Hikers\": server call FAILED: timeout after 20 s")
        at(2.1, "group \"Weekend Hikers\" ← Ana: \"Trail starts at 7, who's in?\" (Viber was 0.5s, listener 140ms)")
        at(2.0, "group \"Weekend Hikers\" → replied \"Thanks for your message! I'll get back to you soon.\" (server 412 ms)")
    }
}
