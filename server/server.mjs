// VibeRelay webhook server. Zero dependencies: needs only Node 18+.
//
// The Android bridge POSTs each new Viber message here. The answer decides what happens:
//   200 {"reply": "text"}  -> the bridge posts "text" in that chat
//   204 (no body)          -> the bridge stays silent
//
// Settings (environment variables):
//   PORT            port to listen on (default 8787)
//   BRIDGE_SECRET   shared secret; when set, requests without a valid signature are refused
//   DEFAULT_REPLY   the reply text (default "Thanks for your message! I'll get back to you soon.")
//   ALLOW_CHATS     optional comma-separated chat IDs or names; when set, only those chats get a reply
//
// Run:  node server/server.mjs

import { createServer } from "node:http";
import { createHmac, timingSafeEqual } from "node:crypto";

const PORT = Number(process.env.PORT || 8787);
const SECRET = process.env.BRIDGE_SECRET || "";
const DEFAULT_REPLY = process.env.DEFAULT_REPLY || "Thanks for your message! I'll get back to you soon.";
const ALLOW_CHATS = (process.env.ALLOW_CHATS || "")
  .split(",")
  .map((s) => s.trim())
  .filter(Boolean);
const MAX_SKEW_MS = 5 * 60 * 1000;

/**
 * The reply logic. Change this to whatever you want the bridge to say.
 * Return a string to reply, or null to stay silent.
 */
function decideReply(event) {
  if (ALLOW_CHATS.length > 0) {
    const allowed = ALLOW_CHATS.includes(event.chat?.id) || ALLOW_CHATS.includes(event.chat?.name);
    if (!allowed) return null;
  }
  if (!event.message || !event.message.trim()) return null;
  return DEFAULT_REPLY;
}

function verifySignature(req, body) {
  if (!SECRET) return true;
  const ts = req.headers["x-bridge-timestamp"];
  const sig = req.headers["x-bridge-signature"];
  if (!ts || !sig) return false;
  if (Math.abs(Date.now() - Number(ts)) > MAX_SKEW_MS) return false;
  const expected = "sha256=" + createHmac("sha256", SECRET).update(`${ts}.${body}`).digest("hex");
  const a = Buffer.from(String(sig));
  const b = Buffer.from(expected);
  return a.length === b.length && timingSafeEqual(a, b);
}

function log(...args) {
  console.log(new Date().toISOString(), ...args);
}

const server = createServer((req, res) => {
  if (req.method === "GET" && req.url === "/health") {
    res.writeHead(200, { "content-type": "application/json" });
    res.end(JSON.stringify({ ok: true, signed: Boolean(SECRET), allowChats: ALLOW_CHATS.length }));
    return;
  }
  if (req.method !== "POST" || req.url !== "/viber") {
    res.writeHead(404).end();
    return;
  }

  let body = "";
  req.setEncoding("utf8");
  req.on("data", (chunk) => {
    body += chunk;
    if (body.length > 256 * 1024) req.destroy();
  });
  req.on("end", () => {
    if (!verifySignature(req, body)) {
      log("REJECTED: bad or missing signature");
      res.writeHead(401).end();
      return;
    }
    let event;
    try {
      event = JSON.parse(body);
    } catch {
      res.writeHead(400).end();
      return;
    }

    const reply = decideReply(event);
    const where = `${event.chat?.is_group ? "group" : "1:1"} "${event.chat?.name}" [${event.chat?.id}]`;
    log(`${event.test ? "TEST " : ""}IN  ${where} ${event.sender}: ${JSON.stringify(event.message)}`);
    if (reply == null) {
      log("OUT (no reply)");
      res.writeHead(204).end();
    } else {
      log(`OUT ${JSON.stringify(reply)}`);
      res.writeHead(200, { "content-type": "application/json; charset=utf-8" });
      res.end(JSON.stringify({ reply }));
    }
  });
});

server.listen(PORT, () => {
  log(`VibeRelay server on http://localhost:${PORT}  (POST /viber, GET /health)`);
  log(`Default reply: ${JSON.stringify(DEFAULT_REPLY)}`);
  log(SECRET ? "Signature check: ON" : "Signature check: OFF (set BRIDGE_SECRET to turn it on)");
  log(ALLOW_CHATS.length ? `Server filter: only replying in ${ALLOW_CHATS.join(", ")}` : "Server filter: none (the app chooses which chats are forwarded)");
});
