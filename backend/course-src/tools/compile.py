"""Stage C: the ladder of chapters for one language. usage: compile.py <code> [max chapters]"""
import sys, json, gzip, re, math, random, zlib, os, time
from collections import Counter, defaultdict
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__))))
from lang import *
L = sys.argv[1]; MAXCH = int(sys.argv[2]) if len(sys.argv) > 2 else 880
SRC = 'A:/Projects/OpenWord/backend/course-src/'
random.seed(11); T0 = time.time()
def say(*a): print(f'[{L} {time.time() - T0:.0f}s]', *a, flush=True)
def load(p): return (json.loads(l) for l in gzip.open(p, 'rt', encoding='utf8'))
CJK = L in ('ja', 'zh'); SCRIPT = L in ('ja', 'zh', 'ko', 'ur')

# ------------------------------------------------------------------ English base forms
import spacy.lookups
import en_core_web_sm
EN = spacy.lookups.Lookups().from_disk(os.path.join(os.path.dirname(en_core_web_sm.__file__), 'en_core_web_sm-3.8.0', 'lemmatizer', 'lookups'))
EXC, IDX, RULES = EN.get_table('lemma_exc'), EN.get_table('lemma_index'), EN.get_table('lemma_rules')
_b = {}
def bases(w):
    if w in _b: return _b[w]
    o = {w}
    for pos in ('noun', 'verb', 'adj', 'adv'):
        o.update(EXC.get(pos, {}).get(w, []))
        for a, b in RULES.get(pos, []):
            if a and w.endswith(a):
                f = w[:-len(a)] + b
                if f in IDX.get(pos, ()): o.add(f)
    o |= {'am': {'be'}, 'is': {'be'}, 'are': {'be'}, 'was': {'be'}, 'were': {'be'}, 'been': {'be'}, "'m": {'be', 'am'}, "'re": {'be', 'are'}, "'s": {'be', 'is'}, "'ll": {'will'}, "'ve": {'have'}, "'d": {'would'}, "n't": {'not'}, 'me': {'i'}, 'him': {'he'}, 'us': {'we'}, 'them': {'they'}, 'an': {'a'}, 'my': {'my'}, 'cannot': {'can', 'not'}, 'grey': {'gray'}, 'centre': {'center'}, 'theatre': {'theater'}, 'colour': {'color'}, 'neighbour': {'neighbor'}, 'favourite': {'favorite'}, 'people': {'person'}, 'mum': {'mom', 'mother'}, 'mom': {'mother'}, 'dad': {'father'}, 'tv': {'television'}, 'phone': {'telephone'}, 'kid': {'child'}, 'bike': {'bicycle'}, 'movie': {'film'}, 'film': {'movie'}, 'everyone': {'everybody'}, 'everybody': {'everyone'}, 'someone': {'somebody'}, 'somebody': {'someone'}, 'autumn': {'fall'}}.get(w, set())
    _b[w] = o; return o
FW = {}
for r in open(SRC + 'function-words.txt', encoding='utf8'):
    if r.startswith(L + ':'):
        for x in r[3:].strip().split(' | '):
            w, m = x.split(' = '); m = m.split(' / ') if L != 'en' else [m]; FW.setdefault(w.strip(), (m[0].strip(), m[1].strip() if len(m) > 1 else None))
def en_tokens(s): return re.findall(r"n't|'\w+|[a-z]+(?:-[a-z]+)*", re.sub(r"n't\b", " n't", s.lower().replace('’', "'")))

