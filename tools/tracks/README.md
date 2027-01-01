# Where the tracks of trains come from

`tools/liveries/tracks.txt` holds the stations, the track between every two of them, and the landscape along it. Made on January 1, 2027, in this order:

1. `route.py` finds the way from station to station over the lines of the North American Rail Network (US DOT, FRA/BTS: public domain, asks to be named). It reads them from `tracks-main.bin`, made from it and kept with the project's files under `version-next/trains/all-tracks/` with its own tools. Which stations follow each other comes from the trains themselves (Amtraker) and the railroads' timetables. Where several lines lead to the same station, the one the timetable's map shows is taken; no line of that map is copied.
2. `write.py 20` leaves out points that don't change a line by more than 20 meters and writes them short. With `x` it also says how far reported trains are from the lines.
3. `land.py in out` adds the landscape, from Natural Earth and the terrain tiles on AWS.

The paths in them are those of the machine they ran on.

Checked with 1,060 reports of 200 trains: half are within 5 m of our lines for Amtrak (97% within 130 m), 9 m for VIA (97% within 180 m) and 7 m for Brightline (97% within 340 m).
