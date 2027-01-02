# Limits

## The frame

| | |
|---|---|
| Model | DPF102, a 10.1-inch Frameo photo frame |
| Android | 6.0.1 (API 23). Only this level matters |
| Screen | 1280 x 800, 160 dpi (1 dp = 1 pixel), 16-bit color, touch. Lies on its side, but can stand upright: 800 x 1280 |
| Memory | 1 GB for everything, Android included |
| Storage | 32 GB |
| Graphics | Mali-400, OpenGL ES 2.0 |
| Processor | ARM, 32-bit apps. The repository has Conscrypt for `armeabi-v7a` and `arm64-v8a` |
| Sound | speakers, no volume buttons: the app has to offer volume itself |
| Missing | a light sensor: the app dims by the sun and the clock |
| Connection | Wi-Fi; a USB-A to USB-C cable for `adb` |
| Oddities | rooted; several frames can have the same serial number |

Java 8 language level. Nothing newer than API 23 may be called without a check of the level: `tools/check_api.py` finds it.

## Memory

Aims, measured with `tools/sim/emulator.sh memory` or `adb shell dumpsys meminfo com.flightframe`, line TOTAL:

| | Aim | Measured in the emulator |
|---|---|---|
| Left alone | under 100 MB | 58 to 69 MB after a start, 87 after 15 minutes (1.18 and 1.19) |
| World tour | under 120 MB | 102 MB (1.19) |
| At the most, while somebody moves the map all over the place | under 170 MB | 166 MB (1.19), 111 after 900 random taps and swipes (1.20) |
| Three minutes after the last touch | under 100 MB | 75 MB, from 120 (1.18); 94 since 40 MB of map pictures stay |

**On a real frame the aims of 100 MB are missed**, by 1.22 with Boston and the switch for aircraft as by 1.23. Measured on January 1, 2027, over a city with about 30 aircraft and passenger trains, 4 minutes after a start 106 and 110 MB, at the most 149 and 148 after 36 swipes, and 119 to 130 and 125 to 134 from three to six minutes later. In use after a collection: 89 and 100 MB. So roads, cities and watched stations, all switched on, take about 11 MB, and the rest was there before.

The aims are ours, not Android's. Graphics memory on a real frame comes on top; the emulator doesn't show it. Nobody has measured a whole night on a real frame yet.

Every store has a fixed size. Something new needs one too:

