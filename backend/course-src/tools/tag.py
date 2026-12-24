"""Stage B: words, dictionary forms and grammar of every sentence. usage: tag.py <code>"""
import sys, json, gzip, time
import spacy
L = sys.argv[1]
MODEL = {'en': 'en_core_web_sm', 'zh': 'zh_core_web_sm'}.get(L, f'{L}_core_news_sm')
def load(p): return [json.loads(l) for l in gzip.open(p, 'rt', encoding='utf8')]
rows = load(f'work/s_{L}.jsonl.gz')
if L == 'ko':
    import re
    for t, en, _, _ in load('work/x_ko.jsonl.gz'):
        if re.search(r'[A-Za-z0-9一-龥\[\]()\-…:;/~"“”]', t) or len(t) > 60 or len(t) < 4: continue
        if not re.search(r'[.!?]$', t):
            if not re.search(r'(다|요|까|니|자|네|지|라)$', t) or not en[:1].isupper(): continue
            t += '?' if en.endswith('?') else '.'
        if not re.search(r'[.!?]$', en): en += '.'
        if ('?' in t) != ('?' in en) or re.search(r'[\[\]()/]|\blit\b', en): continue
        if not en.strip('"')[:1].isupper() or re.search('[―—–\n]', t + en): continue
        rows.append([-len(rows), t, [en.strip('"')], [], 5, 0])
    for i, l in enumerate(open('A:/Projects/OpenWord/backend/course-src/sentences-ko.txt', encoding='utf8')):
        if not l.startswith('#'): t, en = l.strip().split(' | '); rows.append([-100000 - i, t, [en], [], 6, 0])
if L == 'zh':
    # The course is in simplified characters, like the zh-CN voice of the phone.
    import os; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__))); from lang import simplify_chinese
    simp = lambda t: simplify_chinese(t).replace('妳', '你').replace('著', '着')
    seen = set(); new = []
    for r in rows:
        r[1] = simp(r[1]); r[3] = [simp(x) for x in r[3]]
        if r[1] not in seen: seen.add(r[1]); new.append(r)
    rows = new
# A sentence is kept while it still adds a word that has fewer than 45 examples: native speakers and
# sentences without the Tom and Mary of the collection go first, so that they fill the places.
import random, re
from collections import Counter
random.seed(3)
names = re.compile(r"\b(Tom|Mary|Maria|Marie|John|Ken|Boston|Alice|Bob|Jim)\b|トム|メアリ|汤姆|湯姆|玛丽|瑪麗|톰|메리")
rank = lambda r: (r[4] != 6, 0 if r[5] else 1, 1 if names.search(r[1]) else 0, 0 if r[4] >= 5 else 1, random.random())
rows.sort(key=rank); have = Counter(); keep = []
if L == 'ko': rows = [r for i, r in enumerate(rows) if r[1] not in {x[1] for x in rows[:200]} or i < 200]
for r in rows:
    t = r[1].lower()
    ws = set(re.findall(r"[^\W\d_]+", t)) if L not in ('ja', 'zh') else {t[i:i+2] for i in range(len(t) - 1)}
    band = 0 if len(t) < 32 else 1 if len(t) < 60 else 2
    if r[5] or any(have[w, band] < 45 for w in ws):
        keep.append(r)
        for w in ws: have[w, band] += 1
print(L, 'kept', len(keep), 'of', len(rows)); rows = keep[:140000]
nlp = spacy.load(MODEL, exclude=['ner', 'parser', 'senter'])
t0 = time.time(); n = 0
with gzip.open(f'work/t_{L}.jsonl.gz', 'wt', encoding='utf8', compresslevel=4) as f:
    for doc, r in nlp.pipe(((r[1], r) for r in rows), as_tuples=True, batch_size=400):
        toks = [[t.text, t.lemma_, t.pos_ or '', str(t.morph), len(t.whitespace_), t.tag_ if L in ('ko', 'ja', 'en', 'zh') else ''] for t in doc if not t.is_space]
        f.write(json.dumps(r + [toks], ensure_ascii=False) + '\n'); n += 1
print(L, n, round(time.time() - t0), 's')
