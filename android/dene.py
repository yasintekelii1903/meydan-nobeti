"""Paketi sanal telefona kurar; oyun açılıyor mu, geri tuşu, köprüler ve test reklamları çalışıyor mu bakar."""
import json, os, re, subprocess, time, urllib.request
import websocket
P = 'com.tekeligame.meydannobeti'; ID = 'meydan'; YATAY = True; K = 'deneme'; os.makedirs(K, exist_ok=True)
def adb(*a, t=120):
    try: return subprocess.run(['adb', *a], capture_output=True, timeout=t).stdout
    except subprocess.TimeoutExpired: return b''
def sh(c): return adb('shell', c).decode(errors='ignore')
def cek(ad): open(f'{K}/{ad}.png', 'wb').write(adb('exec-out', 'screencap', '-p'))
gunluk = open(f'{K}/sonuc.txt', 'w')
def yaz(*x): print(*x, flush=True); print(*x, file=gunluk, flush=True)
def js(k, t=90):
    pid = sh('pidof ' + P).split()
    if not pid: return 'KAPALI'
    adb('forward', 'tcp:9333', f'localabstract:webview_devtools_remote_{pid[0]}')
    try:
        s = json.load(urllib.request.urlopen('http://127.0.0.1:9333/json', timeout=30))
        u = [x for x in s if 'appassets' in x.get('url', '')][0]['webSocketDebuggerUrl']
        w = websocket.create_connection(u, timeout=t, suppress_origin=True)
        w.send(json.dumps({'id': 1, 'method': 'Runtime.evaluate', 'params': {'expression': k, 'returnByValue': True, 'awaitPromise': True}}))
        while True:
            r = json.loads(w.recv())
            if r.get('id') == 1: w.close(); return r['result']['result'].get('value', r['result'].get('exceptionDetails', {}).get('text'))
    except Exception as e: return 'HATA ' + repr(e)
def ust(): return (re.findall(r'ResumedActivity[^\n]*? ([\w.]+/[\w.$]+)', sh('dumpsys activity activities')) or ['?'])[0]
def kapat():
    for i in range(16):
        if 'MainActivity' in ust(): return True
        sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml')
        m = [n for n in re.findall(r'<node [^>]*>', x) if re.search(r'(text|content-desc)="[^"]*(close|kapat|dismiss|skip)[^"]*"', n, re.I)]
        if m:
            b = list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]*)"', m[-1]).group(1)))); sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}')
        else: sh('input tap 1010 90' if i % 3 == 0 else 'input tap 70 90' if i % 3 == 1 else 'input keyevent 4')
        time.sleep(5)
    return 'MainActivity' in ust()
def bekle(k, n=60):
    for i in range(n):
        r = js(k)
        if r is True: return i * 5
        time.sleep(5)
    return 'GELMEDİ ' + str(r)
