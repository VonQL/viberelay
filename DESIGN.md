---
name: VibeRelay
description: A relay that reports its state like a ship, with a hoist of signal flags readable across the room.
colors:
  navy: "#0E2A47"
  shell-dark: "#0B1F35"
  on-shell: "#FFFFFF"
  on-shell-muted: "#FFFFFFD9"
  heading-dark: "#CFE0F5"
  action-dark: "#B9CDE6"
  on-action: "#FFFFFF"
  on-action-dark: "#0B1F35"
  ground: "#F4F1EA"
  ground-dark: "#0C1622"
  card: "#FFFFFF"
  card-dark: "#142233"
  border: "#E3DED3"
  border-dark: "#243650"
  divider: "#EEE9DF"
  divider-dark: "#1D2D42"
  ink: "#1C1C1C"
  ink-dark: "#ECE8DF"
  muted: "#57544E"
  muted-dark: "#ADA89E"
  flag-blue: "#1F4E9C"
  flag-red: "#D7263D"
  flag-yellow: "#F2B705"
  error: "#C21F35"
  error-dark: "#FF7A86"
  success: "#1F7A3A"
  success-dark: "#6FD69A"
  caution: "#8A5A00"
  caution-dark: "#F2C744"
typography:
  headline:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "20px"
    fontWeight: 500
  title:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 500
  body:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: 1.15
  input:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 400
  caption:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "13px"
    fontWeight: 400
    fontFeature: "\"tnum\""
  button:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 500
  label:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "13px"
    fontWeight: 700
    letterSpacing: "0.1em"
  badge:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 700
    letterSpacing: "0.08em"
  stamp:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "11px"
    fontWeight: 700
    letterSpacing: "0.06em"
rounded:
  stamp: "4px"
  badge: "6px"
  control: "8px"
  card: "12px"
  pill: "9999px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "20px"
  2xl: "24px"
components:
  top-bar:
    backgroundColor: "{colors.navy}"
    textColor: "{colors.on-shell}"
    typography: "{typography.headline}"
    height: "64px"
    padding: "0 24px"
  card:
    backgroundColor: "{colors.card}"
    textColor: "{colors.ink}"
    rounded: "{rounded.card}"
    padding: "18px 20px 20px"
  card-heading:
    textColor: "{colors.navy}"
    typography: "{typography.label}"
  button-filled:
    backgroundColor: "{colors.navy}"
    textColor: "{colors.on-action}"
    typography: "{typography.button}"
    rounded: "{rounded.control}"
    padding: "0 20px"
    height: "48px"
  button-filled-dark:
    backgroundColor: "{colors.action-dark}"
    textColor: "{colors.on-action-dark}"
  button-outlined:
    textColor: "{colors.navy}"
    typography: "{typography.button}"
    rounded: "{rounded.control}"
    padding: "0 20px"
    height: "48px"
  button-text:
    textColor: "{colors.navy}"
    typography: "{typography.button}"
    padding: "0 12px"
    height: "48px"
  button-danger-text:
    textColor: "{colors.error}"
    typography: "{typography.button}"
    padding: "0 12px"
    height: "48px"
  field:
    backgroundColor: "{colors.card}"
    textColor: "{colors.ink}"
    typography: "{typography.input}"
    rounded: "{rounded.control}"
    padding: "12px 14px"
    height: "52px"
  mode-badge-live:
    backgroundColor: "{colors.flag-red}"
    textColor: "{colors.on-shell}"
    typography: "{typography.badge}"
    rounded: "{rounded.badge}"
    padding: "9px 16px"
  mode-badge-dry-run:
    backgroundColor: "{colors.flag-yellow}"
    textColor: "{colors.navy}"
    typography: "{typography.badge}"
    rounded: "{rounded.badge}"
    padding: "9px 16px"
  mode-badge-off:
    textColor: "{colors.on-shell}"
    typography: "{typography.badge}"
    rounded: "{rounded.badge}"
    padding: "9px 16px"
  stamp:
    typography: "{typography.stamp}"
    rounded: "{rounded.stamp}"
    padding: "2px 6px"
  switch-row:
    textColor: "{colors.ink}"
    typography: "{typography.title}"
    padding: "8px 0"
    height: "64px"
---

# Design System: VibeRelay

## Overview

**Creative North Star: "The Signal Hoist"**

VibeRelay reports its state the way a ship does: a navy shell, a warm deck of white cards, and a short hoist of code flags that can be read from across the room. Flag C (blue, white, red stripes) means yes. Flag N (blue and white checks) means no. A dashed empty flag means the check has not run. Everything else on screen is quiet so the flags, the mode badge and the stamped outcomes carry the meaning.