# ------------------------------------------------------------------ dictionary
POSMAP = {'noun': 'NOUN', 'verb': 'VERB', 'adj': 'ADJ', 'adv': 'ADV', 'prep': 'ADP', 'conj': 'CONJ', 'pron': 'PRON', 'num': 'NUM', 'intj': 'INTJ', 'det': 'DET', 'particle': 'PART', 'postp': 'ADP', 'adnominal': 'ADJ', 'classifier': 'NOUN', 'phrase': 'INTJ', 'determiner': 'DET', 'article': 'DET', 'name': 'NAME', 'contraction': 'ADP', 'adj_noun': 'ADJ', 'counter': 'NOUN', 'romanization': None, 'suffix': None, 'prefix': None, 'character': None, 'root': None}
RUDE = re.compile(r'\b(sex\w*|vulgar|slur|genital\w*|penis|vagina|breasts?|prostitut\w*|whore|slut|bitch|bastard|fuck\w*|shit\w*|arse|ass|asshole|fart\w*|feces|excrement|poop|piss\w*|urin\w*|semen|erection|orgasm|masturbat\w*|rape|rapist|suicide|murder\w*|kill\w*|corpse|nazi|terrorist|faggot|nigger|jew\w*|muslim|christian|allah|god|jesus|devil|damn|crap|drug|cocaine|heroin|naked|nude|idiot|stupid|slave\w*|abortion|condom|virgin|retard\w*|gay|homosexual|lesbian|behead\w*)\b', re.I)
SKIPTAG = {'form-of', 'obsolete', 'archaic', 'vulgar', 'offensive', 'derogatory', 'slur', 'dated', 'rare', 'historical', 'dialectal', 'regional', 'misspelling', 'abbreviation', 'initialism', 'letter', 'nonstandard', 'Classical', 'literary'}
simp = ur = None
if L == 'zh':
    from lang import simplify_chinese
norm = (lambda s: simplify_chinese(s)) if L == 'zh' else ur_plain if L == 'ur' else (lambda s: s)
D = defaultdict(list); FORM = defaultdict(set)
def clean_gloss(g):
    g = re.sub(r'\([^)]*\)|\[[^\]]*\]', '', g); g = re.sub(r'\s+', ' ', g).strip(' .;:,')
    return g
def variants(sense):
    """Short English meanings of one sense: 'to eat; to have (food)' gives 'to eat' and 'to have'."""
    raw = ([sense['p'] + ' '] if sense.get('p') and len(sense['p']) < 40 and not re.search(r'form|participle|inflection|plural|spelling|:', sense['p']) else []) + [sense['g']]
    out = []
    for r in raw:
        g = clean_gloss(r)
        for part in re.split(r'[;,]| or (?=to )', g):
            part = part.strip(' .:'); part = re.sub(r'^(a|an|the) ', '', part)
            if 0 < len(part) <= 28 and len(part.split()) <= 4 and re.match(r"^[A-Za-z][A-Za-z' \-]*$", part) and not RUDE.search(part): out.append(part)
    return out
# Only words that the sentences use: a whole dictionary would fill the memory of this laptop.
NEED = None
if L not in ('ur', 'ko'):
    NEED = set()
    for r in load(f'work/t_{L}.jsonl.gz'):
        for t in r[6]: NEED.update((t[0], t[1], t[1].lower(), t[1][:1].upper() + t[1][1:], t[1].split(' ')[0]))
        if L == 'ja':
            for t in r[6]: NEED.add(t[1] + 'する')
    for r in open(SRC + 'core-words.txt', encoding='utf8'):
        for c in r.split('|'): NEED.update(re.split(r"[ /']", c.strip())); NEED.add(c.strip())
def entries():
    with gzip.open(f'work/d_{L}.jsonl.gz', 'rt', encoding='utf8') as f:
        for l in f:
            if NEED is not None:
                w = json.loads(l[6:l.index('", "pos"') + 1])
                if norm(w) not in NEED: continue
            yield json.loads(l)
