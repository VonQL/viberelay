# Phase 0 findings

What the Viber Logger showed about Viber's notifications. Names and numbers are left out on purpose.

Test device: **Xiaomi Pad 7** (HyperOS, Android 15).

## Session 1 (2026-12-11): a 1:1 chat and one test reply

### Confirmed

| Topic | What Viber does | Rule for the Phase 1 bridge |
|---|---|---|
| Which notifications are chat messages | tag `message`, category `msg`, `MessagingStyle` template. The channel varies: `001_messages_1` (1:1), `smart` (group), `reminders` (an unread message re-posted later) | Filter on tag `message` + category `msg`. **Not on the channel** (corrected in session 2) |
| Notifications that are noise | the sync notice "Retrieving recent messages" (id `-220`, channel `system_1`, ongoing, foreground service), posted 3 times within about 1 ms each time. Reactions (tag `reaction`, channel `reminders`, no actions) | Ignore anything ongoing, anything on channel `system_1`, and anything tagged `reaction` |
| Reply action, 1:1 chats | `actions[]` has "Reply" (`semantic=REPLY`, a mutable broadcast PendingIntent, `resultKey=remote_text_input`). The same action is also under the Wear actions | Pick the action whose `semanticAction == REPLY`, falling back to any action with a free-form RemoteInput |
| Replying works | `RemoteInput` + `actionIntent.send()` worked. Viber re-posted the notification about 90 ms later with the reply added | The Phase 0 `ReplySender` approach is valid |
| Stable chat ID | notification id `56` + tag `message`, and `shortcutId` (`56;0;0;…;3`), stayed the same across every update | Identify a chat by `shortcutId`, falling back to id+tag. **Never by title** |
| Title is the latest sender, not the chat | `EXTRA_TITLE` showed the contact's name, then became "Me" after the reply. `conversationTitle` is null in 1:1 chats | For a 1:1 chat's name, use the first sender in `messages` who isn't "Me" |
| Messages stack | `android.messages` grows by one per message (1 → 2 → 3). `subText` shows the count | Use `messages.last()`, and remember the newest timestamp handled for each chat |
| Duplicate posts | Notification updates bring a new `postTime` each time. The sync notice repeated 3 times, and `key+postTime` caught only one repeat | Check duplicates by chat + sender + message time + text |

### The self-detection trap (reply-loop risk)

Viber fills in MessagingStyle's "user" fields **with the other person's details, not yours**:

- `messagingStyleUser`, `messagingUser` and `selfDisplayName` all held the **contact's** name and photo.
- Your own reply came in as a separate person whose name is **"Me"**.

So the standard check ("the sender is null or equals the MessagingStyle user") gets it **backwards** in Viber:

- incoming messages read as `fromSelf=true`
- your own reply read as `fromSelf=false`

A bridge that trusted it would ignore real messages and answer its own replies.

**Rules for Phase 1:**

- Treat a sender named `"Me"` as yourself. Make this a setting, because Viber probably translates "Me" when the phone uses another language.
- Ignore any incoming text that matches what the bridge sent to that chat in the last few minutes.
- After each send, pause that chat for a few seconds.
- Optionally: the update that follows our reply had `FLAG_ONLY_ALERT_ONCE` set and kept only the Reply action (Like and Mark as read disappeared). That's a supporting signal, not proof.

### Other observations

- **Delivery can be late.** Two messages, posted by Viber at 19:22:38 and 19:22:39, reached the listener together at 19:22:42.9, about 4–6 s late. The sync notices were late too. Other events arrived within about 0.3 s. That looks like the logger's process waking up from a frozen or cached state. Check again with battery set to Unrestricted. Phase 1 may need a foreground service.
- **The notification was cleared about 68 s after the reply** (`APP_CANCEL`), probably because the chat was opened or read. That removes the stored reply action. Whether the action still works afterwards hasn't been tested yet.

## Session 2 (2026-12-11): a group chat, and a 1:1 reminder re-post

### Group chats work