The system is flat and plain on purpose. Cards are white with a hairline border on a warm off-white ground; there are no shadows. The UI speaks in the device's own system sans (Roboto on stock Android, MiSans on HyperOS), because this world speaks through flags rather than lettering. Bunting colours are rationed: they appear only where they signal something. Everything you can press is navy.

Density is calm and tablet-first. On a wide screen, a fixed left column holds the status hoist and the Bridge controls; the right column holds chats, connection and activity. On a phone it all stacks to one column in the same order of importance.

**Key Characteristics:**
- Navy shell bar with the mast-and-pennants mark, the name and a mode badge (LIVE red, DRY RUN yellow, OFF outlined).
- Three status rows joined by a halyard line into one hoist of flags.
- White cards, 12dp corners, 1dp warm hairline border, no shadows.
- Each card header carries a 10dp square in its own hue beside an uppercase tracked title.
- Outcomes are outlined stamps (SENT, SKIPPED, DRY RUN, FAILED, INFO) with tabular times and, on tablets, a latency bar whose length is the round trip.
- System sans throughout; tabular figures for times and counts.
- Full light and dark themes; the dark ground is derived from the navy shell.

## Colors

A navy-and-warm-paper base with a strictly rationed set of code-flag colours that only ever carry meaning.

### Primary
- **Signal Navy** (navy): the shell bar, card headings, the halyard line, latency bars, and every interactive element in light mode (filled and outlined buttons, focused field stroke, checked switches and checkboxes). Also the "IN" stamp colour.
- **Night Shell** (shell-dark): the shell bar in dark mode, and the text colour on dark-mode filled buttons.
- **Pale Signal Blue** (action-dark): the interactive colour in dark mode, standing in for navy on buttons, switches, checkboxes and the focused field stroke.
- **Mist Heading** (heading-dark): card headings, the halyard and latency bars in dark mode.

### Secondary: the bunting
- **Flag Blue** (flag-blue): inside the flags only (flag C stripes, flag N checks) and the Chats card's header square. It never appears on a control.
- **Flag Red** (flag-red): flag C's middle stripe, the LIVE badge fill, and the Bridge card's header square.
- **Signal Yellow** (flag-yellow): the DRY RUN badge fill, the Status card's header square, and the upper pennant of the mark.

The bunting colours are identical in light and dark themes: flags stay true to the cloth.

### Tertiary: outcome tones
- **Fault Red** (error / error-dark): FAILED stamps, red latency bars, error inline notes, the Clear text button.
- **Relay Green** (success / success-dark): SENT and TEST OK stamps, success inline notes, the Activity card's header square.
- **Caution Amber** (caution / caution-dark): DRY RUN stamps in the activity log. Darker than Signal Yellow so it reads as text on white.

### Neutral
- **Warm Deck** (ground / ground-dark): the screen ground and window background. The dark ground is a navy-derived near-black, not a generic slate.
- **Card White** (card / card-dark): every card and field fill; also the fill of an unchecked (dashed) flag.
- **Hairline Sand** (border / border-dark): card strokes, field strokes at rest, flag outlines, disabled switch thumbs.
- **Divider Linen** (divider / divider-dark): 1dp rules between rows and sections, disabled switch tracks.
- **Ink** (ink / ink-dark): primary text, row titles, chat names, log messages, field text.
- **Driftwood** (muted / muted-dark): secondary text, helper lines, timestamps, the dashed outline of an unchecked flag, SKIPPED / NO REPLY / INFO stamps, the off switch track.
- **Shell White** (on-shell, on-shell-muted at 85%): the app name and tagline on the navy bar; on-shell-muted also strokes the OFF badge.

### Named Rules
**The Meaning-Only Bunting Rule.** Flag blue, flag red and signal yellow appear only where they signal: inside flags, on the mode badge, in card header squares and in the mark. They never colour a button, a link or a switch.

**The Navy Hand Rule.** Everything the user can press is Signal Navy in light mode and Pale Signal Blue in dark mode. One interactive colour, no exceptions except the red Clear action.

**The Never-Colour-Alone Rule.** Every flag is paired with a "Yes ·" or "No ·" sentence, every badge and stamp carries a word, and every latency bar carries a millisecond content description. Colour reinforces; text states.

## Typography

**Display Font:** none. There is no display face.
**Body Font:** the device's system sans (Roboto on stock Android, MiSans on HyperOS), via `sans-serif` and `sans-serif-medium`.
**Label/Mono Font:** the same system sans; times and counts use tabular figures (`tnum`).

**Character:** native, unbranded and legible at a glance. The voice of the screen is carried by flags, stamps and plain sentences, not by lettering.

