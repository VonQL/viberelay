package dev.viberbridge.logger

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.File
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors

data class ReplyTarget(
    val conversation: String,
    val sbnKey: String,
    val postTime: Long,
    val reply: NotificationDumper.ReplyAction,
)

/**
 * In-process log shared by the listener service and the activity (same process).
 * Recent entries are kept in memory for the screen; everything is appended to a file
 * so "Share log" covers earlier sessions too. Each entry also goes to Logcat (tag VIBERDUMP).
 */
object LogStore {
    private const val TAG = "VIBERDUMP"
    private const val MAX_IN_MEMORY = 40

    private val entries = ArrayDeque<String>()
    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var file: File? = null
    private var counter = 0

    @Volatile
    var listenerConnected = false
        set(value) {
            field = value
            notifyChanged()
        }

    @Volatile
    var latestReplyTarget: ReplyTarget? = null
        set(value) {
            field = value
            notifyChanged()
        }

    @Synchronized
    fun init(context: Context) {
        if (file == null) file = File(context.applicationContext.filesDir, "viber-log.txt")
    }

    @Synchronized
    fun nextId(): Int = ++counter

    fun add(text: String) {
        synchronized(entries) {
            entries.addFirst(text)
            while (entries.size > MAX_IN_MEMORY) entries.removeLast()
        }
        text.lineSequence().forEach { Log.i(TAG, it) }
        val f = file
        io.execute { f?.appendText(text + "\n\n") }
        notifyChanged()
    }

    fun snapshot(): List<String> = synchronized(entries) { entries.toList() }

    fun fileSizeKb(): Long = (file?.takeIf { it.exists() }?.length() ?: 0L) / 1024

    fun clear() {
        synchronized(entries) { entries.clear() }
        val f = file
        io.submit(Runnable { f?.delete() }).get()
        notifyChanged()
    }

    /** Writes device info + the whole log file to a cache file for sharing. */
    fun exportForShare(context: Context): File {
        val out = File(context.cacheDir, "viber-log-share.txt")
        val f = file
        io.submit(Runnable {
            out.writeText(DeviceInfo.header(context) + "\n\n")
            if (f != null && f.exists()) out.appendText(f.readText())
        }).get()
        return out
    }

    fun addListener(l: () -> Unit) = listeners.add(l)
    fun removeListener(l: () -> Unit) = listeners.remove(l)

    private fun notifyChanged() {
        main.post { listeners.forEach { it() } }
    }
}

object Prefs {
    const val VIBER_PACKAGE = "com.viber.voip"
    private fun p(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun viberOnly(c: Context): Boolean = p(c).getBoolean("viber_only", true)
    fun setViberOnly(c: Context, v: Boolean) = p(c).edit().putBoolean("viber_only", v).apply()

    /** 0 = match the system, 1 = always light, 2 = always dark. */
    fun appearance(c: Context): Int = p(c).getInt("appearance", 0)
    fun setAppearance(c: Context, v: Int) = p(c).edit().putInt("appearance", v).apply()
}

object DeviceInfo {
    @Suppress("DEPRECATION")
    fun viberVersion(c: Context): String? = try {
        val i = c.packageManager.getPackageInfo(Prefs.VIBER_PACKAGE, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else i.versionCode.toLong()
        "${i.versionName} ($code)"
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    fun device(): String =
        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}"

    fun header(c: Context): String =
        "Viber Logger export ${NotificationDumper.now()}\n${device()}\nViber: ${viberVersion(c) ?: "not installed"}"
}
