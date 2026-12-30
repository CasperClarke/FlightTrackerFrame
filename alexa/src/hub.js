// Holds the frames' connections, and remembers which Amazon account each frame belongs to. A frame is known by a key it
// made up itself, of which only the hash is kept. While nothing is said this sleeps, and the connections stay.

const WAIT_MS = 5500;         // Alexa gives up after eight seconds.
const TRIES = 5, TRIES_MS = 600000;
const STRANGERS = 20;         // Frames that wait for somebody to say their code.

const plain = (s) => s.toLowerCase().replace(/\b(the|my|frame|flight)\b/g, "").replace(/[^\p{L}\p{N}]/gu, "");

export class Hub {
  constructor(ctx) {
    this.ctx = ctx;
    this.waiting = new Map();
    this.asked = 0;
    ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair("ping", "pong"));
  }

  async fetch(request) {
    if (new URL(request.url).pathname === "/ask") return Response.json({ say: await this.ask(await request.json()) });
    const key = request.headers.get("Authorization").slice(7);
    const id = Buffer.from(await crypto.subtle.digest("SHA-256", Buffer.from(key))).toString("hex");
    for (const old of this.ctx.getWebSockets(id)) shut(old, "Here again");
    const pair = await this.ctx.storage.get("pair:" + id);
    const { 0: theirs, 1: ours } = new WebSocketPair();
    this.ctx.acceptWebSocket(ours, [id]);
    const me = { id, user: pair?.user ?? "", name: pair?.name ?? "", code: "", at: Date.now() };
    if (!me.user) {
      const strangers = this.frames().filter((f) => f.code).sort((a, b) => a.at - b.at);
      while (strangers.length >= STRANGERS) shut(strangers.shift().ws, "Too many");
      do me.code = String(1000 + (crypto.getRandomValues(new Uint32Array(1))[0] % 9000)); while (strangers.some((f) => f.code === me.code));
    }
    ours.serializeAttachment(me);
    tell(ours, me);
    return new Response(null, { status: 101, webSocket: theirs });
  }

  frames() {
    return this.ctx.getWebSockets().map((ws) => ({ ws, ...ws.deserializeAttachment() })).filter((f) => f.id && f.ws.readyState === 1);
  }

  async webSocketMessage(ws, text) {
    const me = ws.deserializeAttachment();
    let m;
    try { m = JSON.parse(text); } catch { return; }
    if (m?.t === "hello") {
      me.name = String(m.name ?? "").slice(0, 40);
      ws.serializeAttachment(me);
      if (me.user) await this.ctx.storage.put("pair:" + me.id, { user: me.user, name: me.name });
    } else if (m?.t === "done") {
      const w = this.waiting.get(m.id);
      if (w?.id === me.id) w.done(String(m.say ?? "").slice(0, 600));
    } else if (m?.t === "leave") {
      await this.ctx.storage.delete("pair:" + me.id);
      shut(ws, "Bye");
    }
  }

  webSocketClose(ws) { shut(ws, ""); }
  webSocketError(ws) { shut(ws, ""); }

  /** Does what was asked, and gives back what to say. */
  async ask({ user, what, value, frame }) {
    if (what === "pair") return this.pair(user, value);
    const mine = this.frames().filter((f) => f.user === user);
    if (!mine.length) {
      for (const p of (await this.ctx.storage.list({ prefix: "pair:" })).values()) if (p.user === user) return "The frame isn't connected right now.";
      return "No frame is linked to this account yet. On the frame, open Settings, Frame, Alexa. Then say: Alexa, ask Flight Frame to pair, and the four digits it shows.";
    }
    const named = (s) => (plain(s) ? mine.filter((f) => plain(f.name).includes(plain(s))) : []);
    let to = mine;
    if (plain(frame ?? "")) {
      to = named(frame);
      if (!to.length) return "I can't find a frame called " + frame + ".";
    } else if (what === "follow") {  // "Dad's plane on the kitchen frame": what is said last can't be told apart from the rest by Alexa.
      const at = value.search(/ on (?!.* on )/i);
      if (at > 0 && named(value.slice(at + 4)).length) { to = named(value.slice(at + 4)); value = value.slice(0, at); }
    }
    if (what === "ask") to = to.slice(0, 1);
    const said = await Promise.all(to.map((f) => this.send(f, what, value)));
    return said.find((s) => s) ?? (what === "follow" ? "It's still looking. Watch the frame." : "The frame didn't answer.");
  }

  send(f, what, value) {
    return new Promise((resolve) => {
      const id = Date.now().toString(36) + "-" + ++this.asked;
      const done = (say) => { clearTimeout(timer); this.waiting.delete(id); resolve(say); };
      const timer = setTimeout(done, WAIT_MS, "");
      this.waiting.set(id, { id: f.id, done });
      try { f.ws.send(JSON.stringify({ t: "do", id, what, value })); } catch { done(""); }
    });
  }

  async pair(user, code) {
    const now = Date.now(), key = "tries:" + user;
    let tries = (await this.ctx.storage.get(key)) ?? { n: 0, at: now };
    if (now - tries.at > TRIES_MS) tries = { n: 0, at: now };
    if (tries.n >= TRIES) return "That was wrong too often. Try again in ten minutes.";
    const f = this.frames().find((f) => f.code === code);
    if (!f) {
      await this.ctx.storage.put(key, { n: tries.n + 1, at: tries.at });
      return "No frame shows " + code.split("").join(" ") + ". Look at the code again.";
    }
    await this.ctx.storage.delete(key);
    await this.ctx.storage.put("pair:" + f.id, { user, name: f.name });
    const me = { id: f.id, user, name: f.name, code: "", at: f.at };
    f.ws.serializeAttachment(me);
    tell(f.ws, me);
    return "Done. " + (f.name || "The frame") + " is linked. Try: Alexa, ask Flight Frame what's overhead.";
  }
}

const tell = (ws, me) => ws.send(JSON.stringify(me.user ? { t: "paired" } : { t: "code", code: me.code }));
function shut(ws, why) { try { ws.close(1000, why); } catch { /* Already gone. */ } }
