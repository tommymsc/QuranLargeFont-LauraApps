import subprocess as sp,time,re,xml.etree.ElementTree as ET
pkg='com.lauraapps.quranamharic.preview2'
def adb(*a):return sp.check_output(['adb',*a],timeout=30)
def go():adb('shell','am','start','-W','-n',pkg+'/com.lauraapps.quranamharic.Reader')
def shot(name):open(name+'.png','wb').write(adb('exec-out','screencap','-p'))
def item(value,tap=False):
 for i in range(10):
  try:
   adb('shell','uiautomator','dump','/sdcard/screen.xml')
   root=ET.fromstring(adb('exec-out','cat','/sdcard/screen.xml'))
   for n in root.iter('node'):
    if value in [n.get('text'),n.get('content-desc')]:
     print('PASS',value,flush=True)
     if tap:
      l,t,r,b=map(int,re.findall(r'\d+',n.get('bounds')))
      adb('shell','input','tap',str((l+r)//2),str((t+b)//2))
     return
  except Exception:pass
  time.sleep(1)
 shot('failure')
 raise RuntimeError(value)
adb('shell','cmd','connectivity','airplane-mode','enable')
go()
item('ቁርኣን')
item('Al-Faatiha')
shot('home')
item('Al-Faatiha',True)
item('1:1')
item('አማርኛ')
shot('reader')
item('ዕልባት 1:1',True)
item('ዕልባት አስወግድ 1:1')
item('አማርኛ',True)
item('1:1')
item('ሌሊት',True)
item('ቀን')
shot('night')
adb('shell','am','force-stop',pkg)
go()
item('ማንበብ ይቀጥሉ')
item('ዕልባቶች',True)
item('Al-Faatiha    1:1')
shot('saved')
print('PASS offline launch, bilingual reader, bookmark persistence, restart')
