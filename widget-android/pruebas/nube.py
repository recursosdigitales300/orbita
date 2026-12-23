"""Supabase de mentira para la prueba en el emulador."""
import json, datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
D = lambda n: str(datetime.date.today() + datetime.timedelta(n)); H = datetime.date.today()
tareas = [{'id': 't1', 'texto': 'Revisar fechas pines', 'dia': D(0)}, {'id': 't2', 'texto': 'Pagar el seguro', 'dia': D(-90), 'mes': (H - datetime.timedelta(3)).day},
          {'id': 't3', 'texto': 'Actualizar la planilla del trabajo', 'dia': D(-30), 'repite': [(H.weekday() + 1) % 7], 'hechas': {}}, {'id': 't4', 'texto': 'Todavía no toca', 'dia': D(9)}, {'id': 't5', 'texto': 'Ya la hice', 'dia': D(-2), 'hecha': D(0)}]
marcas = []
class S(BaseHTTPRequestHandler):
    def r(s, x, c=200):
        b = json.dumps(x).encode(); s.send_response(c); s.send_header('Content-Type', 'application/json'); s.send_header('Content-Length', str(len(b))); s.end_headers(); s.wfile.write(b)
    def cuerpo(s): return json.loads(s.rfile.read(int(s.headers.get('Content-Length') or 0)) or b'null')
    def do_POST(s):
        c = s.cuerpo()
        if 'grant_type=password' in s.path and c['password'] != 'clave-de-prueba': return s.r({'msg': 'Invalid login credentials'}, 400)
        if '/token' in s.path: return s.r({'access_token': 'A', 'refresh_token': 'R', 'expires_in': 30, 'user': {'id': 'u1'}})
        if s.headers.get('Authorization') != 'Bearer A': return s.r({}, 401)
        for m in c: m['id'] = len(marcas) + 1; marcas.append(m)
        s.r(c, 201)
    def do_GET(s):
        if s.path == '/marcas': return s.r(marcas)
        if s.headers.get('Authorization') != 'Bearer A': return s.r({}, 401)
        s.r(marcas if 'marcas_widget' in s.path else [{'tareas': tareas}])
ThreadingHTTPServer(('0.0.0.0', 8000), S).serve_forever()
