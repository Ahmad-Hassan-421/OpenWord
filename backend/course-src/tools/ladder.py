# Continues compile.py: S, BY, POSC, SURF, D, MEAN, meaning(), CORE, find(), good ...
WPC = 6 if L in ('ko', 'ur', 'zh', 'en') else 8
CLOSED = {'ADP', 'PRON', 'DET', 'AUX', 'PART', 'CCONJ', 'SCONJ', 'CONJ', 'NUM', 'PROPN', 'PUNCT', 'INTJ', 'X', 'SYM'}
top40 = {l for l, _ in Counter({l: len(k) for l, k in BY.items()}).most_common(30)}
free = {l for l in BY if POSC[l].most_common(1)[0][0] in CLOSED - {'X'}} | top40
for s in S: s['cl'] = [t[1] for t in s['tk'] if t[2] not in ('PUNCT', 'PROPN', 'NUM') and t[1] not in free]
intro = {}; chapters = []
# Korean and Urdu have few sentences, so there one may come back a few times, far apart.
LIMIT = {'ko': 2, 'ur': 3}.get(L, 1)
class Used(dict):
    now = 0
    def __contains__(self, k):
        u = self.get(k); return bool(u) and (u[0] >= LIMIT or self.now - u[1] < 12)
    def __ior__(self, ks):
        for k in ks: self.add(k)
        return self
    def add(self, k):
        u = self.get(k)
        if u and u[1] == self.now: return
        self[k] = ((u[0] if u else 0) + 1, self.now)
used = Used()

def reading_ja(l):
    c = Counter()
    for k in BY.get(l, ())[:80]:
        for t in S[k]['tk']:
            if t[1] == l and t[0] == l and t[4]: c[t[4]] += 1
    if c: return c.most_common(1)[0][0]
    for p, s, e in D.get(l, ()):
        for f in e.get('f', []):
            if 'romanization' in f[1]: return '=' + f[0]
if L == 'zh':
    from pypinyin import pinyin, Style, load_phrases_dict
    def py(ws): return ' '.join(''.join(x[0] for x in pinyin(w, style=Style.TONE, neutral_tone_with_five=False)) for w in ws)
if L == 'ur':
    ROM = {}
    for w, es in D.items():
        for p, _, e in es:
            if e.get('rom'): ROM.setdefault(w, e['rom'])
            for f in e.get('f', []):
                if len(f) > 2 and f[2] and not re.search(r'[,/ ]', f[2]): ROM.setdefault(ur_plain(f[0]), f[2])
    ROM.update({'میں': 'maiṉ', 'وہ': 'woh', 'یہ': 'yeh', 'ہے': 'hai', 'ہیں': 'hain', 'ہوں': 'hoon', 'ہو': 'ho', 'نے': 'ne', 'کو': 'ko', 'سے': 'se', 'کا': 'ka', 'کی': 'ki', 'کے': 'ke', 'پر': 'par', 'اس': 'us', 'ان': 'un', 'کیا': 'kya', 'اور': 'aur', 'تھا': 'tha', 'تھی': 'thi', 'تھے': 'the', 'گا': 'ga', 'گی': 'gi', 'گے': 'ge', 'آپ': 'aap', 'نہیں': 'nahin', 'مجھے': 'mujhe', 'تم': 'tum', 'ہم': 'hum', 'بھی': 'bhi', 'ٹام': 'Tom', 'ٹوم': 'Tom', 'میری': 'meri', 'کہ': 'keh', 'تو': 'to'})
    simple = lambda r: re.sub('[ʔʕʿʾ]', '', re.sub(r'aa\\b', 'a', re.sub(r'ee\\b', 'i', urrom(r))))
    urrom = lambda r: (unicodedata.normalize('NFC', r).replace('ch', 'chh').replace('c', 'ch').replace('ś', 'sh').replace('ā', 'aa').replace('ī', 'ee').replace('ū', 'oo').replace('ṭ', 't').replace('ḍ', 'd').replace('ṛ', 'r').replace('x', 'kh').replace('ġ', 'gh').replace('ṅ', 'n').replace('ñ', 'n').replace('ã', 'an').replace('ẽ', 'en').replace('õ', 'on').replace('ĩ', 'in').replace('ũ', 'un').replace('č', 'ch').replace('š', 'sh').replace('ʰ', 'h').replace('͠', '').replace('ŋ', 'n').replace('ē', 'e').replace('ō', 'o').replace('ṉ', 'n').replace('ẖ', 'h').replace('ṇ', 'n'))