for e in entries():
    pos = POSMAP.get(e['pos'])
    if not pos: continue
    w = norm(e['w'])
    senses = [s for s in e['s'] if not (set(s.get('t', [])) & SKIPTAG) and s.get('g')]
    if L == 'ur': e['rom'] = next((f[0] for f in e.get('f', []) if 'romanization' in f[1]), None)
    for x in senses: x.pop('syn', None)
    if senses: D[w].append((pos, senses[:14], {k: e[k] for k in ('w', 'h', 'f', 's', 'rom') if k in e} if L in ('ur', 'ko', 'ja') else {'w': e['w'], 'h': e.get('h', '')[:300], 's': [], 'f': [x[:2] for x in e.get('f', []) if ' ' not in x[0] or x[0].startswith('am ')]}))
    if L == 'ur' or L == 'ko':
        for f in e.get('f', []):
            if ' ' in f[0] or set(f[1]) & {'romanization', 'Hindi', 'error-unrecognized-form', 'canonical', 'alternative'}: continue
            if senses: FORM[norm(f[0])].add((w, pos))
say('dictionary', len(D))
NEED = None
from wordfreq import get_frequency_dict
if L == 'ur': FREQ = get_frequency_dict('ur'); FREQ = {ur_plain(k): v for k, v in FREQ.items()}
else: FREQ = get_frequency_dict(L)

# ------------------------------------------------------------------ sentences
FUNC = {'DET', 'AUX', 'PART', 'PUNCT', 'SYM', 'X', 'SPACE', 'PROPN', 'NUM', ''}
def lemma_ko(t):
    parts, tags = t[1].split('+'), t[5].split('+')
    if len(parts) < 2: tags = tags[:1]
    if tags[0].startswith('nq'): return parts[0], 'PROPN'
    s = t[0]
    if tags[0][:1] == 'p' or (len(tags) > 1 and tags[1][:2] == 'xs'):
        st = parts[0] + (parts[1] if len(tags) > 1 and tags[1][:2] == 'xs' else '')
        if st + '다' in D: return st + '다', 'VERB' if any(p == 'VERB' for p, _, _ in D[st + '다']) else 'ADJ'
        fs = [f for f in FORM.get(s, ()) if f[1] in ('VERB', 'ADJ')]
        if len(fs) == 1: return fs[0]
        if parts[0] in D and len(parts[0]) > 1: return parts[0], 'NOUN'
    if s in D and any(p in ('ADV', 'DET', 'PRON', 'INTJ', 'CONJ', 'NOUN') for p, _, _ in D[s]): return s, D[s][0][0]
    if parts[0] in D: return parts[0], D[parts[0]][0][0]
    fs = list(FORM.get(s, ())); 
    if len(fs) == 1: return fs[0]
    for josa in ('에서', '으로', '한테', '에게', '까지', '부터', '이', '가', '을', '를', '은', '는', '에', '도', '의', '로', '와', '과', '만'):
        if s.endswith(josa) and s[:-len(josa)] in D: return s[:-len(josa)], D[s[:-len(josa)]][0][0]
    return parts[0], 'X'
