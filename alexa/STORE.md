# Texts for the Alexa Skills Store

For the **Distribution** tab of the Alexa developer console.

| Field | Text |
|---|---|
| Public name | Flight Frame |
| One sentence | Control your Flight Frame live aircraft map by voice. |
| Example phrases | Alexa, open Flight Frame. |
| | Alexa, ask Flight Frame what's overhead. |
| | Alexa, ask Flight Frame to go home. |
| Category | the closest to smart home or utilities |
| Keywords | flight tracker, aircraft, airplane, plane, aviation, map, tail number |
| Small and large icon | [`skill/icon-108.png`](skill/icon-108.png), [`skill/icon-512.png`](skill/icon-512.png) |
| Privacy policy | https://github.com/CasperClarke/FlightTrackerFrame/blob/main/alexa/PRIVACY.md |

## Detailed description

> Flight Frame shows live aircraft over your home on a tablet or photo frame. With this skill you can follow a tail or flight number, change the brightness, turn
> the weather on or off, go back to the home view, or ask what's overhead.
>
> This skill needs a separate device: an Android tablet or photo frame running the free Flight Frame app. How to set it up:
> https://github.com/CasperClarke/FlightTrackerFrame/blob/main/alexa/SETUP.md
>
> To link it, open Settings > Frame > Alexa on the frame, turn it on, and say "Alexa, ask Flight Frame to pair" and
> the four digits it shows. You do this once for each frame.

## Testing instructions

> This skill controls a separate device: an Android tablet or photo frame with the free Flight Frame app. There is no account and no password.
>
> WITHOUT A DEVICE: "open Flight Frame", "help" and "stop" work. Every command answers that no frame is linked to this account yet, and how to link one. That is the
> intended answer, not an error.
>
> WITH A DEVICE (a tablet or an Android emulator, Android 6 or later):
> 1. Install flight-frame.apk from https://github.com/CasperClarke/FlightTrackerFrame/releases/latest and enter any place, such as Chicago.
> 2. Tap the settings button at the top right, Frame, "Set up" next to Alexa, then "Turn on". Four digits show.
> 3. Say "Alexa, ask Flight Frame to pair" and those digits. Alexa answers "Done".
> 4. Say "Alexa, ask Flight Frame what's overhead", "Alexa, ask Flight Frame to set the brightness to forty percent" and "Alexa, ask Flight Frame to go home".
>
> The steps with more detail: https://github.com/CasperClarke/FlightTrackerFrame/blob/main/alexa/SETUP.md

## Privacy and compliance

These are the publisher's own statements to Amazon: read each question before answering. What the skill does today:

| Question | What is true of this skill |
|---|---|
| Purchases or spending money | none |
| Personal information | it asks for none. It keeps the code Amazon gives for the account, and the name given to the frame: see [`PRIVACY.md`](PRIVACY.md) |
| Directed to children under 13 | no |
| Advertising | none |
| Countries | the skill is in English (US). The aircraft map itself works anywhere |

## Before it is submitted

- The addresses above work only once these files are on `main`.
- The release that the testers download must have Alexa in it: 1.9.0 or newer.
- Everybody's frames then use the relay of this repository. Its free plan allows 100,000 requests a day, and at most 20 frames can wait for their code at the same time.
