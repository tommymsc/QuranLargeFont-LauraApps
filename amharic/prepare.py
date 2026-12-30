from pathlib import Path
import json,hashlib,shutil
base=Path(__file__).resolve().parent
out=base/'src/main/assets'
out.mkdir(exist_ok=True,parents=True)
raw=(base/'translation.json').read_bytes()
assert hashlib.sha256(raw).hexdigest()=='a6997681f253a19dd4d1aff33d14a1d69c84c586a9d5747efffc9cd1d89b30c0'
trans=json.loads(raw)
orig=out/'quran-uthmani.txt'
assert hashlib.sha256(orig.read_bytes()).hexdigest()=='6933e133dd56db778c801bf738848454e43648105a151e8d84d86a7cae39ec5f'
expected=[tuple(map(int,r.split('|')[:2])) for r in orig.read_text().splitlines() if r and not r.startswith('#')]
assert len(trans)==114 and len(expected)==6236
actual=[]
for i in range(1,115):
 rows=trans[str(i)]
 for j,r in enumerate(rows,1):
  assert (r['chapter'],r['verse'])==(i,j) and r['text'].strip(),(i,j)
  actual.append((i,j))
 (out/f'am{i}.json').write_text(json.dumps(rows,ensure_ascii=False))
assert actual==expected
print('Verified Arabic and Amharic verse mapping',len(actual))
