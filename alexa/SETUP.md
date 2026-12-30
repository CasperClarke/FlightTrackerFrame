# Setting up Flight Frame with Alexa

The Flight Frame skill for Alexa controls a separate device: an Android tablet or photo frame that runs the free Flight Frame app. Without one, the skill can only tell
you how to link one.

## What you need

- An Android tablet or photo frame with Android 6 or newer, on Wi-Fi
- An Echo or another device with Alexa, set to English (US)

## 1. Install the app on the tablet

1. On the tablet, open https://github.com/CasperClarke/FlightTrackerFrame/releases/latest and download `flight-frame.apk`.
2. Open the downloaded file. Android asks whether this browser may install apps: allow it, then tap **Install**.
3. Open **Flight Frame** and enter the place whose sky you want to see.

For a Frameo photo frame, follow [Install on a frame](../README.md#install-on-a-frame) instead.

## 2. Link it to Alexa

1. Enable the **Flight Frame** skill in the Alexa app.
2. On the tablet, tap the settings button at the top right, then **Frame**, and **Set up** next to *Alexa*. Tap **Turn on**. It shows four digits.
3. Say "Alexa, ask Flight Frame to pair", followed by the four digits.

Alexa answers "Done", and the tablet says *Linked*. You do this once for each tablet.

## 3. Try it

- "Alexa, ask Flight Frame what's overhead."
- "Alexa, ask Flight Frame to follow Delta four five six."
- "Alexa, ask Flight Frame to set the brightness to forty percent."
- "Alexa, ask Flight Frame to turn the weather on."
- "Alexa, ask Flight Frame to go home."

With several tablets, give each a **Frame name** on the same page, and add it: "...to go home on the kitchen frame."

## If it doesn't work

- **"No frame is linked to this account yet"**: repeat step 2. The Echo must belong to the Amazon account the skill was enabled in.
- **"No frame shows" those digits**: say them again as they are on the screen now. They change when the tablet reconnects.
- **"The frame isn't connected right now"**: check that the tablet is on, shows the map, and has Wi-Fi.

To end the link, switch off **Connect** on the same page. What is kept about a linked frame is in the [privacy policy](PRIVACY.md). Questions: https://github.com/CasperClarke/FlightTrackerFrame/issues
