# Privacy policy of the Flight Frame Alexa skill

Last changed: December 29, 2026

The Flight Frame skill lets you control a Flight Frame, a live aircraft map on a tablet or photo frame, by voice. The skill works through a relay: a small
service that passes what you ask from Amazon to your frame, and the frame's answer back.

## What is kept

For each frame that is linked, the relay keeps:

- the code Amazon gives the skill for your account. It doesn't show your name, email address or other details, and differs for each skill
- a one-way hash of a random key the frame made up
- the name you gave the frame, such as "Kitchen"

If a wrong linking code is said, it also keeps that code for your account with the number of wrong tries, to stop guessing.

## What passes through

- What you ask, such as a tail number to follow or a brightness, goes to your frame and isn't kept.
- The frame's answer, which can say what aircraft is near and how far away, goes back to Alexa and isn't kept.
- The location of your home isn't sent to the relay.

Amazon handles what you say to Alexa under its own privacy notice. The relay runs at Cloudflare, which handles the internet addresses of those who connect to it, as any host does.

## What isn't done

Nothing is sold, used for advertising or shared with anybody else. The skill isn't meant for children, and doesn't ask for personal details.

## Removing it

On the frame, switch off **Settings > Frame > Alexa > Connect**, or use **Reset frame**. That deletes what the relay keeps about that frame. Do this before you
disable the skill, because disabling it in the Alexa app doesn't tell the relay. If you can't reach the frame any more, ask through the address below.

## Questions

Open an issue at https://github.com/CasperClarke/FlightTrackerFrame/issues. Issues are public, so leave personal details out.
