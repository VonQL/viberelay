package dev.viberbridge.logger

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Every Viber chat the bridge has seen, and whether you've ticked it for auto-replies.
 * Chats are added automatically when a message from them shows up; new chats start unticked.
 */
object ChatRegistry {

    data class Chat(val id: String, val name: String, val isGroup: Boolean, val lastSeen: Long, val allowed: Boolean)

    private const val PREFS = "chats"
    private const val KEY = "list"
    private const val SEEN_WRITE_INTERVAL_MS = 60_000L

    private var cache: MutableMap<String, Chat>? = null

    /** Bumped on every change that the screen should show. */
    @Volatile
    var version = 0
        private set

    @Synchronized
    fun all(c: Context): List<Chat> = load(c).values.sortedByDescending { it.lastSeen }

    @Synchronized
    fun allowed(c: Context, id: String): Boolean = load(c)[id]?.allowed == true

    @Synchronized
    fun seen(c: Context, id: String, name: String, isGroup: Boolean) {
        val chats = load(c)
        val now = System.currentTimeMillis()
        val old = chats[id]
        if (old != null && old.name == name && old.isGroup == isGroup && now - old.lastSeen < SEEN_WRITE_INTERVAL_MS) return
        chats[id] = Chat(id, name, isGroup, now, old?.allowed ?: false)
        save(c, old == null || old.name != name)
    }

    @Synchronized
    fun setAllowed(c: Context, id: String, allowed: Boolean) {
        val chats = load(c)
        val old = chats[id] ?: return
        chats[id] = old.copy(allowed = allowed)
        save(c, true)
    }

    @Synchronized
    fun forget(c: Context, id: String) {
        if (load(c).remove(id) != null) save(c, true)
    }

    private fun load(c: Context): MutableMap<String, Chat> {
        cache?.let { return it }
        val map = LinkedHashMap<String, Chat>()
        val raw = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw != null) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val chat = Chat(
                        o.getString("id"), o.optString("name"), o.optBoolean("group"),
                        o.optLong("lastSeen"), o.optBoolean("allowed"),
                    )
                    map[chat.id] = chat
                }
            } catch (e: Exception) {
                LogStore.add("[${NotificationDumper.now()}] chat list unreadable, starting fresh: $e")
            }
        }
        cache = map
        return map
    }

    private fun save(c: Context, visibleChange: Boolean) {
        val arr = JSONArray()
        cache.orEmpty().values.forEach { ch ->
            arr.put(
                JSONObject().put("id", ch.id).put("name", ch.name).put("group", ch.isGroup)
                    .put("lastSeen", ch.lastSeen).put("allowed", ch.allowed),
            )
        }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        if (visibleChange) version++
    }
}
