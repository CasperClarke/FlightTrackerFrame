"""Candidates for berths: a hull of 300 m that lies wholly in water with something solid right along one side."""
from geo import *
import cv2
def still():
    S=json.load(open(OUT+'/seen.json')) if os.path.exists(OUT+'/seen.json') else {}
    return [dict(zip('name la lo sog cog hd st bow stern port star len at'.split(),v),mmsi=k.split()[0]) for k,v in S.items()]
def fit(M,L,B=34,step=5,angles=None):
    """[(score of the side 0..1, x, y, course)] best at each place; near: function x,y -> penalty"""
    r=M.res; a=M.a.astype('float32'); out=[]; h,w=a.shape; n=int(math.hypot(h,w))+2; c0=((w-1)/2,(h-1)/2)
    l=max(3,int(round(L/r))|1); l8=max(3,int(round(L*.8/r))|1); b=int(round(B/r))|1; t=max(1,int(round(8/r)))|1
    for th in (range(0,180,step) if angles is None else angles):          # course th or th+180: hull along columns after turning
        A=cv2.getRotationMatrix2D(c0,th,1); A[0,2]+=(n-w)/2; A[1,2]+=(n-h)/2   # turns so that course th points up
        q=cv2.warpAffine(a,A,(n,n),flags=cv2.INTER_NEAREST,borderValue=.0)
        wet=uniform_filter1d(uniform_filter1d(q,l,axis=0),b,axis=1)
        strip=uniform_filter1d(uniform_filter1d(1-q,l8,axis=0),t,axis=1)
        o=(b+t)//2+1; free=uniform_filter1d(uniform_filter1d(q,l8,axis=0),max(3,int(40/r))|1,axis=1); fo=(b+int(40/r))//2+1
        for sd in(1,-1):
            sp=None if angles is not None else np.roll(uniform_filter1d(uniform_filter1d(cv2.warpAffine(M.s.astype('float32'),A,(n,n),flags=cv2.INTER_NEAREST),l8,axis=0),t,axis=1),-sd*o,axis=1)
            s=np.roll(strip,-sd*o,axis=1)*(wet>.985)*(np.roll(free,sd*fo,axis=1)>.9)
            ys,xs=np.where(s>.3)
            if len(ys)==0: continue
            I=cv2.invertAffineTransform(A); px=I[0,0]*xs+I[0,1]*ys+I[0,2]; py=I[1,0]*xs+I[1,1]*ys+I[1,2]
            X=M.x0+(px+.5)*r; Y=M.y1-(py+.5)*r; sc=s[ys,xs]
            pr=sp[ys,xs] if sp is not None else sc*0
            for z,p_ in zip(zip(sc,X,Y),pr): out.append((*z,th,sd,p_))
    return np.array(out,dtype='float64') if out else np.zeros((0,6))

import re
GOOD=re.compile(r'(?i)terminal|cruise (ship )?(port|pier|dock|center|centre|berth)|cruiseship pier|port of|muelle|puerto de cruceros|molo|gare maritime|邮轮|郵輪|客運|客船|크루즈')
def pick(k,L=300,far=700,most=4,R=1500,debug=False):
    n,la,lo=P[k]; g=G(la,lo); d,x=load(k); M=Map(k,g,-R,-R,R,R,4,d,x)
    # what is named a cruise terminal
    N=[]
    for nm,kind,z in x['name']:
        c=wkb.loads(z).centroid; X,Y=g.xy(c.y,c.x)
        if math.hypot(X,Y)<R and (kind!='place' or GOOD.search(nm)): N.append((X,Y,nm,kind))
    F=fit(M,L); out=[]
    if len(F):
        # only where big ships can be: water that is wide and joined to the rest
        dist=np.hypot(F[:,1],F[:,2])
        sc=F[:,0]*75+F[:,5]*25-dist/12
        if N:
            dn=np.min([np.hypot(F[:,1]-a,F[:,2]-b) for a,b,_,_ in N],axis=0); sc+=np.maximum(0,25-dn/12)
        else: dn=dist
        ok=(dist<far)|(dn<350); F=np.c_[F,sc][ok]
        F=F[np.argsort(-F[:,6])]; H=[]
        while len(F) and len(out)<most:
            f=F[0]
            if out and f[6]<out[0][5]-24: break
            h=hull(f[1],f[2],f[3],L*.98,34)
            if not any(h.intersects(q) for q in H): out.append(refine(k,g,d,x,f,L)); H.append(hull(*out[-1][1:4],L+20,38)); 
            # drop everything whose middle is in the new hull or near it
            q=H[-1]; a=math.radians(out[-1][3]); dx,dy=F[:,1]-out[-1][1],F[:,2]-out[-1][2]
            al=np.abs(dx*math.sin(a)+dy*math.cos(a)); ac=np.abs(dx*math.cos(a)-dy*math.sin(a)); keep=~((al<L*.95)&(ac<40)); keep[0]=False; F=F[keep]
    return g,d,x,M,N,out
def refine(k,g,d,x,f,L):
    X,Y,th,sd=f[1:5]; r=L*.7; m=Map(k,g,X-r,Y-r,X+r,Y+r,2,d,x); q=fit(m,L*.96,angles=range(int(th)-4,int(th)+5))
    if not len(q): return [f[0],X,Y,th,sd,f[6]]
    off=np.hypot(q[:,1]-X,q[:,2]-Y); q=q[(q[:,4]==sd)&(off<60)]
    if not len(q): return [f[0],X,Y,th,sd,f[6]]
    b=q[np.argmax(q[:,0]*100-np.hypot(q[:,1]-X,q[:,2]-Y)*.1)]
    return [b[0],b[1],b[2],b[3],sd,f[6]]
