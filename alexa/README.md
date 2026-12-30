# Alexa

Tell the frame what to do through an Echo: "Alexa, ask Flight Frame to follow November five six five Alpha Bravo."

An Echo can't talk to a frame directly. What is said goes to Amazon, from there to a small relay on the internet, and down
a connection that the frame keeps open to it. The relay is a [Cloudflare Worker](https://developers.cloudflare.com/workers/), and fits in the free plan.
It is needed once for all frames, and so is the skill.

## Setting it up, once

This needs an [Amazon developer account](https://developer.amazon.com/alexa/console/ask), on the same Amazon account as the Echo, a Cloudflare account, and [Node.js](https://nodejs.org).

1. **The skill.** In the Alexa developer console, **Create Skill**: name *Flight Frame*, language *English (US)*, or whichever English the Echo is set to; don't sync locales.
   Then a type of experience like *Other*, model *Custom*, hosting *Provision your own*, and *Start from Scratch*.
2. **Its phrases.** Under **Interaction Model > JSON Editor**, put in all of [`skill/en-US.json`](skill/en-US.json), save, and **Build skill**.
3. **The relay.** The skill's ID is under **Endpoint**, and starts with `amzn1.ask.skill.` In this folder:

   ```powershell
   npx wrangler login
   npx wrangler deploy
   npx wrangler secret put SKILL_ID
   ```

   The last one asks for the skill's ID. Without it the relay refuses everything. `deploy` shows the relay's address, like `https://flight-frame.yourname.workers.dev`;
   opened in a browser, that says "Ready". On a new Cloudflare account it also picks the *yourname* part, and the address takes some minutes to work.
4. **Together.** Under **Endpoint**, choose *HTTPS*, and as *Default Region* the relay's address with `/alexa` after it. For the certificate, choose
   *My development endpoint is a sub-domain of a domain that has a wildcard certificate from a certificate authority*. Save.
5. Under **Test**, switch testing to *Development*. The skill now works on every Echo of that Amazon account, without being published.
6. **In the app.** Put the address in `RELAY` in [`Alexa.java`](../src/com/flightframe/Alexa.java) without `https://`, so that nobody has to type it, and release a new version. Left empty, the frame asks for it. The one there now is the relay of this repository's own skill.

For somebody who only wants to use the skill, the steps are in [`SETUP.md`](SETUP.md).

## Linking a frame

On the frame, **Settings > Frame > Alexa > Turn on**. It shows four digits: "Alexa, ask Flight Frame to pair 4 8 2 1." That is all, once for each frame.

The digits are needed because a skill hears from Amazon, not from the Echo at home, and Amazon doesn't say which home that is.

For an Echo of another Amazon account, invite that account under **Distribution > Availability > Beta Test**, or publish the skill: the texts for the store are in [`STORE.md`](STORE.md), and the privacy policy in [`PRIVACY.md`](PRIVACY.md).

## What to say

"Alexa, ask Flight Frame..."

| | |
|---|---|
| ...to follow November five six five Alpha Bravo, to follow Delta four five six, to follow Dad's plane | goes there, if it is in the air. Names are those of watched aircraft |
| ...to go home, to stop following | |
| ...to set the brightness to forty percent, to make it brighter | by day; the frame still dims itself at night |
| ...to turn the weather off | also the night map, automatic following and airport news |
| ...to set the night mode to clock | or dim, or normal |
| ...what's overhead, what are you following, who's in the air | answered by the Echo |

With more than one frame, all of them do it. To mean one, add its name: "...to turn the weather off on the kitchen frame."

## Who can do what

- The relay checks Amazon's signature on every request, that it is not old, and that it comes from this skill.
- A frame has a secret key it made up itself. The relay keeps only the key's hash, the frame's name, and the Amazon account it is linked to, which Amazon gives as a code that means nothing elsewhere.
- What is said and answered passes through the relay and isn't kept. An answer can hold what is overhead and how far away, but the location of the home isn't sent.
- Everything is encrypted. Switching **Connect** off on the frame, or **Reset frame**, ends the link.

## Checks

```powershell
node test/checks.mjs
```

It plays Cloudflare and Amazon, and needs `openssl`, which comes with Git. `node test/serve.mjs` runs the relay on a computer, to try it with a frame nearby.
