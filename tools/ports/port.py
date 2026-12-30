"""Berths and ways for one port, before anybody chose: python3 port.py OUT.png CODE,CODE"""
from pic import *; import track as T
def port(k,L=300):
    g,d,x,M,N,o=pick(k,L); r=dict(k=k,b=[],t=[],msg=''); r['N']=[(a,b,c) for a,b,c,_ in N]
    if not o: r['msg']='no berth'; return g,r
    b=[(q[1],q[2],q[3],q[4]) for q in o]; r['b']=b; r['sc']=[q[0] for q in o]
    f=T.solidside(b[0][3],b[0][2]); tr,m=T.outer(k,g,d,x,(b[0][0]+f[0]*90,b[0][1]+f[1]*90)); r['msg']=m
    if tr is None: return g,r
    r['t'],_,_=T.inner(k,g,d,x,tr,b); r['trunk']=tr
    return g,r
def two(k):
    import time; t=time.time()
    try: g,r=port(k)
    except Exception as e: import traceback; traceback.print_exc(); return Image.new('RGB',(960,480))
    C=['#d00','#00d','#090','#a0a']; tk=[(q,C[i%4]) for i,q in enumerate(r['t']) if q]
    bx=[(hull(*b[:3],300,34),C[i%4],'%d'%(r['sc'][i]*100)) for i,b in enumerate(r['b'])]
    a=draw(k,W=480,R=1000,boxes=bx,tracks=tk,names=r['N'],g=g,label=r['msg']+' %ds'%(time.time()-t))
    al=[p for q,_ in tk for p in q] or [(0,0)]; xs=[p[0] for p in al]; ys=[p[1] for p in al]; R_=max(max(xs)-min(xs),max(ys)-min(ys))/2*1.1+800
    b=draw(k,W=480,R=R_,tracks=tk,g=g,center=((max(xs)+min(xs))/2,(max(ys)+min(ys))/2),label='%.0f km wide'%(R_/500))
    o=Image.new('RGB',(960,480)); o.paste(a,(0,0)); o.paste(b,(480,0)); return o
if __name__=='__main__':
    ks=sys.argv[2].split(',')
    with cf.ProcessPoolExecutor(4) as p: sheet(list(p.map(two,ks)),sys.argv[1],2)
