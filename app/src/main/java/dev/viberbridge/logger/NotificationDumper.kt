package dev.viberbridge.logger

import android.app.Notification
import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Turns one StatusBarNotification into a readable dump, and pulls out the few facts
 * the Phase 1 bridge will rely on (conversation, latest message, reply action).
 */
object NotificationDumper {

    data class Latest(
        val sender: String?,
        val fromSelf: Boolean,
        val timestamp: Long,
        val text: String,
        val source: String,
    )

    data class ReplyAction(val source: String, val action: NotificationCompat.Action)

    data class Result(
        val raw: String,
        val conversation: String,
        val isGroupConversation: Boolean?,
        val isSummary: Boolean,
        val latest: Latest?,
        val replyActions: List<ReplyAction>,
    )

    private val timeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun time(ms: Long): String = synchronized(timeFmt) { timeFmt.format(Date(ms)) } + " ($ms)"

    fun now(): String = synchronized(timeFmt) { timeFmt.format(Date()) }

    fun q(cs: CharSequence?): String {
        if (cs == null) return "null"
        var s = cs.toString().replace("\n", "⏎")
        if (s.length > 1000) s = s.take(1000) + "…(${cs.length} chars)"
        return "\"$s\""
    }

    fun dump(sbn: StatusBarNotification): Result {
        val n = sbn.notification
        val extras = n.extras ?: Bundle()
        val sb = StringBuilder()

        sb.kv("key", sbn.key)
        sb.kv("id / tag", "${sbn.id} / ${sbn.tag}")
        sb.kv("postTime", time(sbn.postTime))
        sb.kv("when", time(n.`when`))
        sb.kv("groupKey", sbn.groupKey)
        sb.kv("overrideGroupKey", sbn.overrideGroupKey)
        sb.kv("group / sortKey", "${n.group} / ${n.sortKey}")
        sb.kv("channelId", n.channelId)
        sb.kv("shortcutId", n.shortcutId)
        sb.kv("category", n.category)
        sb.kv("flags", flags(n.flags))
        sb.kv("number", n.number.toString())
        sb.kv("visibility", n.visibility.toString())
        sb.kv("ongoing / clearable", "${sbn.isOngoing} / ${sbn.isClearable}")
        sb.kv("user", sbn.user.toString())
        sb.kv("tickerText", q(n.tickerText))
        sb.kv("publicVersion", if (n.publicVersion != null) "present" else "none")
        if (Build.VERSION.SDK_INT >= 29) {
            sb.kv("locusId / bubble", "${n.locusId} / ${n.bubbleMetadata != null}")
        }

        sb.append("extras:\n")
        try {
            dumpBundle(extras, "  ", sb, 0)
        } catch (e: Exception) {
            sb.append("  <failed to read extras: $e>\n")
        }

        // MessagingStyle: the structured view of a chat notification.
        var latest: Latest? = null
        var isGroupConversation: Boolean? = null
        var msTitle: CharSequence? = null
        val ms = try {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        } catch (e: Exception) {
            sb.append("MessagingStyle: <failed: $e>\n")
            null
        }
        if (ms == null) {
            sb.append("MessagingStyle: none\n")
        } else {
            isGroupConversation = ms.isGroupConversation
            msTitle = ms.conversationTitle
            sb.append("MessagingStyle:\n")
            sb.append("  user: ${person(ms.user)}\n")
            sb.append("  conversationTitle: ${q(ms.conversationTitle)}\n")
            sb.append("  isGroupConversation: ${ms.isGroupConversation}\n")
            sb.append("  messages (${ms.messages.size}):\n")
            ms.messages.forEachIndexed { i, m -> sb.append("    [$i] ${message(m, ms.user)}\n") }
            if (ms.historicMessages.isNotEmpty()) {
                sb.append("  historicMessages (${ms.historicMessages.size}):\n")
                ms.historicMessages.forEachIndexed { i, m -> sb.append("    [$i] ${message(m, ms.user)}\n") }
            }
            val last = ms.messages.lastOrNull()
            if (last != null) {
                latest = Latest(
                    sender = last.person?.name?.toString(),
                    fromSelf = isSelf(last, ms.user),
                    timestamp = last.timestamp,
                    text = last.text?.toString() ?: "",
                    source = "MessagingStyle.messages.last",
                )
            }
        }

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
        if (latest == null && text != null) {
            latest = Latest(
                sender = title?.toString(),
                fromSelf = false,
                timestamp = n.`when`,
                text = text.toString(),
                source = "EXTRA_BIG_TEXT/EXTRA_TEXT fallback (sender guessed from EXTRA_TITLE)",
            )
        }
        val conversation = (msTitle
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: title)?.toString() ?: "(no title)"

        // Actions: regular ones, then the ones some apps hide in the Wear extender.
        val replies = mutableListOf<ReplyAction>()
        val count = NotificationCompat.getActionCount(n)
        sb.append("actions ($count):\n")
        for (i in 0 until count) {
            val a = NotificationCompat.getAction(n, i) ?: continue
            describeAction("actions[$i]", a, sb)
            if (isReply(a)) replies += ReplyAction("actions[$i]", a)
        }
        val wear = try {
            NotificationCompat.WearableExtender(n).actions
        } catch (e: Exception) {
            emptyList()
        }
        sb.append("wearableExtender.actions (${wear.size}):\n")
        wear.forEachIndexed { i, a ->
            describeAction("wearable[$i]", a, sb)
            if (isReply(a)) replies += ReplyAction("wearable[$i]", a)
        }

        return Result(
            raw = sb.toString(),
            conversation = conversation,
            isGroupConversation = isGroupConversation,
            isSummary = (n.flags and FLAG_GROUP_SUMMARY) != 0,
            latest = latest,
            replyActions = replies,
        )
    }

