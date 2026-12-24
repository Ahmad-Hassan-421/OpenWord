import bz2,sys,os,re
def pairs(l):
    eng={}
    links={}
    for r in bz2.open(f'src/{l}-eng.bz2','rt',encoding='utf8'):
        a,b=r.split('\t')[:2]; links.setdefault(int(a),[]).append(int(b))
    return links
for l in sys.argv[1:]:
    s={}
    for r in bz2.open(f'src/{l}.tsv.bz2','rt',encoding='utf8'):
        p=r.rstrip('\n').split('\t'); s[int(p[0])]=(p[2],p[3])
    k=pairs(l); print(l,len(s),'linked',sum(1 for i in s if i in k))
    from collections import Counter
    print(Counter(v[1] for i,v in s.items() if i in k).most_common(8))
    import random; random.seed(1)
    for i in random.sample([i for i in s if i in k],14): print(' ',s[i][0])