| Topic | What Viber does | Rule for the Phase 1 bridge |
|---|---|---|
| Group fields | `conversationTitle` and `hiddenConversationTitle` hold the group name, and `isGroupConversation=true`. `EXTRA_TITLE` reads "Group: Sender". Each message carries the sender's name | Get the group name from `conversationTitle` and the sender from the message |
| Reply action, groups | The same "Reply" action as 1:1 (`semantic=REPLY`, `remote_text_input`) | The same send code works for groups and 1:1 |
| Replying in a group | Worked. Viber re-posted the notification about 280 ms later, with the reply shown as sent by "Me" | Confirmed |
| The "user" mix-up | Same as 1:1: MessagingStyle's "user" is the person who sent the message, and your own reply is "Me" | The "Me" rule applies to groups too |
| Group-ness flips after a reply | In the update after the reply, `isGroupConversation` became **false** while `conversationTitle` still held the group name | Don't trust `isGroupConversation` alone. A chat is a group if `conversationTitle` isn't null, or if the `shortcutId` has a group ID (see below) |
| shortcutId shape | Group: `118;<19-digit group id>;1;;3`. 1:1: `56;0;0;<contact hash>;3`. The 2nd field looks like a group ID (0 for 1:1) and the 3rd like a type (1 = group) | Use the whole `shortcutId` as the chat ID. The 2nd and 3rd fields can mark groups, but that's a guess from 2 samples |
| Removed right after the reply | The group notification was cancelled (`APP_CANCEL`) 0.24 s after the post-reply update | Expect **one reply per incoming notification**. If the server returns several messages, join them into one, or wait for the next incoming notification |

### Re-posted reminders

- After a while, Viber re-posts an unread 1:1 message on channel `reminders`, with a new `postTime` and the same message (#21 → #23).
- Checking by `key+postTime` called it NEW, so a bridge using that check would have replied twice. The message-based check correctly caught it as a duplicate. **The message-based check is required.**
- Replying through a re-posted reminder's action worked (49 s after it was posted).
- The other person answered the first test reply, so **replies sent through the notification really are delivered**.

### Serious: the listener gets frozen

- One 1:1 message was posted by Viber at **19:24:35** but reached the logger only at **19:29:13**, **4.5 minutes late**. Everything else that was waiting arrived in the same instant. That moment was very likely when the logger app was opened again.
- So Android or the phone maker froze the app's process while it was in the background, and notification events waited until it woke up. Session 1's 4–6 s delays were the same thing on a smaller scale.
- A bridge in that state would answer minutes late, or not at all.
- **Next test:** set the logger's battery to **Unrestricted** (plus the maker's autostart or "never sleeping" list), lock the phone, and measure again. Logger 0.2 prints `delivered: N ms after Viber posted it` and flags anything over 2 s.
- **If it's still late**, Phase 1 must run a foreground service (a permanent notification) in the listener's process, so Android treats it as active.

## Session 3 (2026-12-11): after the HyperOS battery settings (logger 0.2)

- **The listener now receives events fast.** All three were delivered **241–282 ms** after Viber posted them, after the tablet had been idle for about 5 minutes. The battery and autostart settings stopped the freeze, at least in this one sample. A longer locked test is still needed.
- **Viber itself was late this time.** The incoming "hi" was sent at 19:38:27.7 (the message's own time) but Viber only posted the notification at 19:38:49.4, about **22 s later**. In session 1 the same step took about 2 s. This is upstream of the bridge (Viber's push or its sync while idle). Measure it as `postTime - message time` in Phase 1.
- **The "Me" rule works.** Logger 0.2 marked both of your own replies `fromSelf(Viber rule)=true` and the incoming message `false`. The Android rule got all three wrong.
- **Two replies in a row work in 1:1 chats.** The second reply went out 5 s after the first, through the Reply action on the notification Viber re-posted after the first reply. That notification kept a single Reply action. The group notification in session 2 was removed right after the reply, so for groups the "one reply per incoming notification" caution still applies until it's tested again.
- **Notification access survived the app update.** After installing version 0.2 the listener reconnected by itself (`LISTENER CONNECTED`, then `ALREADY SHOWING AT CONNECT`).

## Still to test

- [x] A group chat: it works (see session 2)
- [x] The freeze delay with battery set to Unrestricted: fixed in session 3 (~250 ms), but only one sample
- [ ] **A long locked test** (30+ minutes, ideally overnight) to confirm the listener stays awake
- [ ] Two quick replies in a **group** (does the group notification survive like the 1:1 one did?)
- [ ] Photos, stickers and voice notes; a long message (300+ characters)
- [ ] A muted group (expect no notification)
- [ ] Whether the reply action still works after a 60 s delay, after the chat is read on another device, and after the notification is swiped away
- [ ] The listener reconnecting after a reboot, and how late delivery is with battery set to Unrestricted
