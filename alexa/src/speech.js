// What was said, as something to do; and what to say back.

const CAN = "You can say: follow November five six five Alpha Bravo, set the brightness to forty percent, turn the weather off, what's overhead, or go home.";

const slot = (request, name) => {
  const s = request.intent?.slots?.[name];
  if (!s?.value || s.value === "?") return "";
  const match = s.resolutions?.resolutionsPerAuthority?.find((r) => r.status.code === "ER_SUCCESS_MATCH");
  return match?.values[0].value.id ?? s.value;
};

/** Either something to say at once, or { what, value, frame } for the frames. frame: what it was called, or "". */
export function understand(request) {
  if (request.type === "LaunchRequest") return { say: "Flight Frame. What should it do?", open: true };
  if (request.type !== "IntentRequest") return { say: "" };
  const get = (name) => slot(request, name), frame = get("frame");
  const unclear = { say: "Sorry, I didn't get that. " + CAN, open: true };
  switch (request.intent.name) {
    case "PairIntent": {
      const code = get("code").replace(/\D/g, "");
      return code.length === 4 ? { what: "pair", value: code } : { say: "Say pair, and the four digits on the frame.", open: true };
    }
    case "BrightnessIntent": {
      const n = get("level");
      return /^\d+$/.test(n) && Number(n) <= 100 ? { what: "brightness", value: n, frame } : { say: "The brightness goes from zero to one hundred. How bright?", open: true };
    }
    case "BrighterIntent": return { what: "brighter", value: "", frame };
    case "DimmerIntent": return { what: "dimmer", value: "", frame };
    case "SwitchIntent": {
      const what = get("feature"), state = get("state").toUpperCase();
      return ["weather", "night_map", "auto_follow", "airport_news"].includes(what) && ["ON", "OFF"].includes(state) ? { what, value: state, frame } : unclear;
    }
    case "NightIntent": {
      const mode = get("mode");
      return ["Normal", "Dim", "Clock"].includes(mode) ? { what: "night", value: mode, frame } : unclear;
    }
    case "HomeIntent": return { what: "home", value: "", frame };
    case "FollowTailIntent": case "FollowIntent": {
      const who = (get("tail") || get("aircraft")).replace(/^(the |my )?(tail|flight|plane|airplane|aircraft)( number)? (?=\S)/i, "").trim();
      return who ? { what: "follow", value: who.slice(0, 64), frame } : unclear;
    }
    case "ClosestIntent": return { what: "ask", value: "closest", frame };
    case "FollowingIntent": return { what: "ask", value: "following", frame };
    case "WatchedIntent": return { what: "ask", value: "watched", frame };
    case "AMAZON.StopIntent": case "AMAZON.CancelIntent": case "AMAZON.NavigateHomeIntent": return { say: "" };
    case "AMAZON.HelpIntent": return { say: CAN + " What should it do?", open: true };
    default: return unclear;
  }
}

const escaped = (s) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");

/** Tail and flight numbers are spelled, or "N565AB" would become a number of five hundred. */
export const ssml = (s) => escaped(s).replace(/\b(N[1-9][0-9A-Z]{0,4}|[A-Z]{1,2}-[A-Z]{3,4}|(?=[A-Z0-9]*[A-Z])[A-Z0-9]{2}[0-9]{1,4}|[A-Z]{3}[0-9]{1,4})\b/g, '<say-as interpret-as="characters">$1</say-as>');

export function response(say, open) {
  const r = { shouldEndSession: !open };
  if (say) r.outputSpeech = { type: "SSML", ssml: "<speak>" + say + "</speak>" };
  if (open) r.reprompt = { outputSpeech: { type: "SSML", ssml: "<speak>What should it do?</speak>" } };
  return { version: "1.0", response: r };
}