    private const val FLAG_GROUP_SUMMARY = 0x200

    private fun isReply(a: NotificationCompat.Action): Boolean =
        a.actionIntent != null && a.remoteInputs?.any { it.allowFreeFormInput } == true

    private fun isSelf(m: NotificationCompat.MessagingStyle.Message, user: Person): Boolean {
        val p = m.person ?: return true // MessagingStyle uses a null sender for the device user
        if (p.key != null && p.key == user.key) return true
        return p.name != null && p.name.toString() == user.name?.toString()
    }

    private fun message(m: NotificationCompat.MessagingStyle.Message, user: Person): String {
        val sender = m.person?.let { person(it) } ?: "null (= device user)"
        val mime = m.dataMimeType?.let { " mime=$it uri=${m.dataUri}" } ?: ""
        return "time=${time(m.timestamp)} sender=$sender self=${isSelf(m, user)} text=${q(m.text)}$mime"
    }

    private fun person(p: Person): String =
        "Person(name=${q(p.name)}, key=${p.key}, uri=${p.uri}, bot=${p.isBot})"

    private fun describeAction(label: String, a: NotificationCompat.Action, sb: StringBuilder) {
        sb.append("  $label: title=${q(a.title)} semantic=${semantic(a.semanticAction)} ")
            .append("showsUI=${a.showsUserInterface} generatedReplies=${a.allowGeneratedReplies} ")
            .append("contextual=${a.isContextual}\n")
        sb.append("    intent: ${pendingIntent(a.actionIntent)}\n")
        a.remoteInputs?.forEachIndexed { j, r ->
            sb.append("    remoteInput[$j]: resultKey=${r.resultKey} label=${q(r.label)} ")
                .append("freeForm=${r.allowFreeFormInput} choices=${r.choices?.joinToString { q(it) }}\n")
        }
        a.dataOnlyRemoteInputs?.forEachIndexed { j, r ->
            sb.append("    dataOnlyRemoteInput[$j]: resultKey=${r.resultKey} mimeTypes=${r.allowedDataTypes}\n")
        }
    }

    fun pendingIntent(p: PendingIntent?): String {
        if (p == null) return "null"
        val base = "PendingIntent(creator=${p.creatorPackage}"
        if (Build.VERSION.SDK_INT < 31) return "$base)"
        val type = when {
            p.isActivity -> "activity"
            p.isForegroundService -> "foreground service"
            p.isService -> "service"
            p.isBroadcast -> "broadcast"
            else -> "unknown"
        }
        return "$base, type=$type, immutable=${p.isImmutable})"
    }

    private fun semantic(s: Int): String = when (s) {
        0 -> "NONE"
        1 -> "REPLY"
        2 -> "MARK_AS_READ"
        3 -> "MARK_AS_UNREAD"
        4 -> "DELETE"
        5 -> "ARCHIVE"
        6 -> "MUTE"
        7 -> "UNMUTE"
        8 -> "THUMBS_UP"
        9 -> "THUMBS_DOWN"
        10 -> "CALL"
        else -> "UNKNOWN($s)"
    }

    private fun flags(f: Int): String {
        val names = listOf(
            0x2 to "ONGOING_EVENT", 0x4 to "INSISTENT", 0x8 to "ONLY_ALERT_ONCE",
            0x10 to "AUTO_CANCEL", 0x20 to "NO_CLEAR", 0x40 to "FOREGROUND_SERVICE",
            0x80 to "HIGH_PRIORITY", 0x100 to "LOCAL_ONLY", 0x200 to "GROUP_SUMMARY",
            0x1000 to "BUBBLE",
        ).filter { (bit, _) -> f and bit != 0 }.map { it.second }
        return "0x%x %s".format(f, names)
    }