sh('settings put secure immersive_mode_confirmations confirmed')
adb('install', '-r', 'android/app/build/outputs/apk/magaza/debug/app-magaza-debug.apk', t=400)
adb('logcat', '-c'); canli = subprocess.Popen(['adb', 'logcat'], stdout=open(f'{K}/canli.txt', 'wb')); bas = time.time()
sh(f'am start -W -n {P}/.MainActivity'); time.sleep(12); cek('1-yukleme')
yaz('karsilama', bekle("!!document.getElementById('orkI')")); time.sleep(4); cek('2-karsilama')
yaz('dil', js("[__en,document.title,navigator.language,innerWidth,innerHeight,document.documentElement.style.cssText].join(' | ')"))
yaz('kopruler', js("[typeof AndroidGiris,typeof AndroidReklam,typeof AndroidPaylas].join()"))
# Google düğmesi: sanal telefonda hesap yok, uyarı ya da hesap ekranı çıkmalı
js("document.querySelector('#orkI [data-b=gir]').click();1"); time.sleep(25); cek('3-google'); yaz('google', ust(), js("(document.querySelector('#orkI .hat')||{}).textContent"))
if 'MainActivity' not in ust(): sh('input keyevent 4'); time.sleep(5)
js("document.querySelector('#orkI [data-b=kap]').click();1"); time.sleep(8); cek('4-menu')
# Yavaş sanal ekran kartı reklamı boğmasın: menüdeyken çizimi durdur
if ID in ('sincap', 'turbo'): js("window.__raf=requestAnimationFrame;window.requestAnimationFrame=()=>0;1"); time.sleep(15)
if ID == 'meydan': js("document.getElementById('go').click();1"); time.sleep(15); js("document.getElementById('skip').click();1"); time.sleep(8); js("document.getElementById('yes').click();1"); time.sleep(25); cek('4b-oyun'); sh('input keyevent 4'); time.sleep(6); cek('4c-harita')
if ID == 'balik': js("document.getElementById('btnStart').click();1"); time.sleep(20); cek('4b-oyun'); sh('input keyevent 4'); time.sleep(4); cek('4c-durak')
if ID == 'baskan': js("document.querySelector('[data-a=newCareer]').click();1"); time.sleep(3); js("document.querySelector('[data-a=pickClub]').click();1"); time.sleep(5); cek('4b-kariyer')
yaz('dil degistir', js("(localStorage.setItem(ID+'_dil','tr'),1)".replace('ID', repr(ID))))
js("Ortak.ac();1"); time.sleep(3); cek('5-hesap'); sh('input keyevent 4'); time.sleep(3); yaz('geri hesabi kapatti', js("!document.getElementById('orkH')"))
yaz('pano', js("(AndroidPaylas.kopyala('deneme 123'),AndroidPaylas.yapistir())"), 'link', js("__link('AB12')"))
yaz('fotograf', js("(()=>{const c=document.createElement('canvas');c.width=c.height=40;c.getContext('2d').fillRect(0,0,40,40);return AndroidPaylas.kaydet(c.toDataURL('image/jpeg'),'deneme.jpg')})()"))
# ödüllü reklam (Google'ın test reklamı)
js("window.__od='bekliyor';Ortak.hazirla();1"); time.sleep(60 if ID in ('sincap', 'turbo') else 20)
js("Ortak.odul(()=>{window.__od='verildi'},s=>{window.__od='yok '+s});1"); time.sleep(12); yaz('odul ekrani', ust()); cek('6-odul'); time.sleep(35)
yaz('kapandi', kapat()); time.sleep(5); yaz('odul', js('__od'), 'kalan', js('Ortak.kalan()'))
# geçiş reklamı: 2 dakika kuralı ve sayaç
while time.time() - bas < 200: time.sleep(5)
js("localStorage.setItem('%s_h_gs','20');AndroidReklam.hazirla('gecis');1" % ID); time.sleep(60 if ID in ('sincap', 'turbo') else 18)
js("window.__ge='bekliyor';Ortak.gecis(()=>{window.__ge='devam'});1"); time.sleep(12); yaz('gecis ekrani', ust(), js('__ge')); cek('7-gecis'); time.sleep(6)
yaz('kapandi', kapat()); time.sleep(5); yaz('gecis', js('__ge'), 'sayac', js("localStorage.getItem('%s_h_gs')" % ID)); cek('8-sonra')
# Türkçe yeniden açılış, geri tuşu ile çıkış ve dönüş
sh('input keyevent 4'); time.sleep(6); yaz('geri sonrasi', ust()); sh(f'am start -n {P}/.MainActivity'); time.sleep(8); yaz('donus', ust(), js("document.title"))
js("location.reload();1"); time.sleep(20); bekle("document.readyState==='complete'"); time.sleep(40); cek('9-turkce'); yaz('dil', js("[__en,document.title].join()"))
if YATAY is False and ID in ('turbo', 'sincap'): js("AndroidPaylas.yon(1);1"); time.sleep(6); yaz('yatay', js("innerWidth>innerHeight"), js("document.documentElement.style.cssText")); cek('10-yatay')
yaz('surec', sh('pidof ' + P).strip()); open(f'{K}/log.txt', 'wb').write(adb('logcat', '-d')); yaz('cokme', sh('logcat -d -b crash').count('FATAL'))
yaz('js hatalari', len(re.findall(r'Uncaught', open(f'{K}/log.txt', encoding='utf8', errors='ignore').read())))
if ID == 'turbo':
    sh('settings put system accelerometer_rotation 0'); sh('am force-stop ' + P); time.sleep(3); sh(f'am start -n {P}/.MainActivity'); time.sleep(90)
    js("document.querySelector('#orkI [data-b=kap]')&&document.querySelector('#orkI [data-b=kap]').click();1"); time.sleep(5); js("document.getElementById('goSolo').click();1"); time.sleep(10); cek('11-secim')
    yaz('goruntu', js("(()=>{const b=[...document.querySelectorAll('#oQ button')];b[b.length-1].click();return b.map(x=>x.textContent).join()})()")); time.sleep(3)
    yaz('yaris basla', js("document.getElementById('start').click();1"))
    for i in range(10): time.sleep(20); cek(f'12-yaris{i}'); yaz('yaris', i, sh('pidof ' + P).strip() or 'KAPALI', js("document.body.className+' '+innerWidth"), sh('cat /proc/meminfo | head -3').split())
canli.kill()
