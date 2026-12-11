# Contributing to VibeRelay

Thanks for helping. Bug reports, device reports and pull requests are all welcome.

## Before you start

- For anything bigger than a small fix, open an issue first, so we can agree on the approach before you write code.
- VibeRelay posts messages as a real person's account. Changes that weaken the safety guards are unlikely to be merged. The guards are: off and dry run by default, ticked chats only, loop protection and rate limits. Changes that send data anywhere other than the user's own webhook won't be merged.

## Development setup

- JDK 17+ and the Android SDK (platform 35), or simply Android Studio.
- Build and lint:

  ```bash
  ./gradlew assembleDebug lintDebug
  ```

- Check the example server:

  ```bash
  node --check server/server.mjs
  ```

- To test on a device, see the Quick start in the [README](README.md). Use a test Viber account or chats whose members know you're testing, and keep **Dry run** on until you trust the change.

## Screenshots and demo data

Debug builds include `DemoSeeder` (in `app/src/debug/`, never in release builds), which fills the app with invented chats and log lines so screenshots never show real messages:

```bash
adb shell am force-stop dev.viberbridge.logger
adb shell am broadcast -n dev.viberbridge.logger/.DemoSeeder      # add --ez dry_run true for the DRY RUN look
adb shell am start -n dev.viberbridge.logger/.MainActivity
adb shell cmd uimode night yes                                     # dark theme; "no" for light
adb exec-out screencap -p > screen.png
```

On an emulator, grant notification access first with `adb shell cmd notification allow_listener dev.viberbridge.logger/dev.viberbridge.logger.ViberDumpService`. The README images in `docs/screenshots/` came from a Pixel 8 and a Pixel Tablet emulator (Android 15).

## Pull requests

- Keep each PR focused on one change, and describe what you tested on which device and Android version.
- `./gradlew assembleDebug lintDebug` must pass. CI runs it on every PR.
- Follow the existing code style. Kotlin uses the official style with 4-space indents (see `.editorconfig`).
- UI changes follow [DESIGN.md](DESIGN.md). Include before and after screenshots.

## Privacy rules for issues, logs and screenshots

The activity log and the verbose dump contain real message text, contact names and chat IDs. **Before posting a log or screenshot:**

- replace names, phone numbers, message text and chat IDs (`56;0;0;…;3`, `118;…;1;;3`) with placeholders;
- crop out the shared secret and your webhook URL.

## Device reports

Viber's notification format and OEM battery managers change often. A report saying "works or doesn't work on device X, Android Y, Viber version Z" is valuable. Use the **Device report** issue form.
