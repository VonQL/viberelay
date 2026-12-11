package dev.viberbridge.logger

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput

/** Fires a notification's Reply action with given text, the way Phase 0 proved works for Viber. */
object ReplySender {

    /** Returns null on success, or a short reason it failed. */
    fun fire(context: Context, action: NotificationCompat.Action, text: String): String? {
        val inputs = action.remoteInputs
        val pi = action.actionIntent
        if (inputs.isNullOrEmpty() || pi == null) return "action has no RemoteInput or no intent"

        val freeForm = inputs.filter { it.allowFreeFormInput }.ifEmpty { inputs.toList() }
        val results = Bundle().apply { freeForm.forEach { putCharSequence(it.resultKey, text) } }
        val intent = Intent()
        RemoteInput.addResultsToIntent(inputs, intent, results)
        RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)

        return try {
            if (Build.VERSION.SDK_INT >= 34) {
                val options = ActivityOptions.makeBasic()
                options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                pi.send(context, 0, intent, null, null, null, options.toBundle())
            } else {
                pi.send(context, 0, intent)
            }
            null
        } catch (e: PendingIntent.CanceledException) {
            "the reply action expired (Viber removed or replaced that notification)"
        } catch (e: Exception) {
            e.toString()
        }
    }

    /** The manual "Send test reply" button. */
    fun send(context: Context, target: ReplyTarget, text: String) {
        val ageSec = (System.currentTimeMillis() - target.postTime) / 1000
        val error = fire(context, target.reply.action, text)
        if (error == null) {
            LogStore.add(
                "[${NotificationDumper.now()}] TEST REPLY SENT to ${NotificationDumper.q(target.conversation)} " +
                    "(notification was ${ageSec}s old), text=${NotificationDumper.q(text)}",
            )
        } else {
            LogStore.add("[${NotificationDumper.now()}] TEST REPLY FAILED: $error (notification was ${ageSec}s old)")
        }
    }
}
