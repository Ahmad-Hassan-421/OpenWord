"""Example sentences with a translation that Wiktionary has: a second source for Korean and Urdu. usage: examples.py <gz> <code>"""
import gzip, sys, json, re
src, L = sys.argv[1:3]; seen=set(); n=0
with gzip.open(f'work/x_{L}.jsonl.gz','wt',encoding='utf8') as o:
    for r in gzip.open(src,'rb'):
        d=json.loads(r)
        for s in d.get('senses',[]):
            if set(s.get('tags',[]))&{'vulgar','offensive','archaic','obsolete','derogatory','slur','literary'}: continue
            for e in s.get('examples',[]):
                t,en=e.get('text','').strip(), (e.get('english') or e.get('translation') or '').strip()
                if e.get('type')=='quotation' or e.get('ref'): continue
                if t and en and t not in seen: seen.add(t); n+=1; o.write(json.dumps([t,en,e.get('roman',''),d['word']],ensure_ascii=False)+'\n')
print(L,n)