| Store | At most |
|---|---|
| Map pictures, `Tiles.java` | 64 MB (96 made the whole app 213 MB with everything on), less where the app may have less than 224 MB (`OTHERS_KB` stays for all else), as on Android 6 they count in that; 40 MB two minutes after the last touch; 28 MB once Android is short |
| Pictures on the graphics chip, `Ground.java` | 40 MB |
| The same, when the map is drawn the old way, `App.java` | 56 MB (Android's own: 24) |
| Globe, `World.java` | 26 MB or a fifth of what the app may have; 6 MB at rest |
| Aircraft, `Shapes.java` | 10 MB |
| Weather, `Weather.java` | 7 MB painted, 3 MB downloaded |
| Lights, `Lights.java` | 2 MB |
| What passes behind an aircraft on its card, `Scenery.java` | 4 MB, nothing from 3 minutes after such a card is closed; 1.6 MB for the map of lands and coasts |
| Trains, `Rails.java`, `Trains.java` | about 2 MB for all tracks and trains, nothing while they are switched off |
| City trains, `City.java` | 400 trains; lines and stations are a file of 36 KB for Boston, 11 for Denver; cars and backgrounds are 160 KB of the livery file, read only then. An open card has up to 12 pictures of cars and 2 of what is behind; they go when it closes. One city at a time on the map. Nothing while switched off, or 3 minutes after the map left, but for the lines of a city with a watched station |
| GTFS-realtime, `Gtfs.java` | an answer 4 MB, one entry 256 KB, 4000 times. Read entry by entry, so Denver's 350 KB are never in memory as a whole |
| Watched stations | 4. One chime for all trains of an answer, one message every 45 s |
| Pittsburgh's timetable, `Permit.java`, `Timetable.java` | 20 MB to download, 60 at most, deleted once the lines are made of it (6 KB). Read line by line on a thread of its own with low priority: 90 MB, of which only the trains are kept |
| Roads, `Roads.java` | a file of 1077 KB, 0.8 MB of the app, 200,000 points: read only while switched on, about 3 MB in memory. At most 3,000 lines at once (`RoadsTest` counts them), placed anew only when the map moves, and copied as they were drawn while it stands still. Read on a thread of its own |
| What passes behind an aircraft, painted, on disk, `Scenery.java` | no set limit: as many as there are drawings in their sizes, 1 to 3 MB. Gone when the app or the livery file changes |
| Map pictures on disk, `Tiles.java` | 1.5 GB, less where under 2 GB would stay free; 180 days |

## Files

| | |
|---|---|
| Livery file, unpacked | 12 MB, or every frame refuses it (6 MB up to 1.10.0). 8.1 MB now |
| Livery file, number of shapes, paints, ships and so on | at least 80% of what the frame has |
| Livery file, tries | 3, then it is left alone |
| Any download | 24 MB; one day's path of an aircraft 3 MB |
| `assets/` | no folders. Built on Windows, files in folders can't be opened on Android: that silenced 1.16.0 and 1.16.1 |
| `versionCode` | stays 1. Android refuses a lower one, and frames have to be able to go back |

## What a user can set

8 tail numbers, 4 flights, 4 airports, 6 ships, 4 ports; names up to 24 characters. Map zoom 2.1 to 14, near a port to 16.

## How often a service may be asked

Limits are **per internet connection**, so all frames in a house share them: count with several. Links and terms of each are in the table under [Data](../README.md#data) in the README; how frames share is under [Several frames in one house](../README.md#several-frames-in-one-house).

| Service | It allows | A frame asks |
|---|---|---|
| adsb.fi | 1 a second | nothing with aircraft switched off, here and at the other services for them. Else at least 1.2 s apart. View every 8 s (16 s when wide), watched tails every 20 s. About 11 a minute, 22 while the map is moved; about 5 frames fit. World tour: about 9 an hour, and one a minute while its list of stops is open |
| adsb.lol | 500 a day | when adsb.fi fails; abroad once a minute. Stops the extra questions at 200 left |
| OpenSky | 400 credits a day, 4 a request | every 2 to 15 minutes, only in wide views |
| FreeFlightMap | 6 a minute | once per card; delays every 10 minutes, a parked tail every 30 |
| Launch Library 2 | 15 an hour | every 6 hours, never more than 7 an hour |
| RainViewer | 100 a minute | at most 90 a minute; where its radars reach, 4 pictures, once after a start, tried again once an hour when that fails |
| CelesTrak | once per update; it blocks who asks more | once a day |
| Aviation Weather Center | | every 15 minutes at most |
| Open Waters (ships) | 120 a minute, 20 for areas and names; a beta | 10 ships a request, 4 requests a minute, at most 6 right after a start or when a ship is tapped, so that several frames in one house fit (`Pace`). When it refuses, as long a rest as it says, up to a day, also over a restart. All every 15 minutes, up to 40 on the map every 5, the one on the card every 3, a watched one near port every 2 |
| NOAA OSMC (ships' weather reports) | | one question for the whole fleet every 30 minutes |
| Pilots' boards, Cruise Port Live, Cozumel's port | Port Canaveral's wants 20 s between requests | every 20 minutes when a ship is due, else every hour |
| Sites with ships' schedules | nothing stated; one refused after 108 pages at 9 a minute | 1 to 5 AM, one page at a time, at least 30 s apart, at most 60 pages a site, each ship every five nights |
| Open-Meteo | 10,000 a day | waves once an hour, time zone once a day. The weather in the picture of an open card every 30 minutes, or 12 km farther on (78 km for an aircraft above the weather), at most 20 questions an hour; after a failure 2 to 15 minutes of rest, 15 at once when it refuses. Planes, trains and ships share that |
| Amtraker (trains) | nothing stated; a hobby project | only with trains switched on: all trains (120 KB) every 4 minutes while one can be seen or a station is watched, else every 15; the one on the card once a minute (1 KB), a watched one every 2. After a failure 1 to 30 minutes of rest |
| RTD (Denver's trains) | nothing stated. Not packed: where they are 30 KB, the times of all trains and buses 350 KB | only with city trains switched on and while the map shows them: the small file every 30 to 35 s, 2 minutes at night with nobody there (86 MB a day if Denver is on the map all day); the large one only for an open card, every 2 minutes (10 MB an hour). After a failure 1 to 30 minutes of rest |
| Pittsburgh Regional Transit | nothing stated; 2 KB a file | the same, but both files every time, as the trains alone don't say where they go next. Nothing at all before somebody accepted its terms; then also the timetable, 20 MB, every 30 days. After a failure it waits an hour, then longer, up to a day |
| A city with a watched station that isn't on the map | as above | once a minute, and only while its chimes can be heard (sounds and station chimes on, not in the night hours) or its messages are switched on. Denver: 43 MB in 24 hours |
| MBTA (Boston's trains) | 20 a minute without a key | only with city trains switched on and while the map shows them: all trains with the numbers of their cars (11 KB) every 30 to 35 s, every 2 minutes at night with nobody there; the train or station on the card once a minute (1 to 3 KB). 3 a minute, so 6 frames fit; up to 12 while somebody taps one after another, at most one every 6 s. After a failure 1 to 30 minutes of rest, by chance |
| GitHub | | once a night between 2 and 5 AM |

What the services allow was read in December 2026. Read their pages again before you ask for more. Requests say `FlightFrame/1.0` and nothing about the owner.
