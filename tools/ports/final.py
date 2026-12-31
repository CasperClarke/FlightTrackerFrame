"""Berths, anchorages and ways as chosen in fixes.txt: python3 final.py CODES. Writes f/CODE.pkl."""
from fix import *; import track as T
def final(k,F=None):
    r=pickle.load(open(f'{OUT}/r/{k}.pkl','rb')); g=G(*P[k][1:]); d,x=load(k); f=(F or fixes()).get(k); msg=[]
    keep,add,anc,opt=f if f else ('','','','')
    op={'via':[]}
    for o in opt.split(';'):
        if '=' in o:
            a,b=o.split('=')
            if a=='via': op['via'].append(tuple(map(float,b.split(','))))
            elif a=='start': op['start']=tuple(map(float,b.split(',')))
            elif a=='tail': op.setdefault('tail',[]).append((int(b.split(':')[0]),[tuple(float(z) for z in q.split(',')) for q in b.split(':')[1].split(' ')]))
            elif a=='way': op.setdefault('way',[]).append((int(b.split(':')[0]),[tuple(float(z) for z in q.split(',')) for q in b.split(':')[1].split(' ')]))
            elif a in('lane','head'): op[a]=[tuple(float(z) for z in q.split(',')) for q in b.split(' ')]
            else: op[a]=float(b)
    T.RN=op.get('rn')
    if keep.strip()=='-': B=[]
    elif keep.strip(): B=[(*r['b'][int(i)],300) for i in keep.split(',') if int(i)<len(r['b'])]
    else: B=[(*q,300) for q in r['b']]
    for a in filter(None,add.split(';')):
        raw=a[0]=='!'; q=[float(z) for z in a.strip('!').split(',')]; L=q[3] if len(q)>3 else 300
        if raw:   # as given; free side = the side with more water, or q[4]
            sd=q[4] if len(q)>4 else None
            if sd is None:
                m=Map(k,g,q[0]-200,q[1]-200,q[0]+200,q[1]+200,4,d,x); e=[]
                for s in(1,-1): f_=T.solidside(s,q[2]); e.append(sum(m.a[m.rc(q[0]+f_[0]*o,q[1]+f_[1]*o)] for o in range(20,150,10)))
                sd=1 if e[0]>=e[1] else -1
            B.append((q[0],q[1],q[2],sd,L)); continue
        b=snap(k,g,d,x,*q[:3],L)
        if b is None: msg.append('nothing at '+a); continue
        b=flip(b,q[2]); B.append((b[0],b[1],b[2],b[3],round(b[5])))
    A=[tuple(map(float,a.split(','))) for a in filter(None,anc.split(';'))]
    all_=B+[(a[0],a[1],a[2] if len(a)>2 else 0,1,0) for a in A]
    o=dict(k=k,b=B,anc=A,t=[],msg='',N=r['N'],bad=msg)
    if not all_: o['msg']='nothing'; return o
    ff=T.solidside(all_[0][3],all_[0][2]) if B else (0,0)
    tr,m=T.outer(k,g,d,x,(all_[0][0]+ff[0]*90,all_[0][1]+ff[1]*90),op.get('start'),op['via']); 
    if tr is None: tr,m=T.outer(k,g,d,x,(all_[0][0]+ff[0]*90,all_[0][1]+ff[1]*90),op.get('start'),op['via'],thin=False); m+=' (walls thin)'
    o['msg']=m
    if tr is None: o['bad'].append(m); return o
    # a lane given by hand, in meters (a lock, an entrance): takes the place of the part of the way beside it. head: from the sea on
    def near_(q):
        best=(9e9,0)
        for i,(a,b) in enumerate(zip(tr,tr[1:])):
            dx,dy=b[0]-a[0],b[1]-a[1]; s=dx*dx+dy*dy or 1; z=max(0,min(1,((q[0]-a[0])*dx+(q[1]-a[1])*dy)/s)); e=math.hypot(a[0]+dx*z-q[0],a[1]+dy*z-q[1])
            if e<best[0]: best=(e,i+z)
        return best[1]
    if 'lane' in op: a,b=near_(op['lane'][0]),near_(op['lane'][-1]); tr=[p for i,p in enumerate(tr) if i<=a-.02]+op['lane']+[p for i,p in enumerate(tr) if i>b+.02]
    if 'head' in op: b=near_(op['head'][-1]); tr=op['head']+[p for i,p in enumerate(tr) if i>b+.02]
    CH=json.load(open(HERE+'/chosen.json')).get(k,{}) if os.path.exists(HERE+'/chosen.json') else {}; en={int(i):c['end'] for i,c in CH.items()}
    if B: o['t'],_,_=T.inner(k,g,d,x,tr,[q[:4] for q in B],ends=en)
    if A: o['t']=o['t']+T.inner(k,g,d,x,tr,[(a[0],a[1],0,1) for a in A],off=(0,))[0]
    if any(q is None for q in o['t']):
        z=T.inner(k,g,d,x,tr,[q[:4] for q in B],off=(95,75,60,45,35,25),thin=False,ends=en)[0] if B else []
        if A: z=z+T.inner(k,g,d,x,tr,[(a[0],a[1],0,1) for a in A],off=(0,),thin=False)[0]
        o['t']=[a or b for a,b in zip(o['t'],z)]; o['msg']+=' (inner thin)'
    for i,z in op.get('tail',[]):   # the last points of one berth's way, by hand
        if o['t'][i] or any(o['t']):   # without a way of its own it follows a neighbor's
            tr=o['t'][i] or next(t for t in o['t'] if t); b=near_(z[0]); o['t'][i]=[p for j,p in enumerate(tr) if j<=b-.02]+z
    for i,z in op.get('way',[]): o['t'][i]=z   # one berth's whole way by hand, from the sea on
    for i,t in enumerate(o['t']):
        if t is None: o['bad'].append('no way to %d'%i)
    return o
def one(k):
    try: o=final(k)
    except Exception as e:
        import traceback; traceback.print_exc(); o=dict(k=k,b=[],anc=[],t=[],msg='error '+repr(e)[:100],N=[],bad=['error'])
    pickle.dump(o,open(f'{OUT}/f/{k}.pkl','wb')); return k,len(o['b']),len(o['anc']),o['msg'],o['bad']
if __name__=='__main__':
    os.makedirs(OUT+'/f',exist_ok=True); ks=sys.argv[1:] or list(fixes())
    with cf.ProcessPoolExecutor(4) as p:
        for q in p.map(one,ks): print(*q,flush=True)