URF = {'ہے': 'ہونا', 'ہیں': 'ہونا', 'ہوں': 'ہونا', 'ہو': 'ہونا', 'تھا': 'ہونا', 'تھی': 'ہونا', 'تھے': 'ہونا', 'تھیں': 'ہونا', 'گا': 'گا', 'گی': 'گا', 'گے': 'گا', 'کا': 'کا', 'کی': 'کا', 'کے': 'کا', 'مجھے': 'میں', 'میری': 'میرا', 'میرے': 'میرا', 'اس': 'وہ', 'ان': 'وہ', 'کیا': 'کیا', 'میں': 'میں', 'نے': 'نے', 'کو': 'کو', 'سے': 'سے', 'پر': 'پر'}
def tokens(r):
    """[surface, lemma, pos, followed by a space, reading]"""
    if L == 'ur':
        out = []
        for m in re.finditer(r'([^\s۔،؟!?.,]+)|([۔،؟!?.,])', r[1]):
            s = m.group(0); sp = int(m.end() < len(r[1]) and r[1][m.end()] == ' ')
            if m.group(2): out.append([s, s, 'PUNCT', sp, '']); continue
            if s in URF: out.append([s, URF[s], 'PART' if s not in ('میں', 'وہ') else 'PRON', sp, '']); continue
            fs = [(s, p) for p, _, _ in D.get(s, ())] or sorted(FORM.get(s, ()), key=lambda f: -FREQ.get(f[0], 0))
            out.append([s, fs[0][0], fs[0][1], sp, ''] if fs else [s, s, 'X', sp, ''])
        return out
    out = []
    for t in r[6]:
        s, lem, pos, morph, sp, tag = t; read = ''
        if L == 'ko':
            if pos == 'PUNCT' or re.match(r'^\W+$', s): pos = 'PUNCT'
            else: lem, pos = lemma_ko(t)
        elif L == 'zh':
            pos = {'VERB': 'VERB'}.get(pos, pos); lem = s
        elif L == 'ja':
            m = re.search(r'Reading=([^|]+)', morph); read = m.group(1) if m else ''
            read = {('私', 'ワタクシ'): 'ワタシ', ('明日', 'アス'): 'アシタ', ('昨日', 'サクジツ'): 'キノウ', ('何時', 'イツ'): 'ナンジ', ('日本', 'ニッポン'): 'ニホン', ('今日', 'コンニチ'): 'キョウ', ('一人', 'イチニン'): 'ヒトリ', ('二人', 'ニニン'): 'フタリ'}.get((s, read), read)
            if pos == 'NOUN' and False: pass
        else:
            if L == 'de' and pos == 'NOUN': lem = lem[:1].upper() + lem[1:]
            elif pos != 'PROPN': lem = lem.lower() if L != 'en' or s != 'I' else 'I'
            lem = lem.split(' ')[0]
            if '|' in lem: lem = lem.split('|')[0]
        out.append([s, lem, pos, sp, read])
    return out
def merge_ja(toks):
    """Joins a verb with its endings, so that 食べました is one tile, as learners meet it."""
    out = []
    for t in toks:
        p = out[-1] if out else None
        if p and p[3] == 0 and p[2] in ('VERB', 'ADJ', 'AUX+') and (t[2] in ('AUX', 'SCONJ', 'PART+') and t[0] in ('た', 'だ', 'ます', 'まし', 'ませ', 'ん', 'ない', 'なかっ', 'て', 'で', 'たい', 'たく', 'たら', 'れ', 'られ', 'れる', 'られる', 'せ', 'させ', 'せる', 'させる', 'よう', 'う', 'ば', 'なく', 'なけれ', 'たかっ', 'ましょう', 'まい', 'ず', 'たり', 'そう', 'ちゃっ', 'ちゃう', 'てる', 'とく')):
            p[0] += t[0]; p[4] += t[4]; p[3] = t[3]
        elif p and p[2] == 'AUX' and t[2] == 'AUX' and t[0] in ('た', 'ん', 'う') : p[0] += t[0]; p[4] += t[4]; p[3] = t[3]
        elif p and p[2] == 'NOUN' and t[1] in ('する', '為る') : p[0] += t[0]; p[4] += t[4]; p[3] = t[3]; p[2] = 'VERB'; p[1] = p[1] + 'する'
        else: out.append(list(t))
    return out