    fun reasonName(reason: Int): String = when (reason) {
        1 -> "CLICK"
        2 -> "CANCEL (user swiped it)"
        3 -> "CANCEL_ALL (user cleared all)"
        4 -> "ERROR"
        5 -> "PACKAGE_CHANGED"
        6 -> "USER_STOPPED"
        7 -> "PACKAGE_BANNED"
        8 -> "APP_CANCEL (Viber removed it)"
        9 -> "APP_CANCEL_ALL (Viber removed all)"
        10 -> "LISTENER_CANCEL"
        11 -> "LISTENER_CANCEL_ALL"
        12 -> "GROUP_SUMMARY_CANCELED"
        13 -> "GROUP_OPTIMIZATION"
        14 -> "PACKAGE_SUSPENDED"
        15 -> "PROFILE_TURNED_OFF"
        16 -> "UNAUTOBUNDLED"
        17 -> "CHANNEL_BANNED"
        18 -> "SNOOZED"
        19 -> "TIMEOUT"
        20 -> "CHANNEL_REMOVED"
        21 -> "CLEAR_DATA"
        22 -> "ASSISTANT_CANCEL"
        23 -> "LOCKDOWN"
        else -> "UNKNOWN($reason)"
    }

    @Suppress("DEPRECATION")
    private fun dumpBundle(b: Bundle, indent: String, sb: StringBuilder, depth: Int) {
        val keys = try {
            b.keySet().sorted()
        } catch (e: Exception) {
            sb.append("$indent<unreadable bundle: $e>\n")
            return
        }
        for (k in keys) {
            val v: Any? = try {
                b.get(k)
            } catch (e: Exception) {
                "<unreadable: ${e.javaClass.simpleName}>"
            }
            sb.append(indent).append(k).append(" = ")
            describe(v, indent, sb, depth)
        }
    }

    private fun describe(v: Any?, indent: String, sb: StringBuilder, depth: Int) {
        val child = "$indent  "
        when {
            v == null -> sb.append("null\n")
            v is String -> sb.append(q(v)).append('\n')
            v is CharSequence -> sb.append(q(v)).append(" (${v.javaClass.simpleName})\n")
            v is Boolean || v is Number || v is Char -> sb.append("$v (${v.javaClass.simpleName})\n")
            v is Bundle -> {
                if (depth >= 4) {
                    sb.append("Bundle {…too deep}\n")
                } else {
                    sb.append("Bundle {\n")
                    dumpBundle(v, child, sb, depth + 1)
                    sb.append(indent).append("}\n")
                }
            }
            v is Array<*> -> {
                sb.append("${v.javaClass.componentType?.simpleName}[${v.size}]\n")
                v.take(50).forEachIndexed { i, e ->
                    sb.append("$child[$i] = ")
                    describe(e, child, sb, depth + 1)
                }
            }
            v is List<*> -> {
                sb.append("List[${v.size}]\n")
                v.take(50).forEachIndexed { i, e ->
                    sb.append("$child[$i] = ")
                    describe(e, child, sb, depth + 1)
                }
            }
            v is IntArray -> sb.append(v.contentToString()).append('\n')
            v is LongArray -> sb.append(v.contentToString()).append('\n')
            v is FloatArray -> sb.append(v.contentToString()).append('\n')
            v is DoubleArray -> sb.append(v.contentToString()).append('\n')
            v is BooleanArray -> sb.append(v.contentToString()).append('\n')
            v is ByteArray -> sb.append("byte[${v.size}]\n")
            v is PendingIntent -> sb.append(pendingIntent(v)).append('\n')
            v is Bitmap -> sb.append("Bitmap ${v.width}x${v.height}\n")
            v is Icon -> sb.append("Icon(type=${if (Build.VERSION.SDK_INT >= 28) v.type.toString() else "?"})\n")
            v is Notification -> sb.append("Notification(channel=${v.channelId}) [not expanded]\n")
            Build.VERSION.SDK_INT >= 28 && v.javaClass.name == "android.app.Person" ->
                sb.append(frameworkPerson(v)).append('\n')
            else -> sb.append("${v.javaClass.name}: ${v.toString().take(300)}\n")
        }
    }

    @RequiresApi(28)
    private fun frameworkPerson(v: Any): String {
        val p = v as android.app.Person
        return "Person(name=${q(p.name)}, key=${p.key}, uri=${p.uri}, bot=${p.isBot}, important=${p.isImportant})"
    }

    private fun StringBuilder.kv(k: String, v: String?) {
        append(k).append(": ").append(v ?: "null").append('\n')
    }
}
