#!/usr/bin/env bash
# Starts the webhook server with the settings in server/.env.
cd "$(dirname "$0")"
set -a
[ -f .env ] && . ./.env
set +a
exec node server.mjs
