"""Cruise ships really lying in port against the chosen berths"""
from final import *
CR='AIDA CELEB NORWEGIAN CARNIVAL MSC COSTA MEIN VOLENDAM ZAANDAM NOORDAM WESTERDAM SEAS DISNEY MARGARIT SEABOURN VIKING|LIBRA VIKING|VESTA PRINCESS LADY SILVER EXPLORA SERENITY SYMPHONY QUEEN MARELLA IRIS SAKURA RENAISSANCE WORLD GOLDEN|HORIZON'.split()
s=json.load(open(OUT+'/seen.json'))
for k,v in s.items():
    n,la,lo,sog,cog,hd,st,a,b,c,d,L,t=v
    if (sog or 0)>.5 or not any(all(w in n for w in q.split('|')) for q in CR) or hd is None: continue
    m=min(P,key=lambda q:(P[q][1]-la)**2+((P[q][2]-lo)*math.cos(math.radians(la)))**2)
    if not os.path.exists(f'{OUT}/f/{m}.pkl'): continue
    g=G(*P[m][1:]); x,y=g.xy(la,lo); h=math.radians(hd); f=((a or 0)-(b or 0))/2; r=((d or 0)-(c or 0))/2
    x+=f*math.sin(h)+r*math.cos(h); y+=f*math.cos(h)-r*math.sin(h)
    if math.hypot(x,y)>12000: continue
    o=pickle.load(open(f'{OUT}/f/{m}.pkl','rb')); e=[(math.hypot(q[0]-x,q[1]-y),i,round((q[2]-hd+90)%180-90)) for i,q in enumerate(o['b'])]; q=min(e) if e else (9999,-1,0)
    print('%-6s %-20s %5d m from berth %d turn %d  | ship %d,%d,%d,%d st %s'%(m,n[:20],q[0],q[1],q[2],x,y,hd,L,st))
