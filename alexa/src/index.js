// The relay between Alexa and the frames, as a Cloudflare Worker. Alexa sends what was said to /alexa. A frame can't be
// reached from outside its home, so each one keeps a connection open to /frame, and what was said goes down that.
import { X509Certificate, verify } from "node:crypto";
import { ROOTS } from "./roots.js";
import { understand, response, ssml } from "./speech.js";

export { Hub } from "./hub.js";

export default {
  async fetch(request, env) {
    const path = new URL(request.url).pathname;
    const hub = () => env.HUB.get(env.HUB.idFromName("hub"));
    if (path === "/frame") {
      if (request.headers.get("Upgrade")?.toLowerCase() !== "websocket") return new Response("Frames connect here.", { status: 426 });
      if (!/^Bearer [0-9a-f]{64}$/.test(request.headers.get("Authorization") ?? "")) return new Response("No key.", { status: 401 });
      return hub().fetch(request);
    }
    if (path === "/alexa" && request.method === "POST") return alexa(request, env, hub);
    if (path === "/") return new Response("Flight Frame relay. " + (env.SKILL_ID ? "Ready." : "SKILL_ID isn't set yet."));
    return new Response("Not found.", { status: 404 });
  },
};

async function alexa(request, env, hub) {
  if (!env.SKILL_ID) return new Response("SKILL_ID isn't set.", { status: 503 });
  if (Number(request.headers.get("Content-Length") ?? 0) > 100000) return new Response("Too long.", { status: 413 });
  const body = Buffer.from(await request.arrayBuffer());
  let said;
  try {
    await signed(request.headers, body);
    said = JSON.parse(body.toString("utf8"));
    if (!(Math.abs(Date.now() - Date.parse(said.request.timestamp)) <= 150000)) throw new Error("old");
    if (said.context.System.application.applicationId !== env.SKILL_ID) throw new Error("another skill");
  } catch (e) {
    console.log("refused: " + e.message);
    return new Response("Refused.", { status: 400 });
  }
  const asked = understand(said.request);
  if (asked.say !== undefined) return Response.json(response(asked.say, asked.open));
  const answer = await hub().fetch("https://hub/ask", {
    method: "POST",
    body: JSON.stringify({ user: said.context.System.user.userId, ...asked }),
  });
  return Response.json(response(ssml((await answer.json()).say), false));
}

// ------------------------------------------------------------ is it really Alexa?
// developer.amazon.com/en-US/docs/alexa/custom-skills/host-a-custom-skill-as-a-web-service.html

const known = new Map();  // Certificates that were found good, by address.

export function certificateAddress(s) {
  const u = new URL(s ?? "");
  if (u.protocol !== "https:" || u.hostname !== "s3.amazonaws.com" || (u.port && u.port !== "443") || u.username || u.password) throw new Error("certificate address");
  const path = u.pathname.replace(/\/{2,}/g, "/");
  if (!path.startsWith("/echo.api/") || path.includes("%")) throw new Error("certificate address");
  return "https://s3.amazonaws.com" + path;
}

/** The first certificate of the chain, when it is Alexa's and leads to a root that is trusted. */
export function trusted(pem, now, roots = ROOTS) {
  const chain = (pem.match(/-----BEGIN CERTIFICATE-----[^-]+-----END CERTIFICATE-----/g) ?? []).slice(0, 6).map((p) => new X509Certificate(p));
  const anchors = roots.map((p) => new X509Certificate(p));
  if (!chain.length) throw new Error("no certificate");
  if (!(chain[0].subjectAltName ?? "").split(/,\s*/).includes("DNS:echo-api.amazon.com")) throw new Error("not Alexa's certificate");
  for (let i = 0; i < chain.length; i++) {
    const c = chain[i];
    if (now < Date.parse(c.validFrom) || now > Date.parse(c.validTo)) throw new Error("certificate out of date");
    if (i > 0 && !c.ca) throw new Error("not an authority");
    if (anchors.some((a) => a.subject === c.issuer && now <= Date.parse(a.validTo) && c.verify(a.publicKey))) return chain[0];
    const next = chain[i + 1];
    if (!next || next.subject !== c.issuer || !c.verify(next.publicKey)) break;
  }
  throw new Error("certificate not trusted");
}

async function signed(headers, body) {
  const address = certificateAddress(headers.get("SignatureCertChainUrl"));
  let c = known.get(address);
  if (!c || Date.now() > Date.parse(c.validTo)) {
    const r = await fetch(address);
    if (!r.ok) throw new Error("certificate: " + r.status);
    c = trusted(await r.text(), Date.now());
    if (known.size > 20) known.clear();
    known.set(address, c);
  }
  if (!verify("sha256", body, c.publicKey, Buffer.from(headers.get("Signature-256") ?? "", "base64"))) throw new Error("signature");
}
