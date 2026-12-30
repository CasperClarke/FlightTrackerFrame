# Texts for the Alexa Skills Store

For the **Distribution** tab of the Alexa developer console.

| Field | Text |
|---|---|
| Public name | Flight Frame |
| One sentence | Control your Flight Frame live aircraft map by voice. |
| Example phrases | Alexa, open flight frame |
| | Alexa, ask flight frame what's overhead |
| | Alexa, ask flight frame to go home |
| Keywords | flight tracker, aircraft, airplane, plane, aviation, map, tail number |
| Small and large icon | [`skill/icon-108.png`](skill/icon-108.png), [`skill/icon-512.png`](skill/icon-512.png) |
| Privacy policy | https://github.com/CasperClarke/FlightTrackerFrame/blob/main/alexa/PRIVACY.md |

## Detailed description

> Flight Frame shows live aircraft over your home on a tablet or photo frame. With this skill you can follow a tail or flight number, change the brightness, turn
> the weather on or off, go back to the home view, or ask what's overhead.
>
> You need a frame running the Flight Frame app. To link it, open Settings > Frame > Alexa on the frame, turn it on, and say "Alexa, ask Flight Frame to pair" and
> the four digits it shows. You do this once for each frame.

## Testing instructions

> This skill controls a separate device: an Android tablet or photo frame with the free Flight Frame app. There is no account and no password.
>
> Without a linked frame, every command answers with how to link one. "Open flight frame" and "help" work without a frame.
>
> To test with a frame: install flight-frame.apk from https://github.com/CasperClarke/FlightTrackerFrame/releases on an Android device or emulator (Android 6 or
> later) and set any location, such as Chicago. Open Settings > Frame > Alexa > Turn on. Say "ask flight frame to pair" and the four digits on the screen. Then try
> "ask flight frame what's overhead", "ask flight frame to set the brightness to forty percent" and "ask flight frame to go home".

## Before it is submitted

- The privacy policy's address works only once this is on `main`.
- The release that the testers download must have Alexa in it, so not 1.7.0 or older.
- Everybody's frames then use the relay of this repository. Its free plan allows 100,000 requests a day, and at most 20 frames can wait for their code at the same time.
