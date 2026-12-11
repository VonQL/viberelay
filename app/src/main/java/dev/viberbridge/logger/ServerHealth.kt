package dev.viberbridge.logger

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Result of the most recent webhook call and today's reply count, shown on the Status card. */
object ServerHealth {
    enum class State { UNKNOWN, OK, FAILED }

    data class Last(val state: State, val at: Long, val ms: Long, val why: String)

    private const val PREFS = "health"
    private fun p(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun today(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    fun record(c: Context, ok: Boolean, ms: Long, why: String = "") {
        p(c).edit()
            .putInt("state", if (ok) State.OK.ordinal else State.FAILED.ordinal)
            .putLong("at", System.currentTimeMillis())
            .putLong("ms", ms)
            .putString("why", why)
            .apply()
    }

    fun last(c: Context): Last {
        val s = p(c)
        val state = State.values().getOrElse(s.getInt("state", 0)) { State.UNKNOWN }
        return Last(state, s.getLong("at", 0), s.getLong("ms", 0), s.getString("why", "") ?: "")
    }

    fun countReply(c: Context) {
        val s = p(c)
        val day = today()
        val n = if (s.getString("day", null) == day) s.getInt("replies", 0) else 0
        s.edit().putString("day", day).putInt("replies", n + 1).apply()
    }

    fun repliesToday(c: Context): Int {
        val s = p(c)
        return if (s.getString("day", null) == today()) s.getInt("replies", 0) else 0
    }
}
