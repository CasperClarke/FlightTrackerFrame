import struct,zlib,json,gzip,glob,math,heapq,sys,collections,time
T0=time.time()
D=open('/home/user/geo/main.bin','rb').read()
n=struct.unpack('<I',D[4:8])[0]
ends=collections.defaultdict(list); lines=[]
base=8+n*12
def vs(b):
    out=[];v=s=0
    for c in b:
        v|=(c&127)<<s
        if c&128: s+=7
        else: out.append(v>>1 if not v&1 else -((v+1)>>1)); v=s=0
    return out
for i in range(n):
    lo,la,o,l=struct.unpack('<hhII',D[8+i*12:20+i*12])
    b=None
    for st in (o,base+o):
        try: b=zlib.decompress(D[st:st+l]); break
        except zlib.error: pass
    a=vs(b);p=1
    for _ in range(a[0]):
        h=a[p];p+=1;k=h%2;m=h//2;x=lo*20000;y=la*20000;pts=[]
        for _ in range(m): x+=a[p];y+=a[p+1];p+=2;pts.append((x,y))
        if len(pts)>1: lines.append((pts,k))
print(len(lines),'lines',round(time.time()-T0,1),file=sys.stderr)
def km(a,b):
    c=math.cos(math.radians((a[1]+b[1])/40000)); return math.hypot((a[0]-b[0])*c,a[1]-b[1])*5e-5*111.195
S={};pairs=set();old={}
def dec(s):
    o=[];i=0;la=lo=0
    while i<len(s):
        r=[]
        for _ in range(2):
            v=sh=0
            while True:
                b=ord(s[i])-63;i+=1;v|=(b&31)<<sh;sh+=5
                if b<32:break
            r.append(~(v>>1) if v&1 else v>>1)
        la+=r[0];lo+=r[1];o.append((lo/5,la/5))
    return o
head=[]
for l in open('/home/user/geo/out.txt',encoding='utf-8').read().split('\n'):
    f=l.split('\t')
    if l.startswith('ZS'): S[f[0][2:]]=(round(float(f[3])*20000),round(float(f[2])*20000)); head.append(l)
    elif l.startswith('ZT'): a,b=f[0][2:],f[1]; pairs.add((a,b)); old[a,b]=dec(f[2])
# pairs that the trains themselves tell of and that no chain covers
adj=collections.defaultdict(set)
for a,b in pairs: adj[a].add(b);adj[b].add(a)
def chained(a,b):
    lim=km(S[a],S[b])*2.2+40; best={a:0};q=[(0,a)]
    while q:
        d,s=heapq.heappop(q)
        if s==b: return True
        for o in adj[s]:
            e=d+km(S[s],S[o])
            if e<lim and e<best.get(o,9e9): best[o]=e;heapq.heappush(q,(e,o))
    return False
new=set()
for fn in sorted(glob.glob('/home/user/rec/*'))[::6]:
    d=json.loads(gzip.open(fn).read())
    for l in d.values():
        for t in l:
            st=[s['code'] for s in t['stations'] if not s['bus']]
            for a,b in zip(st,st[1:]):
                if a in S and b in S and (a,b) not in pairs and (b,a) not in pairs and (a,b) not in new and (b,a) not in new and not chained(a,b): new.add((a,b))
