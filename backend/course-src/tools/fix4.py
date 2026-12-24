p='tools/tag.py'; s=open(p,encoding='utf8').read()
s=s.replace("if L == 'zh':\n    # The","""    for i, l in enumerate(open('A:/Projects/OpenWord/backend/course-src/sentences-ko.txt', encoding='utf8')):
        if not l.startswith('#'): t, en = l.strip().split(' | '); rows.append([-100000 - i, t, [en], [], 6, 0])
if L == 'zh':
    # The""",1)
s=s.replace("0 if r[4] == 5 else 1","0 if r[4] >= 5 else 1").replace("rank = lambda r: (","rank = lambda r: (r[4] != 6, ")
s=s.replace("keep = []\nfor r in rows:\n","keep = []\nif L == 'ko': rows = [r for i, r in enumerate(rows) if r[1] not in {x[1] for x in rows[:200]} or i < 200]\nfor r in rows:\n")
open(p,'w',encoding='utf8').write(s)
p='tools/compile.py'; s=open(p,encoding='utf8').read()
s=s.replace("    for r in rows: r[1] = ur_plain(r[1])","""    MINE = {}; known = set()
    for i, l in enumerate(open(SRC + 'sentences-ur.txt', encoding='utf8')):
        if l.startswith('#'): continue
        t, rom, en = l.strip().split(' | '); t = ur_plain(t); MINE[t] = rom; rows.append([-100000 - i, t, [en], [], 6, 0, None])
        known |= set(re.findall(r'[^\\s۔،؟!]+', t))
    okword = lambda w: w in D or w in FORM or w in known or w in URF or w in ('ٹام', 'مریم', 'ہے')
    BADUR = re.compile(r'(رہا|رہی) ہیں[؟۔]|رہے ہے|(ا|ی) ہیں؟|یے۔|[ٴ]|‏|(میں|سے|پر) ہیں؟$| ؟')
    seen_ur = set(MINE); rows = [r for r in rows if r[4] == 6 or not BADUR.search(ur_plain(r[1])) and ur_plain(r[1]) not in seen_ur and all(okword(w) for w in re.findall(r'[^\\s۔،؟!?.,]+', ur_plain(r[1])))]
    say('usable urdu', len(rows))
    for r in rows: r[1] = ur_plain(r[1])""")
s=s.replace("'nat': r[4] == 5,","'nat': r[4] >= 5, 'mine': r[4] == 6,")
open(p,'w',encoding='utf8').write(s)
p='tools/ladder.py'; s=open(p,encoding='utf8').read()
s=s.replace("    if k in used.keys(): x += 1.2","    if s['mine']: x -= 5\n    if k in used.keys(): x += 1.2")
s=s.replace("    if L == 'ur':\n        o = ''\n","    if L == 'ur':\n        if s['t'] in MINE: return MINE[s['t']]\n        o = ''\n")
s=s.replace("if CJK:\n        o['k']","if s['mine']: o['q'] = 1\n    if CJK:\n        o['k']")
open(p,'w',encoding='utf8').write(s)
