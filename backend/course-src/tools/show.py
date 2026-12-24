import json,sys
L=sys.argv[1]; d=json.load(open(f'out/{L}.json',encoding='utf8')); chs=[c for b in d for c in b['chapters']]
for n in map(int,sys.argv[2:]):
    c=chs[n-1]; print(f"=== {n} {c['cefr']} {c['topic']} | G: {c['g'] and (c['g']['t'],c['g']['new'])}")
    for w in c['words']:
        print(' *',w['w'],w.get('r',''),'=',w['m'],'/',w.get('m2'),w['p'],'|',w.get('f'),'|',w.get('c'),w.get('pp'),w.get('d',''))
        for i in w['s']: print('      ',c['sents'][i]['t'],'—',c['sents'][i]['e'], '|', c['sents'][i].get('r',''))
    for g in c['gs'][:4]: print('  g',g['t'][:g['h'][0]]+'['+g['t'][g['h'][0]:g['h'][1]]+']'+g['t'][g['h'][1]:],g['x'],'—',g['e'])
    print('  rev',c['rev'][:6]); 
    for r in c['rs'][:3]: print('  r',r['t'],'—',r['e'])
    if c.get('read'): print('  READ',c['read']['t'],'—',c['read']['e'])