def translit_word(w, read=None):
    if L == 'ja':
        r = read or reading_ja(w)
        return None if not r else r[1:] if r[0] == '=' else wa(romaji(r))
    if L == 'zh': return py([w])
    if L == 'ko': return romanize_ko(w)
    if L == 'ur': return read or (simple(ROM[w]) if w in ROM else None)
wa = lambda s: macron(s.replace('konnichiha', 'konnichiwa').replace('konbanha', 'konbanwa'))
JAP = {'は': 'wa', 'へ': 'e', 'を': 'o'}
def translit(s):
    tk = s['tk']
    if L == 'ja':
        o = ''
        for t in tk:
            if t[2] == 'PUNCT': o = o.rstrip() + {'。': '.', '、': ', ', '？': '?', '！': '!'}.get(t[0], ' ') + ' '; continue
            if t[2] in ('ADP', 'PART') and t[0] in JAP: o += JAP[t[0]] + ' '
            else:
                r = t[4] or (t[0] if re.match('^[ぁ-んァ-ヶー]+$', t[0]) else None)
                if not r: return None
                o += wa(romaji(r)) + ' '
        o = re.sub(r'\s+([.,?!])', r'\1', re.sub(r'\s+', ' ', o)).strip()
        return None if re.search('[ぁ-んァ-ヶ一-龥]', o) else o[:1].upper() + o[1:]
    if L == 'zh':
        o = ''
        for t in tk: o += {'。': '. ', '，': ', ', '？': '? ', '！': '! ', '、': ', '}.get(t[0], ' ') if t[2] == 'PUNCT' or re.match(r'^\W+$', t[0]) else ' ' + py([t[0]])
        o = re.sub(r'\s+([.,?!])', r'\1', re.sub(r'\s+', ' ', o)).strip(); return o[:1].upper() + o[1:]
    if L == 'ko': o = romanize_ko(s['t']); return o[:1].upper() + o[1:]
    if L == 'ur':
        if s['t'] in MINE: return MINE[s['t']]
        o = ''
        for t in tk:
            if t[2] == 'PUNCT': o = o.rstrip() + {'۔': '.', '،': ',', '؟': '?'}.get(t[0], t[0]) + ' '; continue
            if t[0] not in ROM: return None
            o += simple(ROM[t[0]]) + ' '
        o = o.strip(); return o[:1].upper() + o[1:]
PUNC = {'.', ',', '!', '?', '。', '、', '，', '？', '！', '؟', '۔', '،'}
# A Tatoeba sentence is well known for its odd ones; a dry list of what makes a sentence poor teaching material.
ODD = re.compile(r"\b(die[ds]?|dead|death|blood\w*|gun|guns|shot|shoot|weapon\w*|war|toilet|wife beat|hell|prison|jail|cancer|funeral|corps?e|poison\w*|execut\w*|widow|cigarettes?|beer|wine|whisky|vodka|smok\w+)\b", re.I)
def out_sentence(k):
    s = S[k]; o = {'t': s['t'], 'e': s['en'][0] if s['en'] else ''}
    if s['mine']: o['q'] = 1
    if CJK:
        o['k'] = [t[0] for t in s['tk']]
        if ''.join(o['k']) != s['t']: return None
    if len(s['en']) > 1: o['a'] = s['en'][1:4]
    if s['alt']: o['b'] = s['alt'][:3]
    if SCRIPT:
        r = translit(s)
        if r: o['r'] = r
    return o
