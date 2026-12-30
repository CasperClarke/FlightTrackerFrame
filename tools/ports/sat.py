"""Pictures of a port from the Sentinel-2 satellites, 10 m a pixel, new every few days: shows piers, docks and ships that the map doesn't have yet.
 python3 sat.py OUT.png CODE,x,y,R DATE,DATE or a number, for the clearest ones    x,y,R in meters from the port's place. Lists the days with their clouds when no DATE is given, for the months in MONTHS=2026/12,2026/4, no zero in front"""
from final import *
import pyarrow.fs as fs,rasterio,json
from rasterio.warp import transform as tr; from rasterio.windows import from_bounds
s=fs.S3FileSystem(anonymous=True,region='us-west-2'); B='sentinel-cogs/sentinel-s2-l2a-cogs'
def tile(la,lo):
    z=int((lo+180)//6)+1; b='CDEFGHJKLMNPQRSTUVWX'[min(19,int((la+80)//8))]; e=32600+z if la>=0 else 32700+z; X,Y=(q[0] for q in tr('EPSG:4326',f'EPSG:{e}',[lo],[la]))
    c=('ABCDEFGH','JKLMNPQR','STUVWXYZ')[(z-1)%3][int(X//1e5)-1]; r='ABCDEFGHJKLMNPQRSTUV'[(int(Y//1e5)+(0 if z%2 else 5))%20]; return f'{z}/{b}/{c}{r}'
def days(t,yms):
    q=[f.path for ym in yms for f in s.get_file_info(fs.FileSelector(f'{B}/{t}/{ym}',allow_not_found=True))]
    def one(p):
        n=p.split('/')[-1]
        try: j=json.loads(s.open_input_file(f'{p}/{n}.json').read())['properties']; return n.split('_')[2],p,round(j.get('eo:cloud_cover',-1))
        except Exception: return None
    with cf.ThreadPoolExecutor(16) as e: return [x for x in e.map(one,q) if x]
def pic(k,x,y,R,path,W=640):
    la,lo=P[k][1:]; g=G(la,lo)
    with rasterio.open(s.open_input_file(path+'/TCI.tif')) as d:
        xs,ys=[],[]
        for a,b in((-1,-1),(1,1)): q=g.ll(x+a*R,y+b*R); X,Y=tr('EPSG:4326',d.crs,[q[1]],[q[0]]); xs+=X; ys+=Y
        w=from_bounds(min(xs),min(ys),max(xs),max(ys),d.transform); a=d.read(window=w,boundless=True,fill_value=0)
        if (a.max(0)==0).mean()>.2: return None
        f=np.clip(a.astype(float)*float(os.environ.get('GAIN','1')),0,255).astype('uint8').transpose(1,2,0); im=Image.fromarray(f).resize((W,W),Image.BICUBIC); D_=ImageDraw.Draw(im)
        it=~rasterio.windows.transform(w,d.transform)
        def p(X,Y): q=g.ll(X,Y); U,V=tr('EPSG:4326',d.crs,[q[1]],[q[0]]); c,r=it*(U[0],V[0]); return c*W/w.width,r*W/w.height
    st=100 if R<=600 else 200 if R<=1200 else 500
    for i in range(int((x-R)//st),int((x+R)//st)+1):
        c=p(i*st,y); D_.line([p(i*st,y-R),p(i*st,y+R)],fill=(255,255,0) if i%5==0 else (120,120,60)); D_.text((c[0]+2,W-12),str(i*st),fill='white')
    for i in range(int((y-R)//st),int((y+R)//st)+1):
        c=p(x,i*st); D_.line([p(x-R,i*st),p(x+R,i*st)],fill=(255,255,0) if i%5==0 else (120,120,60)); D_.text((2,c[1]+1),str(i*st),fill='white')
    fp=f'{OUT}/f/{k}.pkl'
    if os.path.exists(fp) and os.environ.get('B'):
        for b in pickle.load(open(fp,'rb'))['b']: q=[p(*z) for z in list(hull(*b[:3],b[4],38).exterior.coords)]; D_.line(q,fill='red')
    D_.text((5,5),f'{k} {path.split("_")[-3]}',fill='red'); return im
if __name__=='__main__':
    k,x,y,R=sys.argv[2].split(','); t=tile(*P[k][1:]); D=sorted(days(t,os.environ.get('MONTHS','2026/12,2026/11').split(',')))
    if len(sys.argv)<4: print(t,' '.join(f'{a}:{c}%' for a,_,c in D)); sys.exit()
    # DATE: that day; a small number N: the N clearest pictures that aren't empty here
    a3=sys.argv[3]; n=int(a3) if a3.isdigit() and len(a3)<3 else 99; L=sorted(D,key=lambda q:q[2]) if n<99 else [q for d in a3.split(',') for q in D if q[0]==d]; ims=[]
    for a,b,c in L:
        if len(ims)>=n: break
        z=pic(k,float(x),float(y),float(R),b)
        if z: ims.append(z)
    sheet(ims,sys.argv[1],min(3,len(ims))) if ims else print('no picture')
