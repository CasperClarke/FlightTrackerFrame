"""Choices made by looking: fixes.txt has lines  CODE|keep|add|anchor|options
 keep: numbers of found berths, "" for all, "-" for none.   add: x,y,course[,length] in meters east and north of the port's place; snapped to the quay
 anchor: x,y;x,y where ships lie at anchor.   options: start=lat,lon  via=lat,lon;lat,lon  L=220  move=lat,lon (port's place)"""
from port import *
def fixes():
    o={}
    for l in open(HERE+'/fixes.txt'):
        l=l.split('#')[0].strip()
        if l: f=(l.split('|')+['']*5)[:5]; o[f[0]]=f[1:]
    return o
def snap(k,g,d,x,X,Y,h,L):
    r=L*.62+130; m=Map(k,g,X-r,Y-r,X+r,Y+r,2.5,d,x); best=None
    h0=h; h=int(round(h))%180
    for LL in (L,L*.85,L*.7):
        q=fit(m,LL,angles=[(h+i)%180 for i in range(-12,13,2)]); 
        if not len(q): continue
        dh=np.abs((q[:,3]-h+90)%180-90); off=np.hypot(q[:,1]-X,q[:,2]-Y); q,dh,off=q[off<130],dh[off<130],off[off<130]
        if not len(q): continue
        s=q[:,0]*100+q[:,5]*20-off*.35-dh*1.5; i=np.argmax(s); b=q[i]; best=(b[1],b[2],b[3],b[4],b[0],LL); break
    if best is None: return None
    return best
def flip(b,h):  # keep the course asked for
    if abs((b[2]-h+180)%360-180)>90: return (b[0],b[1],(b[2]+180)%360,-b[3],*b[4:])
    return b
