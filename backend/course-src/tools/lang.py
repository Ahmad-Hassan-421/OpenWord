"""Per-language helpers: dictionary forms, transliteration, short notes about how a word changes."""
import re, unicodedata

HARAKAT = re.compile('[\u064b-\u065f\u0670\u0658\u06e1]')
def ur_plain(s):
    return re.sub(r'\s+', ' ', HARAKAT.sub('', unicodedata.normalize('NFC', s)).replace('ي', 'ی').replace('ك', 'ک').replace('أ', 'ا')).strip()

# ---- Korean romanisation (Revised Romanization with the usual sound changes between syllables)
L1 = 'g kk n d tt r m b pp s ss _ j jj ch k t p h'.split()
V1 = 'a ae ya yae eo e yeo ye o wa wae oe yo u wo we wi yu eu ui i'.split()
T1 = '_ k k k n n n t l k m l l l p l m p p t t ng t t k t p h'.split()
T_LINK = {1: 'g', 2: 'kk', 3: 'ks', 4: 'n', 5: 'nj', 6: 'n', 7: 'd', 8: 'r', 9: 'lg', 10: 'lm', 11: 'lb', 12: 'ls', 13: 'lt', 14: 'lp', 15: 'r', 16: 'm', 17: 'b', 18: 'ps', 19: 's', 20: 'ss', 21: 'ng', 22: 'j', 23: 'ch', 24: 'k', 25: 't', 26: 'p', 27: ''}
def romanize_ko(s):
    out = []; syl = []
    for ch in s:
        c = ord(ch) - 0xAC00
        syl.append((c // 588, c % 588 // 28, c % 28) if 0 <= c < 11172 else ch)
    for i, x in enumerate(syl):
        if isinstance(x, str): out.append(x); continue
        l, v, t = x; prev = syl[i - 1] if i else None; nxt = syl[i + 1] if i + 1 < len(syl) else None
        on = L1[l].replace('_', '')
        if isinstance(prev, tuple):
            p = prev[2]
            if on == 'r' and p in (4, 8): on = 'l'
            elif on == 'r' and p and p not in (0,): on = 'n'
            elif on == 'n' and p == 8: on = 'l'
            elif p in (27, 6, 15) and on in ('g', 'd', 'j'): on = {'g': 'k', 'd': 't', 'j': 'ch'}[on]
        cod = ''
        if t:
            if isinstance(nxt, tuple):
                nl = nxt[0]
                if nl == 11: 
                    cod = T_LINK[t]
                    if nxt[1] == 20 and t == 25: cod = 'ch'
                    if nxt[1] == 20 and t == 7: cod = 'j'
                else:
                    cod = T1[t]
                    if t == 27 or (t in (6, 15) and L1[nl] in 'gdj'): cod = {27: '', 6: 'n', 15: 'l'}[t]
                    if L1[nl] in ('n', 'm') or (L1[nl] == 'r' and cod in 'ktp'): cod = {'k': 'ng', 't': 'n', 'p': 'm'}.get(cod, cod)
                    if L1[nl] == 'r' and t == 4: cod = 'l'
            else: cod = '' if t == 27 else T1[t]
        out.append(on + V1[v] + cod)
    return ''.join(out)

# ---- Kana to Hepburn
K = dict(zip('あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもやゆよらりるれろわをんがぎぐげござじずぜぞだぢづでどばびぶべぼぱぴぷぺぽぁぃぅぇぉゔ',
 'a i u e o ka ki ku ke ko sa shi su se so ta chi tsu te to na ni nu ne no ha hi fu he ho ma mi mu me mo ya yu yo ra ri ru re ro wa o n ga gi gu ge go za ji zu ze zo da ji zu de do ba bi bu be bo pa pi pu pe po a i u e o vu'.split()))
def hira(s): return ''.join(chr(ord(c) - 0x60) if 'ァ' <= c <= 'ヶ' else c for c in s)
def romaji(s):
    s = hira(s); o = ''; i = 0
    while i < len(s):
        c = s[i]; n = s[i + 1] if i + 1 < len(s) else ''
        if c == 'っ':
            r = romaji(s[i + 1:i + 3]) if n else ''
            o += ('t' if r.startswith('ch') else r[:1] if r[:1].isalpha() and r[:1] not in 'aiueon' else ''); i += 1; continue
        if c == 'ー': o += o[-1:] if o[-1:] in 'aiueo' else ''; i += 1; continue
        if n and n in 'ゃゅょ' and c in K:
            b = K[c][:-1]; v = {'ゃ': 'a', 'ゅ': 'u', 'ょ': 'o'}[n]
            o += b + (v if b in ('sh', 'ch', 'j') else 'y' + v); i += 2; continue
        if n and n in 'ぁぃぅぇぉ' and c in K and c not in 'あいえお':
            b = {'う': 'w', 'ふ': 'f', 'て': 't', 'で': 'd', 'し': 'sh', 'じ': 'j', 'ち': 'ch', 'つ': 'ts', 'ゔ': 'v'}.get(c, K[c][:-1])
            o += b + K[n]; i += 2; continue
        o += K.get(c, c); i += 1
    return o
def macron(s): return s.replace('ou', 'ō').replace('oo', 'ō').replace('uu', 'ū')

ART = {'de': {'m': 'der', 'f': 'die', 'n': 'das'}, 'es': {'m': 'el', 'f': 'la'}, 'it': {'m': 'il', 'f': 'la'}, 'fr': {'m': 'le', 'f': 'la'}, 'pt': {'m': 'o', 'f': 'a'}}
VOWEL = re.compile('^[aeiouhàâéèêëîïôùûœæAEIOUHÉÊÎÔ]')
def article(L, g, w):
    a = ART[L].get(g)
    if not a: return None
    if L == 'fr' and VOWEL.match(w) and w not in ('haut', 'héros', 'hibou', 'homard', 'honte', 'huit', 'hasard', 'haine', 'hanche', 'hauteur', 'hiérarchie', 'hockey', 'hall', 'handicap', 'haricot', 'hache', 'halte', 'hausse', 'onze', 'hors'): return "l'"
    if L == 'it':
        if re.match('^[aeiouAEIOUàèéìòù]', w): return "l'"
        if g == 'm' and re.match(r'^(s[bcdfglmnpqrtvz]|z|ps|pn|gn|x|y)', w): return 'lo'
    if L == 'es' and g == 'f' and re.match(r'^(agua|alma|arma|águila|hambre|área|aula|ala|hacha|ave|arte|habla|hada|ancla|asma)$', w): return 'el'
    return a
def with_article(L, g, w):
    a = article(L, g, w)
    return w if not a else a + ('' if a.endswith("'") else ' ') + w

def gender(L, e):
    h = e.get('h', '')
    m = re.search(re.escape(e['w']) + r'\S*\s+(m or f|f or m|m|f|n)\b', h)
    return m.group(1) if m else None

def form(e, *tags, never=()):
    want = set(tags)
    best = None
    for f in e.get('f', []):
        t = set(f[1])
        if want <= t and not (t & (set(never) | {'archaic', 'obsolete', 'dated', 'rare', 'error-unrecognized-form', 'multiword-construction', 'vos-form', 'Early', 'nonstandard'})):
            n = len(t - want)
            if best is None or n < best[0]: best = (n, f[0])
    return best and best[1]

def forms_note(L, e, pos):
    """One short line: how the word changes."""
    w = e['w']
    if L == 'de':
        if pos == 'NOUN':
            p = form(e, 'nominative', 'plural', never=('diminutive',)) or form(e, 'plural', never=('diminutive', 'genitive', 'dative', 'accusative'))
            return p and p != '-' and ' ' not in p and f'Plural: die {p}'
        if pos == 'VERB':
            a, b, c = form(e, 'present', 'singular', 'third-person', never=('subjunctive', 'subordinate-clause')), form(e, 'past', never=('participle', 'subjunctive', 'plural')), form(e, 'participle', 'past')
            aux = 'ist' if any(f[0] == 'sein' and 'auxiliary' in f[1] for f in e.get('f', [])) else 'hat'
            if a and b and c: return f'er {a} · past: er {b} · perfect: er {aux} {c}'
        if pos == 'ADJ':
            c, s = form(e, 'comparative', never=('strong', 'weak', 'mixed', 'nominative', 'genitive')), form(e, 'superlative', never=('strong', 'weak', 'mixed', 'nominative', 'genitive'))
            if c and s and c != '-': return f'More: {c} · most: {s if s.startswith("am ") else "am " + s}'
    if L in ('es', 'fr', 'it', 'pt'):
        if pos == 'NOUN':
            p = form(e, 'plural', never=('feminine', 'diminutive'))
            return p and p != w and f'Plural: {p}'
        if pos == 'VERB':
            P = {'es': ('yo', 'tú', 'él'), 'fr': ('je', 'tu', 'il'), 'it': ('io', 'tu', 'lui'), 'pt': ('eu', 'você', 'nós')}[L]
            T = [('first-person', 'singular'), ('second-person', 'singular'), ('third-person', 'singular')]
            if L == 'pt': T = [T[0], T[2], ('first-person', 'plural')]
            N = ('subjunctive', 'imperative', 'imperfect', 'preterite', 'future', 'conditional', 'past', 'historic', 'negative', 'pluperfect')
            x = [form(e, 'present', *t, never=N) for t in T]; pp = form(e, 'participle', 'past', never=('feminine', 'plural'))
            if all(x) and pp:
                j = ("j'" if L == 'fr' and VOWEL.match(x[0]) and not x[0].startswith('ha') else P[0] + ' ') + x[0]
                return f'{j} · {P[1]} {x[1]} · {P[2]} {x[2]} · past participle: {pp}'
        if pos == 'ADJ':
            f = form(e, 'feminine', never=('plural',)); p = form(e, 'masculine', 'plural') or form(e, 'plural', never=('feminine',))
            if f and f != w: return f'Feminine: {f}' + (f' · plural: {p}' if p and p != w else '')
            if p and p != w: return f'Same for masculine and feminine · plural: {p}'
    if L == 'en':
        if pos == 'NOUN':
            p = form(e, 'plural'); return p and p != w and f'Plural: {p}'
        if pos == 'VERB':
            a, b, c = form(e, 'present', 'third-person') or form(e, 'third-person', 'singular'), form(e, 'past', never=('participle',)), form(e, 'participle', 'past')
            if b: return f'he/she {a or w + "s"} · past: {b}' + (f' · have {c}' if c else f' · have {b}')
        if pos == 'ADJ':
            c, s = form(e, 'comparative'), form(e, 'superlative')
            if c and s: return f'{w} · {c} · {s}'
    if L == 'ur' and pos == 'NOUN':
        g = re.search(r'\b(m|f)\b', e.get('h', ''))
        return g and ('Masculine' if g.group(1) == 'm' else 'Feminine')
    return None

GODAN = {'う': 'い', 'く': 'き', 'ぐ': 'ぎ', 'す': 'し', 'つ': 'ち', 'ぬ': 'に', 'ぶ': 'び', 'む': 'み', 'る': 'り'}
def ja_verb_note(w, ichidan):
    if w == 'する' or w.endswith('する'): return f'Polite: {w[:-2]}します · past: {w[:-2]}しました'
    if w in ('来る', 'くる'): return 'Polite: 来ます (kimasu) · past: 来ました'
    if w[-1] not in GODAN: return None
    stem = w[:-1] if ichidan else w[:-1] + GODAN[w[-1]]
    return f'Polite: {stem}ます · past: {stem}ました'

_simp = None
def simplify_chinese(s):
    """Traditional to simplified, with the table that comes with wordfreq (its own module needs jieba)."""
    global _simp
    if _simp is None:
        import gzip, msgpack, os, wordfreq
        with gzip.open(os.path.join(os.path.dirname(wordfreq.__file__), 'data', '_chinese_mapping.msgpack.gz'), 'rb') as f: _simp = msgpack.load(f, raw=False, strict_map_key=False)
    return s.translate(_simp).casefold() if False else s.translate(_simp)
