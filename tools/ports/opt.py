"""For berths whose way touches something: tries other ends of the way and other basins, asks the app's own test each time, keeps the best (chosen.json)."""
from hullway import *; import turn,subprocess,shutil,contextlib,io
def app():
    subprocess.run([sys.executable,HERE+'/put.py'],check=True,stdout=subprocess.DEVNULL)
    for a in (['build'],['ways',OUT+'/turns.txt']):
        with open(OUT+'/ways.log','w') as f: subprocess.run(['bash',R+'/tools/look/look.sh']+a,check=True,stdout=f)
def mine(): return {k for k in {l.split()[0] for l in open(OUT+'/turns.txt')}-set(LEAVE) if os.path.exists(f'{OUT}/f/{k}.pkl')}   # ports worked on here
def score(ks):
    q={}; wrong={}
    for l in open(OUT+'/turns.txt'):
        k=l.split()[0]
        if k in ks: q.setdefault(k,[]).append(l.strip())
    for l in open(OUT+'/ways.log'):
        if l.startswith('WRONG'): k,i=l.split()[1:3]; wrong[(k,int(i))]=30
    s={}; IX={}
    for k in list(q):
        o=pickle.load(open(f'{OUT}/f/{k}.pkl','rb')); IX[k]=[i for i,t in enumerate(o['t'][:len(o['b'])]) if t]
        if len(IX[k])!=1+max(int(l.split()[1]) for l in q[k]): del q[k]   # no way at all this time: the old rows are still there
    with cf.ProcessPoolExecutor(4) as p:
        for k,o in p.map(port,q.items()):
            for w,b,m,X,Y,h,off in o: j=int(w.split()[1]); i=IX[k][j]; s[(k,i)]=max(s.get((k,i),0),b if b>3 else 0,wrong.get((k,j),0))
    return s
def bas(a):
    k,var,B=a; 
    if var is None: return k,{}
    need,skip=var; r=turn.turnat(k,need,skip); return k,{i:(X,Y) for X,Y,w in r[1] for i in w}
if __name__=='__main__' and '-s' in sys.argv:   # APP only: write, test, print what touches
    app(); s=score(mine()); print({'%s %d'%q:v for q,v in s.items() if v})
elif __name__=='__main__':
    CF=HERE+'/chosen.json'; ch=json.load(open(CF)) if os.path.exists(CF) else {}
    app() if '-n' not in sys.argv else 0
    every=mine(); s=score(every); bad={q for q,v in s.items() if v}; ks=sorted({k for k,i in bad}); print('start',len(bad),'berths',ks,flush=True)
    cur={}
    for k in ks:
        n=len(pickle.load(open(f'{OUT}/f/{k}.pkl','rb'))['b']); b=pickle.load(open(f'{OUT}/b/{k}.pkl','rb')); z={i:(X,Y) for X,Y,w in b for i in w}
        for i in range(n): cur[(k,i)]=dict(end=ch.get(k,{}).get(str(i),{}).get('end','side'),basin=z.get(i))
    best={q:(s.get(q,0),dict(cur[q])) for q in cur}; first={q:cur[q]['basin'] for q in cur}
    def write(st):
        c=dict(ch)
        for (k,i),v in st.items(): c.setdefault(k,{}); c[k]=dict(c[k]); c[k][str(i)]=dict(end=v['end'],basin=[float(z) for z in v['basin']] if v['basin'] else None)
        json.dump(c,open(CF,'w'))
    sig={k:str([(q,cur[q]['end']) for q in sorted(cur) if q[0]==k]) for k in ks}
    for end in ('+','-','near'):
        for bv in ('same','next'):
            if end=='side' and bv=='same': continue
            todo=[q for q in best if best[q][0]>0]
            if not todo: break
            kk=sorted({k for k,i in todo}); tr={q:dict(best[q][1]) for q in best}
            for q in todo: tr[q]['end']=end
            write(tr); sg={k:str([(q,tr[q]['end']) for q in sorted(tr) if q[0]==k]) for k in kk}; rn=[k for k in kk if sig.get(k)!=sg[k]]; sig.update(sg)
            with cf.ProcessPoolExecutor(4) as p:
                list(p.map(one,rn))
                if bv!='same':
                    jobs=[(k,None if bv=='none' else ((205,[first[q] for q in todo if q[0]==k and first[q]]) if bv=='next' else (260,[])),0) for k in kk]
                    res=dict(p.map(bas,jobs))
                    for q in todo: tr[q]['basin']=res[q[0]].get(q[1])
            for k in kk:
                n=[i for (a,i) in tr if a==k]; pickle.dump([(*tr[(k,i)]['basin'],[i]) for i in n if tr[(k,i)]['basin']],open(f'{OUT}/b/{k}.pkl','wb'))
            app(); s=score(set(kk))
            for q in todo:
                v=s.get(q,99)+(1.5 if bv=='none' else 0)
                if v<best[q][0]: best[q]=(0 if v<2 and bv=='none' else v,dict(tr[q]))
            print(end,bv,'left',sum(v[0]>0 for v in best.values()),flush=True)
    write({q:v[1] for q,v in best.items()}); 
    with cf.ProcessPoolExecutor(4) as p: list(p.map(one,ks))
    for k in ks: pickle.dump([(*best[q][1]['basin'],[q[1]]) for q in best if q[0]==k and best[q][1]['basin']],open(f'{OUT}/b/{k}.pkl','wb'))
    app(); s=score(every); print('END',{'%s %d'%q:v for q,v in s.items() if v})
