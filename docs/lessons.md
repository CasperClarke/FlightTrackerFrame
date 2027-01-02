# Lessons

What already went wrong, by subject. Each line cost a version or a day.

## Speed

The processor that prepares each picture is the bottleneck, not the graphics chip. Everything happens on the main thread unless code says otherwise.

- **Slow on Android 6:** `SystemClock`, `String.matches`, `Paint.measureText`. Ask once per drawing, never per aircraft or label. The simulator doesn't show this, the emulator does.
- **A map picture waits for the processor, not for the connection.** Coloring it took nine tenths of the work, until `Night.paint` and `Tiles.tone` counted in whole numbers. And a thread with Java's priority 1 to 4 gets a twentieth of the processor on Android 6 while the app draws: use `Process.setThreadPriority` with 1 to 9 for what somebody waits for.
- **Following isn't rushing.** No map is fetched while somebody flings it about. Behind a fast plane, zoomed in all the way, that rule once stopped loading for good.
- **Leave the map alone for a minute and look at what still runs.** `am profile start --sampling`, and read it by thread. Found that way after 1.21.0: clouds and rain were smoothed over 166 dots each way when zoomed in to a port, which kept a processor busy for a minute after each move, for a picture that 32 dots show just as well (`Weather.step`). So never let the work grow with the zoom.
- **A `version` that counts up has everything that looks at it done again.** Each ship's way that was worked out counted one up, every second for minutes, and each time all ships were placed and all cards painted. Count only what somebody sees.
- **What comes from the livery file is read once** (`Calls.filed`), and ships take turns with what is due every minute (`Ship.onward`). Else a few hundred of them stop the map together.
- **Every `invalidate()` costs a whole drawing.** At rest the map is drawn a few times a second at most, and less the more aircraft there are. Delayed redraws must not pile up.
- **While the map moves,** do only what moves. Aircraft that nobody follows are redrawn a few times a second, and no new weather is painted for places passed on the way.
- **One new map picture per drawing.** More is a visible hitch.
- **Paint beside the main thread,** and hand over the finished bitmap.
- **Reading big answers:** one aircraft at a time. A whole answer as objects takes 5 MB every few seconds.
- **What stands still is drawn from a copy.** Around New York the roads were 28% of the map's work at rest, though not one of them had moved. `Ground.strip()` keeps lines as they went to the graphics chip, and city trains' stations are placed once for each position of the map.
- **Nothing large goes on a thread that others wait for.** The roads were read on the trains' thread, so after a start every train waited for them, 8 to 17 seconds in the emulator.
- **A start with everything switched on** is the worst case: ships watched, all ships' last places saved. 1.19 was about to stand still for 28 seconds that way; it is 3 to 6 in the emulator now, and could be cut into slices.

## Memory

- **On Android 6 pictures count in the app's own memory, and the chip holds a copy.** So one picture can cost twice.
- **Let go when nobody looks.** Two minutes after the last touch only 40 MB of map pictures stay, or what is on the screen. Letting go of all others once took a long trip from 108 to 60 MB.
- **Dusk is the worst moment:** the map needs its day and its night pictures at once.
- New stores get a limit, and a line in [limits.md](limits.md).

## Drawing

- **Blur:** before Android 9, `drawPath` under `canvas.scale()` is a small picture stretched. Paint into a bitmap at its real size first, as `Scene.sharp`, `MapView.sketch` and `Overlay` do.
- **Silently ignored by Android 6 on the screen:** `setMaskFilter`, and `setShadowLayer` on anything but text. Into a bitmap they work.
- **Since 1.16 the chip draws the map.** `MapView` draws onto a sheet that only notes pictures (`Ground.java`): a path or text drawn there is lost. Put it into a bitmap, or on the panels' layer (`Overlay.java`).
- **A card's moving picture is a view of its own** (`Scene.java`), the card below it is painted beside the main thread (`Overlay.java`). On a busy frame that took seconds, and the new ship lay on the old card. So the picture waits for its card: `Scene.on`, `Scene.ready`.
- **Nothing slow for each line of the livery file.** It has thousands, and what the lists need is read on the main thread. `String.matches` makes a new pattern each time, and a calendar or `Double.parseDouble` is slow on Android 6 too: `Tables.value`, `Calls.first` and `Ship.port` do without. That and smaller helpings in `Ships.open` cut the first half minute's standstills from about 10 s of work to 2.5.
- **The chip can fail.** After two crashes in a day the app draws the old way for a day. Keep both ways working.
- **Tried and dropped:** aircraft as a hardware layer. The Mali-400 took over a second for each drawing.

## Touch

- **The map has to see every touch,** or it doesn't know when it was last touched and goes home too early.
- **`buttons` in `MapView` must match what is on the screen.** A button that is drawn but not listed is dead, one that is listed but gone catches taps.
- A dead spot on one frame was its screen protector. Ask for that before you look for it in the code.

## Requests

- **The services are free because people are kind.** Have one answer do for several things, and ask only for what is on the screen or watched. Never add a request for each aircraft or ship.
- **After a refusal wait a random time, longer each time.** Several frames behind one connection otherwise refuse each other in step.
- **All recurring work runs at a random minute of the night, on the frame itself.** Nobody's computer is always on.
- **A page that looks different counts as a failure.** What was read before stays and gets old.
- **Never the same number of calls twice for one thing:** after a change, count them. `TourTest count` is an example.

## Aircraft

