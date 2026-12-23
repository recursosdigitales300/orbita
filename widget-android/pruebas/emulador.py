"""Instala la mini app en el emulador, entra, pone el widget y marca una tarea."""
import subprocess, time, re, json, urllib.request, sys, os
os.makedirs('fotos', exist_ok=True)
def adb(*a, bin=False):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=60); return r.stdout if bin else r.stdout.decode(errors='replace') + r.stderr.decode(errors='replace')
def foto(n): open(f'fotos/{n}.png', 'wb').write(adb('exec-out', 'screencap', '-p', bin=True))
def arbol(): adb('shell', 'uiautomator', 'dump', '/sdcard/v.xml'); return adb('exec-out', 'cat', '/sdcard/v.xml')
def buscar(t, seg=25, clase=''):
    fin = time.time() + seg
    while time.time() < fin:
        for n in re.findall(r'<node[^>]*>', arbol()):
            if clase in n and re.search(rf'(text|content-desc)="{t}"', n):
                a, b, c, d = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups())
                if c > a and d > b: return (a + c) // 2, (b + d) // 2
        time.sleep(.7)
    foto('falla'); print(arbol()[:6000]); print(adb('logcat', '-d', '-s', 'AndroidRuntime:E')[-4000:]); sys.exit(f'No aparece: {t}')
def tocar(t, **k): x, y = buscar(t, **k); adb('shell', 'input', 'tap', str(x), str(y))
def marcas(): return json.load(urllib.request.urlopen('http://localhost:8000/marcas'))
print(adb('install', '-r', sys.argv[1]))
adb('shell', 'am', 'start', '-n', 'ar.orbita.widget/.Principal'); buscar('Entrar', seg=60); foto('1-entrar')
def entrar(clave):
    tocar('Mail', clase='EditText'); adb('shell', 'input', 'text', 'ana@example.com'); tocar('Contraseña', clase='EditText'); adb('shell', 'input', 'text', clave); adb('shell', 'input', 'keyevent', '111'); tocar('Entrar')
entrar('mala'); buscar('Mail o contraseña incorrectos.'); print('clave mala: bien')
adb('shell', 'am', 'force-stop', 'ar.orbita.widget'); adb('shell', 'am', 'start', '-n', 'ar.orbita.widget/.Principal')
entrar('clave-de-prueba'); buscar('Poner el widget en la pantalla'); foto('2-adentro')
tocar('Poner el widget en la pantalla'); tocar('(?:[Aa]dd automatically|[Aa]dd to home screen|ADD AUTOMATICALLY|Add)'); time.sleep(2)
adb('shell', 'input', 'keyevent', 'HOME'); time.sleep(2)
buscar('Revisar fechas pines', seg=40); foto('3-widget'); v = arbol()
assert 'Todavía no toca' not in v and 'Ya la hice' in v and '1 de 4' in v and 'Del ' in v, v
tocar('Pagar el seguro'); buscar('2 de 4'); fin = time.time() + 30
while not marcas() and time.time() < fin: time.sleep(1)
foto('4-marcada'); print('marcas:', marcas()); assert marcas()[0]['tarea'] == 't2' and marcas()[0]['hecha'] and marcas()[0]['clave'] < marcas()[0]['dia']
adb('shell', 'cmd', 'uimode', 'night', 'yes'); time.sleep(6)
if 'Revisar fechas pines' not in arbol(): adb('shell', 'input', 'swipe', '900', '1300', '150', '1300', '250'); time.sleep(2)   # el inicio puede volver a la primera página
buscar('Revisar fechas pines'); foto('5-oscuro')
tocar('Pagar el seguro'); buscar('1 de 4'); fin = time.time() + 40
while len(marcas()) < 2 and time.time() < fin: time.sleep(1)
print('desmarcada:', marcas()[1:]); assert marcas()[1]['hecha'] is False
tocar('Agregar un pendiente'); time.sleep(6); foto('6-mas'); print(adb('shell', 'dumpsys', 'activity', 'activities').split('ResumedActivity')[1][:200])
err = adb('logcat', '-d', '-s', 'AndroidRuntime:E'); assert 'ar.orbita.widget' not in err, err
print('TODO BIEN')