def target_len(c): return (3.6 + 8.4 * min(1, (c / 420)) ** .75) * {'ko': .62, 'zh': .85, 'ja': .9, 'ur': 1.1}.get(L, 1)
def cost(k, c, now, tl):
    s = S[k]; unk = 0; fresh = 0; near = 0
    for l in s['cl']:
        i = intro.get(l)
        if l in now: near += 1
        elif i is None: unk += 1
        elif c - i <= 40: fresh += 1
    x = 3.2 * unk + .42 * abs(s['n'] - tl) + (1.8 if c < 60 else .9) * s['name'] + (0 if s['nat'] else .8) - .5 * min(near, 3) - .25 * min(fresh, 2) + (1.6 if ODD.search(' '.join(s['en']) or s['t']) else 0) + (2 if s['long'] else 0)
    if s['mine']: x -= 5
    if k in used.keys(): x += 1.2
    if s['n'] < 3: x += 2.2 if c > 12 else .8
    return x, unk
def pick(ks, c, now, want, maxunk, taken):
    tl = target_len(c)
    ks = [k for k in ks if k not in used and k not in taken and not S[k]['long'] and S[k]['n'] <= tl * 1.75 + 2]
    if len(ks) > 500: ks = random.Random(len(ks)).sample(ks, 500)
    sc = sorted((cost(k, c, now, tl) + (k,) for k in ks))
    res = []; sig = []
    for x, unk, k in sc:
        if unk > maxunk: continue
        ws = {t[0].lower() for t in S[k]['tk'] if t[2] != 'PUNCT'}
        if any(len(ws & o) >= .6 * min(len(ws), len(o)) for o in sig): continue        # too similar to one we have
        res.append(k); sig.append(ws)
        if len(res) == want: break
    return res
# ---- words that go together
PAIR = {'VERB': {'NOUN', 'ADV'}, 'NOUN': {'VERB', 'ADJ'}, 'ADJ': {'NOUN'}, 'ADV': {'VERB', 'ADJ'}}
CO = defaultdict(Counter); PREP = defaultdict(Counter)
goodset = set(good) | {l for c in CORE for l in lowered.get(c['bare'].lower(), ())}
for s in S:
    tk = [t for t in s['tk'] if t[2] != 'PUNCT']
    for i, a in enumerate(tk):
        if a[1] not in goodset: continue
        for b in tk[max(0, i - 3):i + 4]:
            if b[1] != a[1] and b[1] in goodset and b[1] not in top40 and b[2] in PAIR.get(a[2], ()): CO[a[1]][b[1]] += 1
        if a[2] == 'VERB' and L in ('de', 'es', 'fr', 'it', 'pt', 'en'):
            for b in tk[i + 1:i + 2]:
                if b[2] == 'ADP': PREP[a[1]][b[1]] += 1
def collocates(l):
    n = len(BY.get(l, ())); o = []
    for b, c in CO[l].most_common(60):
        lift = c * NS / (n * max(1, len(BY[b])))
        if c >= 3 and lift >= 4 and meaning(b): o.append((c * min(lift, 40) ** .5, b))
    o.sort(reverse=True)
    r = [[(with_article(L, gender(L, MEAN[b][3]), b) if L in ART and MEAN[b][2] == 'NOUN' else b), MEAN[b][0]] for _, b in o[:3]]
    return [x for x in r if L != 'en'] if L != 'en' else [[b, ''] for _, b in o[:3]]
def entry_note(l, pos, e):
    if L == 'ko' and pos in ('VERB', 'ADJ'):
        a, b = form(e, 'indicative', 'informal', 'non-past', 'polite'), form(e, 'indicative', 'informal', 'past', 'polite')
        return f'Polite: {a} ({romanize_ko(a)})' + (f' · past: {b}' if b else '') if a else None
    if L == 'ja' and pos == 'VERB': return ja_verb_note(l, 'ichidan' in ' '.join(t for s in e['s'] for t in s.get('t', [])) or 'ichidan' in e.get('h', ''))
    try: n = forms_note(L, e, pos)
    except Exception: n = None
    return n or None
def core_entry(c):
    want = 'VERB' if c['m'].startswith('to ') else None
    ls = sorted(lowered.get(c['bare'].lower(), ()), key=lambda l: -len(BY[l])) or [c['bare']]
    for l in ls + [c['bare']]:
        es = D.get(l, []); es = [x for x in es if (x[0] == want if want else x[0] != 'VERB')] or es
        if es: 
            hs = set(heads(c['m'])); es = sorted(es, key=lambda x: -any(hs & set(re.findall('[a-z]+', s['g'].lower())) for s in x[1][:6]))
            return ls[0], es[0]
    return ls[0], None
