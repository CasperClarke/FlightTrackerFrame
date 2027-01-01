# Releasing an update

Frames update themselves from GitHub releases, the same way the [Flight Dial](https://github.com/CasperClarke/FlightDial) does. This page covers how to publish a new version, how the frames pick it up, and what to do when something goes wrong.

## How frames find updates

Each frame reads this file:

```
https://github.com/CasperClarke/FlightTrackerFrame/releases/latest/download/manifest.json
```

It always points at the newest published release. Pre-releases don't count, which is why the paint in `liveries-v1` ([LIVERIES.md](LIVERIES.md)) is one: never mark that release as the latest. The manifest looks like this:

```json
{
  "version": "1.0.1",
  "url": "https://github.com/CasperClarke/FlightTrackerFrame/releases/download/v1.0.1/flight-frame.apk"
}
```

When `version` is higher than the version the frame is running, the frame downloads the app from `url` and installs it.

- **By itself:** between 2 and 5 AM, each frame at its own random time, once nobody has touched the frame for 10 minutes. A check by hand the evening before doesn't change that, and a download that breaks off is tried again the same night. A frame that is always off at that hour checks after three days instead, whenever it is idle. **Automatic updates** under **Settings > Frame** turns this off.
- **By hand:** **Check**, then **Install**, under **Settings > Frame**.

Installing takes about 10 seconds, and the map comes back by itself. A frame only accepts a file signed with the same key as the version it has. Installing without a tap needs a frame set up with `setup.ps1`; on any other, Android asks on the screen.

## Keep the signing key safe

`debug.keystore` is the key. It is not in this repository. **Back it up somewhere other than this computer**: without it no frame accepts another update, and each would have to be set up again over USB. Never publish it: whoever has it, and can publish a release here, can put an app on every frame.

## Publishing a new version

Publishing needs the owners' OK: frames install it by themselves the next night. Look at `main` and the latest release right before, as others publish too. What to test: [docs/testing.md](docs/testing.md).

1. **Try it on one frame first**, over USB or Wi-Fi:
   ```powershell
   powershell -ExecutionPolicy Bypass -File build.ps1
   powershell -ExecutionPolicy Bypass -File install.ps1 -LocalApp
   ```

2. **Raise `versionName`** in `AndroidManifest.xml`. Versions are `MAJOR.MINOR.PATCH` and must go up. Leave `versionCode` at 1: Android refuses to go back to a lower one, which would break going back from a bad version.

3. **Commit the change and push it:**
   ```powershell
   git commit -am "Version 1.0.1"
   git push
   ```

4. **Build the release files:**
   ```powershell
   python tools/make_release.py
   ```
   This needs Windows and `debug.keystore`, and stops without the key.
   This builds the app, checks its version and signature, and writes `release/flight-frame.apk` and `release/manifest.json`. The `release/` folder is not committed.

5. **Publish the release.** This creates the tag and attaches both files:
   ```powershell
   gh release create v1.0.1 release/flight-frame.apk release/manifest.json --repo CasperClarke/FlightTrackerFrame --title v1.0.1 --notes "What changed"
   ```

6. **Check it.** The manifest should show the new version, and **Check** on a frame should offer it:
   ```powershell
   curl.exe -sL https://github.com/CasperClarke/FlightTrackerFrame/releases/latest/download/manifest.json
   ```

## If a release is bad

A version that arrived by update has to run for two minutes. If it crashes three times without managing that, the frame puts the version before it back and skips the bad one. Settings then says so, and **Check** offers it again.

This does not catch a version that runs but works badly. Frames never install a lower version, so publish a fixed one with a higher number. To stop more frames from installing the bad one meanwhile, delete it:

```powershell
gh release delete v1.0.1 --repo CasperClarke/FlightTrackerFrame --cleanup-tag
```

## Changing where updates come from

The address is `MANIFEST` in `Updates.java`. If the repository moves, change it there and release once from the old place, so the frames learn the new address.
