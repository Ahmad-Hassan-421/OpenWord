"""Stage A: clean sentence pairs for one language. usage: prep.py <tatoeba code> <app code>"""
import bz2, tarfile, re, sys, json, gzip, io, unicodedata
from collections import defaultdict, Counter
T, L = sys.argv[1:3]
def rows(p):
    with bz2.open(p, 'rt', encoding='utf8') as f:
        for r in f: yield r.rstrip('\n').split('\t')
# Subjects that do not belong in a language course for everyone.
BAD = re.compile(r"\b(sex\w*|rap(e|ed|es|ing|ist)|porn\w*|nud(e|es|ity)|naked|penis\w*|vagina\w*|breasts?|boobs?|orgasm\w*|masturbat\w*|condoms?|erotic\w*|"
 r"prostitut\w*|whores?|sluts?|bitch\w*|bastards?|fuck\w*|shit\w*|ass|asses|assholes?|damn\w*|goddamn\w*|crap|piss\w*|dick|cock|pussy|fart\w*|poop\w*|"
 r"suicid\w*|kill(s|ed|er|ers|ing)?|murder\w*|corpses?|behead\w*|tortur\w*|slaughter\w*|massacre\w*|genocide\w*|holocaust|stab(bed|bing)?|strangl\w*|hang(ed)? (him|her|my)self|"
 r"hitler\w*|nazi\w*|terroris\w*|jihad\w*|isis|bomb\w*|slaves?|slavery|n[ie]gg\w*|fag\w*|retard\w*|gay|gays|lesbian\w*|homosexual\w*|transgender\w*|bisexual\w*|"
 r"jew|jews|jewish|muslims?|islam\w*|christians?|allah|jesus|christ|god|satan|devil|quran|koran|bible|atheis\w*|palestin\w*|israel\w*|gaza|zionis\w*|kabyl\w*|"
 r"trump|biden|obama|putin|clinton|bush|netanyahu|zelensky\w*|stalin|lenin|communis\w*|fascis\w*|racis\w*|abortion\w*|cocaine|heroin|marijuana|weed|junkie|drugs?|drunk\w*|"
 r"tatoeba|esperanto|sami|layla|fadil|yanni|skura|ziri|rima|mennad|baya|idiots?|stupid|moron\w*|ugly|fat|shut up|virgin\w*|pregnan\w*|diarrh\w*|vomit\w*|cannibal\w*|hate you|"
 r"algeria\w*|berber\w*|ukrain\w*|russian (army|troops|invasion)|crimea\w*|taiwan\w*|kashmir\w*)\b", re.I)
bad_target = {
 'ur': re.compile('قتل|خودکشی|شراب|اللہ|خدا|جنس|مسلمان|یہودی|ہندو'), 'ko': re.compile('섹스|자살|살인|씨발|죽이|죽여|새끼'),
 'ja': re.compile('セックス|自殺|殺|死ね|くそ|糞'), 'zh': re.compile('性交|自杀|自殺|杀|殺|操你|他妈|屎|台湾|台灣|共产|共產'),
}.get(L)
levels = {}
with tarfile.open('src/ul.tar.bz2') as t:
    for r in io.TextIOWrapper(t.extractfile('user_languages.csv'), encoding='utf8'):
        p = r.split('\t')
        if p[0] == T and p[1].isdigit(): levels[p[2]] = int(p[1])
eng_need = defaultdict(list); link = defaultdict(list)
if L != 'en':
    for a, b in ((r[0], r[1]) for r in rows(f'src/{T}-eng.bz2')): link[int(a)].append(int(b))
MAXC = {'ja': 60, 'zh': 45, 'ko': 70}.get(L, 150)
SPLIT = re.compile(r'(?<=[.!?。！？؟۔])["”»’]?\s*')
want = {}
for i, _, s, u in (r[:4] for r in rows(f'src/{T}.tsv.bz2')):
    i = int(i); s = unicodedata.normalize('NFC', s.replace('\u00a0', ' ').replace('\u202f', ' ').strip()); s = re.sub(r'\s+', ' ', s)
    if L != 'en' and i not in link: continue
    lv = levels.get(u, -1)
    if 0 <= lv < 4: continue                       # written by a learner
    parts = [x for x in SPLIT.split(s) if x.strip()]
    long = len(parts) >= 3
    if len(s) > (420 if long else MAXC) or len(s) < 2: continue
    if not long and len(parts) > 1 : 
        if len(parts) > 2: continue
    if re.search(r'[\d@#*_/\\|<>\[\]{}%€$£+=~^()…]|\.\.|https?|--| - |—|–', s): continue
    if not long and re.search(r'["“”«»„「」『』:;]', s): continue
    if not re.search(r'[.!?。！？؟۔]["”»」]?$', s): continue
    if re.search(r'[A-Z]{3,}', s): continue
    if L in ('ja', 'zh', 'ko', 'ur') and re.search(r'[A-Za-z]', s): continue
    if L == 'en' and BAD.search(s): continue
    if bad_target and bad_target.search(s): continue
    want[i] = (s, lv, long)
eng = {}
if L != 'en':
    need = {e for i in want for e in link[i]}
    elv = {}
    with tarfile.open('src/ul.tar.bz2') as t:
        for r in io.TextIOWrapper(t.extractfile('user_languages.csv'), encoding='utf8'):
            p = r.split('\t')
            if p[0] == 'eng' and p[1].isdigit(): elv[p[2]] = int(p[1])
    for i, _, s, u in (r[:4] for r in rows('src/eng.tsv.bz2')):
        i = int(i)
        if i in need:
            s = re.sub(r'\s+', ' ', s.replace('’', "'").replace('“', '"').replace('”', '"').strip())
            lv = elv.get(u, -1)
            if 0 <= lv < 4: continue
            eng[i] = (s, lv)
back = defaultdict(list)
for i in want:
    for e in link.get(i, ()): back[e].append(i)
out = []; seen = set()
for i, (s, lv, long) in want.items():
    if L == 'en': es = []
    else:
        cand = [(e, *eng[e]) for e in link[i] if e in eng]
        if not cand or any(BAD.search(c[1]) for c in cand): continue
        cand = [c for c in cand if re.search(r'[.!?]"?$', c[1]) and not re.search(r'[\d@#*_/\\|<>\[\]{}%€$£+=~^()…]|\.\.', c[1])]
        # A question stays a question; a wrong end mark is the commonest sign of a loose translation.
        q = bool(re.search(r'[?？؟]', s)); cand = [c for c in cand if ('?' in c[1]) == q]
        if not cand: continue
        cand.sort(key=lambda c: (-c[2], c[0]))
        es = []
        for c in cand:
            if c[1] not in es: es.append(c[1])
        ratio = len(es[0]) / len(s)
        lo, hi = {'ja': (1, 5), 'zh': (1.5, 7), 'ko': (1, 4)}.get(L, (.45, 2.1))
        if len(s) > 12 and not lo <= ratio <= hi: continue
    k = re.sub(r'\W', '', s.lower())
    if k in seen: continue
    seen.add(k)
    alt = []
    if es:
        for e in link[i]:
            for j in back.get(e, ()):
                if j != i and want[j][0] not in alt and eng.get(e, ('',))[0] == es[0]: alt.append(want[j][0])
    out.append([i, s, es[:4], alt[:4], lv, int(long)])
with gzip.open(f'work/s_{L}.jsonl.gz', 'wt', encoding='utf8') as f:
    for r in out: f.write(json.dumps(r, ensure_ascii=False) + '\n')
c = Counter(r[4] for r in out); print(L, len(want), len(out), 'native', c[5], 'long', sum(r[5] for r in out))
