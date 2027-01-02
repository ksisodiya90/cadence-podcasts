import subprocess as sp, time, re, io, base64
import xml.etree.ElementTree as ET
from PIL import Image
def adb(*args):
    return sp.check_output(['adb',*args],timeout=65)
def sh(*args):
    return adb('shell',*map(str,args))
def snap(name,delay=1.6):
    time.sleep(delay)
    im=Image.open(io.BytesIO(adb('exec-out','screencap','-p'))).convert('RGB')
    
    b=io.BytesIO()
    im.save(b,'JPEG',quality=86)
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
import sqlite3, wave, http.server, threading, os
from PIL import ImageDraw
pkg='com.cadence.podcasts.debug'
def launch():
    sh('am','start','-W','-n',pkg+'/app.podiumpodcasts.podium.AppActivity')
    time.sleep(6)
    if any(n['text']=='Wait' for n in nodes()):
        tap('Wait')
        time.sleep(3)
launch()
snap(os.environ['PASS']+'Empty')
sh('am','force-stop',pkg)
def runas(*args):
    return adb('exec-out','run-as',pkg,*args)
for suffix in ('','-wal','-shm'):
    name='podiumDB'+suffix
    data=runas('cat','databases/'+name)
    if len(data)>256: open('/tmp/'+name,'wb').write(data)
os.chdir('/tmp')
os.mkdir('media')
os.chdir('media')
with wave.open('episode.wav','wb') as f:
    f.setparams((1,2,8000,0,'NONE',''))
    f.writeframes(bytes(8000*2*180))
im=Image.new('RGB',(600,600),'#16424c')
pen=ImageDraw.Draw(im)
for i in range(8):pen.arc((25+i*25,25+i*25,575-i*25,575-i*25),25,310,fill='#ffaf67',width=12)
im.save('art.png')
server=http.server.ThreadingHTTPServer(('127.0.0.1',8290),http.server.SimpleHTTPRequestHandler)
threading.Thread(target=server.serve_forever,daemon=True).start()
adb('reverse','tcp:8290','tcp:8290')
db=sqlite3.connect('/tmp/podiumDB')
base='http://127.0.0.1:8290/'
now=int(time.time())
desc='Listen to the sounds of the city at dawn. This is a test episode for the Cadence Android audit.'
db.execute('insert into podcast values (?,?,?,?,?,?,?,?,?,?,?,?)',(base,base,'City Sounds',desc,'Studio One',base+'art.png',-15252916,'en',0,'',0,0))
db.execute('insert into podcastSubscription values (?,?,?,?,?,?,?,?)',(base,0,0,now,2,'','',''))
for i,title in enumerate(['Early trains and the changing rhythm of a city before sunrise','Walking by the river','On the night bus']):
    db.execute('insert into podcastEpisode values (?,?,?,?,?,?,?,?,?,?,?,?,?,?)',(str(i),str(i),base,base,title,desc,base+'art.png','Studio One',now-900*(i+1),180,base+'episode.wav?i='+str(i),'City Sounds',-15252916,i!=0))
    db.execute('insert into podcastEpisodePlayState values (?,?,?,?)',(str(i),28 if i==0 else 0,0,now))
db.commit()
db.execute('pragma wal_checkpoint(truncate)')
db.close()
runas('rm','-f','databases/podiumDB-wal','databases/podiumDB-shm')
adb('push','/tmp/podiumDB','/data/local/tmp/live.db')
print('copy',runas('cp','/data/local/tmp/live.db','databases/podiumDB'))
print('verified',runas('cat','databases/podiumDB')==open('/tmp/podiumDB','rb').read())
launch()
w,h=map(int,re.findall(r'(\d+)x(\d+)',sh('wm','size').decode())[-1])
def hit(x,y):
    sh('input','tap',int(w*x),int(h*y))
def capture(name):
    global snap
    snap(os.environ['PASS']+name,2)
capture('Home')
hit(.5,.935)
time.sleep(5)
capture('Discover')
hit(.34,.095)
time.sleep(1)
if b'mInputShown=true' in sh('dumpsys','input_method'): sh('input','keyevent',4)
capture('Search')
sh('am','force-stop',pkg)
launch()
if tap('Play|Resume.*|.*left|3m|3:00|Play episode|.*min'):
    time.sleep(3)
    sh('input','keyevent',127)
    capture('Player')
else: raise RuntimeError('Missing playback action')
server.shutdown()
