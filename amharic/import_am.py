import json,urllib.request,time,hashlib,concurrent.futures,re
from pathlib import Path
from urllib.parse import urljoin
src='https://quranenc.com/api/v1/'
key='amharic_sadiq'
def get(url):
    for n in range(3):
        try:
            with urllib.request.urlopen(url,timeout=25) as f:return f.read()
        except Exception as e:
            print(url,e,flush=True)
            if n==2:raise
            time.sleep(2+n*4)
def api(path):return json.loads(get(src+path))
out=Path('am-output')
out.mkdir(exist_ok=True)
meta=json.load(open('app/src/main/assets/metadata.json'))
def version():
    items=api('translations/list/am')['translations']
    item=next(i for i in items if i['key']==key)
    print(item['title'],item['version'],list(item),flush=True)
    return item['version']
v=version()
def chapter(i):
    time.sleep(.35)
    rows=api('translation/sura/'+key+'/'+str(i))['result']
    if i==1:print(list(rows[0]),flush=True)
    assert len(rows)==meta['surahs'][i-1]['count']
    for j,r in enumerate(rows,1):
        assert int(r['sura'])==i and int(r['aya'])==j and r['translation'].strip(),(i,j)
    (out/f'{i}.json').write_text(json.dumps(rows,ensure_ascii=False))
    return len(rows)
with concurrent.futures.ThreadPoolExecutor(3) as pool:
    assert sum(pool.map(chapter,range(1,115)))==6236
assert v==version()
(out/'version.txt').write_text(v)
print('Validated 6236 translations',flush=True)