### Hierarchy
- **Headline** (500, 20sp): the app name on the shell bar, and the Bridge card's state sentence ("Live. Replies are posted in Viber."), which replaces that card's title.
- **Title** (500, 16sp): status row titles, switch row titles, chat names, sub-section titles.
- **Input** (400, 16sp): text in fields.
- **Button** (500, 15sp, sentence case, never all caps): every action button.
- **Body** (400, 14sp, 1.15 line spacing): status answers, notes, log messages (1.1), field labels (500). Long notes cap at 600dp.
- **Caption** (400, 13sp): helper text under fields, the status footer, chat metadata, log timestamps (tabular figures, fixed 64dp column).
- **Label** (700, 13sp, 0.1em tracking, uppercase): card titles in Signal Navy / Mist Heading, marked as accessibility headings.
- **Badge** (700, 15sp, 0.08em tracking, uppercase): the mode badge.
- **Stamp** (700, 11sp, 0.06em tracking, uppercase): outcome stamps in the activity log.

### Named Rules
**The Native Voice Rule.** Use the platform's system sans at every size. Do not theme a brand face; this world speaks through flags.

**The Tabular Clock Rule.** Times, counts and latencies line up: use tabular figures wherever digits stack in a column.

## Layout

A single scrolling column of cards under a fixed navy bar, splitting into two columns on tablets.

- **Breakpoint:** at 720dp screen width and above the layout is "wide": a fixed 400dp left column (Status, Bridge, Advanced), a 24dp gutter, and a flexible right column (Chats, Connection, Activity). Below 720dp the cards stack in one column: Status, Bridge, Chats, Connection, Activity, Advanced.
- **Container:** side padding is 16dp on phones; on wide screens it is at least 24dp and grows to centre content at a 1240dp maximum width. Top padding is 16dp (phone) or 24dp (wide).
- **Shell bar:** at least 64dp tall, edge-to-edge behind the status bar, horizontal padding 16 or 24dp plus system insets. The tagline appears only on wide screens.
- **Rhythm:** cards are separated by 20dp. Card padding is 20dp at the sides and bottom, 18dp at the top (8dp when the header holds actions). The header-to-content gap is 14dp (6dp with actions). Fields are 16dp apart. Row minimum heights: 48dp for buttons, 60dp for chat rows, 64dp for switch rows.
- **Edge to edge:** the app draws behind the system bars and pads for bars, cutouts and the keyboard.

### Named Rules
**The Isolation Rule.** A control that posts as the user or destroys data stands apart by space, not by decoration: Dry run sits 20dp below a divider away from Bridge on, and Clear sits 24dp from Share.

## Elevation & Depth

The system is flat. No surface casts a shadow and buttons have no press elevation (the state animator is removed). Depth comes from tonal layering only: a warm ground, white cards on top, each card outlined by a 1dp hairline. Press feedback is a ripple clipped to the control's corners.

### Named Rules
**The Flat Deck Rule.** Cards sit on the ground with a hairline border and no shadow. If something needs to stand out, give it meaning (a flag, a stamp, a badge), not elevation.

## Shapes

Gentle, consistent corners on a small scale, with sharp-cornered flags as the one exception.

- **Cards:** softly rounded (12dp), 1dp hairline stroke.
- **Controls:** buttons, fields and ripples share an 8dp corner.
- **Mode badge:** 6dp corner. **Stamps:** 4dp corner with a 1.5dp outline.
- **Latency bar:** a 6dp-tall bar with fully rounded ends, never shorter than 4dp.
- **Flags:** square-cornered rectangles (52 by 36dp) with a 1dp border-colour outline; an unchecked flag has a 1.5dp dashed muted outline (4dp dash, 3dp gap).
- **Header squares:** 10dp, square-cornered, solid.
- **The mark:** a white mast with a round truck flying a yellow pennant over a smaller red one, on a navy tile with 24-unit corners (108-unit viewbox). The status-bar icon is the same silhouette in white.

## Components

### Buttons
Plain, tactile and unshouting: sentence-case labels, 48dp tall, no elevation.
- **Shape:** gently rounded corners (8dp).
- **Filled:** navy fill, white text (dark mode: pale signal blue fill, night-shell text), 20dp horizontal padding. The first action in a row.
- **Outlined:** transparent with a 1.5dp navy stroke and navy text. The second action in a row.
- **Text:** navy text only, 12dp horizontal padding, used in card headers (Share, Show / Hide).
- **Danger text:** fault-red text only (Clear). Confirmation happens in a dialog.
- **Press:** a ripple in the label colour at 20% opacity, clipped to the 8dp corner. Minimum width 64dp.