S = []   # {t, en, alt, nat, long, tk, ens}
from itertools import islice
src = islice(load(f'work/t_{L}.jsonl.gz') , 140000) if L != 'ur' else None
if L == 'ur':
    rows = [r + [None] for r in load('work/s_ur.jsonl.gz')]
    for t, en, rom, _ in load('work/x_ur.jsonl.gz'):
        t = ur_plain(t).replace('ا ِ', 'ا')
        if re.search(r'[A-Za-z0-9\[\]()\-…:;/~"“”]', t) or not en[:1].isupper() or len(t) < 6 or re.search(r'[\[\]()/]|\blit\b', en): continue
        if not re.search(r'[۔؟!]$', t): t += '؟' if en.endswith('?') else '۔'
        if not re.search(r'[.!?]$', en): en += '.'
        if ('؟' in t) == ('?' in en): rows.append([-len(rows), t, [en], [], 5, 0, None])
    MINE = {}; known = set()
    for i, l in enumerate(open(SRC + 'sentences-ur.txt', encoding='utf8')):
        if l.startswith('#'): continue
        t, rom, en = l.strip().split(' | '); t = ur_plain(t); MINE[t] = rom; rows.append([-100000 - i, t, [en], [], 6, 0, None])
        known |= set(re.findall(r'[^\s۔،؟!]+', t))
    okword = lambda w: w in D or w in FORM or w in known or w in URF or w in ('ٹام', 'مریم', 'ہے')
    BADUR = re.compile(r'(رہا|رہی) ہیں[؟۔]|رہے ہے|(ا|ی) ہیں؟|یے۔|[ٴ]|‏|(میں|سے|پر) ہیں؟$| ؟')
    seen_ur = set(MINE); rows = [r for r in rows if r[4] == 6 or not BADUR.search(ur_plain(r[1])) and ur_plain(r[1]) not in seen_ur and all(okword(w) for w in re.findall(r'[^\s۔،؟!?.,]+', ur_plain(r[1])))]
    say('usable urdu', len(rows))
    for r in rows: r[1] = ur_plain(r[1]).replace('?', '؟')
    src = rows
NAMEY = re.compile(r'\b(Tom|Mary|John|Ken|Boston|Alice|Bob|Jim|Mike|Nancy|Jack|Bill)\b')
for r in src:
    tk = tokens(r)
    if L == 'ja': tk = merge_ja(tk)
    if not 1 < sum(t[2] != 'PUNCT' for t in tk): continue
    en = r[2]
    if re.search(r'[!?！？]{2}|\b(daß|muß|mußte\w*|läßt|wußte\w*|müßte\w*)\b', r[1]) or ' .' in r[1]: continue
    if L != 'en' and RUDE.search(' '.join(en)): continue
    es = set()
    for x in en[:3]:
        for w in en_tokens(x): es |= bases(w)
    S.append({'i': r[0], 't': r[1], 'en': en, 'alt': r[3], 'raw': r[6] or (), 'nat': r[4] >= 5, 'mine': r[4] == 6, 'long': r[5], 'tk': tk, 'es': es, 'name': min(3, max(len(NAMEY.findall(' '.join(en[:1]) if en else r[1])), sum(t[2] == 'PROPN' for t in tk))), 'n': sum(t[2] != 'PUNCT' for t in tk)})
say('sentences', len(S))
BY = defaultdict(list); POSC = defaultdict(Counter); SURF = defaultdict(Counter)
for k, s in enumerate(S):
    for l in {t[1] for t in s['tk'] if t[2] not in ('PUNCT', 'PROPN')}: BY[l].append(k)
    for t in s['tk']: POSC[t[1]][t[2]] += 1; SURF[t[1]][t[0].lower() if L != 'de' else t[0]] += 1
BG = Counter()
for s in S: BG.update(s['es'])
NS = max(1, len(S))

# ------------------------------------------------------------------ meanings, proved by the translations
STOP = set('a an the to be of in on at for with and or not it is are i you he she we they do have that this one something someone somebody oneself by as from up out off'.split())
def heads(g):
    ws = [w for w in re.findall(r"[a-z]+", g.lower())]
    c = [w for w in ws if w not in STOP]
    return c or [w for w in ws if w != 'to' or len(ws) == 1] or ws
def posfit(p, q):
    if p == q: return True
    return (p, q) in {('CCONJ', 'CONJ'), ('SCONJ', 'CONJ'), ('AUX', 'VERB'), ('SCONJ', 'ADP'), ('ADP', 'CONJ'), ('PRON', 'DET'), ('DET', 'PRON'), ('ADV', 'CONJ'), ('DET', 'ADJ'), ('ADV', 'PRON'), ('SCONJ', 'ADV'), ('ADV', 'ADP'), ('INTJ', 'ADV'), ('PART', 'ADV'), ('PRON', 'ADV'), ('ADJ', 'DET')} or p in ('X', '')
