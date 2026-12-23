// Arma casos con la lógica real de index.html para comparar con Tarea.java
const fs = require('fs'), s = fs.readFileSync(__dirname + '/../../index.html', 'utf8');
const cod = s.slice(s.indexOf('const seRepite = t =>'), s.indexOf('const textoRepite = t =>'));
let HOY; const p2 = n => String(n).padStart(2, '0'), iso = d => `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())}`;
const fromIso = k => { const [a, m, d] = k.split('-').map(Number); return new Date(a, m - 1, d); }, sumar = (d, n) => new Date(d.getFullYear(), d.getMonth(), d.getDate() + n), hoy = () => fromIso(HOY);
const f = new Function('iso', 'fromIso', 'sumar', 'hoy', cod + '; return { seRepite, tocaba, tocaTarea, tareaHecha }')(iso, fromIso, sumar, hoy);
let x = 7; const az = n => (x = (x * 48271) % 2147483647) % n, dia = () => iso(new Date(2026, 9, 1 + az(200)));
const out = [];
for (let i = 0; i < 20000; i++) {
  const t = { dia: dia() }, tipo = az(3); HOY = dia(); const k = az(2) ? HOY : dia();
  if (tipo === 1) t.mes = 1 + az(31);
  if (tipo === 2) t.repite = [0,1,2,3,4,5,6].filter(() => az(3) === 0);
  if (tipo && !t.mes && !t.repite.length) t.repite = [az(7)];
  if (!az(4)) t.hasta = dia();
  if (!tipo) { if (az(2)) t.hecha = az(2) ? k : dia(); }
  else { t.hechas = {}; const o = f.tocaba(t, k); if (o && az(2)) t.hechas[o] = az(3) ? k : az(2) ? true : dia(); }
  const o = f.seRepite(t) ? f.tocaba(t, k) : null;
  out.push([t.dia, t.hecha || '', t.mes || 0, (t.repite || []).join(','), t.hasta || '', Object.entries(t.hechas || {}).map(e => e.join('=')).join(','), k, HOY, !!f.tocaTarea(t, k), !!f.tareaHecha(t, k), o || ''].join('|'));
}
fs.writeFileSync(process.argv[2], out.join('\n'));
