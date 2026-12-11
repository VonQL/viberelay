# Changelog

All notable changes to this project are documented here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

## [1.2.0] - 2026-12-11

### Added
- New "Signal Flags" interface: a status hoist (Notification access, Listener, Server) with yes/no flags and inline fixes, an OFF / DRY RUN / LIVE badge, stamped activity rows with round-trip bars, and a two-column tablet layout.
- Appearance setting: Match system, Light or Dark.
- New name, logo and adaptive launcher icon.
- The shared secret is hidden by default, with Show / Hide.

### Changed
- Feedback appears inline instead of in toasts.

## [1.1.0] - 2026-12-11

### Added
- Chats list: choose which chats are forwarded. New chats start unticked; **All chats** asks for confirmation.

## [1.0.0] - 2026-12-11

### Added
- Notification listener that forwards Viber messages to a signed HTTPS webhook and posts the reply through the notification's Reply action.
- Safety guards: off and dry run by default, own-message and loop detection, duplicate filtering, 15-minute age limit, and rate limits.
- Foreground keep-alive service and start on boot.
- Example zero-dependency Node webhook server and Cloudflare quick-tunnel script.