### Cards / Containers
- **Corner Style:** 12dp.
- **Background:** card white on the warm deck ground.
- **Shadow Strategy:** none (see Elevation & Depth).
- **Border:** 1dp hairline sand.
- **Header:** a 10dp solid square, 10dp gap, then the uppercase tracked label title in heading navy; text actions may trail on the right. Square hues as built: Status signal yellow, Bridge flag red, Chats flag blue, Connection heading navy, Activity relay green, Advanced driftwood.
- **Internal Padding:** 20dp sides and bottom, 18dp top.
- **Bridge card:** its heading is the state sentence in Headline type, not a label, followed by a muted stats line.
- **Advanced card:** collapsed by default to its header with a Show / Hide text button.

### Inputs / Fields
- **Style:** card fill, 1.5dp hairline sand stroke, 8dp corners, 52dp minimum height, 12 by 14dp padding, 16sp ink text, driftwood hint.
- **Label:** 14sp medium ink above the field (6dp gap), with an optional trailing text button (the secret's Show / Hide). A 13sp muted helper sits 4dp below.
- **Focus:** the stroke thickens to 2dp in the interactive colour.
- **Errors:** reported in an inline note under the card's actions in fault red, never in a vanishing toast.

### Navigation
There is one screen and no navigation chrome. The navy shell bar holds the mark (22 by 32dp), the name, the tagline on wide screens, then on the right a 48dp Appearance button (a white ring with its right half filled, `ic_appearance.xml`) and, 12dp after it, the mode badge.

### Appearance
The Appearance button opens a standard single-choice dialog: Match system, Light, Dark (stored in `Prefs.appearance`, applied in `attachBaseContext` by overriding the night bit, then `recreate()`). Light and dark are both first-class: every colour comes from `Palette`, never a hard-coded value.

### Mode Badge
- **LIVE:** flag-red fill, white text. **DRY RUN:** signal-yellow fill, navy text. **OFF:** transparent with a 1.5dp shell-white stroke at 85%, white text.
- 6dp corners, 9 by 16dp padding, badge type. Its accessibility label reads "Bridge mode: ...".

### Switch Rows
- A medium 16sp title over a 14sp muted subtitle, the switch on the right, 64dp minimum height, 8dp vertical padding. The whole row toggles the switch.
- **Switch tint:** checked thumb and track in the interactive colour; unchecked thumb white (dark: driftwood) on a driftwood track; disabled thumb hairline on a divider track.

### Chat Rows
- A checkbox tinted in the interactive colour (driftwood when unchecked), a 16sp medium name truncated to one line, and a 13sp muted line ("Group · last message ..."). 60dp minimum height, divided by 1dp rules. The whole row toggles; a long press asks to remove the chat.

### Status Hoist (signature)
Three rows (Notification access, Listener, Server), each led by a FlagView: a 52 by 36dp flag hung from a 2dp halyard line in heading colour, with two short toggles tying it on. The halyard runs from the top flag to the bottom flag so the three rows read as one hoist. To the right: a 16sp title, a "Yes · ..." / "No · ..." answer, and, when the answer is no, a muted hint and a filled plus outlined fix button right under it. A divider and a muted footer line (keep-alive, Viber version, device, app version, separated by spaced middots) close the card.

### Activity Stamps (signature)
Each log row is a tabular 13sp time in a fixed 64dp column, an outlined stamp in a fixed 84dp (wide: 92dp) column, and the message in 14sp ink, clamped to three lines until tapped. Stamps: SENT and TEST OK in relay green, DRY RUN in caution amber, FAILED in fault red, IN in the heading/interactive navy, SKIPPED, NO REPLY and INFO in driftwood. On wide screens a 96dp latency bar follows, length = round trip over 2 seconds, heading colour or fault red for failures. Rows are divided by 1dp rules. Row press highlights are tinted from the ink colour at 14%, so they show in both themes; chat rows disabled by All chats fade to 70%.

## Do's and Don'ts

### Do:
- **Do** pair every flag with a "Yes ·" or "No ·" sentence and put the fix directly under a "No".
- **Do** use Signal Navy (light) or Pale Signal Blue (dark) for every interactive control.
- **Do** keep bunting colours (flag blue, flag red, signal yellow) to flags, the mode badge, header squares and the mark.
- **Do** give each card a 10dp header square and an uppercase tracked 13sp title, or, for the Bridge card, its state sentence.
- **Do** use outlined stamps with a word for every outcome, and tabular figures for times and latencies.
- **Do** separate risky controls (going live, clearing data) by space and confirm them in a dialog.
- **Do** keep touch targets at 48dp or more and the layout flat with 1dp hairline borders.

### Don't:
- **Don't** use flag blue, flag red or signal yellow on buttons, links or switches.
- **Don't** add shadows or elevation to cards, buttons or badges.
- **Don't** theme a brand or display typeface; use the system sans.
- **Don't** show a state by colour alone.
- **Don't** use purple or violet, a speech bubble with a phone handset, or anything resembling Viber's brand.
- **Don't** report errors in toasts; use the card's inline note.
