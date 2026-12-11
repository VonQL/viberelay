package dev.viberbridge.logger

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * The Phase 1 pipeline: Viber notification → new incoming messages → webhook → reply.
 *
 * Only chats ticked in the app's Chats list are forwarded, unless "All chats" is on.
 *
 * Guards, all from FINDINGS.md:
 *  - only messages newer than the last one handled in that chat (stops reminder re-posts and repeats)
 *  - never your own messages: sender "Me", or text the bridge sent there in the last 10 minutes
 *  - nothing older than 15 minutes (no replying to a backlog after a freeze or reboot)
 *  - at most 5 replies per chat and 30 in total per minute
 *  - the reply uses the newest Reply action for that chat, since Viber replaces it on every update
 */
object Bridge {
    private const val MAX_AGE_MS = 15 * 60 * 1000L
    private const val SENT_MEMORY_MS = 10 * 60 * 1000L
    private const val PER_CHAT_PER_MIN = 5
    private const val GLOBAL_PER_MIN = 30

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private class LiveReply(val sbnKey: String, val action: NotificationCompat.Action)

    private val liveReplies = ConcurrentHashMap<String, LiveReply>()
    private val recentSent = ConcurrentHashMap<String, MutableList<Pair<String, Long>>>()
    private val sendTimes = ArrayDeque<Pair<String, Long>>()

    /** seedOnly: remember what's already showing (at connect) without replying to it. */
    fun onPosted(context: Context, sbn: StatusBarNotification, seedOnly: Boolean) {
        val selfName = BridgeConfig.selfName(context)
        val ev = try {
            ViberParser.parse(sbn, selfName)
        } catch (e: Exception) {
            log("parse failed: $e")
            null
        } ?: return

        ChatRegistry.seen(context, ev.chatId, ev.chatName, ev.isGroup)
        ev.reply?.let { action ->
            liveReplies[ev.chatId] = LiveReply(sbn.key, action)
            LogStore.latestReplyTarget =
                ReplyTarget(ev.chatName, sbn.key, sbn.postTime, NotificationDumper.ReplyAction("reply", action))
        }

        val last = ChatState.lastHandled(context, ev.chatId)
        val incoming = ev.messages.filter { it.time > last && !isSelf(ev.chatId, it, selfName) }
        if (incoming.isEmpty()) return
        ChatState.setLastHandled(context, ev.chatId, incoming.maxOf { it.time })

        val label = "${if (ev.isGroup) "group" else "1:1"} ${NotificationDumper.q(ev.chatName)}"
        if (seedOnly) return
        if (!BridgeConfig.enabled(context)) {
            log("$label: new message, bridge is OFF, ignored")
            return
        }
        if (!BridgeConfig.allChats(context) && !ChatRegistry.allowed(context, ev.chatId)) {
            log("$label: not ticked in Chats, not forwarded")
            return
        }
        val latest = incoming.last()
        val ageMs = System.currentTimeMillis() - latest.time
        if (ageMs > MAX_AGE_MS) {
            log("$label: skipped, message is ${ageMs / 60000} min old")
            return
        }
        if (!underRateLimit(ev.chatId)) {
            log("$label: skipped, reply rate limit reached")
            return
        }

        log("$label ← ${latest.sender}: ${NotificationDumper.q(latest.text)} (Viber was ${(sbn.postTime - latest.time) / 1000.0}s, listener ${System.currentTimeMillis() - sbn.postTime}ms)")
        val app = context.applicationContext
        val body = payload(ev, incoming, test = false)
        io.execute { callServer(app, ev.chatId, label, body) }
    }

    fun onRemoved(sbn: StatusBarNotification) {
        liveReplies.entries.removeIf { it.value.sbnKey == sbn.key }
    }

    /** "Test webhook" button: a fake event to the server; never sent to Viber. */
    fun testWebhook(context: Context) {
        val ev = ChatEvent("test", "Bridge test", false, listOf(ChatMessage("Bridge", "ping", System.currentTimeMillis(), null)), null)
        val body = payload(ev, ev.messages, test = true)
        val app = context.applicationContext
        log("TEST: calling the webhook…")
        io.execute {
            val url = BridgeConfig.webhookUrl(app)
            if (url.isBlank()) {
                log("TEST: no webhook URL set")
                return@execute
            }
            val started = System.currentTimeMillis()
            val r = WebhookClient.post(url, BridgeConfig.secret(app), body)
            val ms = System.currentTimeMillis() - started
            ServerHealth.record(app, r !is WebhookClient.Result.Failed, ms, (r as? WebhookClient.Result.Failed)?.why ?: "")
            when (r) {
                is WebhookClient.Result.Reply -> log("TEST OK in $ms ms, server would reply: ${NotificationDumper.q(r.text)}")
                WebhookClient.Result.NoReply -> log("TEST OK in $ms ms, server chose not to reply")
                is WebhookClient.Result.Failed -> log("TEST FAILED: ${r.why}")
            }
        }
    }