def make_word(l, show, m, second, pos, e, read, ks, topic=None):
    w = {'w': show, 'm': m, 'p': pos}
    if second: w['m2'] = second
    if SCRIPT:
        r = read if L == 'ur' and read else translit_word(l if L != 'ja' else show, read)
        if r: w['r'] = r
        if L == 'ja' and read and read != show: w['y'] = read
        elif L == 'ja':
            y = reading_ja(l)
            if y and y[0] != '=' and hira(y) != show and re.search('[一-龥]', show): w['y'] = hira(y)
    n = e and entry_note(l, pos, e)
    if n: w['f'] = n
    c = collocates(l) if pos in ('NOUN', 'VERB', 'ADJ') else None
    if c: w['c'] = c
    if PREP[l]:
        b, k = PREP[l].most_common(1)[0]; n = len(BY[l])
        if k >= 4 and k / n >= .3 and pos == 'VERB': w['pp'] = b
    w['s'] = ks; return w

# ---- grammar points and the sentences that show them
GP = []; c = 0
def trim(t, a, b):
    while b > a and re.match(r'[\s.,!?;:。、，？！؟۔،]', t[b - 1]): b -= 1
    while a < b and re.match(r'[\s¿¡]', t[a]): a += 1
    return (a, b) if b > a else None
BATCHIM_B = ''.join(chr(c) for c in range(0xAC00, 0xD7A4) if (c - 0xAC00) % 28 == 17)
def spans(pat, s):
    if pat[:2] == 'k:':                      # a Korean particle, by the tag of the last part of the word
        _, tag, *only = pat.split(':'); pos = 0
        for t in s['raw']:
            a = s['t'].find(t[0], pos)
            if a < 0: return None
            pos = a + len(t[0]); parts, tags = t[1].split('+'), t[5].split('+')
            if len(parts) > 1 and len(parts) == len(tags) and tags[-1] == tag and t[0].endswith(parts[-1]) and len(t[0]) > len(parts[-1]) and (not only or parts[-1] in only[0].split('|')): return pos - len(parts[-1]), pos
        return None
    if pat[:2] == 't:':
        m = re.search(pat[2:], s['t'], re.I)
        return m and m.lastindex and m.start(1) >= 0 and trim(s['t'], m.start(1), m.end(1)) or None
    line = ' '.join('/'.join(x.replace(' ', '_').replace('/', '_') or '_' for x in t[:4]) for t in s['raw'])
    m = re.search(pat[2:], line)
    if not m: return None
    one = m.lastindex and m.group(1) is not None
    g = m.start(1) if one else m.start(); i = line[:g].count(' '); j = i + (m.group(1) if one else m.group(0)).strip().count(' ')
    pos = 0; st = []
    for t in s['raw']:
        a = s['t'].find(t[0], pos)
        if a < 0: return None
        st.append((a, a + len(t[0]))); pos = a + len(t[0])
    return (st[i][0], st[min(j, len(st) - 1)][1]) if i < len(st) else None
for r in open(SRC + f'grammar/{L}.txt', encoding='utf8'):
    p = [x.strip() for x in r.rstrip('\n').split(' || ')]
    if len(p) != 6: continue
    GP.append({'cefr': p[0], 't': p[1], 'x': p[2], 'ex': p[3], 'en': p[4], 'pat': p[5].replace('{P}', BATCHIM_B), 'hit': []})
for k, s in enumerate(S):
    if s['long'] or s['n'] > 16: continue
    for g in GP:
        if len(g['hit']) > 6000 : continue
        try: sp = spans(g['pat'], s)
        except re.error as err: say('BAD PATTERN', g['t'], err); g['pat'] = 't:(?!)'; continue
        if sp and sp[1] > sp[0]: g['hit'].append((k, sp))
for g in GP:
    g['forms'] = Counter(S[k]['t'][a:b].lower() for k, (a, b) in g['hit'])
say('grammar', len(GP), 'few examples:', [(g['t'], len(g['hit'])) for g in GP if len(g['hit']) < 25])
LEMFORMS = defaultdict(Counter)
for l, c in SURF.items():
    for f, n in c.items(): LEMFORMS[f.lower()][l] += n
