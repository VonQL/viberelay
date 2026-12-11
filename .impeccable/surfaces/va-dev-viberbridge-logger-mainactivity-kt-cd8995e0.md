---
version: 1
slug: "va-dev-viberbridge-logger-mainactivity-kt-cd8995e0"
primary_target: "app/src/main/java/dev/viberbridge/logger/MainActivity.kt"
related_targets: []
---

# Surface: VibeRelay main screen (Android, tablet-first)

Mode: Operate. Audience: the maker now, open-source developers later. Job: set up the relay (permissions, webhook, chats, dry run), then glance to confirm it's on and healthy.

## Direction contract

THESIS: The relay reports its state the way a ship does, with a hoist of signal flags readable across the room. It refuses the grey Material settings list with one blue accent.

OWN-WORLD: Navy #0E2A47 shell bar, warm white #F4F1EA ground, white cards with a hairline border. Code-flag colours carry meaning only: flag C (blue-white-red stripes, "yes") for a healthy check, flag N (blue-white checks, "no") for a failed one, signal yellow #F2B705 for dry run, red #D7263D for live and errors. Each section header has a small square in its own flag hue. The UI uses the device's system sans: Roboto on stock Android, MiSans on HyperOS. That is the platform's native face; Android says to theme a brand face only when a world needs one, and this world speaks through flags, not lettering. Times and counts use tabular figures (tnum). Interactive colour is the navy shell; flag blue appears only inside flags.

STORY: The visitor sees immediately whether VibeRelay is live or in dry run and whether all three checks say yes. If one says no, the row says why and offers the fix. They tick chats, test the webhook, then read stamped log outcomes.

FIRST VIEWPORT: The navy bar has the logo, the name, and a mode badge on the right (LIVE in red, DRY RUN in yellow, OFF in grey). On a tablet there are two columns. Left (about 380dp): the Status hoist of three flag rows (Notification access, Listener, Server), then the Bridge card with its switches and actions. Right: the Chats card with checkboxes, then Connection settings, then Activity with stamped rows (SENT / SKIPPED / DRY RUN / FAILED / INFO) and latency bars. On a phone it stacks to one column.

FORM: Signal Flags, the dealt direction (candidate 7 of 7 on the grounded list). seed:5428af90e2bb2edb. Raises: stamped outcomes (Ticket Wallet); latency bar length = round trip (Labanotation); Go live / Clear log isolated by space (Developer Console).

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
