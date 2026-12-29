# Updating liveries without a release

The drawings and paint are a data file, `assets/liveries.txt`. Every version of the app comes with one, and a frame also looks for a newer one here:

```
https://github.com/CasperClarke/FlightTrackerFrame/releases/download/liveries-v1/latest.json
```

That is one release of this repository. It keeps the tag `liveries-v1`, and its files are replaced with every update. **It has to stay marked as a pre-release:** GitHub never makes a pre-release the latest one, and the latest release is where frames look for new versions of the app.

It looks between 2 and 5 AM, each frame at its own random time, once nobody has touched it for 10 minutes, or after three days if it is always off at that hour. **Update by itself** under **Settings > Frame** turns this off too. Nothing shows on the screen, and the app does not restart.

## What a frame checks

It takes a file only when all of this holds, and otherwise keeps the one it has:

- Its number is higher than that of the app's own file and of the last download.
- The download matches the checksum in `latest.json`, and the file carries the same number.
- It has at least 80% as many shapes, paints, tail numbers and names as the frame has now, and everything it refers to is there.
- The frame can draw every shape and every paint in it. This happens in the background, at a small size.

A file that fails three times is left alone. An app release with a higher number replaces the download.

The file holds drawings and names, never code. The checksum catches damaged downloads, not a bad publisher: anyone who can publish a release in this repository can change the pictures on every frame.

## Publishing

1. Change the paint in `tools/liveries/` and look at it.
2. `python tools/make_liveries.py` builds the file and raises its number.
3. `python tools/publish_liveries.py` packs it into `release/liveries/` and prints the commands that publish it.
4. Run those commands in that order. The first time, one of them creates the release. The new file goes up before `latest.json`, so no frame is ever sent to a file that isn't there.
5. Check that the latest release is still the app's:
   ```powershell
   gh api repos/CasperClarke/FlightTrackerFrame/releases/latest --jq .tag_name
   ```

To take back a livery, change it and publish again: frames never go back to a lower number.

If the app ever needs a file that older versions cannot read, raise the number after `V` in `make_liveries.py` and in `LiveryFile.java`, and use a new release `liveries-v2`. Older versions keep reading `liveries-v1`.