small = [w for w, (a, b) in FW.items() if not re.match(r'the\b|a \(|\(', a) and "'" not in w and w in lowered and len(w) > (1 if SCRIPT else 2)]
FAMILY = {'ko': ['은 는 이 가 을 를 에 에서 도 만'], 'ja': ['は が を に で も の と へ から だけ'], 'ur': ['کا کی کے میں پر سے کو تک نے', 'ہوں ہے ہیں ہو', 'تھا تھی تھے', 'آپ تم میں وہ ہم', 'میرا میری میرے', 'لیکن کیونکہ اگر کہ'],
          'zh': ['的 得 地 了 着 过', '在 从 到 给 跟 对 比 把 被', '很 不 也 都 没 最 太', '会 能 可以 要 想 应该 必须', '让 使 被 给']}.get(L, [])
def wrong_forms(g, right):
    for fam in FAMILY:
        fam = fam.split()
        if right in fam: return random.Random(right + str(len(g['hit'])) + str(c)).sample([x for x in fam if x != right], min(4, len(fam) - 1))
    return other_forms(g, right)
def other_forms(g, right):
    """Other forms for the blank: first of the same word, then what else fills this gap in the language."""
    o = []
    for l, _ in LEMFORMS[right.lower()].most_common(1):
        o += [f for f, n in SURF[l].most_common(9) if f.lower() != right.lower() and n >= 2]
    o = o[:2] if len(g['forms']) > 3 else o[:4]
    o += [f for f, n in g['forms'].most_common(12) if f != right.lower() and abs(len(f) - len(right)) < 9 and n > 1]
    if len(o) < 3: o += random.Random(right).sample(small, min(6, len(small)))
    r = []
    for f in o:
        f = f[:1].upper() + f[1:] if right[:1].isupper() and not SCRIPT else f
        if f.lower() != right.lower() and f not in r: r.append(f)
    return r[:4]

