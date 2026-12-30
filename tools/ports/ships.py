"""Ships lying still around each port, from the position service. Slow on purpose: 20 questions a minute at most."""
import time,urllib.request,datetime
from lib import *
done=set(); out={}; n=0
fn=OUT+'/seen.json'; out=json.load(open(fn)) if os.path.exists(fn) else {}
for k,(nm,la,lo) in P.items():
    if k in done: continue
    h=.25; b=(la-h,lo-h,la+h,lo+h)
    done|={q for q,(x,a,o) in P.items() if abs(a-la)<.2 and abs(o-lo)<.2}
    u='https://ais.openwaters.io/v1/vessels?type=60,61,62,63,64,65,66,67,68,69&max_age_moving=72h&bbox=%.3f,%.3f,%.3f,%.3f'%b
    try:
        d=json.load(urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'FlightFrame/1.0'}),timeout=30))
        for v in d['features']:
            p=v['properties']
            if (p.get('length') or 0)<150: continue
            c=v['geometry']['coordinates']; key='%s %s'%(p['mmsi'],p['position_at'])
            out[key]=[p.get('name'),c[1],c[0],p.get('sog'),p.get('cog'),p.get('heading'),p.get('nav_status'),p.get('to_bow'),p.get('to_stern'),p.get('to_port'),p.get('to_starboard'),p['length'],p['position_at']]; n+=1
    except Exception as e: print(k,e,flush=True)
    time.sleep(3.2)
json.dump(out,open(fn,'w')); print('done',n,len(out))
