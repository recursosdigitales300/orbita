// Órbita · función "avisos": manda las notificaciones a los celulares.
// Pegar entera en Supabase > Edge Functions > Deploy a new function > Via Editor.
// Nombre de la función: avisos  ·  "Verify JWT": apagado (se protege con su propio secreto).
//
// No lleva claves: las de las notificaciones las crea sola la primera vez y las guarda
// en la tabla avisos_config, que solo puede leer el servidor.

const URL_BASE = Deno.env.get('SUPABASE_URL');
const CLAVE = JSON.parse(Deno.env.get('SUPABASE_SECRET_KEYS') || '{}').default || Deno.env.get('SUPABASE_SERVICE_ROLE_KEY');
const APP = 'https://recursosdigitales300.github.io/orbita/';

/* ---------- base de datos ---------- */
async function bd(ruta, opciones = {}) {
  const headers = { apikey: CLAVE, 'Content-Type': 'application/json', ...(opciones.headers || {}) };
  if (!CLAVE.startsWith('sb_')) headers.Authorization = `Bearer ${CLAVE}`;
  const r = await fetch(`${URL_BASE}/rest/v1/${ruta}`, { ...opciones, headers });
  const texto = await r.text();
  if (!r.ok) throw new Error(`Base de datos ${r.status}: ${texto.slice(0, 200)}`);
  return texto ? JSON.parse(texto) : null;
}

/* ---------- cifrado de las notificaciones (Web Push: RFC 8291 y RFC 8292) ---------- */
const texto = new TextEncoder();
const a64 = b => btoa(String.fromCharCode(...new Uint8Array(b))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const de64 = t => Uint8Array.from(atob(t.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0));
const unir = (...p) => { const r = new Uint8Array(p.reduce((n, x) => n + x.length, 0)); let i = 0; for (const x of p) { r.set(x, i); i += x.length; } return r; };
const EC = nombre => ({ name: nombre, namedCurve: 'P-256' });

async function hkdf(sal, material, info, largo) {
  const k = await crypto.subtle.importKey('raw', material, 'HKDF', false, ['deriveBits']);
  return new Uint8Array(await crypto.subtle.deriveBits({ name: 'HKDF', hash: 'SHA-256', salt: sal, info }, k, largo * 8));
}
async function cifrar(sub, mensaje) {
  const suya = de64(sub.p256dh), par = await crypto.subtle.generateKey(EC('ECDH'), true, ['deriveBits']);
  const mia = new Uint8Array(await crypto.subtle.exportKey('raw', par.publicKey));
  const publica = await crypto.subtle.importKey('raw', suya, EC('ECDH'), false, []);
  const comun = new Uint8Array(await crypto.subtle.deriveBits({ name: 'ECDH', public: publica }, par.privateKey, 256));
  const material = await hkdf(de64(sub.auth), comun, unir(texto.encode('WebPush: info\0'), suya, mia), 32);
  const sal = crypto.getRandomValues(new Uint8Array(16));
  const clave = await crypto.subtle.importKey('raw', await hkdf(sal, material, texto.encode('Content-Encoding: aes128gcm\0'), 16), 'AES-GCM', false, ['encrypt']);
  const iv = await hkdf(sal, material, texto.encode('Content-Encoding: nonce\0'), 12);
  const cuerpo = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, clave, unir(texto.encode(mensaje), new Uint8Array([2]))));
  return unir(sal, new Uint8Array([0, 0, 16, 0, mia.length]), mia, cuerpo);
}
async function firma(endpoint, cfg) {
  const k = await crypto.subtle.importKey('jwk', cfg.privada, EC('ECDSA'), false, ['sign']);
  const parte = o => a64(texto.encode(JSON.stringify(o)));
  const base = parte({ typ: 'JWT', alg: 'ES256' }) + '.' + parte({ aud: new URL(endpoint).origin, exp: Math.floor(Date.now() / 1000) + 12 * 3600, sub: APP });
  return `vapid t=${base}.${a64(await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, k, texto.encode(base)))}, k=${cfg.publica}`;
}

/* ---------- mandar ---------- */
async function mandar(sub, cfg, aviso, horas) {
  const r = await fetch(sub.endpoint, {
    method: 'POST',
    headers: { Authorization: await firma(sub.endpoint, cfg), 'Content-Encoding': 'aes128gcm', 'Content-Type': 'application/octet-stream', TTL: String(horas * 3600), Urgency: 'high' },
    body: await cifrar(sub, JSON.stringify(aviso)),
  });
  await r.body?.cancel();
  if (r.ok) return true;
  console.error('No se pudo mandar', new URL(sub.endpoint).host, r.status);
  // 404 o 410: ese celu ya no recibe (desinstaló la app o apagó los avisos)
  if (r.status === 404 || r.status === 410) await bd(`suscripciones?endpoint=eq.${encodeURIComponent(sub.endpoint)}`, { method: 'DELETE' });
  return false;
}
async function mandarA(subs, cfg, aviso, horas = 24) {
  const r = await Promise.all(subs.map(s => mandar(s, cfg, aviso, horas).catch(e => { console.error(e.message); return false; })));
  return r.filter(Boolean).length;
}
const subsDe = id => bd(`suscripciones?user_id=eq.${id}&select=*`);