# ---- build
N_FREQ = len(good)
total = min(MAXCH, (len(CORE) + N_FREQ) // WPC)
HALF = WPC // 2
queue = [('core', c) for c in CORE] + [('v', l) for l in good]
late = []; dropped = 0; qi = 0
base = min(500, total)
BANDS = {'A1': (0, .125), 'A2': (.125, .31), 'B1': (.31, .64), 'B2': (.64, .95)}
sched = {}
for lv, (a, b) in BANDS.items():
    gs = [g for g in GP if g['cefr'] == lv]
    for j, g in enumerate(gs):
        c = int(a * base + (b - a) * base * j / max(1, len(gs))) + 1
        while c in sched: c += 1
        sched[c] = g
learned = []
def cefr(c):
    w = c * WPC; r = c / base if total < 500 else None
    if r is not None and total < 300: return 'A1' if w <= 420 else 'A2' if w <= 1100 else 'B1'
    return 'A1' if w <= 500 else 'A2' if w <= 1200 else 'B1' if w <= 2600 else 'B2' if w <= 5000 else 'C1'
longs = [k for k, s in enumerate(S) if (s['long'] or (len(re.findall(r'[.!?。！？؟۔]', s['t'])) >= 2 and len(s['t']) >= {'ja': 30, 'zh': 22, 'ko': 32, 'ur': 45}.get(L, 70))) and not ODD.search(' '.join(s['en'][:1]) or s['t']) and '"' not in s['t'] and len(s['t']) < 330]
say('readings', len(longs), 'chapters planned', total)
usedlong = set(); c = 0; history = []
while c < total:
    c += 1; used.now = c; words = []; now = set(); taken = set(); titles = []
    while len(words) < WPC and (qi < len(queue) or late):
        due = [x for x in late if x[0] <= c]
        if due and len(words) >= 2: x = due[0]; late.remove(x); kind, item, tries = x[1], x[2], x[3]
        elif qi < len(queue): kind, item = queue[qi]; tries = 0; qi += 1
        elif late: x = late.pop(0); kind, item, tries = x[1], x[2], 9
        else: break
        if kind == 'core':
            l, ent = core_entry(item); ks = find(item['bare'])
            if L != 'en':
                hs = [bases(h) for h in heads(item['m'])]
                proved = [k for k in ks if all(h & S[k]['es'] for h in hs)]
                ks = proved if len(proved) >= 2 else ks
            now.add(l); got = pick(ks, c, now, 3, 3 if c < 12 else 2, taken)
            if len(got) < 3: got += pick(ks, c, now, 3 - len(got), 6, taken | set(got))
            pos = ent[0] if ent else 'WORD'
            w = make_word(l, item['show'], item['m'], None, pos, ent and ent[2], item['read'], got, item['topic'])
            intro[l] = c; taken |= set(got); words.append((w, l)); titles.append(item['topic'])
        else:
            l = item; m = MEAN[l]
            if l in intro or any(m[0] == w['m'] for w, _ in words): 
                if l not in intro and tries < 3: late.append((c + 3, kind, item, tries + 1))
                continue
            now.add(l); mu = 1 if c > 40 else 2
            ks = [k for k in BY[l]]
            # only sentences whose translation shows the meaning that we teach
            if L != 'en' and l not in FW:
                hs = [bases(h) for h in heads(m[0])] ; hs2 = [bases(h) for h in heads(m[1])] if m[1] else None
                ks = [k for k in ks if all(h & S[k]['es'] for h in hs) or (hs2 and all(h & S[k]['es'] for h in hs2))]
            if L not in ('ur', 'ko', 'zh'):
                fit = [k for k in ks if any(t[1] == l and posfit(t[2], m[2]) for t in S[k]['tk'])]
                ks = fit if len(fit) >= 2 else ks
            got = pick(ks, c, now, 3, mu, taken)
            if len(got) < 2 and tries >= 2: got += pick(ks, c, now, 3 - len(got), 3, taken | set(got))
            if len(got) < 2:
                now.discard(l)
                if tries < 3: late.append((c + 12 * (tries + 1), kind, item, tries + 1))
                else: dropped += 1
                continue
            g = gender(L, m[3]) if L in ART and m[2] == 'NOUN' else None
            show = with_article(L, g, l) if g else l
            w = make_word(l, show, m[0], m[1], m[2], m[3], None, got)
            if m[5] and len(m[5]) < 80 and L != 'en': w['d'] = m[5]
            intro[l] = c; taken |= set(got); words.append((w, l))
    if len(words) < WPC: total = c - 1; break
    used |= taken
    # grammar of this chapter: a new point, or an earlier one with new sentences
    g = sched.get(c); isnew = bool(g)
    if g: learned.append([g, c, 1])
    else:
        r = max(learned, key=lambda x: (c - x[1]) / (4 * 2 ** min(x[2], 4))) if learned else None
        if r: g = r[0]; r[1] = c; r[2] += 1
    gs = []
    if g:
        tl = target_len(c); cand = []
        hits = g['hit'] if len(g['hit']) <= 700 else random.Random(c).sample(g['hit'], 700)
        for k, sp in hits:
            if k in used and k not in taken: continue
            x, unk = cost(k, c, now, tl)
            if S[k]['n'] < 3: x += 1.5
            cand.append((x, unk, k, sp))
        cand.sort(key=lambda x: x[0]); seenr = Counter()
        for x, unk, k, (a, b) in cand:
            right = S[k]['t'][a:b]; o = out_sentence(k)
            if not o or unk > (3 if c < 60 else 2) or seenr[right.lower()] >= 2: continue
            wf = wrong_forms(g, right)
            if len(wf) < 2: continue
            seenr[right.lower()] += 1; o['h'] = [a, b]; o['x'] = wf; gs.append(o); used.add(k)
            if len(gs) == 6: break
    # spaced review: words from 1, 3, 7, 15, 30 and 60 chapters ago, in sentences not seen before
    rev = []; rs = []
    for back in (1, 3, 7, 15, 30, 60, 120):
        if c - back >= 1:
            for w, l in random.Random(c * 31 + back).sample(chapters[c - back - 1]['_w'], 2 if back < 60 else 1):
                rev.append([w['w'], w['m']] + ([w['r']] if w.get('r') else []))
                got = pick(BY.get(l, ()), c, set(), 1, 1, taken | set(rs))
                rs += got
    used |= set(rs)
    # a short text to read
    rd = None; best = None
    cn = {l for _, l in words}
    for k in (longs if len(longs) < 900 else random.Random(c).sample(longs, 900)):
        if k in usedlong: continue
        s = S[k]; u = sum(1 for l in s['cl'] if l not in intro); f = u / max(1, len(s['cl']))
        if f > (.34 if c > 60 else .45): continue
        x = f * 6 + abs(s['n'] - (9 + 26 * min(1, c / 450))) * .12 - len(cn & set(s['cl'])) * .5 + .8 * s['name']
        if best is None or x < best[0]: best = (x, k)
    if best: rd = out_sentence(best[1]); usedlong.add(best[1])
    ch = {'n': c, 'cefr': cefr(c), 'topic': titles[0] if titles else None, 'words': [], 'sents': [], 'g': None, 'gs': [x for x in gs], 'rev': rev, '_w': words}
    if g: ch['g'] = {'t': g['t'], 'x': g['x'], 'ex': g['ex'], 'en': g['en'], 'new': isnew, 'cefr': g['cefr']}
    for w, l in words:
        ix = []
        for k in w['s']:
            o = out_sentence(k)
            if o: ch['sents'].append(o); ix.append(len(ch['sents']) - 1)
        w['s'] = ix; ch['words'].append(w)
    ch['rs'] = [o for o in map(out_sentence, rs) if o][:8]
    if rd: ch['read'] = rd
    chapters.append(ch)
say('chapters', len(chapters), 'dropped', dropped, 'late', len(late))

# ---- what each tapped word means: surface -> [meaning, base form, transliteration]
def glosses(chs):
    out = {}
    texts = set()
    for ch in chs:
        for o in ch['sents'] + ch['gs'] + ch['rs'] + ([ch['read']] if ch.get('read') else []): texts.add(o['t'])
    return texts
TX = {s['t']: s for s in S}
coremean = {}
for c0 in CORE:
    for l in lowered.get(c0['bare'].lower(), ()): coremean.setdefault(l, c0['m'])
def tapmean(l, surf=None):
    if surf in FW: return FW[surf][0]
    if l in FW: return FW[l][0]
    if l in coremean: return coremean[l]
    m = meaning(l)
    if m: return m[0] if L != 'en' else m[0]
    if L == 'en': return None
    for pos, senses, e in D.get(l, ()):
        if pos == 'NAME': continue
        for s in senses[:2]:
            v = variants(s)
            if v and len(BY.get(l, ())) : return v[0]
    return None
def block(chs):
    g = {}
    for t in glosses(chs):
        for tk in TX[t]['tk']:
            if tk[2] in ('PUNCT', 'PROPN'): continue
            key = tk[0].lower()
            if key in g: continue
            m = tapmean(tk[1], key)
            if not m: continue
            v = [m, tk[1] if tk[1].lower() != key else '']
            if SCRIPT:
                r = wa(romaji(tk[4])) if L == 'ja' and tk[4] and not (tk[2] in ('ADP', 'PART') and tk[0] in JAP) else JAP.get(tk[0]) if L == 'ja' else py([tk[0]]) if L == 'zh' else romanize_ko(tk[0]) if L == 'ko' else simple(ROM[tk[0]]) if tk[0] in ROM else ''
                v.append(r or '')
            g[key] = v
    return g
raw = []
for ch in chapters: ch.pop('_w')
for i in range(0, len(chapters), 10): raw.append({'chapters': chapters[i:i + 10], 'gloss': block(chapters[i:i + 10])})
os.makedirs('out', exist_ok=True)
json.dump(raw, open(f'out/{L}.json', 'w', encoding='utf8'), ensure_ascii=False, separators=(',', ':'))
b = open(f'out/{L}.json', 'rb').read()
say('size', len(b) // 1024, 'KB, packed', len(zlib.compress(b, 9)) // 1024, 'KB; no reading', sum('read' not in c for c in chapters), 'few grammar sentences', sum(len(c['gs']) < 3 for c in chapters), 'words with < 2 sentences', sum(len(w['s']) < 2 for c in chapters for w in c['words']), 'forms', round(sum('f' in w for c in chapters for w in c['words']) / len(chapters) / WPC, 2), 'colloc', round(sum('c' in w for c in chapters for w in c['words']) / len(chapters) / WPC, 2))
