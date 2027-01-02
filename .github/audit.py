import subprocess as sp, time, re, io, base64
import xml.etree.ElementTree as ET
from PIL import Image
def adb(*args):
    return sp.check_output(['adb',*args],timeout=30)
def sh(*args):
    return adb('shell',*map(str,args))
def snap(name,delay=1.6):
    time.sleep(delay)
    im=Image.open(io.BytesIO(adb('exec-out','screencap','-p'))).convert('RGB')
    im.thumbnail((390,880))
    b=io.BytesIO()
    im.save(b,'JPEG',quality=82)
    data=base64.b64encode(b.getvalue()).decode()
    for i in range(0,len(data),3500):
        print('FRAME',name,i,data[i:i+3500])
def nodes():
    for _ in range(2):
        try:
            sh('uiautomator','dump','/sdcard/tree.xml')
            return [n.attrib for n in ET.fromstring(sh('cat','/sdcard/tree.xml')).iter('node')]
        except Exception:
            time.sleep(1)
    return []
def tap(label):
    items=nodes()
    for n in items:
        if any(re.fullmatch(label,n[k],re.I) for k in ('text','content-desc')):
            a,b,c,d=map(int,re.findall(r'\d+',n['bounds']))
            sh('input','tap',(a+c)//2,(b+d)//2)
            return True
    print('MISS',label,[n['text'] or n['content-desc'] for n in items][:28])
    return False
def back():
    sh('input','keyevent',4)
    time.sleep(1)
def visit(label,name):
    if tap(label):
        snap(name)
        back()
sh('am','start','-W','-n','com.cadence.podcasts.debug/app.podiumpodcasts.podium.AppActivity')
snap('home',7)
if tap('Settings'):
    snap('settings')
    for l in ['Appearance','Playback','Downloads and storage','Background activity','Database and Backup','Synchronization','Privacy']:
        visit(l,l.split()[0]+'Pane')
    sh('input','swipe',550,1780,550,380,400)
    snap('settingsLower')
    visit('Open-source licenses','licenses')
    back()
visit('Add','add')
if tap('Discover'):
    snap('discover',5)
    if tap('Search.*'):
        snap('discoverSearch')
        back()
        if not any(n['text']=='Library' for n in nodes()): back()
if tap('Library'):
    snap('library')
    for l in ['Downloads','Liked','Continue playing.*','New episodes.*','Hear later','History']:
        visit(l,l.split()[0])
    if tap('Shows'): snap('shows')
    if tap('Folders'): visit('New folder','folder')
    if tap('Search.*'): snap('librarySearch')
