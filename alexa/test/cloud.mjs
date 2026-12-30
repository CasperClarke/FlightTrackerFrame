// Plays as much of Cloudflare and Amazon as the relay needs, for the checks and for trying it out with a frame nearby.
import { execFileSync } from "node:child_process";
import { createHash, sign } from "node:crypto";
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import http from "node:http";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { ROOTS } from "../src/roots.js";

export const SKILL = "amzn1.ask.skill.test";

class End {  // One end of a WebSocket inside the relay.
  readyState = 1; kept = null; heard = [];
  send(s) { if (this.readyState !== 1) throw new Error("closed"); this.other.heard.push(s); this.other.onText?.(s); }
  close(code, why) { if (this.readyState !== 1) return; this.readyState = this.other.readyState = 3; this.other.onEnd?.(code, why); }
  serializeAttachment(o) { this.kept = JSON.stringify(o); }
  deserializeAttachment() { return JSON.parse(this.kept); }
}
globalThis.WebSocketPair = class { constructor() { this[0] = new End(); this[1] = new End(); this[0].other = this[1]; this[1].other = this[0]; } };
globalThis.WebSocketRequestResponsePair = class { constructor(q, a) { this.q = q; this.a = a; } };
const RealResponse = globalThis.Response;
globalThis.Response = class extends RealResponse {
  constructor(body, init = {}) { const up = init.status === 101; super(body, up ? { ...init, status: 200 } : init); if (up) { this.up = true; this.webSocket = init.webSocket; } }
};

export async function cloud() {
  const { default: relay, Hub } = await import("../src/index.js");
  const stored = new Map(), open = [];
  const storage = {
    get: async (k) => structuredClone(stored.get(k)), put: async (k, v) => void stored.set(k, structuredClone(v)), delete: async (k) => stored.delete(k),
    list: async ({ prefix }) => new Map([...stored].filter(([k]) => k.startsWith(prefix))),
  };
  const ctx = {
    storage, setWebSocketAutoResponse(p) { ctx.auto = p; },
    acceptWebSocket(ws, tags) { open.push({ ws, tags }); },
    getWebSockets: (tag) => open.filter((o) => o.ws.readyState === 1 && (!tag || o.tags.includes(tag))).map((o) => o.ws),
  };
  let hub = new Hub(ctx);
  const env = { SKILL_ID: SKILL, HUB: { idFromName: (n) => n, get: () => ({ fetch: (r, i) => hub.fetch(r instanceof Request ? r : new Request(r, i)) }) } };
  return {
    env, stored, sleep() { hub = new Hub(ctx); },  // Cloudflare forgets everything but the connections and what is stored.
    fetch: (r) => relay.fetch(r, env),
    text(theirs, s) { if (s === ctx.auto.q) theirs.onText?.(ctx.auto.a); else return hub.webSocketMessage(theirs.other, s); },
    gone(theirs) { theirs.readyState = theirs.other.readyState = 3; hub.webSocketClose(theirs.other); },
  };
}

