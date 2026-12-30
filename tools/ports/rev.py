"""What all.py found, small, with the numbers for fixes.txt: python3 rev.py OUT.png CODE,CODE"""
from port import *
def small(k):
    r=pickle.load(open(f'{OUT}/r/{k}.pkl','rb')); g=G(*P[k][1:]); C=['#d00','#00d','#090','#a0a','#c60','#088']
    tk=[(q,C[i%6]) for i,q in enumerate(r['t']) if q]; bx=[(hull(*b[:3],r.get('L',300),34),C[i%6],str(i)) for i,b in enumerate(r['b'])]
    S=[]
    for s in still():
        X,Y=g.xy(s['la'],s['lo'])
        if math.hypot(X,Y)<9000 and (s['sog'] or 0)<.6 and s['hd'] is not None and s['hd']<360:
            o_=((s['bow'] or 0)-(s['stern'] or 0))/2; a=math.radians(s['hd']); S.append((hull(X+o_*math.sin(a),Y+o_*math.cos(a),s['hd'],s['len'],32),'black',''))
    a=draw(k,W=400,R=r.get('R',1000),boxes=bx+S,tracks=tk,names=r['N'],g=g,center=r.get('c',(0,0)))
    al=[p for q,_ in tk for p in q] or [(0,0)]; xs=[p[0] for p in al]; ys=[p[1] for p in al]; R_=max(max(xs)-min(xs),max(ys)-min(ys))/2*1.1+800
    b=draw(k,W=240,R=R_,tracks=tk,g=g,center=((max(xs)+min(xs))/2,(max(ys)+min(ys))/2),label='%.0fkm'%(R_/500))
    o=Image.new('RGB',(642,402),'black'); o.paste(a,(0,0)); o.paste(b,(401,0)); ImageDraw.Draw(o).text((405,250),(r['msg']+'\n'+' '.join('%.0f'%(q*100) for q in r.get('sc',[]))+'\n'+'\n'.join(sorted({c[:34] for _,_,c in r['N']})[:8])).encode('latin1','replace').decode('latin1'),fill='white'); return o
if __name__=='__main__':
    with cf.ProcessPoolExecutor(4) as p: sheet(list(p.map(small,sys.argv[2].split(','))),sys.argv[1],3)
