#!/usr/bin/env bash
# Opens a free Cloudflare quick tunnel to the local server (no account needed).
# Prints a public https://….trycloudflare.com address; it changes every time this restarts.
exec cloudflared tunnel --no-autoupdate --url "http://localhost:${PORT:-8787}"