/** Signs requests as Alexa does, with certificates made up here. */
export function amazon({ name = "echo-api.amazon.com", trust = true } = {}) {
  const dir = mkdtempSync(join(tmpdir(), "relay-")), run = (...a) => execFileSync("openssl", a, { cwd: dir, stdio: "pipe", env: { ...process.env, MSYS_NO_PATHCONV: "1" } });
  try {
    writeFileSync(join(dir, "ca.cnf"), "[req]\ndistinguished_name=d\nx509_extensions=v\nprompt=no\n[d]\nCN=Test Root " + Math.random() + "\n[v]\nbasicConstraints=critical,CA:true\n");
    writeFileSync(join(dir, "leaf.cnf"), "[req]\ndistinguished_name=d\nprompt=no\n[d]\nCN=" + name + "\n");
    writeFileSync(join(dir, "san"), "subjectAltName=DNS:" + name + "\n");
    run("req", "-x509", "-newkey", "rsa:2048", "-nodes", "-keyout", "ca.key", "-out", "ca.pem", "-days", "30", "-config", "ca.cnf");
    run("req", "-newkey", "rsa:2048", "-nodes", "-keyout", "leaf.key", "-out", "leaf.csr", "-config", "leaf.cnf");
    run("x509", "-req", "-in", "leaf.csr", "-CA", "ca.pem", "-CAkey", "ca.key", "-CAcreateserial", "-out", "leaf.pem", "-days", "30", "-extfile", "san");
    const read = (f) => readFileSync(join(dir, f), "utf8"), ca = read("ca.pem"), key = read("leaf.key"), pem = read("leaf.pem") + ca;
    if (trust) ROOTS.push(ca);
    const address = "https://s3.amazonaws.com/echo.api/test-" + Math.random().toString(36).slice(2) + ".pem", real = globalThis.fetch;
    globalThis.fetch = async (u, i) => (String(u) === address ? new RealResponse(pem) : real(u, i));
    return {
      pem, ca, address,
      request(intent, slots = {}, { user = "me", skill = SKILL, at = Date.now(), spoil = (b) => b, from = address, type = "IntentRequest" } = {}) {
        const body = JSON.stringify({
          version: "1.0", context: { System: { application: { applicationId: skill }, user: { userId: user } } },
          request: { type, timestamp: new Date(at).toISOString(), intent: { name: intent, slots: Object.fromEntries(Object.entries(slots).map(([k, v]) => [k, Array.isArray(v)
            ? { name: k, value: v[1], resolutions: { resolutionsPerAuthority: [{ status: { code: "ER_SUCCESS_MATCH" }, values: [{ value: { name: v[1], id: v[0] } }] }] } } : { name: k, value: v }])) } },
        });
        return new Request("https://relay/alexa", { method: "POST", headers: { SignatureCertChainUrl: from, "Signature-256": sign("sha256", Buffer.from(body), key).toString("base64") }, body: spoil(body) });
      },
    };
  } finally {
    rmSync(dir, { recursive: true });
  }
}

/** The relay as a web server, without encryption. */
export function serve(c, port, more = () => null) {
  const server = http.createServer(async (q, a) => {
    const parts = [];
    for await (const p of q) parts.push(p);
    const r = (await more(q, Buffer.concat(parts))) ?? (await c.fetch(new Request("http://relay" + q.url, { method: q.method, headers: q.headers, ...(parts.length ? { body: Buffer.concat(parts) } : {}) })));
    a.writeHead(r.status, Object.fromEntries(r.headers));
    a.end(Buffer.from(await r.arrayBuffer()));
  });
  server.on("upgrade", async (q, socket) => {
    const r = await c.fetch(new Request("http://relay" + q.url, { headers: q.headers }));
    if (!r.up) return socket.end(`HTTP/1.1 ${r.status} No\r\nContent-Length: 0\r\n\r\n`);
    const accept = createHash("sha1").update(q.headers["sec-websocket-key"] + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").digest("base64");
    socket.write(`HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ${accept}\r\n\r\n`);
    const ws = r.webSocket, frame = (kind, body) => socket.write(Buffer.concat([body.length < 126 ? Buffer.from([128 | kind, body.length]) : Buffer.from([128 | kind, 126, body.length >> 8, body.length & 255]), body]));
    for (const s of ws.heard) frame(1, Buffer.from(s));
    ws.onText = (s) => frame(1, Buffer.from(s));
    ws.onEnd = () => { frame(8, Buffer.from([3, 232])); socket.end(); };
    let left = Buffer.alloc(0);
    socket.on("data", (d) => {
      left = Buffer.concat([left, d]);
      while (left.length > 5) {
        let n = left[1] & 127, at = 2;
        if (n === 126) { n = left.readUInt16BE(2); at = 4; }
        if (left.length < at + 4 + n) break;
        const mask = left.subarray(at, at + 4), body = Buffer.from(left.subarray(at + 4, at + 4 + n)).map((b, i) => b ^ mask[i & 3]), kind = left[0] & 15;
        left = left.subarray(at + 4 + n);
        if (kind === 1) c.text(ws, body.toString());
        else if (kind === 8) { c.gone(ws); socket.end(); }
      }
    });
    socket.on("close", () => { if (ws.readyState === 1) c.gone(ws); });
    socket.on("error", () => {});
  });
  return new Promise((done) => server.listen(port, "0.0.0.0", () => done(server)));
}
