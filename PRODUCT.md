# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

- **Now:** the maker, running VibeRelay on one dedicated Android tablet (Xiaomi Pad 7, HyperOS, Android 15) to auto-answer selected Viber chats.
- **Later:** developers and tinkerers who find it as an open-source project through Medium and LinkedIn posts, sideload it and point it at their own webhook.
- **Usage changes by phase.** While setting up, the user tweaks settings, tests the webhook and reads the activity log closely. Once it's running, they glance to confirm it's on and healthy, and occasionally tick a new chat.

## Product Purpose

VibeRelay turns an Android device running Viber into an auto-responder. When a new message arrives in a chat the user has selected, VibeRelay sends it to the user's own HTTPS webhook. If the webhook returns a reply, VibeRelay posts that reply in the same chat. Success means:
- replies arrive within seconds
- it never answers its own messages
- it never posts in a chat the user didn't choose

## Positioning

It needs no Viber bot account and no official API. It works through Android's notification Reply action, so it can answer ordinary 1:1 chats and groups from a normal Viber account. The reply logic lives entirely on the user's own server.

## Operating Context

- **Device:** a dedicated tablet, plugged in, with Viber in the background. A permanent "on" notification keeps HyperOS from freezing the app.
- **Server:** the user's webhook, typically a local Node server exposed through a Cloudflare quick tunnel (`server/`). Requests are signed with a shared secret.
- **Setup steps:**
  - Android: notification access, "Allow restricted settings", battery "No restrictions" and Autostart
  - VibeRelay: the webhook URL and shared secret, then a webhook test
  - choosing chats, then a dry run before going live
- **Phase 0 research** on Viber's notification behaviour is recorded in FINDINGS.md.

## Capabilities and Constraints

- **Settings:**
  - Bridge on/off
  - dry run
  - webhook URL
  - shared secret
  - own sender name (default "Me")
  - all chats vs ticked chats
  - verbose dump
- **Chats list:** every chat seen; new chats start unticked; long-press removes one.
- **Status:**
  - notification access
  - listener
  - bridge mode
  - keep-alive
  - webhook
  - Viber version
  - device
- **Activity log:** newest first, shareable as a file, with a manual test reply.
- **Built-in guards:** ignores own messages, skips duplicates and messages older than 15 min, limits replies to 5 per chat and 30 in total per minute, and seeds already-showing notifications without replying.
- **Can only answer** a message whose notification is still showing. It can't start conversations.
- **Tech:** Kotlin, programmatic Android Views (no Compose, no XML layouts), androidx.core and OkHttp only, minSdk 26, targetSdk 35. The listener class name `ViberDumpService` and the package `dev.viberbridge.logger` must stay, because Android ties notification access to them.

## Brand Commitments

- **Name:** VibeRelay, chosen by the user. Before publishing, note that another small product called VibeRelay exists, and that the lowercase spelling contains "viber".
- **Not affiliated with Rakuten Viber.** It must not resemble Viber's brand: no purple or violet, no speech bubble with a phone handset, no Viber logo. Public materials need a "not affiliated with or endorsed by Rakuten Viber" line.

## Evidence on Hand

- **Real, measured results** in FINDINGS.md: listener delivery about 250 ms after the HyperOS settings; reply posted about 90–280 ms after sending; group and 1:1 replies confirmed.
- **No users, testimonials or download numbers yet.** Don't invent them.

## Product Principles

1. **Safe by default.** Nothing is posted until the user turns the bridge on, ticks chats and leaves dry run.
2. **Show the truth about state.** It should always be obvious whether the bridge is on, live or dry run, and healthy.
3. **The server decides, the device obeys.** Reply logic stays on the user's server; the app is a dependable pipe.
4. **Explain the Android setup steps in place,** because most failures come from permissions and battery settings.
5. **Honest about limits and risk,** including Viber's terms on automation.

## Accessibility & Inclusion

Meet WCAG 2.1 AA contrast and touch-target sizes. Status must never be shown by colour alone. Text must remain readable at the system font scale on a tablet.