- No free source says where a flight is going, and lists by flight number are wrong about a third of the time. Show only what holds up, and leave the rest blank: [From and to](../README.md#from-and-to).
- What was really heard and what is estimated must stay apart, on the card too. An estimated place never sets off a sound.
- **The height that is sent isn't the height.** It is worked out from 1013.25 hPa, whatever the weather: 380 feet too low in Chicago on January 2, 2027, 300 too high in London, so aircraft on the runway showed heights far off or below 0. The pressure that the pilots around have set (`nav_qnh`) sets it right, within 11 feet of the weather reports at six airports. Paths and go-arounds stay with the heights as sent (`Plane.sentFt`), as downloaded paths are in those.
- **Nobody hears a landing for about half a minute.** Near the ground the reports stop, and the first one after it can be from the taxiway. `Touchdown` fills that in for the eyes only: no sound, message or landing in the log comes from it.
- **The speed of a climb says nothing about the way.** Right after takeoff a jet does 170 knots, and with that it was expected eight hours too late, another time every few seconds. Until it is up, `Route.landing` counts with what a jet usually flies.

## Ships

- **Most positions come from stations on the coast,** and many of them through AISHub, whose terms may end that in January 2027. So ships nobody hears are estimated from schedules, pilots' boards and habits: [drawings/ports.md](drawings/ports.md).
- **Look ships up by MMSI number.** Names arrive cut short and misspelled.
- **Old positions sometimes come again as new ones.** `Ship.really()` catches them.

## Weather on cards

- **An answer counts only close by.** 1.21.0 used one from up to 60 km away as if it were from there, and up to 150 km while it waited. On January 1, 2027 it snowed in the San Gabriel Mountains at 1.6 degrees, so it also snowed on the cards at Los Angeles airport, 67 km on, at 15 degrees. Now 20 km, and never snow above 3 degrees.
- **Radar and forecast often disagree about rain.** That evening the forecast had heavy rain in Ontario, California, and the radar nothing. Somebody who looks at the map and a card sees both, so the radar on the map decides what falls, read from the very sheet that is painted over the map. Nothing on the radar means dry only where radar reaches: RainViewer has a picture of that, asked for once after a start. At sea and in Antarctica the forecast decides.
- **Not known isn't clear.** While the answer is on its way the sky on a card is pale, and when none comes it has a few clouds.

## Words and times

- **Settings:** the label says what it does, verb first. At most one line below it, about 70 letters. Say "plane" and "you"; no clever fragments.
- **Every time on the screen names its zone,** and adds the frame's own time where that differs: `Prefs.time(ms, zone)` and `Prefs.when(ms, zone)`, never a format of your own. Android 6 has old rules for daylight saving, so the zones come from `assets/zones.bin`.

## Trains

- **Drawn too large they get too long.** A plane that is drawn ten times its size is a large plane; a train covers miles of track. So while they are larger than life only four vehicles are drawn.
- **Nobody may see a correction.** Reports are minutes old and come every three minutes, so each one finds the train drawn a mile or so off. Up to 1.21.0 that was made up at full strength at once: a train that steadily said 80 mph swung between 87 and 55, and it looked like a rubber band. Now it makes up for it over some minutes, at most an eighth faster or a fifth slower, never backward. Only over 10 km it fades to its new place.
- **Speed belongs to a place, not to a time.** A train drawn behind the real one has to brake where the station is, not at the moment when the real one gets there. Else it crawls on the open line, and then runs through the station.
- **The same place with a new time isn't a stop.** Brightline sends that once or twice in a row for a train at 100 mph. Three times is a stop.
- **A train has one point that is its place, standing or moving: its middle.** When it stood by its middle and moved by its nose, it jumped by half its length, which is over a mile on the map, at each stop.
- **A train needs its track in the station before it is there.** It got one when it stood, so it came in on top of the one that was standing. Now it has one from about two train lengths out until all of it has left, and each car changes over where the switch would be.
- **A train off the screen can come onto it between two reports.** So those that may have done so since their last report are worked out too.
- **A train that was said to stand waits for the next word.** Leaving by the timetable, one in six set off while the real one still stood there, and stopped again a mile on. Now it waits 8 minutes, which is no farther off on average.
- **Letting late trains pull away faster didn't help.** Replayed on recordings they were no closer to the real place, only rougher. The delay is in the source.
- **Trains take minutes to gain speed.** Amtrak's, by 1,900 reports: 15 mph one minute after leaving, 27 after two, 42 after three, about 60 after five. They brake over more than a mile. `Run` does it like that.
- **An ordinary train at 100 mph looks wrong, and is.** Most lines allow 79 mph, and `Train.most()` holds it to that. The card shows the speed it is drawn with, and its next stop is the next one on the map (`Train.coming()`), even if the real train has left that one already.
- **Zooming turns nothing and nothing jumps in size.** A train that is drawn miles long along its track points elsewhere at every zoom: half of them by 20 degrees or more. Its locomotive goes by the track right there (`Way.course()`), and the other vehicles bend only a little. Stations grow without a step.
- **A stopped train's picture stands still,** all of it. Looking along the cars looks like a train that rolls.
- **No news for five minutes, and city trains go.** They were only looked through when an answer came, so with the Wi-Fi or the service down they stood on the map until it was back. And no Wi-Fi isn't a refusal: they are asked for again within two minutes, and only a service that says no is left alone for up to half an hour.
- **A station has one name on the map.** Where city trains share it with long-distance ones, `Railway` writes it, and before the smaller ones get theirs.
- **"At the station" is one question,** `Train.at()`, for the map, the train's card and the station's. Amtraker has two codes for some stations (`Station.one`), railroads say "left" too early, and Brightline goes on expecting a train that stands at its last stop.

## Updates

- **A frame updates with the code it already has.** A fix to updating only helps from the version after it.
- **A newer app refuses a livery file without its newer lines,** and says nothing: [LIVERIES.md](../LIVERIES.md), "Publishing".
- **Android 6 keeps one entry for each Wi-Fi name,** so a new password replaces the old one before it was tried.
