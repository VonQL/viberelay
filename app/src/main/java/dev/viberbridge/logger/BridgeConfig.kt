package dev.viberbridge.logger

import android.content.Context

/** User settings for the bridge. Defaults are the safe ones: off, and dry run on. */
object BridgeConfig {
    private fun p(c: Context) = c.getSharedPreferences("bridge", Context.MODE_PRIVATE)

    fun enabled(c: Context): Boolean = p(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("enabled", v).apply()

    /** Dry run: call the server and log the reply, but never post it to Viber. */
    fun dryRun(c: Context): Boolean = p(c).getBoolean("dry_run", true)
    fun setDryRun(c: Context, v: Boolean) = p(c).edit().putBoolean("dry_run", v).apply()

    /** All chats: forward every chat. Off (default): only the chats ticked in the app's Chats list. */
    fun allChats(c: Context): Boolean = p(c).getBoolean("all_chats", false)
    fun setAllChats(c: Context, v: Boolean) = p(c).edit().putBoolean("all_chats", v).apply()

    fun webhookUrl(c: Context): String = p(c).getString("webhook_url", "") ?: ""
    fun secret(c: Context): String = p(c).getString("secret", "") ?: ""

    /** The sender name Viber gives your own messages ("Me" in English). */
    fun selfName(c: Context): String = (p(c).getString("self_name", "Me") ?: "Me").ifBlank { "Me" }

    /** Also write the full Phase 0 dump of every notification to the log. */
    fun verboseDump(c: Context): Boolean = p(c).getBoolean("verbose", false)
    fun setVerboseDump(c: Context, v: Boolean) = p(c).edit().putBoolean("verbose", v).apply()

    fun saveConnection(c: Context, url: String, secret: String, selfName: String) {
        p(c).edit()
            .putString("webhook_url", url.trim())
            .putString("secret", secret.trim())
            .putString("self_name", selfName.trim())
            .apply()
    }
}

/** Per-chat memory that survives restarts: the newest incoming message time already handled. */
object ChatState {
    private fun p(c: Context) = c.getSharedPreferences("chat_state", Context.MODE_PRIVATE)

    fun lastHandled(c: Context, chatId: String): Long = p(c).getLong(chatId, 0L)

    fun setLastHandled(c: Context, chatId: String, time: Long) {
        if (time > lastHandled(c, chatId)) p(c).edit().putLong(chatId, time).apply()
    }
}
