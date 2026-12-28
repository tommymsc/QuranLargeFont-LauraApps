"""Isolated emulator with Google demo units. Never tap ad content."""
import re
import sys
import subprocess
import time
import xml.etree.ElementTree as ET

pkg="com.lauraapps.quranlargefont.preview"
def adb(*args):
    return subprocess.check_output(["adb",*args],text=True,timeout=45)

def logs():
    return adb("logcat","-d","-s","QuranAds:D")

def wait(*keys,seconds=25):
    for _ in range(seconds):
        data=logs()
        if any(key in data for key in keys):return data
        time.sleep(1)
    raise AssertionError((keys,logs()))

def start(*extras):
    adb("shell","am","force-stop",pkg)
    adb("logcat","-c")
    adb("shell","am","start","-W","-a","android.intent.action.MAIN","-c","android.intent.category.LAUNCHER","-n",pkg+"/com.lauraapps.quranlargefont.MainActivity",*extras)

def shot(name):
    with open("qa-"+name+".png","wb") as out:
        subprocess.run(["adb","exec-out","screencap","-p"],stdout=out,check=True,timeout=30)

def tap(label):
    for _ in range(6):
        try:
            adb("shell","uiautomator","dump","/sdcard/ui.xml")
            tree=ET.fromstring(adb("shell","cat","/sdcard/ui.xml"))
        except (subprocess.SubprocessError,ET.ParseError):continue
        for node in tree.iter("node"):
            if node.get("package")!=pkg:continue
            if node.get("content-desc")!=label and (label in ("Quran","Plan","Progress","Home") or node.get("text")!=label):continue
            x,y,r,b=map(int,re.findall(r"-?\d+",node.get("bounds")))
            adb("shell","input","tap",str((x+r)//2),str((y+b)//2))
            time.sleep(1)
            return
        time.sleep(1)
    raise AssertionError("Missing "+label)

def dismiss(target):
    time.sleep(7)
    for _ in range(4):
        if target in logs():return
        try:
            adb("shell","uiautomator","dump","/sdcard/ui.xml")
            tree=ET.fromstring(adb("shell","cat","/sdcard/ui.xml"))
        except (subprocess.SubprocessError,ET.ParseError):continue
        if any(n.get("text","").replace("’","'") in ("Pixel Launcher isn't responding","Quickstep isn't responding") for n in tree.iter("node")):
            close=next(n for n in tree.iter("node") if n.get("resource-id")=="android:id/aerr_close")
            x,y,r,b=map(int,re.findall(r"-?\d+",close.get("bounds")))
            adb("shell","input","tap",str((x+r)//2),str((y+b)//2))
            time.sleep(2)
            continue
        # Only use SDK dismissal controls on the demo application.
        for n in tree.iter("node"):
            if n.get("package")!=pkg:continue
            if not any(n.get(k,"").strip().lower() in ("continue to app","close","close ad","dismiss","close interstitial ad") for k in ("text","content-desc")):continue
            x,y,r,b=map(int,re.findall(r"-?\d+",n.get("bounds")))
            if target in logs():return
            adb("shell","input","tap",str((x+r)//2),str((y+b)//2))
            break
        else:
            print("Dismiss controls",[(n.get("text"),n.get("content-desc")) for n in tree.iter("node") if n.get("text") or n.get("content-desc")][:14],flush=True)
            adb("shell","input","keyevent","KEYCODE_BACK")
        time.sleep(2)

def inspect_reader():
    adb("shell","uiautomator","dump","/sdcard/ui.xml")
    tree=ET.fromstring(adb("shell","cat","/sdcard/ui.xml"))
    return [n for n in tree.iter("node") if n.get("package")==pkg]

def verify_reader():
    shot("reading")
    tap("Increase text size")
    tap("Reading settings")
    shot("settings")
    tap("Large text and high contrast")
    tap("DONE" if any(n.get("text")=="DONE" for n in inspect_reader()) else "Done")
    shot("contrast")
    tap("Full screen")
    shot("focus")
    assert not any(n.get("text")=="Mark as read" for n in inspect_reader())
    tap("Auto-scroll")
    time.sleep(3)
    adb("shell","input","tap","540","810")
    time.sleep(1)
    assert any(n.get("content-desc")=="Auto-scroll" for n in inspect_reader())
    assert re.search(r"flow stopped offset -[1-9]",logs()),logs()
    tap("Exit full screen")
    tap("Go to verse")
    entry=next(n for n in inspect_reader() if n.get("class")=="android.widget.EditText")
    x,y,r,b=map(int,re.findall(r"-?\d+",entry.get("bounds")))
    adb("shell","input","tap",str((x+r)//2),str((y+b)//2))
    adb("shell","input","text","4")
    tap("GO" if any(n.get("text")=="GO" for n in inspect_reader()) else "Go")
    assert any("4 / 7" in n.get("text","") for n in inspect_reader())
    start()
    wait("section home",seconds=7)
    time.sleep(1)
    tap("CONTINUE READING")
    assert any("4 / 7" in n.get("text","") for n in inspect_reader())
    assert "requesting" not in logs()
    print("PASS reader settings, focus, pause, verse 4 restored offline",flush=True)

time.sleep(20)
adb("shell","wm","dismiss-keyguard")
adb("shell","settings","put","secure","immersive_mode_confirmations","confirmed")
def reader_checks():
    adb("shell","am","force-stop",pkg)
    adb("shell","cmd","connectivity","airplane-mode","enable")
    adb("shell","svc","wifi","disable")
    adb("shell","svc","data","disable")
    time.sleep(4)
    start()
    wait("section home",seconds=6)
    assert "requesting" not in logs()
    time.sleep(1)
    tap("CONTINUE READING")
    wait("section reader")
    shot("offline")
    verify_reader()
    assert "impression" not in logs()
    print("PASS offline home and reader",logs(),flush=True)
    adb("shell","cmd","connectivity","airplane-mode","disable")
    adb("shell","svc","wifi","enable")
    adb("shell","svc","data","enable")
    time.sleep(10)
    assert "app_open impression" not in logs() and "interstitial impression" not in logs(),logs()
    adb("shell","input","keyevent","KEYCODE_BACK")
    wait("banner impression",seconds=40)
    print("PASS reconnection without interrupting reading",flush=True)

try:
    if "reader" in sys.argv:
        reader_checks()
        sys.exit(0)
    adb("shell","pm","clear",pkg)
    for attempt in range(2):
        start()
        wait("app_open startup waiting")
        if "app_open impression" in wait("app_open impression","section home"):break
        assert "app_open startup timeout" in logs() or "app_open failed" in logs(),logs()
        time.sleep(7)
        assert "app_open impression" not in logs(),logs()
        print("PASS delayed ad suppressed after startup",flush=True)
    if "app_open impression" in wait("app_open impression","section home"):
        shot("opening")
        dismiss("section home")
    wait("section home")
    wait("banner impression")
    shot("home")
    if "native impression" not in logs():
        adb("shell","input","swipe","480","1410","480","540","690")
    wait("native impression",seconds=65)
    assert logs().count("app_open impression")<=1,logs()
    shot("native")
    assert logs().count("interstitial requesting")==1 and "interstitial impression" not in logs(),logs()
    time.sleep(10)
    tap("Quran")
    wait("section catalog")
    assert logs().count("interstitial requesting")==1 and "interstitial impression" not in logs(),logs()
    assert 1<=logs().count("app_open requesting")<=2,logs()
    shot("catalog")
    tap("Plan")
    wait("section plan")
    wait("interstitial loaded")
    assert logs().count("banner requesting")==1,logs()
    tap("Progress")
    wait("interstitial impression")
    shot("interstitial")
    dismiss("section progress")
    wait("section progress")
    assert logs().count("interstitial impression")==1
    assert logs().count("interstitial requesting")==1,logs()
    assert logs().count("banner requesting")==1
    print("PASS one banner request across four sections and interstitial",logs(),flush=True)
    print("PASS native and bounded opening",flush=True)
    start("--ez","qa_no_fill","true")
    if "app_open impression" in wait("app_open impression","section home"):dismiss("section home")
    wait("section home")
    if "native simulated" not in logs():
        adb("shell","input","swipe","480","1250","480","720","550")
    wait("native failed no_fill wait_ms=600000")
    wait("banner impression")
    assert logs().count("native simulated")==1 and logs().count("banner requesting")==1,logs()
    time.sleep(2)
    start()
    if "app_open impression" in wait("app_open impression","section home"):dismiss("section home")
    wait("section home")
    wait("native deferred")
    wait("banner impression")
    assert "native requesting" not in logs() and logs().count("banner requesting")==1,logs()
    print("PASS simulated native no-fill across restart, one footer banner",logs(),flush=True)
finally:
    print(logs(),flush=True)
    print(adb("logcat","-d","-s","Ads:W","AndroidRuntime:E")[-3000:],flush=True)
    shot("last")
    adb("shell","cmd","connectivity","airplane-mode","disable")
    adb("shell","svc","wifi","enable")
    adb("shell","svc","data","enable")
