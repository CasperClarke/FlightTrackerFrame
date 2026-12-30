// The relay on this computer, to try it with a frame or an emulator nearby: node test/serve.mjs 8787
// The frame's relay address is then ws://<this computer>:8787. To say something, from this computer only:
// curl localhost:8787/say -d '{"intent":"FollowIntent","slots":{"aircraft":"november five six five alpha bravo"}}'
import { amazon, cloud, serve } from "./cloud.mjs";

const c = await cloud(), a = amazon();
await serve(c, Number(process.argv[2] ?? 8787), async (q, body) => {
  if (q.url !== "/say" || !/^(::ffff:)?127\.0\.0\.1$|^::1$/.test(q.socket.remoteAddress)) return null;
  const { intent, slots } = JSON.parse(body), t = Date.now(), r = await (await c.fetch(a.request(intent, slots))).json();
  return new Response((r.response.outputSpeech?.ssml ?? "").replace(/<[^>]+>/g, "") + "  [" + (Date.now() - t) + " ms]\n");
});
console.log("ready");
