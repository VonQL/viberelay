# Security policy

## Supported versions

Only the latest release on the `main` branch gets security fixes.

## Reporting a vulnerability

**Please don't open a public issue.** Use GitHub's private reporting instead: the **Security** tab of this repository, then **Report a vulnerability**. You'll get a reply within 7 days.

Useful details: the affected version, steps to reproduce, and the impact. Leave out real message contents, phone numbers and secrets.

## Scope

In scope:
- the Android app, for example a way to make it post in a chat that isn't ticked, bypass the loop guard, leak messages to anyone but the configured webhook, or accept unsigned instructions;
- the example server in `server/`, for example a signature check bypass.

Out of scope:
- Viber itself (report those to Rakuten Viber);
- your own webhook code;
- Cloudflare tunnels.

## Hardening notes for users

- Use a long random `BRIDGE_SECRET` (`openssl rand -hex 16`), and change it if it ever appears in a screenshot or log.
- Your webhook should verify `X-Bridge-Signature` and reject old `X-Bridge-Timestamp` values, as `server/server.mjs` does.
- Keep **Dry run** on while you change reply logic.