print('new',sorted(new),file=sys.stderr)
pairs=sorted(pairs|new)
# index of lines by cells of 0.05 degrees
cell=collections.defaultdict(set)
for i,(p,k) in enumerate(lines):
    for a,b in zip(p,p[1:]):
        m=max(1,int(max(abs(a[0]-b[0]),abs(a[1]-b[1]))/500))
        for j in range(m+1): cell[(a[0]+(b[0]-a[0])*j//m)//1000,(a[1]+(b[1]-a[1])*j//m)//1000].add(i)
def near(s,most):
    out=[];c=math.cos(math.radians(s[1]/20000)); seen=set()
    for dx in(-1,0,1):
        for dy in(-1,0,1): seen|=cell.get((s[0]//1000+dx,s[1]//1000+dy),set())
    for i in seen:
        p=lines[i][0];best=None
        for j,(a,b) in enumerate(zip(p,p[1:])):
            ax,ay,bx,by=(a[0]-s[0])*c,a[1]-s[1],(b[0]-s[0])*c,b[1]-s[1]
            vx,vy=bx-ax,by-ay;L=vx*vx+vy*vy;t=0 if L==0 else max(0,min(1,-(ax*vx+ay*vy)/L))
            d=math.hypot(ax+vx*t,ay+vy*t)*5e-5*111.195
            if best is None or d<best[0]: best=(d,j,(round(a[0]+(b[0]-a[0])*t),round(a[1]+(b[1]-a[1])*t)))
        if best[0]<most: out.append((best[0],i,best[1],best[2]))
    return sorted(out)
length=[sum(km(a,b) for a,b in zip(p,p[1:])) for p,k in lines]
node=collections.defaultdict(list)
for i,(p,k) in enumerate(lines): node[p[0]].append((i,0));node[p[-1]].append((i,1))
# dead ends that nearly touch something
def deadends():
    for q,l in list(node.items()):
        if len(l)==1:
            for d,i,j,at in near(q,0.06):
                if i!=l[0][0] : yield q,i,j,at; break
gaps=list(deadends()); cut=collections.defaultdict(list)
for q,i,j,at in gaps: cut[i].append((j,at,q))
N=len(lines)
for i,c in cut.items():
    p,k=lines[i];c.sort(key=lambda t:(t[0],km(p[t[0]],t[1])));parts=[];cur=[p[0]];last=0
    for j,at,q in c:
        cur+=p[last+1:j+1]; cur.append(at); parts.append(cur); cur=[at]; last=j
        lines.append(([q,at],k))
    cur+=p[last+1:]; parts.append(cur); parts=[x for x in parts if len(x)>1]
    lines[i]=(parts[0],k); lines+= [(x,k) for x in parts[1:]]
node=collections.defaultdict(list);cell.clear()
for i,(p,k) in enumerate(lines):
    node[p[0]].append((i,0));node[p[-1]].append((i,1))
    for a,b in zip(p,p[1:]):
        m=max(1,int(max(abs(a[0]-b[0]),abs(a[1]-b[1]))/500))
        for j in range(m+1): cell[(a[0]+(b[0]-a[0])*j//m)//1000,(a[1]+(b[1]-a[1])*j//m)//1000].add(i)
length=[sum(km(a,b) for a,b in zip(p,p[1:]))*(1.25 if k else 1) for p,k in lines]
print(len(gaps),'gaps',round(time.time()-T0,1),file=sys.stderr)
def ang(a,b):
    c=math.cos(math.radians(a[1]/20000)); return math.atan2(b[1]-a[1],(b[0]-a[0])*c)
def turn(a,b):
    d=abs(a-b)%(2*math.pi); return min(d,2*math.pi-d)
def guide(o):
    g=set()
    for a,b in zip(o,o[1:]):
        m=max(1,int(max(abs(a[0]-b[0]),abs(a[1]-b[1]))/60))
        for j in range(m+1):
            x,y=a[0]+(b[0]-a[0])*j/m,a[1]+(b[1]-a[1])*j/m
            for dx in(-1,0,1):
                for dy in(-1,0,1): g.add((int(x//120)+dx,int(y//120)+dy))
    return g
def route(A,B,G=None):
    def cost(i):
        if G is None: return length[i]
        p=lines[i][0]; q=p[::max(1,len(p)//8)]; f=sum((x//120,y//120) in G for x,y in q)/len(q)
        return length[i]*(1+4*(1-f))
    sa,sb=near(A,2.5)[:8],near(B,2.5)[:8]
    if not sa or not sb: return None
    d0,e0=sa[0][0],sb[0][0]
    sa=[s for s in sa if s[0]<d0+0.15];sb=[s for s in sb if s[0]<e0+0.15]
    best={};by={};q=[];lim=km(A,B)*2.2+40;goal={}
    for d,i,j,at in sb: goal.setdefault(i,[]).append((j,at,d))
    done=None;c=0
    for d,i,j,at in sa:
        p=lines[i][0]; sc=length[i]/max(1e-9,sum(km(a,b) for a,b in zip(p,p[1:])))
        for dr in(0,1):
            path=([at]+p[j+1:]) if dr else ([at]+p[:j+1][::-1])
            # goal on the same line
            for gj,gat,gd in goal.get(i,[]):
                same=(gj,km(p[gj],gat))>=(j,km(p[j],at))
                if same==bool(dr):
                    mid=p[j+1:gj+1] if dr else p[gj+1:j+1][::-1]
                    w=[at]+mid+[gat]; L=sum(km(a,b) for a,b in zip(w,w[1:]))+4*(d+gd)
                    if done is None or L<done[0]: done=(L,w)
            path=[x for n_,x in enumerate(path) if n_==0 or x!=path[n_-1]]
            if len(path)<2: path=[at,at]
            L=sum(km(a,b) for a,b in zip(path,path[1:]))*sc+4*d
            s=(i,dr)
            if L<best.get(s,9e9): best[s]=L;by[s]=(None,path);heapq.heappush(q,(L+km(path[-1],B),L,s))
    while q:
        f,L,s=heapq.heappop(q)
        if L>best[s]: continue
        if done and f>=done[0]: break
        path=by[s][1];e=path[-1]; out=ang(path[-2],e) if path[-2]!=e else None
        for i,w in node[e]:
            if i==s[0] : continue
            p=lines[i][0]; p=p if w==0 else p[::-1]
            pen=0
            if out is not None:
                t=turn(out,ang(p[0],p[1])); pen=0 if t<0.9 else 15 if t>1.6 else 2
            if i in goal:
                for gj,gat,gd in goal[i]:
                    o=lines[i][0]
                    w2=(o[:gj+1]+[gat]) if w==0 else (o[gj+1:][::-1]+[gat])
                    L2=L+pen+sum(km(a,b) for a,b in zip(w2,w2[1:]))+4*gd
                    if L2<lim*(1.6 if G is None else 3) and (done is None or L2<done[0]): done=(L2,(s,w2))
            s2=(i,1-w);L2=L+pen+cost(i)
            if L2<lim*(1.6 if G is None else 3) and L2<best.get(s2,9e9): best[s2]=L2;by[s2]=(s,p);heapq.heappush(q,(L2+km(p[-1],B),L2,s2))
    if done is None: return None
    w=done[1]
    if isinstance(w,list): return w
    s,w=w;parts=[w]
    while s: parts.append(by[s][1]);s=by[s][0]
    out=[]
    for x in reversed(parts): out+=x if not out else x[1:] if x[0]==out[-1] else x
    return out
if __name__=='__main__':
    res={};
    for a,b in pairs:
        r=route(S[a],S[b],guide(old[a,b]) if (a,b) in old else None); res[a+' '+b]=r
    json.dump({'res':res,'head':head},open('/home/user/geo/routes.json','w'))
    print('routed',sum(r is not None for r in res.values()),'of',len(res),round(time.time()-T0,1),file=sys.stderr)
    def off(p,l):
        c=math.cos(math.radians(p[1]/20000));b=9e9
        for a,d in zip(l,l[1:]):
            ax,ay,bx,by=(a[0]-p[0])*c,a[1]-p[1],(d[0]-p[0])*c,d[1]-p[1];vx,vy=bx-ax,by-ay;L=vx*vx+vy*vy;t=0 if L==0 else max(0,min(1,-(ax*vx+ay*vy)/L));b=min(b,math.hypot(ax+vx*t,ay+vy*t))
        return b*5e-5*111.195
    for k,r in res.items():
        o=old.get(tuple(k.split()))
        if r is None: print(k,'NONE',round(km(S[k.split()[0]],S[k.split()[1]])));continue
        L=sum(km(a,b) for a,b in zip(r,r[1:]))
        if o:
            M=sum(km(a,b) for a,b in zip(o,o[1:])); dv=max(off(p,r) for p in o[::max(1,len(o)//60)])
            if dv>0.8 or abs(L-M)>0.06*M+1: print(k,'new %.1f old %.1f apart %.1f'%(L,M,dv))
        else: print(k,'added %.1f'%L)
