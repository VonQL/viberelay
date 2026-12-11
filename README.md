<p align="center">
  <img src="docs/viberelay-logo.svg" alt="VibeRelay logo: a mast flying two signal pennants" width="96">
</p>

<h1 align="center">VibeRelay</h1>

<p align="center">
  Auto-reply for chat notifications. An Android app that forwards new Viber messages to your own webhook and posts the webhook's reply back into the chat.
</p>

<p align="center">
  <a href="https://github.com/VonQL/viberelay/actions/workflows/ci.yml"><img src="https://github.com/VonQL/viberelay/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-0E2A47.svg" alt="MIT license"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-0E2A47.svg" alt="Android 8.0+">
</p>

<p align="center">
  <img src="docs/screenshots/phone-light.png" alt="VibeRelay on a phone, light theme: status flags all Yes, bridge live, chat list" width="240">
  &nbsp;
  <img src="docs/screenshots/phone-dark.png" alt="VibeRelay on a phone, dark theme: activity log with SENT, IN, FAILED, NO REPLY and DRY RUN stamps" width="240">
</p>
<p align="center">
  <img src="docs/screenshots/tablet-light.png" alt="VibeRelay on a tablet, light theme: two-column layout with status, bridge, chats and connection" width="720">
</p>
<p align="center">
  <img src="docs/screenshots/tablet-dark.png" alt="VibeRelay on a tablet, dark theme" width="720">
</p>
<p align="center"><sub>Android emulator screenshots with made-up demo data. "Viber not installed" is the emulator; on a real device it shows the Viber version.</sub></p>