// Una sola vez por día: primero se anota, y si no salió ninguno se borra para volver a probar
async function unaVez(user_id, tipo, dia, enviar) {
  const nuevo = await bd('avisos_enviados?on_conflict=user_id,tipo,dia', {
    method: 'POST', headers: { Prefer: 'resolution=ignore-duplicates,return=representation' }, body: JSON.stringify({ user_id, tipo, dia }),
  });
  if (!nuevo?.length) return 0;
  const n = await enviar();
  if (!n) await bd(`avisos_enviados?user_id=eq.${user_id}&tipo=eq.${tipo}&dia=eq.${dia}`, { method: 'DELETE' });
  return n;
}

/* ---------- qué avisar ---------- */
function ahoraEn(zona) {
  const f = z => Object.fromEntries(new Intl.DateTimeFormat('en-CA', { timeZone: z, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }).formatToParts(new Date()).map(p => [p.type, p.value]));
  let p; try { p = f(zona); } catch { p = f('America/Argentina/Buenos_Aires'); }
  return { dia: `${p.year}-${p.month}-${p.day}`, hora: `${p.hour}:${p.minute}` };
}
const tomaPastilla = (d, dia) => d.etapas ? d.etapas.some(e => (!e.desde || e.desde <= dia) && (!e.hasta || dia <= e.hasta)) : d.modo === 'pastilla';

async function revisar(cfg) {
  const c = x => `${x}:contenido->${x}`, t = x => `${x}:contenido->>${x}`;
  const [gente, vinculos, subs] = await Promise.all([
    bd(`datos?select=user_id,${[c('nombres'), c('compartir'), c('etapas'), c('tomadas'), c('avisosFase'), t('modo'), t('horaAviso'), t('avisoEl')].join(',')}`),
    bd('vinculos?select=duena,pareja'), bd('suscripciones?select=*'),
  ]);
  let n = 0;
  for (const d of gente) {
    const suyas = subs.filter(s => s.user_id === d.user_id);
    const pareja = vinculos.find(v => v.duena === d.user_id)?.pareja;
    const deEl = pareja ? subs.filter(s => s.user_id === pareja) : [];
    const { dia, hora } = ahoraEn((suyas[0] || deEl[0])?.zona || 'America/Argentina/Buenos_Aires');
    const falta = tomaPastilla(d, dia) && !d.tomadas?.[dia], ella = d.nombres?.yo || 'Ella';
    if (falta && suyas.length && d.horaAviso && hora >= d.horaAviso)
      n += await unaVez(d.user_id, 'pastilla', dia, () => mandarA(suyas, cfg, { titulo: 'Hora de tu pastilla', texto: 'Cuando la tomes, marcala en Órbita.', tag: 'pastilla' }, 6));
    if (!deEl.length || !d.avisoEl || hora < d.avisoEl) continue;
    if (falta && d.compartir?.pastillas)
      n += await unaVez(pareja, 'sin-pastilla', dia, () => mandarA(deEl, cfg, { titulo: `${ella} todavía no marcó la pastilla`, texto: 'Si querés, mandale un recordatorio.', tag: 'pastilla' }, 6));
    const fase = d.compartir?.fase && d.avisosFase?.find(a => a.dia === dia);
    if (fase) n += await unaVez(pareja, 'fase', dia, () => mandarA(deEl, cfg, { titulo: 'Órbita', texto: fase.texto, tag: 'fase' }, 12));
  }
  return n;
}
async function notita(id, cfg) {
  const [nota] = await bd(`notas?id=eq.${Number(id)}&select=de,para,texto`);
  if (!nota) return 0;
  const subs = await subsDe(nota.para); if (!subs.length) return 0;
  const [v] = await bd(`vinculos?duena=in.(${nota.de},${nota.para})&select=duena`);
  const [d] = v ? await bd(`datos?user_id=eq.${v.duena}&select=nombres:contenido->nombres`) : [];
  const quien = (v?.duena === nota.de ? d?.nombres?.yo : d?.nombres?.el) || 'tu pareja';
  return mandarA(subs, cfg, { titulo: `Notita de ${quien}`, texto: nota.texto, tag: `nota-${id}`, tipo: 'notita' });
}

/* ---------- entrada ---------- */
async function configuracion() {
  let [cfg] = await bd('avisos_config?id=eq.1&select=*');
  if (cfg && !cfg.publica) {
    const par = await crypto.subtle.generateKey(EC('ECDSA'), true, ['sign', 'verify']);
    const publica = a64(await crypto.subtle.exportKey('raw', par.publicKey)), privada = await crypto.subtle.exportKey('jwk', par.privateKey);
    await bd('avisos_config?id=eq.1&publica=is.null', { method: 'PATCH', body: JSON.stringify({ publica, privada }) });
    [cfg] = await bd('avisos_config?id=eq.1&select=*');
  }
  return cfg;
}
Deno.serve(async req => {
  try {
    const secreto = req.headers.get('x-orbita');
    if (!secreto) return new Response('No autorizado', { status: 401 });
    const cfg = await configuracion();
    if (!cfg || secreto !== cfg.secreto) return new Response('No autorizado', { status: 401 });
    const pedido = await req.json().catch(() => ({}));
    let enviados;
    if (pedido.nota) enviados = await notita(pedido.nota, cfg);
    else if (pedido.prueba) enviados = await mandarA(await subsDe(pedido.prueba), cfg, { titulo: '¡Funciona!', texto: 'Así te van a llegar los avisos de Órbita.', tag: 'prueba' }, 1);
    else enviados = await revisar(cfg);
    return Response.json({ enviados });
  } catch (e) {
    console.error(e);
    return new Response('Error', { status: 500 });
  }
});
