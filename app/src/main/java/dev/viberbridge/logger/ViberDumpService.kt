package dev.viberbridge.logger

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.NotificationListenerService.RankingMap
import android.service.notification.StatusBarNotification

/**
 * The notification listener. Every Viber notification goes to the bridge pipeline (Bridge.kt).
 * With "Verbose dump" on, it also writes the full Phase 0 dump of each notification to the log.
 * Keep this class name: Android ties the notification-access grant to it.
 */
class ViberDumpService : NotificationListenerService() {

    private companion object {
        const val VIBER_SELF_NAME = "Me"
    }

    private val seenFingerprints = cappedMap()
    private val seenKeyPostTime = cappedMap()

    override fun onCreate() {
        super.onCreate()
        LogStore.init(this)
    }

    override fun onListenerConnected() {
        LogStore.listenerConnected = true
        LogStore.add("[${NotificationDumper.now()}] LISTENER CONNECTED")
        val active = try {
            activeNotifications?.toList().orEmpty()
        } catch (e: Exception) {
            emptyList()
        }
        // Remember what is already showing so the bridge never answers old messages.
        active.forEach { Bridge.onPosted(this, it, seedOnly = true) }
        if (BridgeConfig.verboseDump(this)) active.filter(::wanted).forEach { handle(it, "ALREADY SHOWING AT CONNECT") }
        if (BridgeConfig.enabled(this) && !KeepAliveService.running) KeepAliveService.start(this)
    }

    override fun onListenerDisconnected() {
        LogStore.listenerConnected = false
        LogStore.add("[${NotificationDumper.now()}] LISTENER DISCONNECTED, asking the system to rebind")
        NotificationListenerService.requestRebind(ComponentName(this, ViberDumpService::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (BridgeConfig.verboseDump(this) && wanted(sbn)) handle(sbn, "POSTED")
        if (sbn.packageName == Prefs.VIBER_PACKAGE) Bridge.onPosted(this, sbn, seedOnly = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap, reason: Int) {
        if (sbn.packageName == Prefs.VIBER_PACKAGE) Bridge.onRemoved(sbn)
        if (!BridgeConfig.verboseDump(this) || !wanted(sbn)) return
        LogStore.add(
            "#${LogStore.nextId()} REMOVED  ${NotificationDumper.now()}  key=${sbn.key}  " +
                "reason=${NotificationDumper.reasonName(reason)}",
        )
    }

    private fun wanted(sbn: StatusBarNotification): Boolean =
        sbn.packageName != packageName &&
            (!Prefs.viberOnly(this) || sbn.packageName == Prefs.VIBER_PACKAGE)

    private fun handle(sbn: StatusBarNotification, event: String) {
        val id = LogStore.nextId()
        val r = try {
            NotificationDumper.dump(sbn)
        } catch (e: Exception) {
            LogStore.add("#$id $event ${sbn.packageName}: dump failed: $e")
            return
        }
        val q = NotificationDumper::q
        val sb = StringBuilder()
        sb.append("#$id $event  ${NotificationDumper.now()}  ${sbn.packageName}\n")
        sb.append("── analysis ──\n")
        if (event == "POSTED") {
            // Time from Viber posting the notification to this listener receiving it.
            val delayMs = System.currentTimeMillis() - sbn.postTime
            val warn = if (delayMs > 2000) "  ⚠ LATE: the listener was probably frozen or asleep" else ""
            sb.append("delivered: ${delayMs} ms after Viber posted it$warn\n")
        }
        sb.append("conversation: ${q(r.conversation)}  isGroupConversation=${r.isGroupConversation ?: "unknown"}  groupSummary=${r.isSummary}\n")

        val latest = r.latest
        if (latest == null) {
            sb.append("latest message: none found\n")
        } else {
            // Viber puts the other person in MessagingStyle's "user" slot and sends your own
            // messages as a sender named "Me", so the Android rule is inverted for Viber.
            val viberSelf = latest.sender == VIBER_SELF_NAME
            sb.append("latest message: sender=${q(latest.sender)} fromSelf(Viber rule)=$viberSelf ")
                .append("fromSelf(Android rule)=${latest.fromSelf} ")
                .append("time=${NotificationDumper.time(latest.timestamp)}\n")
            sb.append("  text: ${q(latest.text)}\n")
            sb.append("  source: ${latest.source}\n")
            if (viberSelf) sb.append("  ⚠ latest message is your own (sender \"Me\"): a bridge must not reply to this\n")
        }

        val kp = "${sbn.key}@${sbn.postTime}"
        val kpSeen = seenKeyPostTime[kp]
        if (kpSeen == null) seenKeyPostTime[kp] = id
        sb.append("dedup by key+postTime: ${if (kpSeen == null) "NEW" else "DUPLICATE of #$kpSeen"}\n")

        if (latest != null) {
            val fp = "${r.conversation}|${latest.sender}|${latest.timestamp}|${latest.text}"
            val fpSeen = seenFingerprints[fp]
            if (fpSeen == null) seenFingerprints[fp] = id
            sb.append("dedup by message fingerprint: ${if (fpSeen == null) "NEW" else "DUPLICATE of #$fpSeen"}\n")
        }

        if (r.replyActions.isEmpty()) {
            sb.append("reply action: NONE\n")
        } else {
            r.replyActions.forEach { ra ->
                val keys = ra.action.remoteInputs?.joinToString { it.resultKey }
                sb.append("reply action: ${ra.source} ${q(ra.action.title)} resultKeys=[$keys]\n")
            }
        }
        if (!r.isSummary && r.replyActions.isNotEmpty()) {
            LogStore.latestReplyTarget = ReplyTarget(r.conversation, sbn.key, sbn.postTime, r.replyActions.first())
            sb.append("→ set as latest reply target\n")
        }

        sb.append("── raw ──\n").append(r.raw)
        LogStore.add(sb.toString().trimEnd())
    }

    private fun cappedMap(): MutableMap<String, Int> = object : LinkedHashMap<String, Int>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int>?): Boolean = size > 1000
    }
}