MEAN = {}
def meaning(l):
    """(main meaning, second meaning or None, part of speech, dictionary entry, support)"""
    if l in MEAN: return MEAN[l]
    MEAN[l] = None
    if l not in D or l not in BY: return None
    ks = BY[l]; ks = ks if len(ks) <= 240 else random.Random(5).sample(ks, 240)
    top = POSC[l].most_common(1)[0][0]
    cands = {}
    for pos, senses, e in D[l]:
        if pos == 'NAME' and top != 'PROPN': continue
        fit = 1.0 if SCRIPT and L != 'ja' or posfit(top, pos) else 0.55
        for si, s in enumerate(senses[:14]):
            for vi, g in enumerate(variants(s)):
                hs = heads(g)
                if not hs: continue
                hit = sum(1 for k in ks if all(bases(h) & S[k]['es'] or h in S[k]['es'] for h in hs))
                bg = 1.0
                for h in hs: bg = min(bg, (BG.get(h, 0) + 1) / NS)
                f = hit / len(ks); lift = f / bg
                key = g.lower() if not re.match(r'^[A-Z]', g) or g[:2] == 'I ' else g
                need = 3 if len(ks) > 15 else 2
                if hit < min(need, len(ks)) or lift < (3 if not set(hs) <= STOP else 1.3): continue
                score = f * fit * (1 - .012 * min(si, 12)) * (1 - .02 * min(vi, 4)) * (1 + .04 * (len(hs) - 1)) * (.7 if g.lower() in ('us', 'me', 'him', 'them', 'whom', 'her') else 1)
                if key not in cands or cands[key][0] < score: cands[key] = (score, f, pos, e, s)
    if not cands: return None
    o = sorted(cands.items(), key=lambda x: -x[1][0])
    g, (sc, f, pos, e, s) = o[0]
    if f < .17: return None
    second = None
    for g2, (sc2, f2, pos2, e2, _) in o[1:]:
        if pos2 == pos and sc2 > .33 * sc and f2 >= .10 and not (set(heads(g2)) & set(heads(g))) and not any(bases(a) & bases(b) for a in heads(g2) for b in heads(g)): second = g2; break
    MEAN[l] = (g, second, pos, e, f, clean_gloss(s['g']) if s.get('p') else None)
    return MEAN[l]
if L == 'en':
    def meaning(l):
        if l in MEAN: return MEAN[l]
        MEAN[l] = None
        if l not in D or l not in BY: return None
        top = POSC[l].most_common(1)[0][0]
        for pos, senses, e in D[l]:
            if not posfit(top, pos): continue
            for s in senses:
                g = re.sub(r'\s+', ' ', re.sub(r'\([^)]*\)', '', s['g'])).strip(' .;:')
                g = re.sub(r'^(If |When )(something|someone|you|a person|a thing|two or more people|people)', lambda m: m.group(0), g)
                g = re.sub(rf"^(?:an? |the )?{re.escape(l)} (?:is|are|means) (?=\w)", '', g, flags=re.I)
                g = re.sub(rf"\b{re.escape(l)}(?:s|es|d|ed|ing)?\b", '~', g, flags=re.I)
                if g.count('~') > 2 or len(g) < 6: continue
                if len(g) > 95: g = re.split(r'(?<=\w)[.;] ', g)[0]
                if 6 <= len(g) <= 95 and not re.search(r'\b(past tense|(?:past|present) participle|plural|comparative|superlative|form|spelling|way of spelling) (?:form )?of\b', g) and not RUDE.search(g):
                    MEAN[l] = (g[0].lower() + g[1:] if not g.startswith('I ') else g, None, pos, e, 1, None); return MEAN[l]
        return None

