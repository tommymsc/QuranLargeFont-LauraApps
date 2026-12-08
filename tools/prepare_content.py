#!/usr/bin/env python3
from pathlib import Path
import xml.etree.ElementTree as ET
import json, hashlib, shutil, base64
EXPECTED_TEXT_SHA256='6933e133dd56db778c801bf738848454e43648105a151e8d84d86a7cae39ec5f'
EXPECTED_METADATA_SHA256='8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a'
ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'content'; OUT=ROOT/'app/src/main/assets'
COUNTS=[7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6]
def main():
    q=SRC/'quran-uthmani.txt'; m=SRC/'quran-data.xml'; digest=SRC/'quran-uthmani.sha256'
    if not all(p.is_file() for p in (q,m,digest)):
        raise SystemExit('Required: original numbered Tanzil text, metadata XML and reviewed SHA-256 in content/.')
    raw=q.read_bytes(); expected=digest.read_text().split()[0].lower()
    if expected!=EXPECTED_TEXT_SHA256 or hashlib.sha256(raw).hexdigest()!=EXPECTED_TEXT_SHA256: raise SystemExit('Source checksum mismatch')
    if hashlib.sha256(m.read_bytes()).hexdigest()!=EXPECTED_METADATA_SHA256: raise SystemExit('Metadata checksum mismatch')
    verses=[]
    for line in raw.decode('utf-8-sig').splitlines():
        if not line.strip() or line.startswith('#'): continue
        parts=line.split('|',2)
        if len(parts)!=3: raise SystemExit('Expected numbered Tanzil text: sura|aya|text')
        s,a,t=parts; verses.append((int(s),int(a),t))
    order=[(s,a) for s,n in enumerate(COUNTS,1) for a in range(1,n+1)]
    if len(verses)!=6236 or len(COUNTS)!=114 or [(s,a) for s,a,t in verses]!=order or any(not t.strip() for s,a,t in verses): raise SystemExit('Verse sequence invalid')
    if b'Tanzil' not in raw or b'Copyright' not in raw: raise SystemExit('Original copyright notice missing')
    root=ET.parse(m).getroot(); suras=root.findall('./suras/sura'); juzs=root.findall('./juzs/juz')
    if len(suras)!=114 or len(juzs)!=30: raise SystemExit('Metadata incomplete')
    names=[]
    for i,s in enumerate(suras,1):
        if int(s.attrib['index'])!=i or int(s.attrib['ayas'])!=COUNTS[i-1]: raise SystemExit('Metadata mismatch')
        names.append({'ar':s.attrib['name'],'en':s.attrib['tname'],'count':COUNTS[i-1]})
    starts=[]
    for j,z in enumerate(juzs,1):
        if int(z.attrib['index'])!=j: raise SystemExit('Juz order mismatch')
        s,a=int(z.attrib['sura']),int(z.attrib['aya'])
        if (s,a) not in order: raise SystemExit('Invalid Juz start')
        starts.append([s,a])
    if starts[0]!=[1,1] or [tuple(x) for x in starts]!=sorted(set(map(tuple,starts))): raise SystemExit('Invalid Juz ordering')
    OUT.mkdir(parents=True,exist_ok=True); shutil.copyfile(q,OUT/'quran-uthmani.txt')
    (OUT/'metadata.json').write_text(json.dumps({'surahs':names,'juz':starts},ensure_ascii=False),encoding='utf8')
    fontdir=OUT/'fonts'
    font=base64.b64decode((fontdir/'AmiriQuran.b64').read_text().strip(),validate=True)
    if font[:4]!=b'\x00\x01\x00\x00' or len(font)<50000: raise SystemExit('Invalid Amiri Quran font')
    git_hash=hashlib.sha1(('blob '+str(len(font))+'\0').encode()+font).hexdigest()
    if git_hash!='2a4de2c4fd3e6fd23656586151935a98723acaff': raise SystemExit('Amiri Quran font checksum mismatch')
    if 'SIL OPEN FONT LICENSE' not in (fontdir/'OFL.txt').read_text(): raise SystemExit('Font license missing')
    (fontdir/'AmiriQuran.ttf').write_bytes(font)
    print('Amiri Quran font verified:',git_hash)
    print('Validated structural integrity: 114 surahs, 6236 verses, 30 juz. SHA-256:',expected)
if __name__=='__main__': main()
