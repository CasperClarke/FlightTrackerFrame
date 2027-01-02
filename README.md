# Flight Frame

Working on the app, yourself or with an AI agent? Start at [AGENTS.md](AGENTS.md).

![The map at rest over Boston, with planes, trains, subway lines, roads and the cruise port switched on](screenshot-home.png)

[Flight Dial](https://github.com/CasperClarke/FlightDial) for a 10-inch Android photo frame (Frameo and similar). It shows live aircraft over real satellite imagery,
opens by itself when the frame starts, and follows chosen tail numbers whenever they fly. Everything runs on the
frame; there is no server.

This is a wall display. ADS-B feeds are delayed and incomplete. Do not use it for navigation or air-traffic decisions.

## What it does

- **Map.** Cloud-free satellite imagery worldwide, with place names, borders, airports and runways, and sharper aerial photos closest in over the United States. Drag, pinch,
  double-tap, or use the + and − buttons that appear while you touch it. The map goes back to the home view two minutes after the last touch,
  or to what it follows after 45 seconds. Closing a card leaves the map where it is until then; the round button with the crosshair goes back at once.
  What you center the map on, by tapping, following or searching it or with that button, keeps the zoom you are at. Three minutes after the last touch the map goes back to its own zoom.
  Ports and launches are always shown whole, and a space station from no closer than about 440 miles across.
- **Night map.** The map shows day and night where they are right now, with a soft line of dusk between them and city lights on the dark side. On the globe the ground fades out towards the night, the
  cities glow gold, and the air shines along the sunlit edge. Zoomed out it is NASA's picture of the
  earth at night. That ends at about 500 m a pixel, so closer in its light is laid over the darkened satellite photo.
  The lights are from 2016, not live. It can be turned off in Settings.
- **Weather.** Rain, snow and storms from weather radar lie over the map and the globe, see-through, with aircraft and names on top. Green is rain, up to
  yellow, orange and red where it is heaviest; blue is snow. The radar's pictures are coarse, so they are smoothed, and drizzle that hardly reaches the ground is
  left out. The radar picture is new every 10 minutes, and goes away if it gets older than 30.
  Most of Africa and the open sea have no radar, so a clear map there says nothing. Off until it is turned on in Settings.
- **Clouds.** A layer of its own under the rain, also off at first: clouds as satellites see them by their cold, so by night too. There is a new picture once an hour,
  about an hour late. They fade out towards the poles, where the satellites don't see.
- **Globe.** Zoom all the way out and the map curls into a globe you can spin. It is built into the app, so it works
  offline, and it shows under the flat map until sharper photos arrive.
- **Wide views.** Zoomed out, traffic comes from everywhere, not just around home, and is thinned to an even spread so it
  stays readable. The count under the clock includes the ones left out. Zoom in to see them all.
- **Aircraft.** Some 280 aircraft from above, drawn from their real length, wingspan and engines, for about 460 types, in
  the colors of their livery. Helicopters turn their rotors. Rarer types are one of 88 silhouettes. They move
  smoothly between reports. Emergency squawks (7500, 7600, 7700) turn red, and the map can [follow them](#emergencies). **Settings > Map > Plane colors** has two other
  looks: **Edge**, with an edge in the color of the altitude, and **Classic**, one-color silhouettes by altitude.
  **Settings > Aircraft > Aircraft** switches them off, for a frame that only shows ships, trains or launches. Airports are on the same page and go with them, and nothing about aircraft is asked for, followed or announced.
  The watched tails, flights and airports are kept for when it is switched on again.
- **What is around it.** On its card an aircraft flies through a picture of where it is: a sky as light as it is there, the weather there
  (clouds, rain, snow, fog, thunderstorms), and below it farmland, woods, mountains, desert, a city, ice or the sea. Above about 12,000 feet
  the weather lies below it. Land begins where the coast is, to within a mile. The airport, one of three drawings by its size, and the runway are there on the ground, right after takeoff
  and just before touching down. While rain and snow are switched on for the map, the card has what the map shows at that place.
- **Climbing and descending.** On its card an aircraft points its nose up while it climbs and down while it descends, by
  5 degrees at most and the faster the more. In level flight it is level.
- **Wheels, lights and propellers.** On its card an aircraft has its landing gear out on the ground, on takeoff and on
  final approach, made for its type. Its lights go by the same: wing tip and tail lights, red beacon, strobes, landing
  and taxi lights, flashing as real ones do, and propellers and rotors turn while it runs. Zoomed in, the map shows the
  lights too, and at night those of a landing aircraft light up the ground ahead of it. On the map only the aircraft that
  is followed or tapped flashes, the others stay lit. With **Settings > Map > Blinking lights** off, nothing flashes.
- **Details.** Tap an aircraft for its type, operator, altitude, speed, distance from home, the path it has flown and
  an altitude chart. It also
  shows where the aircraft came from and, when that can be worked out, [where it is going](#from-and-to).
- **Taxiing.** An aircraft that moves on the ground says **Taxiing**, also while it waits its turn for up to 2 minutes. Many small
  airports are out of reach of the receivers: there it only shows up once it has taken off.
- **Heights and landings.** Heights go by the air pressure of the day, which the aircraft around or an airport's weather report tell.
  Near the runway reports often stop for half a minute. Meanwhile an aircraft comes down as it did, touches down, says **Landing** and slows
  to a stop, on the map and on its card, until it is heard again. That part is worked out.
- **Liveries.** An aircraft's card shows it from the side, in the paint that very aircraft wears when its tail number is
  known here (Atlas Air's 747s and the Dreamlifters, NASA's fleet, single private jets), otherwise in its airline's, and
  a private aircraft in its maker's style. That is about 200 airlines on some 80 shapes from airliners to Cessnas,
  simplified and drawn for this app. Regional jets wear the airline they fly for, military aircraft are gray, and a type
  without a shape gets no picture.
- **Flight numbers.** Airline flights show the number on the ticket (DL4993) beside the tail number, on the card and in the
  list of watched tails. It is left out when the callsign doesn't give it away.
- **Watching for a tail number.** Add up to 8 in Settings, or tap **Watch this tail** on an aircraft's card. When one is
  in the air, the map moves to it and follows, closer in for takeoff and landing and about 560 miles wide while it is high and fast (from 28,000 feet and 400 mph, until it is below 26,000 feet or 345 mph; the world tour stays closer). A zoom set by hand stays until nobody has touched the screen for three minutes. It returns home when the aircraft
  has been on the ground for 2 minutes (one that says nothing about it counts as down once it is slow and low, or slow and quite still; a hovering helicopter doesn't), or its signal has been lost for good (see below). The signal is
  often lost just before the runway: one that goes quiet less than 1,000 feet above an airport and within 6 km, coming down
  towards it, counts as landed there unless it is heard in the air again. Among mountains
  the signal can be lost thousands of feet above the field. One that had begun to come down, with one airport as the clear choice within 45 km, counts as
  **probably landed** near there after five and a half minutes without a word. In lower country it does when one airport within 70 km lies right ahead of it, once it would have got there. A flight that was looked up stays on the list for another 15 minutes, in case it is heard again. The list in Settings is in order of
  priority: with several in the air, the map follows the highest, moves to a higher one when it takes off, and goes on to the
  next when one lands. Change it with the arrows beside each one. Flights that were looked up have an order of their own, ahead of the tails. Tap another in the list on the map to switch by hand; that choice
  stands until one higher up takes off. **Stop following** goes home two minutes later and leaves the
  aircraft that are up now alone until their next flight.
  Any other aircraft you follow by hand is let go the same way after it lands.
- **Passenger trains.** Off until switched on in **Settings > Trains**. Amtrak, VIA Rail and Brightline trains run along their tracks, a
  locomotive and a few cars from far away, as many and as long as the real one when zoomed in. Tap one for its speed, how late it is and its stops,
  with the train in front of the land it goes through, in the weather there; tap a station
  for the trains there and on their way. **Watch** up to 6: the map follows one while it is under way and leaves it while it stands for long.
  The world tour stops at them too. Positions are some minutes old when they come; in between, the app works out where a train should be.
- **City trains: Boston, Denver and Pittsburgh.** Off until switched on in **Settings > Trains > City trains**. Once the map is over one of these cities and close enough, it shows the lines
  of the subway, the streetcars and the commuter trains in their colors, and every train on them. Tap one for where it goes, its next stations and when it gets there; the map follows it.
  The card of a subway train or streetcar shows its own cars with their numbers, going through the tunnel or standing at the station. When nobody says which cars it has, it shows what that line usually runs.
  Tap a station for the next trains that leave it, and one of those to follow it. Where Amtrak stops too, its trains are in the same list.
  Denver says nothing of its cars, so its trains always show what the line usually runs. Denver and Pittsburgh tell times for about an hour ahead; a train whose end isn't known yet shows its line only.
  Pittsburgh is off until somebody reads and accepts its operator's terms in **Settings > Trains > Pittsburgh light rail**: only then may a frame have its data. The frame gets it from there by itself, which takes a few minutes, and **Remove** deletes it again.
- **Watched stations.** **Watch** on the card of any station, or **Settings > Trains > Add a station**, up to 4. They are in the list at the top right, below the watched trains, with how many trains are there or on their way; tap one for its card. The map rests there when nothing else goes on, as at a watched port. When a train arrives or leaves, a chime plays
  (**Station chimes**, on, but only while **Settings > Frame > Sounds** is on too), and for Amtrak, Brightline and VIA Rail a message shows (**Notify on the map**, on). Subways, light rail and a city's commuter trains come every few minutes, so their
  messages are a switch of their own, **Notify about city trains**, which is off. Only what was reported counts. Amtrak's news can be 5 minutes old, a city's up to a minute.
- **Interstates and major roads.** Off until switched on in **Settings > Roads**. Interstates are pale yellow lines from zoom 5 on, other freeways and US highways thinner ones from closer up, below everything that moves.
  United States only, and no traffic. They come with the app, so nothing is asked for.
- **Search.** The magnifying glass beside the settings button finds flights, tail numbers, cruise ships, ports, trains, stations, spacecraft and launches. While somebody types,
  ships and ports whose names fit are offered with what they are and where the ship is: a part of the name is enough, other spellings work (ST THOMAS, CHARLOTTE AMALIE), and with a small mistake it
  asks what was meant. Tap one to go there, as with a tap on the map: a port, or a ship in port, with all the ships around it. A ship nobody has heard yet is asked for first, and the map goes there if it is heard within two minutes.
  The names are the frame's own, so nothing is asked for while typing. With aircraft, cruise ships, launches or space stations switched off it offers to switch them on.
  Space stations, Hubble and spacecraft are found by name (ISS, CREW DRAGON, SOYUZ): one that is docked opens its station. Upcoming launches are found by mission, rocket or maker (STARLINER, FALCON 9, SPACEX) and open their pad; LAUNCHES opens the whole list.
  A flight number is typed as AA123 or Delta 456. For it, or a tail number, the search looks online. It shows the airline, the route when that is known, and whether it is in the air. **Watch this flight**
  follows it at once, or on the day you pick: the map looks for it that day and follows once it takes off. Up to 4 flights
  can wait at the top of the list, ahead of the watched tails and however far from home. Each leaves the list
  two minutes after it lands, or when FreeFlightMap knows of the landing if nobody heard it here; else the day after. For a flight sold by one airline and flown by
  another, like AA6780 on a British Airways plane, **Operated by another airline?** asks for that airline and the two airports
  ("British Airways JFK LHR") and lists its planes in the air on that route with their landing times, to pick from. No free source
  says who flies such a number, so this works only while the plane is in the air. An aircraft chosen here that is in the air is followed at once, whatever is followed then and also
  with **Follow automatically** off or beyond **Only near home**. The list also says when the number of a waiting
  flight last left, or usually leaves once two days agree, and in the air when it should land. The departure is left out when the number left at quite another
  time on another day or flies several ways a day. In a sample of 14 flights, yesterday's time was within half an hour for 7. Limits: there is no timetable behind it, so it can't tell of a cancellation or today's departure
  time; and many flights within Europe use another number on the radio, so only their tail number works.
- **No signal.** Receivers lose aircraft in flight, over mountains and oceans above all. When adsb.fi loses one that is followed or
  watched, adsb.lol is asked for it too. When neither hears it for a minute, it goes on along its way at its last speed, see-through, with a dashed line behind it
  and the word **Estimated**, and glides to its real place once it is heard again. It flies the way a flight between the same two airports took before, when the frame has followed one or
  has it in the flight log of a watched tail; else it bends towards where it is going, and lines up with the runway the wind there favors. Half of the time
  that is within 4 km after 5 minutes, 13 after 20 and 50 after an hour of cruising, and within 18 after 20 minutes when it is close to landing. The ways of up to 40 pairs of airports are kept, about 30 KB.
  It ends 5 minutes after it should have landed; where nobody knows where it is going, after 20 minutes, or 6 when it was below 18,000 feet. After 6 minutes another
  watched aircraft that is heard takes the map, unless this one was picked by hand. An estimate never counts as a landing.
- **Last landing.** Watched tails that aren't flying show where and when they last landed, up to four in the list on the map and all of
  them in Settings. It comes from the frame when it saw the landing, else from FreeFlightMap, which only goes back two days
  and misses some: then it says when the aircraft was last heard. **Near KSSI** means that nobody heard the landing: it was on its way down to there when its signal was lost. What is known is kept until the next flight.
- **Names.** Tap a watched tail or flight in **Settings > Aircraft** to give it a name, like Dad's plane. The list, the card, the map
  and the messages use it, with the tail number beside it on the card.
- **Flight log.** The last 3 days of the watched tails, up to 7 flights on the card: airports, time and how long. **Flights** on a watched aircraft's
  card opens it, or a tap on one in the list that isn't flying. The map shows the paths: the picked one in the colors of its altitude,
  a straight thin line where only the airports are known. The sources go back a day or two and miss some, so the first days can have gaps.
- **Go-arounds.** When a followed or watched aircraft comes down to a runway and climbs away again without landing, a message says so, about 40 seconds after its lowest point. Its card says where and when, a ring marks the spot on
  its path, and the flight log keeps it with the time, also when it lands later. It counts further ones on the same flight; after three there are no more messages, as that is training. Worked out from the path alone, with heights above the
  field. It has to have been lined up, under 1,300 feet, and climb at least 400 feet over or along the runway. Helicopters, and touching down and taking off again, don't count. Small aircraft that don't say when they are on the ground can still be taken wrongly now and then.
- <a name="emergencies"></a>**Emergencies.** The frame asks for aircraft anywhere in the world that send an emergency code: every 2 minutes for 7700, the general one, and every 6 for
  7600 (radio failure) and 7500 (hijacking). Codes are sometimes set by mistake, so only one named in two answers in a row counts, and none on the ground. A 7700 over the US
  takes the map until the aircraft has landed, or has flown on for 10 minutes with an ordinary code: then it was a mistake or is over. Losing its signal doesn't count as that. It takes it from a cruise ship or a port too, unless that was picked after the emergency was known. An aircraft picked by hand, a launch, Santa and what is on the list go first; then, and for a 7700 elsewhere and the other two codes,
  a line at the top tells of it, and a tap goes there. Those of the other two codes come at most three in an hour. **Stop following** leaves an aircraft alone for 12 hours. With **Follow automatically** off there is only the line, and **Only near home** counts here too.
  The card says what is known. The red line has what the aircraft reports and for how long: some send a status beside the code, such as medical or low fuel, but nearly all only say "general",
  and then it says **reason not known**. The line **On the map** is what the frame sees in its path: a fast descent (4,000 ft a minute or more), circling, turning back, a new course, coming in to land, or where it landed and how long after the code.
  Nothing guesses at a reason, and no news is looked up.
  Nothing of this wakes the night clock. **Settings > Map > Emergencies** turns it off. Type EMERGENCY in the search to try it: the map follows the nearest aircraft for 5 minutes as if it had one, marked as practice. Not during a launch or a real emergency.
- **Rare aircraft.** A line at the top points out one that is really worth a look, such as a Dreamlifter, a B-29 or an airship, when it is on the map or
  within 80 km of its middle. Each comes once a day, at most three in an hour, and a tap on the line follows it. The list, chosen by hand, is
  `assets/rare.txt`: types, single tails and a few paints. **Settings > Map > Rare aircraft** turns it off.
- **World tour.** Off until **Settings > Map > World tour** is on. While there is nothing to follow and nobody has touched the screen for 3 minutes, the map goes to a cool aircraft
  somewhere in the world, stays 15 minutes and goes on to another: the rare ones above, special paints and the types in `assets/tour.txt`, such as the A380 or a C-17. It likes best what is just happening: one of those that is
  about to land or to take off and, with cruise ships switched on, a ship that comes in, leaves or crosses a canal. Then the map stays until it is down or at its pier, up to 25 minutes. To take off means that it taxies after it has stood for 20 minutes or more; if it is still on the ground after 10 minutes, the tour goes on. Other ships are stops where there is something to see, such as fjords or
  islands (the list is in `Tour.java`), hardly ever on the open sea, and never while they only lie in port. Two stops of the same group don't follow each other while there is something else; a common airliner in special paint comes less often than a rare type.
  It goes on early when the aircraft has landed or its signal is lost. It doesn't come back to the same one, a rare type or a special paint within a day, nor to another of a type like the A380 within hours, also after a restart. The choice is by chance, so two frames seldom show the same. Everything else goes first: aircraft
  on the list that take off (as **Follow automatically** and **Only near home** say), launches, emergencies in the US, Santa and what is picked by hand. An aircraft or ship of the tour stays once somebody asks for it or puts the aircraft on the list, and aircraft on the list are never stops. **Follow** on its card does that as well.
  The globe at the top of the map starts it at once,
  also with the setting off and while aircraft on the list are up: those don't interrupt it, but one that takes off after that does, and then the tour goes on. A second tap ends it and goes home for at least 3 minutes. Anything
  picked by hand ends it too: an aircraft (also the one the tour is at), a ship, an airport, or an aircraft on an airport's card. With the setting on, the tour comes back once that is over. With the screen dimmed at night it rests once nobody has touched it for half an hour, and nothing of it wakes the night clock. **Next**, beside the globe, goes to another stop at once.
  The clock that runs back, beside them once there is a stop, opens the list of the last 24 hours, also after a restart: what was to see, when, and what each one does now, such as when it should land. A tap goes there and shows its card with **Follow** and **Watch this tail**, which ends the tour like any other pick. Where
  they are is only asked for while the list is open, in one request a minute for all aircraft in it.
  The next stop is chosen once, 3 minutes ahead, and the map there is loaded; a minute before, one request makes sure that the aircraft still flies, and its path is loaded. adsb.lol is asked at most once an hour who flies those types, and adsb.fi then
  where they are. Within that hour, up to 200 of those that were found, also those on the ground, are asked about again in one request for each stop, which tells who is about to land or to take off.
- **Santa.** On Christmas Eve he is at the top of the list and the map follows him: from 4 AM Eastern time on the 24th until he is back at the North Pole on the
  25th, he reaches each place just after midnight there, the home of the frame too. Pick another aircraft to follow that instead, until it lands;
  **Stop following** leaves him alone for the night, and a tap on his line in the list goes back to him. The way is worked out on the frame, without a connection.
  The ✕ on that line takes him off the list and the map until next year.
  To try it on another day, type SANTA in the search: a practice flight comes by in 5 minutes and ends after 15, or with the ✕. On Christmas Eve that brings him back.
- **Rocket launches.** Five minutes before a launch in the US the map goes to the launch pad, with a countdown and the rocket on its pad in the picture of the card.
  It then shows the way up on the map and the flight in the picture, until the rocket is in orbit and its boosters have landed, and goes back to the next aircraft or home.
  An aircraft picked by hand stays; then a line at the top tells of the launch, and a tap on it or on the rocket's line in the list goes there. Launches abroad are drawn on the map but never move it.
  The rocket only leaves the pad once the launch list says it has, a minute or so after it did; the picture then catches up. Holds and new times show too.
  Way, height and speed are estimates from the planned times: nobody publishes live positions of rockets. Nothing of this wakes the night clock.
  **Settings > Space** lists the next 15 launches worldwide: rocket, mission, place, date and a running countdown, or a word that the time isn't set or the launch is on hold.
  A tap on one shows its pad and estimated way on the map and the rocket on its card, until something else takes the map or for 20 minutes. The list is kept for when there is no internet.
  Crews coming home to the US are shown the same way, from 20 minutes before the landing. Type LAUNCH or LANDING in the search to try them, or BOOSTBACK, FALCON HEAVY, STARSHIP or NEW GLENN for other ways boosters come back.
- **In orbit.** The Space Station, Tiangong, Hubble and crew and cargo ships on their way are on the map where they are now, worked out on the frame from orbits it gets once a day.
  They never move the map: tap one or type ISS, TIANGONG or HUBBLE in the search to follow it. Its card says when it can next be seen from home, and a line at the top says so a few minutes before.
  **Settings > Space** has a switch for launches and one for orbits.
- **Cruise ships.** Off until **Settings > Ships > Cruise ships** is on; then the ships and their ports are on the map, and nothing about ships is asked for while it is off.
  Every ship of Carnival, MSC, Norwegian, Royal Caribbean, Virgin and some twenty more lines has its own drawing, from the side and from above; any other passenger ship can be added by name there and gets a plain one.
  Seen from far away the ships in a port are over its anchor, and a tap there opens the port. Close up they lie at their piers in their real size:
  where they reported from, or, if nobody hears them, at the terminal their line usually takes there. In a port the map can go closer than elsewhere.
  Behind a ship the map is about 430 miles wide on the open sea and closes in bit by bit: so that the nearest land is in view (down to about 45 miles), about 11 miles near a port, and up to 2 in its channel.
  Near land a slow ship is shown from closer than a fast one. A zoom set by hand stays until nobody has touched the screen for three minutes.
  Tap a ship for its card: where from, where to and when, speed, and a picture of it with waves as high as they are at that spot, or tied up at its pier. In port, and from about 7 miles before it until 9 miles after it, the port is behind the ship. Ports without a drawing of their own get the landscape that aircraft have there. Rain, snow, fog, clouds and thunderstorms are the real ones there.
  In the Panama Canal the picture shows the locks filling and emptying, in Alaska ice breaking off a glacier, and there are more such places, from Norway's fjords to Antarctica. Tap a port for the ships in it and on their way to it; the map goes as close as it can with all of them in view.
  A light blue line shows where the tapped ship has been in the last 10 days, brighter since its last port. It is dashed where nobody heard the ship for hours, because that part is only estimated. This is asked for once a ship is tapped, one or two short questions, and kept on the frame for the last 12 ships.
  *From* is the last port the ship was seen lying in, or the last one in the port calendars. When it was silent for so long that it may have called somewhere unseen, the card has no such line.
  A ship that nobody has heard for three days, and that can't be placed any more, isn't left standing somewhere: it joins the other lost ships at a party in the middle of nowhere, at 0, 0, and its card says *Lost*. It is back in its real place as soon as somebody hears it.
  Where there is no pier, as at Grand Cayman, ships lie at anchor off the shore, bow into the wind, and small boats go between them and the port.
  Receivers hear ships only near a coast. Far from it many can be placed by the weather reports they send to NOAA, about once an hour and up to 10 km off: many ships of Royal Caribbean, Celebrity, Disney and Holland America,
  some of Carnival and MSC, few of Norwegian and Princess. The later of the two counts; places no ship could have reached are left out, and a berth stays exact while weather reports only confirm it.
  In between, the frame moves a ship on at its speed and along the sea way to the port it named, so that it gets there when it said, and then shows it in that port until it is heard again or half a day has passed.
  At a port it takes the usual track through the channel to the berth its line normally has, slowly, and the same way out again. One that names no port keeps its course and speed for 3 hours, but stops before land.
  When a real position comes, the ship sails over to it calmly and over water, or fades over when it is very far away.
  Such a place says *Estimated*, and the ship is fainter on the map. After that its card says where it was due, and a ship nobody has heard for days leaves the map until it is heard again.
  Up to 6 ships can be watched: they are in the list at the top right. Ships never take the map from an aircraft you watch or from a launch:
  one that takes off gets the map at once, and one that is already flying when you tap a ship or port gets it back after 5 minutes without a touch. Without either, the map goes home after 3 hours with a ship and 20 minutes with a port, unless it is a [watched one](#where-the-map-stays).
  **Watch** on a port's card, or **Settings > Ships > Add a port**, puts up to 4 ports in the list at the top right, with how many ships are in port. The map says when a ship has just come in or left, as far as it was heard,
  and when one is due by the port's own calendar, each once and at most every 45 seconds, several at one port together. What happened while the frame was off isn't told later. This can be turned off there too.
- **Sounds.** Off until **Settings > Frame > Sounds** is on. The bing bong heard on board when an aircraft that is watched or followed takes off or lands, and a ship's horn when a
  watched or followed cruise ship leaves port or comes in. The bing bong is also for trains at a watched station, unless **Settings > Trains > Station chimes** is off. They go by what was really heard: an aircraft that only turns up low and climbing has just taken off, but one that is first heard high up, or a ship whose
  report comes half an hour late or whose place is only estimated, makes no sound. For a launch the map follows, a made-up voice counts down and says what happens: a hold, a new time, a launch that is put off, the liftoff
  with the sound of the engines, the stages, the landing, the orbit, or that it went wrong. A real liftoff is only known a minute or so later. Until then the voice says that it waits, and after it the stages and landing go by the plan, so it says *expected* or *should*
  unless the launch list knows better. The volume is the frame's own, as many frames have no buttons for it, and three buttons there play the sounds. In the night hours, unless both **Dim at night** and **Night clock** are off, and while another app
  is in front there is none. The loudspeaker on a launch's card turns the sound on or off for that launch alone: in the night hours, or while sounds are switched off, it is off until it is tapped. A launch with the sound turned on that way keeps the night clock away until it is over. Stops of the world tour have none either. Type LAUNCH in the search to hear a launch, or LAUNCH HOLD or LAUNCH FAILURE for one with trouble.
- **Airports.** Marked on the map, more of them as you zoom in, down to small airfields. Tap one for a card of what is
  [landing and what just left](#arrivals-and-departures); tap a flight on the card to see that aircraft. **Watch** up to
  4, and they are listed at the top right and announced on the map when a plane is landing or has just left. At a busy
  airport announcements come at most every 45 seconds, grouped, and wait while another message is up. They can be turned off in Settings.
  The card also has the weather there: temperature, rain or fog, wind and clouds, from the airport's own report. Small fields often have none.
- <a id="where-the-map-stays"></a>**Where the map stays.** A watched airport or port keeps the map until you close its card or stop watching it: tap it in the list, press **Watch** on its card, find it with the search or add it in Settings. With several, the last one chosen has it.
  What moves goes first: aircraft on the list that take off, launches, Santa, emergencies and whatever is picked by hand. When that is over, the map comes back, also after a restart. An aircraft that was already flying when the place was picked
  gets the map after 5 minutes without a touch. Messages never move the map, and the world tour doesn't start by itself meanwhile, but its button works, and the map comes back when the tour is ended.
  Taken off the list, a place stays on the map for another two minutes without a touch.
- **At night.** The frame has no light sensor, so it goes by the sun and the clock. Around sunset at its location the screen fades to a fifth
  less bright, as the eye sees it, over about an hour, and back around sunrise. In the night hours (10 PM to 7 AM at first) it is very dim; that fades in over the half hour
  before them and out over the half hour after. Only the backlight is turned down; the map's colors stay as they are, so on a very dim screen the sunny side of the earth looks like night too.
  **Settings > Frame > Night brightness** says how dim, and the screen shows it while the slider is moved. In the settings it is always as bright as by day, so that they can be read. **Dim at night** turns the dimming off.
  **Night clock**, a switch of its own, shows only a clock in the night hours, half as bright as the map would be, or at the brightness of the day when nothing is dimmed.
  A tap on the clock brings the map back until it hasn't been touched for 5 minutes. In the night hours a map
  that nobody touches and that follows nothing asks for positions every 20 seconds instead of 8 and is drawn less often. Behind the clock nothing is
  asked of the aircraft, map or weather services, so nothing is followed either.
- **Look.** Panels are dark and let a little of the map through. Highlights take the altitude color of the aircraft on
  the card, and are white without one.
- **Settings.** Seven pages: *Aircraft* (aircraft on or off, tails, automatic following, and the airports you watch with their announcements), *Ships* (cruise ships on or off, the ships and ports you watch, and messages about ports), *Trains* (passenger trains on or off, and the trains you watch), *Roads* (interstates and major roads on or off), *Space* (rocket launches and space stations on or off, and the coming launches), *Map* (home, home view, night map, weather, clouds, world tour, rare aircraft, emergencies, units) and *Frame*
  (brightness by day and at night, the night clock, Wi-Fi, sounds, 12 or 24 hours, time zone, Alexa, Home Assistant, updates, wireless debugging, Android's own settings, resetting the frame; a floating **Map** button leads back from other apps). It has its own on-screen keyboard. It closes by itself after 3 minutes without a touch.
- **Wi-Fi.** The first screen and **Settings > Frame > Wi-Fi** list the networks around. Tap one and type its password; it says whether that was
  wrong, and whether there is internet. **Other network** takes the name of a hidden one, and a saved one can be forgotten. Android shows
  the list only to an app that may know the location: a frame set up with `setup.ps1` gives it that by itself, another one asks once. Networks
  that ask for a user name need Android's own settings, and those with only WPA3 don't work with Android 6.
- **Reset.** **Settings > Frame > Reset frame** clears the location, everything watched and all settings, and shows the first screen again.
  The version, the liveries and the saved map stay. On a frame set up with `setup.ps1` it can forget the Wi-Fi too, and then also deletes the saved map.
- **Time.** The time zone is that of the location, or one picked from a list, and holds for the whole frame, with 12 hours unless 24 is chosen.
  Every time names its zone. One of an airport, port or launch pad elsewhere is given by the clock there, with the frame's own beside or below it: *6:40 PM PST (9:40 PM EST)*,
  and the day where it is another one. When both clocks agree there is only one time. Zones whose letters mean something else to most people, as China's *CST* does, are written *GMT+8*.
  Far out at sea there is only the frame's time. Which zone a place is in comes with the app (`assets/zones.bin`), so nothing is asked for it. Because an old Android has old rules for when clocks change, it is checked once a day, and every hour while Android has it wrong.
- **Alexa.** Ask an Echo to follow a tail number, change the brightness, or say what's overhead. Off unless it is set up; see [alexa/README.md](alexa/README.md).
- **Home Assistant.** For homes that have it, the frame can be a device there. Off unless it is set up; see [Home Assistant](#home-assistant).
- **Updates.** New versions install by themselves overnight, and one that keeps crashing is undone. See [RELEASING.md](RELEASING.md).

## Build

Needs the Android SDK (build-tools 35.0.0, platform 35) and a JDK. No Gradle.

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1
python tools/check_api.py
```

The second command checks that nothing newer than Android 6 is called. Keep `debug.keystore`: an update only installs
over a copy signed with the same key. Without one the build makes a new key, and frames refuse an update that has it. `assets` has no folders: on Windows the build writes them so that Android can't open what is in them, and then stops.

On Linux, or in WSL, without anything but Java, Python and a few usual tools; it gets the SDK's parts itself:

```bash
bash tools/build.sh
bash tools/checks/run.sh
```

`tools/checks` tries out the rules on a computer: destinations, landings, searches, time zones, sunset, rockets and orbits, emergency codes, ships' schedules, sharing requests and more.
How to test the rest, on a simulated and on an emulated Android 6: [docs/testing.md](docs/testing.md). What the frame, the files and the services allow: [docs/limits.md](docs/limits.md).

## Install on a frame

1. In Frameo: **Settings > About > Beta Program**, and turn on **ADB access**.
2. Connect the frame with a **USB-A to USB-C data cable**. USB-C to USB-C often doesn't work on these frames.
3. Look before changing anything:

   ```powershell
   powershell -ExecutionPolicy Bypass -File install.ps1 -Check
   ```

4. Install:

   ```powershell
   powershell -ExecutionPolicy Bypass -File install.ps1
   ```

5. Restart the frame to check that the map opens by itself.

It installs the newest [published version](https://github.com/CasperClarke/FlightTrackerFrame/releases), after checking that it is signed with the right key; `-LocalApp` installs the one
`build.ps1` made instead. `adb` is found in the Android SDK, in `C:\adb` or on the path.

`-Watch`, `-Airports` and `-HomePlace` fill in the settings from the computer. If the frame's own app comes back on top after a
restart, use `-MakeHome`. `-Undo` removes the app and switches Frameo back on. Apart from that the installer never changes Frameo.

### A whole new frame (DPF102, Android 6.0.1)

`setup.ps1` does everything in one go: the app, Frameo and the maker's test programs off, Flight Frame as the home app, the
startup pictures, a restart, and a check of each step. It needs this folder, the internet, and `adb` in the Android SDK,
in `C:\adb` or on the path.

1. On the frame, join Wi-Fi. Then **Settings > About > Beta Program**, and turn on **ADB access**.
2. Connect it with a **USB-A to USB-C data cable**, and accept the message on its screen, if there is one.
3. Run this. It asks once before it changes anything, and takes about 4 minutes:

   ```powershell
   powershell -ExecutionPolicy Bypass -File setup.ps1
   ```

4. It worked when the last lines say **Done.** in green and the frame shows the map. A step that failed says **FAILED** in red; it is safe to run it again.
5. For the next frame, unplug this one and start again at 1.

`-Check` only looks at the frame. Newer liveries arrive within about half an hour, and new versions overnight. Frames of this model can all have the same
serial number, so connect one at a time. It says so if two have the same Wi-Fi address, because they can't both stay on one Wi-Fi.

It installs the latest release from GitHub, so nothing has to be built first, and only installs an app signed with the right key. `-LocalApp` installs `build/flight-frame.apk` instead.

It also lets the app install its own updates (as Android's "device owner"), and removes a computer the maker left with debugging access to the frame.

It stops without changing anything on another model or a frame without root. `-HomePlace`, `-Watch` and `-Airports` work here too.
`-KeepFirstLogo` leaves the still logo from before Android starts. The maker's pictures are kept in `boot/saved/<serial>-<Wi-Fi address>`. `python tools/make_boot.py` draws the new ones.

To get Frameo back: `adb shell su 0 pm enable net.frameo.frame`. Whenever Frameo runs, it switches off SystemUI, and Android's own
brightness slider crashes without that; `adb shell su 0 pm enable com.android.systemui` repairs it once Frameo is off.

### Over Wi-Fi

**Wireless debugging** under **Settings > Frame** lets a computer connect without the cable, for an hour or until a restart. The page shows the address:

```powershell
adb connect 192.168.1.20:5555
```

Only computers the frame has approved get in; a new one has to be accepted on its screen. The connection isn't encrypted, so use it on a network you trust.

### Older Android

**Android 6** needs three things the app brings itself: current root certificates (`assets/roots.pem`), TLS 1.3 for the satellite photos
(`libs/`, [Conscrypt](https://github.com/google/conscrypt) 2.10.0, Apache 2; `Modern.java` keeps it switched on), and a class that library expects
(`src/javax`).

It also works around two of its habits. While connected, it looks for a better Wi-Fi access point every 20 seconds, which on this frame's Wi-Fi chip held up everything else for 1 to 3 seconds each time; `Wifi.java` turns
that off. And it gives pictures 24 MB on the graphics chip, too little at dusk, when the map is drawn from both its day and night pictures; `App.java` asks for 56.

Since 1.16 the graphics chip draws the map by itself. If the app crashes twice within a day over that, it draws the map the way it did before for a day, and then tries the chip again; a new version tries at once.
`adb shell setprop debug.flightframe.gpu -1` and starting the app again turns the chip off until the frame restarts.

## Home Assistant

Optional. A frame without it works just the same, and nothing of this runs. With it, the frame shows up in Home Assistant by itself, through its
[MQTT integration](https://www.home-assistant.io/integrations/mqtt/) and a broker such as Mosquitto. Nothing has to be installed in Home Assistant for the frame.

1. In Home Assistant, set up the MQTT integration and its broker, and make a user for the frames.
2. On the frame, **Settings > Frame > Home Assistant**: type the broker's address (numbers, like 192.168.1.20; the port only when it isn't 1883), the user name and the password.
3. With more than one frame, give each its own **Frame name** there.

| In Home Assistant | What |
|---|---|
| Brightness | by day, 0 to 100%. The frame still dims itself at night |
| Weather, Follow automatically, Night map, Airport news | switches, as in Settings |
| At night | Normal, Dim, or Clock, which dims too. How dim, and a clock without dimming, is set on the frame |
| Home view | a button that stops following and goes home |
| Follow | text: a tail or flight number, or the name of a watched aircraft. The map goes there if it is in the air; it isn't added to the list. Empty goes home |
| Follow ... | a button for each watched tail and flight |
| Following, Closest aircraft | with type, altitude, speed and distance as attributes. The closest is only known while the map is at home, so not during a world tour |
| Watched in the air | the names of the watched aircraft that are flying, or Nobody. For automations, like a light when Dad's plane takes off |
| Answer | what came of the last thing to follow, for reading out |

**Follow** also takes numbers as they are said, "November five six five Alpha Bravo", so an automation can listen for them:

```yaml
triggers:
  - trigger: conversation
    command: "follow {plane} on the frame"
actions:
  - action: text.set_value
    target:
      entity_id: text.flight_frame_follow
    data:
      value: "{{ trigger.slots.plane }}"
  - delay: 8
  - set_conversation_response: "{{ states('sensor.flight_frame_answer') }}"
```

The connection isn't encrypted, so use it only within your own network. The broker gets what the table shows, not the location of the home.
Switching **Connect** off, or **Reset frame**, takes the device out of Home Assistant. When the frame is only off, it shows there as unavailable.

## Data

| What | Source | Terms |
|---|---|---|
| Aircraft | [adsb.fi](https://adsb.fi) | personal, non-commercial; one request a second per internet connection, shared by all frames in the house, any Flight Dial and the Fireplace Pi. See [Several frames in one house](#several-frames-in-one-house) |
| Aircraft worldwide, for wide views | [OpenSky Network](https://opensky-network.org) | research and non-commercial; 400 credits a day without an account, 4 per request. Asked every 2 to 15 minutes, only while a wide view is open; aircraft are moved along their course in between |
| Aircraft, when adsb.fi refuses or takes more than a few seconds, and outside the lower 48 states as well as adsb.fi | [adsb.lol](https://adsb.lol) | ODbL; 500 requests a day. As well as adsb.fi: once a minute, after 10 minutes where it had nothing to add, and not once 200 requests are left |
| US ZIP codes, when setting home | [Zippopotam.us](https://api.zippopotam.us) | only the ZIP is sent |
| Airline names, whose paint a regional jet wears, flight and tail numbers that are looked up | [adsbdb](https://www.adsbdb.com) | |
| Routes by flight number | [adsb.lol](https://github.com/adsblol/vrs-standing-data) | Checked before use, see below. With an airport watched or open, or a search by airline and route, the whole list (4.5 MB) is fetched, at most once a week |
| Where flight numbers went and watched tails and flights landed in the last two days, and delays at US airports | [FreeFlightMap](https://freeflightmap.com/api) | non-commercial, credit shown on the map; no key. 6 requests a minute per internet connection. Asked once for the aircraft on the card, about delays every 10 minutes at most, and about each watched tail that isn't flying every 30 minutes |
| Paths of watched tails on the last days | [adsb.fi](https://globe.adsb.fi) | personal, non-commercial; one small file per tail and finished day, asked for once, at most one a minute. Not a documented service: when it refuses, the log leaves it alone for a day and has fewer paths |
| Weather at airports | [Aviation Weather Center](https://aviationweather.gov/data/api/) of the US weather service, else FreeFlightMap | public domain; no key. Asked for the airport on the card, every 15 minutes at most, for the air pressure near a followed or watched aircraft that is low where no other tells it, and with its runways for the one a quiet aircraft is about to land at |
| Rocket launches and crews' landings | [Launch Library 2](https://thespacedevs.com/llapi) by The Space Devs | credit shown on the map; no key. 15 requests an hour per internet connection. Asked every 6 hours or so, 3 times around a US launch that goes as planned, every hour for 8 hours after one that didn't leave as planned, and never more than 7 times an hour. If several frames use up the 15, the rocket waits on its pad for the word and then catches up |
| Engines and voice of a launch, in the app | [NASA](https://images.nasa.gov): the engines of Artemis I. [Kokoro](https://huggingface.co/hexgrad/Kokoro-82M): the voice, which is no real person's | NASA's recordings are free to use, Kokoro has the Apache 2.0 license. `tools/sounds` makes them, and the bing bong and the horn |
| Orbits of the stations, their ships and Hubble | [CelesTrak](https://celestrak.org) | credit shown on the map; no key. Asked once a day |
| Cruise ships | [Open Waters](https://openwaters.io) AIS, with stations of AISHub contributors | non-commercial, credit shown on the map; no key. Only with ships switched on: 10 ships a request and 4 requests a minute, so that several frames in one house stay under its limit of 20; all of them every 15 minutes, up to 40 on the map every 5, the one on the card every 3, and those you watch every 2 while they are in or near a port. A beta service: when it fails, the frame goes on from what it last heard |
| Cruise ships far from a coast, and in ports without a receiver | Ships' weather reports from the [Observing System Monitoring Center](https://osmc.noaa.gov/erddap/info/OSMC_flattened/index.html) of NOAA | public domain (CC0), credit shown on the map; no key. Only with ships switched on: one question for the whole fleet every 30 minutes, about 20 KB |
| Cruise ships' calls | the pilots' boards of Port Canaveral and [Miami](https://www.bbpilots.com/), [Cruise Port Live](https://cruiseportlive.com), Cozumel's port, [OnShore](https://www.onshoreday.com), [Schiffsradar24](https://schiffsradar24.de), Caribbean Shore Excursion Planner | no key; Cruise Port Live wants a visible link, shown on the map. Only with ships switched on. Boards every 20 to 60 minutes, the other sites at night, one page at a time. The drawings file also brings plans of [Crew Center](https://crew-center.com), which frames don't ask. What is known of their terms: [docs/drawings/ports.md](docs/drawings/ports.md) |
| Weather in the picture on the card of an aircraft, a ship or a train | [Open-Meteo](https://open-meteo.com) | non-commercial; no key. While the card is open every 30 minutes, or sooner when it has moved on; at most 20 questions an hour. Whether it rains or snows is taken from the radar below while the map shows it |
| Waves at the ship on the card | [Open-Meteo](https://open-meteo.com/en/docs/marine-weather-api) | non-commercial; no key. Once an hour |
| Passenger trains | [Amtraker](https://amtraker.com): Amtrak, VIA Rail Canada and Brightline | ODC-By, credit shown on the map; no key. Only with trains switched on: all of them every 4 minutes while one can be seen, else every 15, the one on the card once a minute |
| Denver's trains, and their lines and stations (`assets/denver.txt`) | [RTD](https://www.rtd-denver.com/open-records/open-spatial-information/gtfs) | RTD's license for open data: free to use, copy and pass on, no logos; credit shown on the map; no key. Only with city trains switched on and while the map shows them, or once a minute for a watched station: where they are every 30 seconds; times, for an open card, every 2 minutes |
| Pittsburgh's light rail, and its timetable | [Pittsburgh Regional Transit](https://www.rideprt.org/business-resources/) | [PRT's developer license](https://www.rideprt.org/policies/developer-license-agreement/): free, no logos, with the notice below, can be taken back, and **everybody who gets the data has to agree first**. So nothing of it is in this repository or in the app. Once somebody accepted the terms in the settings, their frame gets the timetable (20 MB, again every 30 days) and both files with the trains (every 30 seconds while they are on the map) directly from PRT; credit shown on the map; no key |
| Boston's trains, and their lines and stations (`assets/boston.txt`) | [MBTA](https://www.mbta.com/developers), provided by MassDOT | [MassDOT Developers License Agreement](https://www.mass.gov/files/documents/2017/10/27/develop_license_agree_0.pdf), credit shown on the map, no logos; no key. Only with city trains switched on and while the map shows them, or once a minute for a watched station: all of them every 30 seconds, what the card of a train or station shows once a minute |
| Interstates and major roads (`assets/roads.txt`) | [TIGER/Line 2025](https://www2.census.gov/geo/tiger/TIGER2025/), US Census Bureau | not copyrighted, but the Bureau has to be named as the source: credit shown on the map while there are roads on it; no key, nothing asked for by the frame |
| Railroad lines, in the livery file and `assets/rails.bin` | [North American Rail Network](https://catalog.data.gov/dataset/north-american-rail-network-lines1) of the US Department of Transportation | public domain |
| Rain and snow | [RainViewer](https://www.rainviewer.com/api.html) | personal use, credit shown on the map; no key. Asked every 5 minutes while weather is on, at most 90 requests a minute |
| Rain and snow, when RainViewer fails | [LibreWXR](https://github.com/JoshuaKimsey/LibreWXR) | credit shown on the map; a volunteer's public server |
| Clouds | LibreWXR, from the GMGSI satellite pictures of NOAA | the same, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). New once an hour |
| Time zones of places | [timezone-boundary-builder](https://github.com/evansiroky/timezone-boundary-builder), from OpenStreetMap (ODbL), and the [tz database](https://www.iana.org/time-zones) (public domain) | Bundled, with the changes of clocks to 2037. `tools/make_zones.py` makes a new file: do so when a country changes its clocks, or for new airports and ports close to a border |
| Airports | [OurAirports](https://ourairports.com/data/) | Bundled; `tools/make_airports.py` makes a new list |
| Imagery, closer in | [Sentinel-2 cloudless 2020](https://s2maps.eu) by EOX | non-commercial, credit shown on the map |
| Imagery, closest in, in the United States | [USGS The National Map](https://basemap.nationalmap.gov/arcgis/rest/services/USGSImageryOnly/MapServer) | public domain, credit shown on the map; no key. Only from zoom 13.75; when it doesn't answer it is left alone for a minute |
| Imagery, zoomed far out | NASA Blue Marble (GIBS) | public domain |
| City lights | NASA Black Marble 2016 (GIBS) | public domain |
| Names, borders, runways | [OpenFreeMap](https://openfreemap.org), OpenStreetMap | credit shown on the map |
| Country names and borders on the globe | [Natural Earth](https://www.naturalearthdata.com) | public domain |
| Kinds of land behind aircraft on their cards (`assets/lands.bin`) | [Natural Earth](https://www.naturalearthdata.com): land, lakes, cities, glaciers and land cover; heights from [Terrain Tiles](https://registry.opendata.aws/terrain-tiles/) on AWS, by Mapzen | public domain; the heights' [sources](https://github.com/tilezen/joerd/blob/master/docs/attribution.md) are named there. Bundled |
| Coasts and canals for the ways of ships (`assets/coast.bin`, `assets/lanes.txt`), and berths and channels of ports in the livery file | © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, by way of [Overture Maps](https://docs.overturemaps.org/attribution/) | [ODbL](https://opendatacommons.org/licenses/odbl/1-0/), credit shown on the map: `assets/coast-LICENSE.txt` |
| Place search | Open-Meteo, freeairportdb | |
| Time zone | [Open-Meteo](https://open-meteo.com) | non-commercial; no key. Asked when the location changes and once a day, with the location to within about a kilometer |
| Updates | GitHub releases | asked once a night |
| Font | [Figtree](https://github.com/erikdkennedy/figtree) | OFL, `assets/Figtree-LICENSE.txt` |
| Aircraft shapes | adsb.fi / [tar1090](https://github.com/wiedehopf/tar1090) | GPL |

For Pittsburgh: Reproduced with permission granted by Pittsburgh Regional Transit (PRT). The information has been provided by means of a nonexclusive, limited, and revocable license granted by PRT. PRT does not guarantee the accuracy, adequacy, completeness, or usefulness of any information. PRT provides this information "as is" without warranty of any kind, express or implied, including, but not limited to, warranties of merchantability or fitness for a particular purpose and assumes no responsibility for anyone's use of the information.

Imagery is saved on the frame (up to 1.5 GB, while 2 GB stay free), so places seen before load without a connection. The area on screen is
sent to the aircraft, map and weather services in order to fetch it; watched tail numbers, watched flights and the places of watched airports are sent to adsb.fi or adsb.lol, the place of the aircraft or ship on the card to Open-Meteo (for the weather to within about a kilometer), the airport where a flight looked up by airline and route lands also to Open-Meteo (for its local time), watched tail numbers also to FreeFlightMap, the code of an airport whose card is open to the Aviation Weather Center or FreeFlightMap, flight and tail numbers
you look up to those and adsbdb, and
the flight number of the aircraft on the card to adsbdb, adsb.lol and FreeFlightMap, and for some airlines its tail number to adsbdb.

### Several frames in one house

The services count requests per internet connection, so all frames in a house share one allowance, and none can see the others. They
don't talk to each other. Instead, each

- asks about all watched tails in one request, and about a followed aircraft only when it isn't in the answer about the view;
  the watched tails are left out while that answer has them all;
- has one answer do for several things: every other question about the view takes watched airports near it along, airports of one city share a question,
  and a followed aircraft that has gone quiet is asked about with the watched ones;
- asks about a view of 250 nautical miles or more every 16 seconds, about the circles of a wide view once a minute, and every 3 minutes where there was no
  aircraft. While somebody moves the map quickly, each new place is asked about at once, but after a few of them at most every 4 seconds;
- asks again 1 to 4 seconds after adsb.fi refuses, at a random moment, and waits longer each time it refuses again;
- asks less often while others are busy, down to every 28 seconds or so for the view, and returns to every 8 once it goes well;
- lets its questions take turns, the one furthest behind first, so that a refused one doesn't hold up the others;
- goes to adsb.lol, with its 500 requests a day for the whole house, only when adsb.fi doesn't work, or for a question that has gone without an
  answer for 50 seconds (the view), 60 (a followed aircraft) or 100 (watched ones). Aircraft leave the map after 75, and a watched one counts as gone after 120.

A frame takes adsb.fi 11 requests a minute with watched tails, with or without an airport nearby, and about 22 while the map is moved all over the place, so about five fit at full speed if it counts over a minute. It doesn't say how
strictly it counts. More frames get slower news, and aircraft move along their course in between.

## From and to

No free source says where a flight is really going, and tables that go by flight number are wrong about a third of the
time. So the card shows only what holds up, and leaves the rest blank:

- **Left** is where the aircraft's own path left the ground.
- **To** is where the same flight number went from this airport in the last two days. When that isn't known, or it went to several,
  it comes from the route table, but only when the table also has the airport the aircraft really left from.
  When nobody heard the takeoff, the aircraft has to be above 10,000 feet, close to the way there and pointed along it. Once told, both stay in turns and in the descent.
  It goes away if the aircraft strays from the way there. Allegiant is left out, because its listings failed this too often.
- **Landing at** is worked out from height, descent and direction, once one airport is clearly the answer.
- **Landed at** is the airport it is on the ground at.

Checked in December 2026 on 389 airline flights: halfway there, "To" was shown for 254 and was the wrong airport
for 2. "Landing at" named a neighboring airport at first for about 1 in 100. Private aircraft have no listed route, so
they get no "To". That was with the route table alone.

On 73 flights that had landed (29 December 2026, 47 in the US), knowing only the airport each had left, the table named the right destination for 59
and a wrong one for 1. With FreeFlightMap asked first it was 66 and 0; the other 7 stayed blank.

The harder case is when nobody heard the takeoff. Of 135 such flights the same day, with the table alone, 3 went somewhere else than the card
would have said. One of those was diverted.

### Expected landing, diversions

The line below the route is the frame's own estimate, not the airline's word. No source that is free and needs no key has today's timetable.

- **Expected** comes from the distance left and the speed, with some time added for lining up to land. On 109
  flights (29 December 2026, most in the US), 20 to 117 minutes before landing, it was 4 minutes off on average, and within 10 for 101.
- It doesn't say how late a flight is. Measured against the last time the number flew, 23 of 66 flights came out 15 minutes or more late, and
  FreeFlightMap called none of those that late.
- **Off the usual way** and **This flight usually goes to** are the signs of a diversion: the aircraft has left the way to where its number
  goes, or is landing somewhere else. It isn't called a diversion, because the number may simply have a new route.
- For US airports, what holds up arrivals there is shown after the expected time.

## Arrivals and departures

An airport's card is not its timetable. It lists aircraft within 115 miles that behave as if they are landing there or
have just left, so delays and cancellations take care of themselves, and flights still far away are missing.

- **Landing now** and **Just left** come from height, climb and direction.
- **On the way** (a distance) needs the route table to list the flight there, and the aircraft to be coming down towards it.
- **From** and **to** come from the route table. Without a listing the aircraft type is shown instead.
- **Landed** can be a guess: many receivers lose aircraft in the last few hundred feet.

Checked in December 2026 against 445 recorded flights: 400 of 419 landings and 252 of 270 departures were caught, landings
usually about 23 minutes ahead. A flight was first put at the wrong airport in 8 of 300 cases on the way in, 22 of 423
landing and 11 of 263 leaving, mostly at a field right beside the real one. The listed origin was right for 192 of 195, and
the listed destination for 191 of 197.

## Files

| File | What |
|---|---|
| `MapView.java` | camera, touch, and everything drawn on screen |
| `Tracker.java` | the aircraft list, and when to follow a watched tail |
| `Feed.java`, `Net.java`, `Batch.java`, `Question.java` | requests for aircraft, sharing them with other frames in the house, and the switch to the backup source |
| `Keep.java` | which aircraft are worth keeping: those on the map or near its edge, at a watched airport, or chosen |
| `FlightSearch.java`, `Trip.java` | looking up a flight or tail number, and a flight watched on one day |
| `Named.java` | finding a cruise ship, a port, a spacecraft or a launch by a part of its name, with other spellings and small mistakes |
| `Tiles.java`, `Mvt.java` | imagery, names and runways; day and night mixed at dusk; memory and disk cache |
| `Board.java`, `Routes.java` | arrivals and departures at one airport, and the route list |
| `Airports.java`, `Route.java` | the airport list, and where one aircraft came from, is going, and when it should be there |
| `Flights.java`, `History.java` | where a flight number went lately, and airport delays |
| `Landings.java`, `FlightLog.java` | where watched tails last landed, and their flights of the last 3 days |
| `GoArounds.java` | finding go-arounds in a path |
| `Report.java`, `Reports.java` | the weather at an airport |
| `Rare.java`, `assets/rare.txt` | aircraft worth pointing out |
| `Tour.java`, `assets/tour.txt` | where the world tour goes |
| `Recall.java` | the tour's stops of the last day |
| `Pressure.java` | heights by the real air pressure |
| `Touchdown.java` | the last seconds of a landing, between two reports |
| `Onward.java`, `Runways.java` | where an aircraft that has gone quiet should be by now |
| `Stage.java`, `Lights.java` | landing gear and lights, and when they are out or on |
| `Distress.java`, `Trouble.java` | aircraft with an emergency code, and what the card says of it |
| `NightClock.java` | the dim clock |
| `Sounds.java`, `Moves.java`, `Announcer.java` | The sounds, what an aircraft or ship has just done, and what the voice says about a launch. `tools/sounds` makes them |
| `Santa.java`, `Sleigh.java` | Santa's way around the world, and his sleigh |
| `Space.java`, `Launches.java`, `LaunchReader.java` | launches, crews' landings and orbits on the map; when they are asked for, and reading the answers |
| `Launch.java`, `Homecoming.java`, `Orbit.java` | the way of a rocket and its boosters, of a crew coming home, and of what is in orbit (SGP4) |
| `Rocket.java`, `RocketArt.java`, `Scene.java` | kinds of rockets, how they and their pads are drawn, and the moving picture on the card. The rockets are in the livery file too: `tools/liveries/rockets.py` and `rocketart.py`, see [LIVERIES.md](LIVERIES.md) |
| `Ship.java`, `Ships.java` | the cruise ships and their ports, where a ship is or should be by now; when ships and waves are asked for |
| `Calls.java`, `Plans.java`, `Boards.java` | when ships call where: ports' calendars, web sites' schedules read at night, and the harbor pilots' boards |
| `Been.java`, `Habits.java`, `Voyage.java`, `Lanes.java`, `Party.java` | where a ship has been, what it usually does, the lanes ships take, and where those go that nobody can place any more |
| `PortNews.java` | which ships have come into a watched port or left it, and when that is told |
| `Approach.java` | the ends of a ship's way: along the usual track from the sea to its berth, and out again |
| `Sea.java`, `assets/coast.bin`, `assets/lanes.txt`, `tools/make_coast.py` | the way by sea between two places, the canals, and the script that makes the chart of all coasts |
| `Scenic.java`, `Passage.java`, `ScenicArt.java` | places worth seeing at sea: where they are, when a ship that nobody hears gets there, and what moves in the picture |
| `Forecast.java`, `Skies.java` | the weather at whatever is on the card: asking for it, and drawing it into the picture |
| `PlaneScene.java`, `Scenery.java` | the moving picture on an aircraft's card, and what passes behind it: `tools/liveries/airside.py`, in the livery file |
| `Lands.java`, `assets/lands.bin`, `tools/make_lands.py` | the kind of land in every quarter of a degree of the world, for that picture, and the script that makes it |
| `Harbor.java`, `ShipArt.java`, `SeaArt.java` | ships and ports on the map and on their cards, how a ship is drawn, and the sea, pier and ropes around it. The ships are in the livery file too: `tools/liveries/ship*.py`, see [LIVERIES.md](LIVERIES.md) |
| `Train.java`, `Run.java`, `Trains.java` | a train and where it should be by now; how it gains speed and brakes; when trains are asked for, and reading the answers |
| `Rails.java`, `Lines.java`, `assets/rails.bin`, `tools/tracks/` | stations and the tracks between them; all other main lines, for detours and passing sidings; the scripts that make both |
| `Railway.java`, `TrainArt.java`, `RailScene.java` | trains and stations on the map and on their cards, and the moving picture |
| `Metro.java`, `MetroScene.java`, `tools/liveries/metros.py` | what subway cars and tunnels look like, which car has which number, and the moving picture on the card; the script that draws them |
| `City.java`, `Subway.java`, `assets/boston.txt`, `tools/make_boston.py` | a city's lines, stations and trains and where each should be by now; drawing and asking for them, and the card; the script that makes Boston's lines |
| `Transit.java`, `Gtfs.java`, `assets/denver.txt`, `tools/make_city.py` | which cities there are and how each is asked; reading GTFS-realtime; Denver's lines, and the script that makes them |
| `Permit.java`, `Timetable.java` | Pittsburgh: its license in the settings, getting its timetable afterwards, and making its lines from that on the frame |
| `StationNews.java` | which trains have come into a watched station or left it, and when that is heard and told |
| `Roads.java`, `assets/roads.txt`, `tools/make_roads.py` | interstates and major roads: reading and drawing them; the script that makes the file from the Census Bureau's |
| `Glass.java` | the panels: dark, or the blurred map where the graphics chip can't draw the map |
| `Ground.java`, `Overlay.java` | the map drawn by the graphics chip itself, and the panels as pictures on top of it |
| `Night.java`, `Sun.java` | the night map, and where it is dark |
| `Sky.java` | the worldwide aircraft picture |
| `Weather.java` | the weather layers: fetches the pictures, and has them painted for what is in view |
| `Look.java`, `Radar.java`, `Clouds.java` | how rain, snow and clouds are painted |
| `World.java`, `tools/make_world.py` | the globe, and the script that builds its picture |
| `Shapes.java`, `Above.java`, `SvgPath.java` | aircraft on the map: from above in their paint, and silhouettes |
| `Livery.java`, `tools/liveries/` | side views, paint by tail number, airline or maker, flight numbers; after a change run `python tools/make_liveries.py`. A new tail number goes in `TAILS` in `houses.py`, a special livery in `special.py` |
| `Tables.java`, `tools/liveries/tables.py` | lists in the livery file that go before the app's own: launch sites, orbits, flames, rare aircraft, the tour, the sea chart |
| `docs/drawings/`, `tools/look/` | how planes, rockets, ships and ports are drawn, [step by step](docs/drawings/README.md); pictures of the drawings, what is missing, and the checks before publishing |
| `LiveryFile.java`, `tools/publish_liveries.py` | newer liveries without a new version of the app; see [LIVERIES.md](LIVERIES.md) |
| `SettingsPanel.java`, `Places.java` | settings, keyboard, place search |
| `BootReceiver.java` | opens the map at startup |
| `Networks.java` | the Wi-Fi page: finding, joining and forgetting networks |
| `Zones.java` | the time zone of the frame |
| `Times.java` | the time zones of all other places, and how times are written; new texts get theirs from `Prefs.time` and `Prefs.when` |
| `Commands.java`, `Spoken.java` | what the frame can be told from elsewhere, and numbers as they are said |
| `HomeAssistant.java`, `Mqtt.java` | the frame as a device in Home Assistant |
| `Alexa.java`, `Line.java`, `alexa/` | what Alexa is asked: on the frame, the connection to the relay, and the relay and the skill themselves |
| `Updates.java`, `App.java`, `Admin.java` | updates, and going back from a bad one |
| `Wireless.java`, `Wifi.java`, `Props.java` | wireless debugging, steady Wi-Fi, Android's system properties |
| `setup.ps1`, `install.ps1`, `setup/` | putting the app on a frame |
| `AGENTS.md`, `docs/` | where to start, [limits](docs/limits.md), [testing](docs/testing.md), [lessons](docs/lessons.md) |
| `build.ps1`, `tools/build.sh`, `tools/check_api.py` | building on Windows and on Linux, and finding calls that Android 6 doesn't have |
| `tools/checks/`, `tools/sim/` | the rules, and the whole app on a simulated and an emulated Android 6 |
| `tools/make_release.py` | builds a release, see [RELEASING.md](RELEASING.md) |