# ------------------------------------------------------------------ core words (mine)
LIX = ['en', 'de', 'es', 'fr', 'it', 'pt', 'ja', 'zh', 'ko', 'ur'].index(L)
CORE = []; topic = None
lowered = defaultdict(set)
for l in BY: lowered[l.lower()].add(l)
for r in open(SRC + 'core-words.txt', encoding='utf8'):
    r = r.strip()
    if not r or r.startswith('# en'): continue
    if r.startswith('#'): topic = r[2:]; continue
    cells = [c.strip() for c in r.split('|')]; en, w = cells[0], cells[LIX]; read = None
    if '/' in w: w, read = w.split('/')
    if L == 'ur': w = ur_plain(w)
    bare = re.sub(r"^(der|die|das|el|la|los|las|le|les|il|lo|gli|i|o|os|as|a) (?=\S+)|^l'", '', w) if L in ('de', 'es', 'fr', 'it', 'pt') and ' ' in w + "'" and w not in ('por favor',) else w
    if L == 'en': w = bare = re.sub(r'^to (?=\w)', '', en)
    CORE.append({'show': w, 'bare': bare, 'read': read, 'm': en, 'topic': topic})
def find(w):
    """Sentences with a core word, by dictionary form or as written."""
    ls = lowered.get(w.lower(), ())
    ks = [k for l in ls for k in BY[l]]
    if len(ks) < 6:
        pat = re.compile(re.escape(w) if CJK else rf'(?<!\w){re.escape(w)}(?!\w)', re.I)
        ks = [k for k, s in enumerate(S) if pat.search(s['t'])]
    return ks

# ------------------------------------------------------------------ vocabulary by frequency
def freq(l): return max(FREQ.get(l.lower(), 0) * .6, sum(FREQ.get(x.lower(), 0) for x, c in SURF[l].most_common(12) if c >= .02 * sum(SURF[l].values()))) 
corelemmas = {l for c in CORE for l in lowered.get(c['bare'].lower(), ())} | {c['bare'] for c in CORE}
vocab = []; minlen = 1 if CJK or L == 'ko' else 2
minsent = 3 if L not in ('ur',) else 2
for l, ks in BY.items():
    if l in corelemmas or len(ks) < minsent or len(l) < minlen: continue
    if not re.match(r"^[^\W\d_]+(?:['’\-][^\W\d_]+)*$", l): continue
    top, c = POSC[l].most_common(1)[0]
    if top in FUNC and not (L in ('ko', 'ur') and top == 'X') and top not in ('DET',): continue
    if L == 'ja' and (top in ('AUX', 'PART') or len(l) == 1 and 'ぁ' <= l <= 'ん'): continue
    if L == 'ko' and l in ('에', '와', '아', '가', '도', '만', '의', '은', '는', '을', '를', '로'): continue
    if not SCRIPT and l not in FW and l not in SURF[l] and SURF[l].most_common(1)[0][0].lower() in FW: continue
    if POSC[l]['PROPN'] > .35 * sum(POSC[l].values()): continue
    vocab.append((freq(l), l))
vocab.sort(reverse=True)
for l, (a, b) in FW.items():
    if l not in D or l not in BY or a.startswith('('): continue
    want = POSC[l].most_common(1)[0][0]
    es = sorted(D[l], key=lambda x: (not posfit(want, x[0]), x[0] == 'NAME'))
    MEAN[l] = (a, b, es[0][0], es[0][2], 1.0, None)
vocab = vocab[:14000]
say('candidates', len(vocab))
good = []; seenmean = Counter()
for f, l in vocab:
    m = meaning(l)
    if not m: continue
    if m[2] == 'NAME' or L != 'en' and l in FW and re.match(r'the\b|a \(|of the|\(|-ly', m[0]) or m[0] in ('a', 'an'): continue
    good.append(l)
    if len(good) >= 9000: break
say('words with a proved meaning', len(good), 'examples', [(l, MEAN[l][0], MEAN[l][1]) for l in good[:14]])
json.dump({l: [MEAN[l][0], MEAN[l][1], MEAN[l][2], round(MEAN[l][4], 2), len(BY[l])] for l in good}, open(f'work/v_{L}.json', 'w', encoding='utf8'), ensure_ascii=False)
if '--words' in sys.argv: sys.exit()
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'ladder.py'), encoding='utf8').read())
