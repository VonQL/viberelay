package dev.viberbridge.logger

import android.app.Notification
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

data class ChatMessage(val sender: String, val text: String, val time: Long, val mime: String?)

data class ChatEvent(
    val chatId: String,
    val chatName: String,
    val isGroup: Boolean,
    val messages: List<ChatMessage>,
    val reply: NotificationCompat.Action?,
)

/**
 * Reads a Viber chat notification, following the rules found in Phase 0 (FINDINGS.md):
 * only tag "message"; chat ID from shortcutId; group if conversationTitle is set;
 * your own messages are the sender "Me" (MessagingStyle's "user" slot is unreliable in Viber).
 */
object ViberParser {
    private const val FLAG_ONGOING_EVENT = 0x2
    private const val FLAG_GROUP_SUMMARY = 0x200

    fun parse(sbn: StatusBarNotification, selfName: String): ChatEvent? {
        if (sbn.packageName != Prefs.VIBER_PACKAGE) return null
        if (sbn.tag != "message") return null
        val n = sbn.notification
        if (n.flags and (FLAG_GROUP_SUMMARY or FLAG_ONGOING_EVENT) != 0) return null
        val ms = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) ?: return null

        val messages = ms.messages.map { m ->
            ChatMessage(
                // A null sender means the device user in Android's model, so treat it as you.
                sender = m.person?.name?.toString() ?: selfName,
                text = m.text?.toString() ?: "",
                time = m.timestamp,
                mime = m.dataMimeType,
            )
        }
        if (messages.isEmpty()) return null

        val chatId = n.shortcutId ?: "${sbn.id}|${sbn.tag}"
        val title = ms.conversationTitle?.toString()
            ?: n.extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
        val isGroup = title != null || chatId.split(";").getOrNull(2) == "1"
        val name = title
            ?: messages.firstOrNull { !isSelfName(it.sender, selfName) }?.sender
            ?: "(unknown chat)"

        return ChatEvent(chatId, name, isGroup, messages, findReply(n))
    }

    fun isSelfName(sender: String, selfName: String): Boolean =
        sender.trim().equals(selfName.trim(), ignoreCase = true)

    private fun findReply(n: Notification): NotificationCompat.Action? {
        val usable = { a: NotificationCompat.Action ->
            a.actionIntent != null && a.remoteInputs?.any { it.allowFreeFormInput } == true
        }
        val actions = (0 until NotificationCompat.getActionCount(n)).mapNotNull { NotificationCompat.getAction(n, it) }
        return actions.firstOrNull { it.semanticAction == NotificationCompat.Action.SEMANTIC_ACTION_REPLY && usable(it) }
            ?: actions.firstOrNull(usable)
            ?: try {
                NotificationCompat.WearableExtender(n).actions.firstOrNull(usable)
            } catch (e: Exception) {
                null
            }
    }
}
