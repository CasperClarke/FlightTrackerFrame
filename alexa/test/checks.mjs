// Checks of the relay, without Cloudflare or Amazon: node test/checks.mjs (needs openssl)
import { readFileSync } from "node:fs";
import { amazon, cloud, SKILL } from "./cloud.mjs";
import { certificateAddress, trusted } from "../src/index.js";
import { ssml } from "../src/speech.js";

let wrong = 0;
const is = (what, got, want) => { const ok = JSON.stringify(got) === JSON.stringify(want); if (!ok) wrong++; console.log((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + JSON.stringify(got) + ", not " + JSON.stringify(want))); };
const fails = (what, f) => { let e = null; try { f(); } catch (x) { e = x; } is(what, e !== null, true); };
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
console.log = ((l) => (s) => String(s).startsWith("refused") || l(s))(console.log);

const c = await cloud(), a = amazon();
const status = async (r) => (await c.fetch(r)).status;
const say = async (...args) => { const r = await (await c.fetch(a.request(...args))).json(); return (r.response.outputSpeech?.ssml ?? "").replace(/<[^>]+>/g, ""); };
async function frame(key, name, answer) {
  const r = await c.fetch(new Request("https://relay/frame", { headers: { Upgrade: "websocket", Authorization: "Bearer " + key.repeat(64) } }));
  const f = { ws: r.webSocket, got: r.webSocket.heard.map((s) => JSON.parse(s)), asked: [] };
  f.ws.onText = async (s) => { if (s === "pong") { f.pong = true; return; } const m = JSON.parse(s); f.got.push(m); if (m.t === "do") { f.asked.push(m.what + "=" + m.value); const t = answer(m); if (t !== null) c.text(f.ws, JSON.stringify({ t: "done", id: m.id, say: t })); } };
  await c.text(f.ws, JSON.stringify({ t: "hello", name }));
  return f;
}

// Is it Alexa?
is("a signed request", await status(a.request("AMAZON.HelpIntent")), 200);
is("another skill's", await status(a.request("AMAZON.HelpIntent", {}, { skill: "amzn1.ask.skill.other" })), 400);
is("changed on the way", await status(a.request("AMAZON.HelpIntent", {}, { spoil: (b) => b.replace("Help", "Stop") })), 400);
is("three minutes old", await status(a.request("AMAZON.HelpIntent", {}, { at: Date.now() - 180000 })), 400);
is("not signed", await status(new Request("https://relay/alexa", { method: "POST", body: "{}" })), 400);
is("another root", await status(amazon({ trust: false }).request("AMAZON.HelpIntent")), 400);
is("somebody else's certificate", await status(amazon({ name: "example.com" }).request("AMAZON.HelpIntent")), 400);
fails("out of date", () => trusted(a.pem, Date.now() + 40 * 86400000));
is("Amazon's example address", certificateAddress("https://s3.amazonaws.com:443/echo.api/../echo.api/echo-api-cert.pem"), "https://s3.amazonaws.com/echo.api/echo-api-cert.pem");
for (const u of ["http://s3.amazonaws.com/echo.api/c.pem", "https://notamazon.com/echo.api/c.pem", "https://s3.amazonaws.com/EcHo.aPi/c.pem", "https://s3.amazonaws.com/invalid.path/c.pem", "https://s3.amazonaws.com:563/echo.api/c.pem", "https://s3.amazonaws.com/echo.api/%2e%2e/x/c.pem", ""]) fails("not " + (u || "nothing"), () => certificateAddress(u));
const real = await fetch("https://s3.amazonaws.com/echo.api/echo-api-cert-12.pem").then((r) => (r.ok ? r.text() : null), () => null);
if (real) is("a certificate Alexa really used, in its time", trusted(real, Date.parse("2023-06-01")).subject, "CN=echo-api.amazon.com"); else console.log("skipped: Amazon's own certificate, no connection");
const id = c.env.SKILL_ID; c.env.SKILL_ID = ""; is("not set up yet", await status(a.request("AMAZON.HelpIntent")), 503); c.env.SKILL_ID = id;

// Frames
is("a frame without a key", await status(new Request("https://relay/frame", { headers: { Upgrade: "websocket" } })), 401);
is("no frame yet", (await say("HomeIntent")).startsWith("No frame is linked"), true);
const one = await frame("a", "Kitchen Frame", (m) => (m.what === "follow" ? "Following " + m.value : m.what + " done"));
const code = one.got[0].code;
is("shows a code", /^[1-9]\d{3}$/.test(code), true);
is("a wrong code", (await say("PairIntent", { code: code === "1234" ? "1235" : "1234" })).startsWith("No frame shows"), true);
is("the right one", (await say("PairIntent", { code })).startsWith("Done. Kitchen Frame is linked"), true);
is("the frame hears", one.got.at(-1), { t: "paired" });
is("the code is used up", (await say("PairIntent", { code }, { user: "you" })).startsWith("No frame shows"), true);
is("not for others", (await say("HomeIntent", {}, { user: "you" })).startsWith("No frame is linked"), true);
is("follow", await say("FollowIntent", { aircraft: "tail number november five six five alpha bravo" }), "Following november five six five alpha bravo");
is("a tail", await say("FollowTailIntent", { tail: "n565ab" }), "Following n565ab");
await say("SwitchIntent", { feature: ["weather", "rain"], state: ["off", "off"] });
is("a switch", one.asked.at(-1), "weather=OFF");
await say("BrightnessIntent", { level: "40" });
is("brightness", one.asked.at(-1), "brightness=40");
is("too bright", (await say("BrightnessIntent", { level: "400" })).startsWith("The brightness goes"), true);
is("not understood", (await say("BrightnessIntent", { level: "?" })).startsWith("The brightness goes"), true);
is("goodbye", await say("AMAZON.StopIntent"), "");
is("the end of a talk", await say("x", {}, { type: "SessionEndedRequest" }), "");
await c.text(one.ws, "ping"); is("ping", one.pong, true);
c.sleep();
is("after a sleep", await say("HomeIntent"), "home done");

