import re
G='A:/Projects/OpenWord/backend/course-src/grammar/'
def setpat(l,m):
    r=open(G+l+'.txt',encoding='utf8').read().split('\n')
    for i,x in enumerate(r):
        if i+1 in m:
            p=x.split(' || '); assert len(p)==6,(l,i); p[5]=m[i+1]; r[i]=' || '.join(p)
    open(G+l+'.txt','w',encoding='utf8',newline='\n').write('\n'.join(r))
setpat('ko',{2:'k:jxt',3:'k:jcs',4:'k:jco',7:'k:jca:에|에서',11:'k:jxc:도|만',20:'t:([가-힣]*(?:[아어해워빠파라]서)|(?<![{P}])니까|때문에) '})
tok=lambda w:'m:(?:^| )('+w+')/'
setpat('ja',{2:'m:(?:^| )(は)/は/ADP',3:tok('を'),5:tok('の'),8:'m:(?:^| )(が)/が/ADP',9:'m:(?:^| )(に|で)/(?:に|で)/ADP',13:tok('も|だけ'),14:'m:(?:^| )(た|だ|でし)/た/AUX' ,15:'m:(?:^| )(ない)/',26:'t:(と思|と言|って言)'})
setpat('zh',{1:tok('是'),3:tok('不'),5:tok('的'),10:tok('想|要'),11:tok('会|能|可以'),13:tok('也|都'),14:tok('了'),18:tok('得'),19:tok('比'),20:tok('最'),25:tok('从|到'),26:tok('给|跟|对'),29:tok('把'),30:tok('被'),33:tok('着'),42:tok('让|使')})
p='tools/ladder.py'; s=open(p,encoding='utf8').read()
s=s.replace("def spans(pat, s):\n","""BATCHIM_B = ''.join(chr(c) for c in range(0xAC00, 0xD7A4) if (c - 0xAC00) % 28 == 17)
def spans(pat, s):
    if pat[:2] == 'k:':                      # a Korean particle, by the tag of the last part of the word
        _, tag, *only = pat.split(':'); pos = 0
        for t in s['raw']:
            a = s['t'].find(t[0], pos)
            if a < 0: return None
            pos = a + len(t[0]); parts, tags = t[1].split('+'), t[5].split('+')
            if len(parts) > 1 and len(parts) == len(tags) and tags[-1] == tag and t[0].endswith(parts[-1]) and len(t[0]) > len(parts[-1]) and (not only or parts[-1] in only[0].split('|')): return pos - len(parts[-1]), pos
        return None
""",1)
s=s.replace("'pat': p[5], 'hit'","'pat': p[5].replace('{P}', BATCHIM_B), 'hit'")
s=s.replace("def wrong_forms(g, right):","""FAMILY = {'ko': ['은 는 이 가 을 를 에 에서 도 만'], 'ja': ['は が を に で も の と へ から だけ'], 'ur': ['کا کی کے میں پر سے کو تک نے', 'ہوں ہے ہیں ہو', 'تھا تھی تھے', 'آپ تم میں وہ ہم', 'میرا میری میرے', 'لیکن کیونکہ اگر کہ'],
          'zh': ['的 得 地 了 着 过', '在 从 到 给 跟 对 比 把 被', '很 不 也 都 没 最 太', '会 能 可以 要 想 应该 必须', '让 使 被 给']}.get(L, [])
def wrong_forms(g, right):
    for fam in FAMILY:
        fam = fam.split()
        if right in fam: return random.Random(right + str(len(g['hit'])) + str(c)).sample([x for x in fam if x != right], min(4, len(fam) - 1))
    return other_forms(g, right)
def other_forms(g, right):""",1)
s=s.replace("GP = []\n","GP = []; c = 0\n",1)
s=s.replace("macron(romaji(","wa(romaji(").replace("JAP = {'は'","wa = lambda s: macron(s.replace('konnichiha', 'konnichiwa').replace('konbanha', 'konbanwa'))\nJAP = {'は'")
open(p,'w',encoding='utf8').write(s)
p='tools/compile.py'; s=open(p,encoding='utf8').read()
s=s.replace(", 100000) if L"," , 140000) if L")
s=s.replace("read = m.group(1) if m else ''\n","read = m.group(1) if m else ''\n            read = {('私', 'ワタクシ'): 'ワタシ', ('明日', 'アス'): 'アシタ', ('昨日', 'サクジツ'): 'キノウ', ('何時', 'イツ'): 'ナンジ', ('日本', 'ニッポン'): 'ニホン', ('今日', 'コンニチ'): 'キョウ', ('一人', 'イチニン'): 'ヒトリ', ('二人', 'ニニン'): 'フタリ'}.get((s, read), read)\n")
s=s.replace("    if POSC[l]['PROPN'] > .35","    if L == 'ko' and l in ('에', '와', '아', '가', '도', '만', '의', '은', '는', '을', '를', '로'): continue\n    if not SCRIPT and l not in FW and l not in SURF[l] and SURF[l].most_common(1)[0][0].lower() in FW: continue\n    if POSC[l]['PROPN'] > .35")
open(p,'w',encoding='utf8').write(s)
