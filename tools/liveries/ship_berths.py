"""Where the cruise lines tie up: port, terminal, the lines that use it with the most usual berth first ("*" is any), the middle
of a ship there, and where its bow points. The app uses it for ships in port that nobody hears; one that is heard lies where it says.

Which line uses which terminal: the ports' own pages and port guides, looked up December 2026. Terminals with an "m" were measured from
ships lying there (reported place, moved from the antenna to the middle); the others are laid along the quay on OpenStreetMap's
map (Overture Maps, December 2026). A ship is about 330 m long, so neighbors have to be that far apart."""
from ship_tracks import basins, track

BERTHS = '''
USMIA|V|Virgin|25.78070,-80.18065,21|m
USMIA|F|Carnival|25.77926,-80.17498,115|m
USMIA|E|Carnival|25.77797,-80.17202,115|
USMIA|D|Carnival|25.77667,-80.16903,115|
USMIA|C|*|25.77540,-80.16610,115|
USMIA|B|Norwegian|25.77414,-80.16319,115|
USMIA|A|Royal Caribbean,Celebrity|25.77283,-80.15884,115|
USMIA|AA|MSC|25.77147,-80.15567,115|
USMIA|AAA|MSC|25.76997,-80.15207,115|
USPEF|2|Princess|26.09750,-80.12014,358|
USPEF|4|Disney|26.09478,-80.12204,88|
USPEF|18|Royal Caribbean|26.08779,-80.11984,358|
USPEF|25|Celebrity|26.08832,-80.11475,165|
USPEF|26|Holland America,Carnival|26.08500,-80.11424,6|
USPEF|21|Carnival,Holland America,*|26.08851,-80.11626,358|
USPEF|19|*|26.08625,-80.11799,88|
USPCV|1|Royal Caribbean,Celebrity|28.40872,-80.61166,90|m
USPCV|3|Carnival|28.40874,-80.60004,94|
USPCV|8|Disney|28.41377,-80.62904,135|m
USPCV|10|MSC,Princess|28.41168,-80.62785,90|
USPCV|5/6|Norwegian,Carnival,*|28.41572,-80.62816,89|m
USGLS|25|Carnival,Princess,*|29.30916,-94.79617,74|m
USGLS|28|Disney,Carnival|29.30856,-94.79990,85|
USGLS|10|Royal Caribbean|29.31668,-94.78301,44|
USGLS|16|MSC,Norwegian|29.31295,-94.78805,56|
USTPA|3|*|27.94560,-82.44356,3|m
USTPA|6|*|27.94918,-82.44334,3|
USTPA|2|*|27.94263,-82.44571,72|
USMSY|Erato|*|29.94072,-90.06089,178|m
USMSY|Julia|*|29.94399,-90.06128,173|
USNYC|88|*|40.76745,-73.99932,119|
USNYC|90|*|40.76875,-73.99842,119|
USBYC||*|40.66508,-74.07073,120|
USBKN||*|40.68303,-74.01412,52|
USLAX|93|*|33.74793,-118.27658,300|m
USLAX|91|*|33.74512,-118.27571,26|
USLGB||*|33.75133,-118.18683,179|m
USSAN|B north|*|32.71813,-117.17520,90|
USSAN|B south|*|32.71674,-117.17520,90|
USSFO|27|*|37.80616,-122.40038,7|
USSFO|35|*|37.80869,-122.40582,177|
USSEA|66|Norwegian|47.61110,-122.35050,132|
USSEA|91 west|Holland America,Princess,Carnival,Royal Caribbean,Celebrity,*|47.62870,-122.38394,0|
USSEA|91 east|Carnival,Royal Caribbean,Celebrity,Holland America,Princess,*|47.62870,-122.38196,0|
USSJU|4 east|Carnival,*|18.46217,-66.10950,354|
USSJU|4 west|*|18.46223,-66.11030,354|
USSJU|Pan Am|Royal Caribbean,Celebrity|18.45940,-66.09869,98|
'''

def _rows(code, anchor): return [f for f in (l.split('|') for l in BERTHS.strip().split('\n')) if f[0] == code and (f[4] == 'a') == anchor]
def _text(code, anchor): return ';'.join('%s:%s' % (f[2], f[3] + track(code, f[1])) for f in _rows(code, anchor))
def berths(code): return _text(code, False)
def turning(code): return basins(code, [f[1] for f in _rows(code, False)])
def anchors(code):
    """Where ships lie at anchor and send their boats ashore: rows that end in "a", with the course -1. Read from app 1.14.0 on, passed over before."""
    return _text(code, True)
