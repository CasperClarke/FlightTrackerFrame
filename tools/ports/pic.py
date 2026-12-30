"""Pictures of a port from above, for looking."""
from berth import *
from PIL import Image,ImageDraw,ImageFont
import urllib.request,io,concurrent.futures as cf
def draw(k,out=None,W=900,R=1100,far=None,boxes=(),tracks=(),dots=(),names=(),label='',center=(0,0),M=None,g=None):
    n,la,lo=P[k]; g=g or G(la,lo); d,x=load(k); cx,cy=center; r=2*R/W
    M=Map(k,g,cx-R,cy-R,cx+R,cy+R,r,d,x); a=M.a; im=np.zeros((M.h,M.w,3),'uint8'); im[:]=(222,214,196); im[a==1]=(150,190,215); im[(a==1)&(M.reef==1)]=(190,205,170); im[M.s==1]=(120,110,100)
    im=Image.fromarray(im); D_=ImageDraw.Draw(im); p=lambda q:((q[0]-M.x0)/r,(M.y1-q[1])/r)
    for t,c in tracks: 
        D_.line([p(q) for q in t],fill=c,width=2)
        for q in t: a_,b_=p(q); D_.ellipse((a_-2,b_-2,a_+2,b_+2),fill=c)
    for (h,c,t) in boxes:
        q=[p(z) for z in h.exterior.coords]; D_.polygon(q,outline=c,fill=None); D_.line([q[0],q[1]],fill='red',width=4)
        if t: D_.text((sum(z[0] for z in q[:4])/4,sum(z[1] for z in q[:4])/4),t,fill='black')
    for X,Y,t in names: a_,b_=p((X,Y)); D_.ellipse((a_-3,b_-3,a_+3,b_+3),fill='magenta'); D_.text((a_+4,b_-5),t[:28].encode('latin1','replace').decode('latin1'),fill='purple')
    a_,b_=p((0,0)); D_.line((a_-7,b_,a_+7,b_),fill='black'); D_.line((a_,b_-7,a_,b_+7),fill='black')
    D_.rectangle((0,0,W,13),fill='white'); D_.text((3,1),(k+' '+n+' '+label).encode('latin1','replace').decode('latin1'),fill='black')
    if out: im.save(out)
    return im
def sheet(ims,out,c=3):
    w,h=ims[0].size; o=Image.new('RGB',(w*c,h*((len(ims)+c-1)//c)))
    for i,m in enumerate(ims): o.paste(m,(i%c*w,i//c*h))
    o.save(out)
