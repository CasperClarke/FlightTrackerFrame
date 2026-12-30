"""Writes the results f/ and b/ into tools/liveries/ship_berths.py and ship_tracks.py. Rows of ports that this kit made are replaced; all others stay.
 python3 put.py [more CODES to leave alone]"""
from final import *
def rows(src,name):
    a=src.index(name+" = '''\n")+len(name)+7; b=src.index("'''",a); return a,b
WHO={(f[0],int(i)):f[2] for f in (l.strip().split('|') for l in open(HERE+'/lines.txt') if l.strip()) for i in f[1].split(',')}   # which line usually lies where
def main(leave):
    fb=R+'/tools/liveries/ship_berths.py'; ft=R+'/tools/liveries/ship_tracks.py'; sb=open(fb).read(); st=open(ft).read(); nb,nt,nn=[],[],[]; codes=[]
    for k in P:
        f=f'{OUT}/f/{k}.pkl'
        if k in leave or not os.path.exists(f): continue
        o=pickle.load(open(f,'rb')); g=G(*P[k][1:]); L=lambda p,n=5:'%.*f,%.*f'%(n,g.ll(*p)[0],n,g.ll(*p)[1])
        ways=[]; n=len(o['b']); idx={}
        for i,t in enumerate(o['t']):
            if not t: continue
            if i<n: idx[i]=len(idx); nm=str(len(idx)); b=o['b'][i]; nb.append(f'{k}|{nm}|{WHO.get((k,i),"*")}|{L(b[:2])},{round(b[2])%360}|')
            else: j=i-n; nm='anchorage'+(' %d'%(j+1) if j else ''); nb.append(f'{k}|{nm}|*|{L(o["anc"][j][:2])},-1|a')
            nt.append(f'{k}|{nm}|'+' '.join(L(p,4 if q<len(t)-2 else 5) for q,p in enumerate(t)))
        if idx or n<len(o['t']): codes.append(k)
        fb_=f'{OUT}/b/{k}.pkl'
        if os.path.exists(fb_):
            for X,Y,w in pickle.load(open(fb_,'rb')):
                w=[idx[i] for i in w if i in idx]
                if w: nn.append(f"{k}|{'' if len(w)==len(idx) else ','.join(str(i+1) for i in w)}|{L((X,Y),4)}")
    def sub(s,name,new):
        a,b=rows(s,name); by={}; out=[]
        for l in new: by.setdefault(l.split('|')[0],[]).append(l)
        for l in s[a:b].strip().split('\n'):   # in the place of the old ones, new ports last
            k=l.split('|')[0]
            if k not in codes: out.append(l)
            elif k in by: out+=by.pop(k)
        return s[:a]+'\n'.join(out+sum(by.values(),[]))+'\n'+s[b:]
    open(fb,'w').write(sub(sb,'BERTHS',nb)); open(ft,'w').write(sub(sub(st,'TRACKS',nt),'BASINS',nn)); print(len(codes),'ports',len(nb),'berths and anchorages',len(nn),'basins')
if __name__=='__main__': main(set(LEAVE+sys.argv[1:]))