let quiet = false;
const two = await frame("b", "Office", (m) => (quiet ? null : "office " + m.what));
await say("PairIntent", { code: two.got[0].code });
await say("SwitchIntent", { feature: ["weather", "weather"], state: ["on", "on"], frame: "office" });
is("only the one that is named", [one.asked.at(-1), two.asked.at(-1)], ["home=", "weather=ON"]);
await say("FollowIntent", { aircraft: "dad's plane on the office frame" });
is("named after a plane", [one.asked.at(-1), two.asked.at(-1)], ["home=", "follow=dad's plane"]);
await say("FollowIntent", { aircraft: "spirit on the hill" });
is("not a frame's name", [one.asked.at(-1), two.asked.at(-1)], ["follow=spirit on the hill", "follow=spirit on the hill"]);
is("no such frame", await say("HomeIntent", { frame: "garage" }), "I can't find a frame called garage.");
quiet = true;
const t = Date.now();
is("no answer", await say("FollowIntent", { aircraft: "delta 456 on office" }), "It's still looking. Watch the frame.");
is("in time for Alexa", Date.now() - t < 7000, true);

const again = await frame("a", "Kitchen", () => "again");
is("back after a break: still linked, and the old line closed", [again.got[0].t, one.ws.readyState], ["paired", 3]);
is("the new name", await say("HomeIntent", { frame: "kitchen" }), "again");
await c.text(again.ws, JSON.stringify({ t: "leave" }));
is("switched off", [again.ws.readyState, [...c.stored.keys()].filter((k) => k.startsWith("pair:")).length], [3, 1]);
is("then only the other", await say("HomeIntent", { frame: "kitchen" }), "I can't find a frame called kitchen.");
c.gone(two.ws);
is("away", await say("HomeIntent"), "The frame isn't connected right now.");

for (let i = 0; i < 5; i++) await say("PairIntent", { code: "0000" }, { user: "guess" });
const three = await frame("c", "C", () => "");
is("guessing", (await say("PairIntent", { code: three.got[0].code }, { user: "guess" })).startsWith("That was wrong too often"), true);
const many = []; for (const k of "0123456789def") many.push(await frame(k, k, () => ""));
for (const k of "0123456789") { const r = await c.fetch(new Request("https://relay/frame", { headers: { Upgrade: "websocket", Authorization: "Bearer " + (k + "f").repeat(32) } })); many.push({ ws: r.webSocket }); }
is("not too many strangers", many.filter((f) => f.ws.readyState === 1).length + (three.ws.readyState === 1 ? 1 : 0), 20);

is("spelled", ssml("Following N565AB, flight UA5595 & C-GABC, an Airbus A-319 or 737, 10 miles"), 'Following <say-as interpret-as="characters">N565AB</say-as>, flight <say-as interpret-as="characters">UA5595</say-as> &amp; <say-as interpret-as="characters">C-GABC</say-as>, an Airbus A-319 or 737, 10 miles');

// The skill
const { intents, types } = JSON.parse(readFileSync(new URL("../skill/en-US.json", import.meta.url))).interactionModel.languageModel;
const source = readFileSync(new URL("../src/speech.js", import.meta.url), "utf8");
is("every intent is known to the relay", intents.filter((i) => !source.includes('"' + i.name + '"') && i.name !== "AMAZON.FallbackIntent").map((i) => i.name), []);
const all = intents.flatMap((i) => i.samples);
is("no phrase twice", all.filter((s, i) => all.indexOf(s) !== i), []);
is("slots fit", intents.flatMap((i) => i.samples.flatMap((s) => [...s.matchAll(/\{(\w+)\}/g)].map((m) => m[1]).filter((n) => !i.slots?.some((x) => x.name === n)))), []);
is("types exist", intents.flatMap((i) => i.slots ?? []).map((s) => s.type).filter((t) => !t.startsWith("AMAZON.") && !types.some((x) => x.name === t)), []);
is("phrases are plain", all.filter((s) => !/^[A-Za-z' {}]+$/.test(s)), []);
console.log(wrong ? wrong + " wrong" : "all ok");
process.exit(wrong ? 1 : 0);