> **Not affiliated with Viber.** VibeRelay is an independent open-source project. It is not affiliated with, endorsed by or sponsored by Rakuten Viber. "Viber" is a trademark of its owner and is used here only to say which app VibeRelay works with.
>
> **Read Viber's terms first.** Viber's [Fair Usage Policy](https://www.viber.com/en/terms/fair-usage-policy/) and [Acceptable Use Policy](https://viber.com/app/uploads/Viber-Acceptable-Use-Policy-EN-June-2026.pdf) restrict automated messaging outside Viber's approved channels. Automating your account may break those terms and could get it limited or banned. Use VibeRelay only on your own account, in chats whose members expect it, and never for bulk or unsolicited messages. You are responsible for how you use it.

## How it works

1. A new Viber message shows up as a notification on an Android phone or tablet.
2. VibeRelay reads it, using Android's notification access, and POSTs it to **your** HTTPS webhook, signed with a shared secret.
3. If the webhook answers with a reply, VibeRelay posts it in that chat through the notification's own **Reply** action.

## Architecture

```mermaid
flowchart LR
    subgraph Phone["Android phone or tablet"]
        direction TB
        Viber["Viber app"]
        subgraph App["VibeRelay app"]
            direction TB
            Listener["ViberDumpService<br/>notification listener"]
            Parser["ViberParser<br/>chat, sender, messages,<br/>Reply action"]
            Bridge["Bridge<br/>ticked chats · own-message guard<br/>duplicates · age · rate limits"]
            Client["WebhookClient<br/>HMAC-SHA256 signed POST"]
            Sender["ReplySender<br/>RemoteInput reply"]
            UI["MainActivity<br/>status · chats · activity log"]
            Store[("ChatRegistry · LogStore<br/>ServerHealth · Prefs")]
            Keep["KeepAliveService<br/>foreground service + boot"]
        end
    end
    subgraph Yours["Your side"]
        Tunnel["HTTPS tunnel<br/>(optional, e.g. Cloudflare)"]
        Server["Webhook<br/>server/server.mjs or your own"]
        Logic{{"decideReply()<br/>fixed text, LLM, rules…"}}
    end

    Viber -- "new message notification" --> Listener
    Listener --> Parser --> Bridge
    Bridge -- "forward" --> Client
    Client -- "POST /viber" --> Tunnel --> Server --> Logic
    Logic -. "200 {reply} or 204" .-> Client
    Client -. "reply text" .-> Bridge
    Bridge -- "post (unless dry run)" --> Sender
    Sender -- "fires the notification's Reply action" --> Viber
    Bridge <--> Store
    UI <--> Store
    Keep -. "keeps the process alive" .-> Listener
```

One message, end to end:

```mermaid
sequenceDiagram
    autonumber
    participant V as Viber
    participant L as Listener + Parser
    participant B as Bridge
    participant W as Your webhook
    V->>L: Notification (MessagingStyle)
    L->>B: chat ID, sender, new messages, Reply action
    alt not ticked, from you, duplicate, too old or over the rate limit
        B-->>B: log SKIPPED, stop
    else passes every guard
        B->>W: signed POST /viber (JSON)
        alt 200 {"reply": "..."}
            W-->>B: reply text
            alt Dry run on
                B-->>B: log DRY RUN
            else Live
                B->>V: send reply through the Reply action
                B-->>B: log SENT
            end
        else 204
            W-->>B: nothing
            B-->>B: log NO REPLY
        end
    end
```

- It needs no Viber bot account and no official API, and works in 1:1 chats and groups.
- The reply logic lives entirely on your server: a fixed text, an LLM, a ticketing system, anything that speaks HTTP.
- It can only *answer* a message whose notification is still showing. It can't start conversations.

## Features

- **Safe by default:** it starts **off** and in **dry run**, and only chats you tick are forwarded (new chats start unticked).
- **Loop-proof:** it ignores your own messages, de-duplicates re-posted notifications, skips backlogs older than 15 minutes, and rate-limits replies to 5 per chat and 30 in total per minute.
- **Signed requests:** every request carries an HMAC-SHA256 signature, and the bundled server refuses unsigned ones.
- **Status at a glance:** Notification access, Listener and Server checks show as signal flags (yes or no), each "no" with its fix. A badge shows OFF, DRY RUN or LIVE.
- **Activity log:** every outcome is stamped SENT, DRY RUN, SKIPPED, FAILED and so on, with the server's round-trip time.
- Light and dark themes, a tablet two-column layout, and a foreground service that keeps aggressive battery managers (HyperOS, MIUI) from freezing it.
- A zero-dependency Node webhook server and a one-line Cloudflare tunnel script for trying it out.

## Requirements

- An Android 8.0+ device with Viber installed and signed in. This was tested on a Xiaomi Pad 7 with HyperOS and Android 15/16.
- To build the app: JDK 17 or newer and the Android SDK (platform 35). Android Studio has both.
- For the example server: Node.js 18 or newer, plus [`cloudflared`](https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/) if you want a public URL without opening ports.

## Quick start

### 1. Run a webhook

```bash
cp server/.env.example server/.env   # then edit BRIDGE_SECRET and DEFAULT_REPLY
./server/start.sh                    # listens on http://localhost:8787
./server/tunnel.sh                   # in a second terminal: prints https://<random>.trycloudflare.com
```

- The quick-tunnel address changes every time `tunnel.sh` restarts. For anything long-lived, use a named tunnel or your own HTTPS host.
- The reply logic is `decideReply()` in [server/server.mjs](server/server.mjs). By default it answers every forwarded message with `DEFAULT_REPLY`.

### 2. Build and install the app

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk   # or copy the APK to the device
```

### 3. Set it up on the device

1. Open **VibeRelay**. Under **Status**, tap the fix button on each row that says **No**:
   - **Notification access**: allow VibeRelay. On Android 13+, if the switch is greyed out, open **App info**, tap the three-dot menu and choose **Allow restricted settings** first.
   - **Listener**: on Xiaomi, HyperOS or MIUI, set Battery to **No restrictions**, turn on **Autostart**, and lock the app in Recents. Do the same for Viber.
2. Under **Connection**, enter the webhook URL (the tunnel address plus `/viber`), the shared secret, and your name as Viber shows it (`Me` in English).
3. Tap **Test webhook**. **Activity** shows `TEST OK` and the **Server** flag turns to Yes.
4. Turn **Bridge on**. It starts in **dry run**, so replies are logged, not posted.
5. Have someone message you. The chat appears under **Chats**, unticked. Tick it.
6. When the dry-run log looks right, turn **Dry run** off. The top-bar badge turns red: **LIVE**.

The half-filled circle in the top bar switches **Appearance** between Match system, Light and Dark.

## Webhook contract

`POST <your URL>` with `Content-Type: application/json` and two headers:

- `X-Bridge-Timestamp: <unix ms>`
- `X-Bridge-Signature: sha256=<hex HMAC-SHA256(secret, "<timestamp>.<raw body>")>`

```json
{
  "event_id": "9f2c1a7b3d4e5f60",
  "test": false,
  "chat": { "id": "118;<group id>;1;;3", "name": "Weekend Hikers", "is_group": true },
  "sender": "Ana",
  "message": "hi",
  "message_time": 1796989107693,
  "new_messages": [{ "sender": "Ana", "text": "hi", "time": 1796989107693, "mime": null }],
  "received_at": 1796989129700,
  "bridge": { "version": "1.2", "device": "Xiaomi …" }
}
```

Respond with:
- `200 {"reply": "text"}` to reply. Replies are capped at 2,000 characters.
- `204`, or `200 {}`, to stay silent.

Answer within about 20 seconds. If the chat's notification is gone by then (the chat was opened or read), the reply can't be sent and the log says so. `test: true` marks the app's **Test webhook** ping; nothing is posted for it.

Verify the signature and reject timestamps more than a few minutes old. [server/server.mjs](server/server.mjs) shows how.

## Safety guards

| Guard | Why |
|---|---|
| Starts **off**, and in **dry run** | Nothing is posted until you've seen what it would send |
| Only **ticked chats** are forwarded; new chats start unticked | A new group or contact never gets an auto-reply you didn't choose. Unticked chats aren't even sent to your server |
| Ignores your own messages (sender `Me`, or text it sent to that chat in the last 10 min) | Viber reports "who is me" backwards; without this, it would answer its own replies forever |
| Only messages newer than the last one handled in that chat | Viber re-posts notifications and unread reminders |
| Nothing older than 15 min | No burst of replies to a backlog after a freeze or reboot |
| At most 5 replies per chat and 30 in total per minute | A brake if something loops anyway |
| Notifications already showing when the listener connects are skipped | No replies to old messages after a restart |
| Requests are signed, and the example server refuses unsigned ones | Your webhook URL is public |

## Privacy

- VibeRelay sends message text, sender names and chat names from **ticked chats only** (or every chat, if you turn on **All chats**) to the webhook **you** configure. It talks to nothing else and has no analytics.
- If you use a Cloudflare tunnel, that traffic passes through Cloudflare.
- The in-app activity log and the example server's console both contain message text and names. They stay on your devices, so treat them as private, and crop them out of screenshots.

## Troubleshooting

| Symptom | Fix |
|---|---|
| Listener says **No**, or messages arrive minutes late | The OS froze the app. Set Battery to *No restrictions*, turn on Autostart, and lock VibeRelay and Viber in Recents |
| `server call FAILED: HTTP 401` | The shared secret doesn't match `BRIDGE_SECRET` |
| `server call FAILED: …timeout` or `Unable to resolve host` | The server or tunnel isn't running, or the tunnel address changed |
| `reply NOT sent, Viber removed the notification…` | The chat was read before the server answered. Answer faster |
| Nothing at all for a chat | It isn't ticked under **Chats**, or the chat is muted in Viber, which posts no notification |
| Replies come out in the wrong language's "Me" | Set **Your name in Viber** to the word Viber uses for you in your language |

The **Advanced** card has a verbose dump of every notification, which helps when Viber changes its notification format.

## Project layout

```
app/src/main/java/dev/viberbridge/logger/
  ViberDumpService.kt   notification listener (Android ties notification access to this class name)
  ViberParser.kt        Viber notification → chat ID, name, group flag, messages, Reply action
  Bridge.kt             the pipeline: filters, loop guard, rate limits, webhook call, reply
  WebhookClient.kt      signed HTTPS POST (OkHttp)
  ReplySender.kt        fires Viber's Reply action
  ChatRegistry.kt       seen chats and which are ticked
  ServerHealth.kt       last webhook result and today's reply count
  KeepAliveService.kt   foreground service and boot receiver
  MainActivity.kt, Ui.kt  the screen (see DESIGN.md)
  LogStore.kt, NotificationDumper.kt  activity log and the verbose dump
server/                 example webhook (Node, zero dependencies) and tunnel script
FINDINGS.md             how Viber's notifications actually behave, measured on a device
DESIGN.md, PRODUCT.md   design system and product notes
```

The package name `dev.viberbridge.logger` comes from the project's first prototype. Changing it would make every existing install grant notification access again, so it stays for now.

## Contributing

Issues and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md). To report a security problem, see [SECURITY.md](SECURITY.md). Don't open a public issue for it.

## License

[MIT](LICENSE)
