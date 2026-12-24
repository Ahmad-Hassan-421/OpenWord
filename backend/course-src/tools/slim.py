# Streams one Wiktionary extract and keeps only what the course needs.
import sys,json,zlib,urllib.request,gzip,time
name,code,url=sys.argv[1:4]
DROP={'table-tags','inflection-template','class'}
BADS={'obsolete','archaic','dated','rare','vulgar','slang','offensive','derogatory','historical','dialectal','misspelling','nonstandard'}
def lines(u):
    with (gzip.open(u,'rb') if u.endswith('.gz') else open(u,'rb')) as f: yield from f
n=k=0; out=gzip.open(f'work/d_{code}.jsonl.gz','wt',encoding='utf8',compresslevel=3)
for l in lines(url):
    n+=1
    try:e=json.loads(l)
    except Exception: continue
    ss=[]
    for s in e.get('senses',[]):
        g=s.get('glosses')
        if not g: continue
        t=s.get('tags',[]); f=(s.get('form_of') or s.get('alt_of') or [{}])[0].get('word')
        o={'g':g[-1][:160]}
        if len(g)>1:o['p']=g[0][:80]
        if t:o['t']=t
        if f:o['f']=f
        ss.append(o)
        if len(ss)>=8: break
    if not ss: continue
    fs=[[f['form'],f.get('tags',[])]+([f['roman']] if f.get('roman') else []) for f in e.get('forms',[]) if f.get('form') and f['form']!='-' and not DROP&set(f.get('tags',[]))][:140]
    o={'w':e['word'],'pos':e.get('pos'),'s':ss}
    if fs:o['f']=fs
    h=e.get('head_templates')
    if h:o['h']=h[0].get('expansion','')[:200]
    snd=[x for x in e.get('sounds',[]) if x.get('zh_pron') or x.get('other') or x.get('roman')]
    if code=='zh':
        p=[x['zh_pron'] for x in e.get('sounds',[]) if x.get('zh_pron') and 'Pinyin' in x.get('tags',[]) and ('Mandarin' in x.get('tags',[]))]
        if p:o['py']=p[0]
    if e.get('synonyms'):o['syn']=[x['word'] for x in e['synonyms'][:5]]
    out.write(json.dumps(o,ensure_ascii=False)+'\n'); k+=1
out.close(); print(code,n,k,flush=True)