    private fun callServer(context: Context, chatId: String, label: String, body: String) {
        val url = BridgeConfig.webhookUrl(context)
        if (url.isBlank()) {
            log("$label: no webhook URL set")
            return
        }
        val started = System.currentTimeMillis()
        val r = WebhookClient.post(url, BridgeConfig.secret(context), body)
        ServerHealth.record(context, r !is WebhookClient.Result.Failed, System.currentTimeMillis() - started, (r as? WebhookClient.Result.Failed)?.why ?: "")
        when (r) {
            is WebhookClient.Result.Failed -> log("$label: server call FAILED: ${r.why}")
            WebhookClient.Result.NoReply -> log("$label: server chose not to reply (${System.currentTimeMillis() - started} ms)")
            is WebhookClient.Result.Reply -> main.post { deliver(context, chatId, label, r.text, System.currentTimeMillis() - started) }
        }
    }

    private fun deliver(context: Context, chatId: String, label: String, text: String, serverMs: Long) {
        if (BridgeConfig.dryRun(context)) {
            recordSend(chatId)
            log("$label: DRY RUN, would reply ${NotificationDumper.q(text)} (server ${serverMs} ms)")
            return
        }
        val live = liveReplies[chatId]
        if (live == null) {
            log("$label: reply NOT sent, Viber removed the notification before the server answered (server ${serverMs} ms)")
            return
        }
        rememberSent(chatId, text)
        recordSend(chatId)
        val error = ReplySender.fire(context, live.action, text)
        if (error == null) {
            ServerHealth.countReply(context)
            log("$label → replied ${NotificationDumper.q(text)} (server ${serverMs} ms)")
        } else {
            log("$label: reply FAILED: $error")
        }
    }

    private fun isSelf(chatId: String, m: ChatMessage, selfName: String): Boolean {
        if (ViberParser.isSelfName(m.sender, selfName)) return true
        val cutoff = System.currentTimeMillis() - SENT_MEMORY_MS
        val sent = recentSent[chatId] ?: return false
        synchronized(sent) {
            sent.removeAll { it.second < cutoff }
            return sent.any { it.first == m.text }
        }
    }

    private fun rememberSent(chatId: String, text: String) {
        val list = recentSent.getOrPut(chatId) { mutableListOf() }
        synchronized(list) { list.add(text to System.currentTimeMillis()) }
    }

    @Synchronized
    private fun underRateLimit(chatId: String): Boolean {
        val cutoff = System.currentTimeMillis() - 60_000
        while (sendTimes.isNotEmpty() && sendTimes.first().second < cutoff) sendTimes.removeFirst()
        return sendTimes.size < GLOBAL_PER_MIN && sendTimes.count { it.first == chatId } < PER_CHAT_PER_MIN
    }

    @Synchronized
    private fun recordSend(chatId: String) {
        sendTimes.addLast(chatId to System.currentTimeMillis())
    }

    private fun payload(ev: ChatEvent, incoming: List<ChatMessage>, test: Boolean): String {
        val latest = incoming.last()
        val news = JSONArray()
        incoming.forEach { m ->
            news.put(JSONObject().put("sender", m.sender).put("text", m.text).put("time", m.time).put("mime", m.mime ?: JSONObject.NULL))
        }
        return JSONObject()
            .put("event_id", eventId(ev.chatId, latest))
            .put("test", test)
            .put("chat", JSONObject().put("id", ev.chatId).put("name", ev.chatName).put("is_group", ev.isGroup))
            .put("sender", latest.sender)
            .put("message", latest.text)
            .put("message_time", latest.time)
            .put("new_messages", news)
            .put("received_at", System.currentTimeMillis())
            .put("bridge", JSONObject().put("version", BuildInfo.VERSION).put("device", "${Build.MANUFACTURER} ${Build.MODEL}"))
            .toString()
    }

    private fun eventId(chatId: String, m: ChatMessage): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("$chatId|${m.sender}|${m.time}|${m.text}".toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    private fun log(msg: String) = LogStore.add("[${NotificationDumper.now()}] $msg")
}

object BuildInfo {
    const val VERSION = "1.2"
}
