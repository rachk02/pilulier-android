/*
 * api/suivi — le relais du suivi à distance : une boîte aux lettres aveugle (api/sync.js de l'ancien
 * Pilulier, revu).
 *
 * Il garde un bloc chiffré sous un identifiant opaque et le rend à qui le demande. Il ne voit ni le nom de
 * la personne, ni ses médicaments, ni le code de liaison : tout est chiffré sur le téléphone avant l'envoi,
 * avec une clé qu'il n'a jamais. Ce qu'il voit : l'identifiant, la taille du bloc, l'heure, et l'adresse IP
 * de qui l'appelle, comme tout serveur.
 *
 * Un bloc sans nouvelle publication s'efface au bout de 30 jours. Rompre la liaison l'efface aussitôt.
 * Stockage : Upstash (Redis) par son API REST, sans dépendance. Sans base branchée, un stockage en mémoire
 * prend le relais, et le relais le dit : il s'efface quand la fonction s'endort.
 */

/* Les noms des variables dépendent du préfixe choisi en branchant Upstash dans Vercel : les noms connus
   d'abord, puis toute paire « …REST_API_URL » en https et son jeton de même préfixe (jamais le jeton en
   lecture seule, qui ferait échouer les dépôts, et seulement eux). */
function trouverLaBase(env = process.env) {
  const propre = (v) => String(v || '').trim().replace(/\/+$/, '');
  for (const [u, t] of [['KV_REST_API_URL', 'KV_REST_API_TOKEN'], ['UPSTASH_REDIS_REST_URL', 'UPSTASH_REDIS_REST_TOKEN']]) {
    if (env[u] && env[t]) return { url: propre(env[u]), token: String(env[t]).trim() };
  }
  for (const cle of Object.keys(env)) {
    if (!/REST(_API)?_URL$/.test(cle) || !/^https:\/\//i.test(String(env[cle] || ''))) continue;
    const base = cle.replace(/URL$/, '');
    const jeton = [base + 'TOKEN', base + 'READ_WRITE_TOKEN'].find((n) => env[n] && !/READ_ONLY/.test(n));
    if (jeton) return { url: propre(env[cle]), token: String(env[jeton]).trim() };
  }
  return { url: '', token: '' };
}

const { url: BASE, token: JETON } = trouverLaBase();
const DUREE_S = 60 * 60 * 24 * 30;
const MAX_OCTETS = 64 * 1024;
const memoire = new Map();

const identifiantValide = (id) => /^[0-9a-f]{32}$/.test(String(id || ''));
const base64 = (s) => typeof s === 'string' && s.length > 0 && s.length < MAX_OCTETS && /^[A-Za-z0-9+/]+={0,2}$/.test(s);

async function redis(commande) {
  const r = await fetch(BASE, { method: 'POST', headers: { Authorization: `Bearer ${JETON}` }, body: JSON.stringify(commande) });
  if (!r.ok) throw new Error(`stockage ${r.status}`);
  return (await r.json()).result;
}

async function lire(cle) {
  if (!BASE) {
    const e = memoire.get(cle);
    if (!e || e.fin < Date.now()) { memoire.delete(cle); return null; }
    return e.val;
  }
  return redis(['GET', cle]);
}

async function ecrire(cle, val) {
  if (!BASE) { memoire.set(cle, { val, fin: Date.now() + DUREE_S * 1000 }); return; }
  await redis(['SET', cle, val, 'EX', String(DUREE_S)]);
}

async function effacer(cle) {
  if (!BASE) { memoire.delete(cle); return; }
  await redis(['DEL', cle]);
}

async function corpsDe(req) {
  if (typeof req.body === 'string') return req.body;
  if (req.body && typeof req.body === 'object') return JSON.stringify(req.body);
  let s = '';
  for await (const morceau of req) { s += morceau; if (s.length > MAX_OCTETS) break; }
  return s;
}

export default async function relais(req, res) {
  res.setHeader('Cache-Control', 'no-store');
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  const id = new URL(req.url, 'http://relais').searchParams.get('id');

  /* La signature du relais : un identifiant invalide reçoit toujours cette réponse, qui dit aussi si le
     stockage est durable. L'application s'en sert pour savoir à quoi elle parle, et le dire. */
  if (!identifiantValide(id)) {
    return res.status(400).send(JSON.stringify({ service: 'pilulier-suivi', version: 2, stockage: BASE ? 'durable' : 'memoire' }));
  }
  const cle = `pilulier:suivi:${id}`;
  try {
    if (req.method === 'GET') {
      const val = await lire(cle);
      return val ? res.status(200).send(val) : res.status(404).send('{"erreur":"rien de publié"}');
    }
    if (req.method === 'PUT') {
      const texte = await corpsDe(req);
      if (!texte || texte.length > MAX_OCTETS) return res.status(413).send('{"erreur":"bloc absent ou trop grand"}');
      let b;
      try { b = JSON.parse(texte); } catch { return res.status(400).send('{"erreur":"json illisible"}'); }
      /* On ne garde que la forme d'un bloc chiffré, rien d'autre : un champ en clair glissé à côté ne passe pas. */
      if (!b || b.v !== 2 || !base64(b.iv) || !base64(b.ct)) return res.status(400).send('{"erreur":"bloc chiffré attendu"}');
      await ecrire(cle, JSON.stringify({ v: 2, iv: b.iv, ct: b.ct }));
      return res.status(200).send(JSON.stringify({ ok: true, duree: DUREE_S }));
    }
    if (req.method === 'DELETE') {
      await effacer(cle);
      return res.status(204).end();
    }
    return res.status(405).send('{"erreur":"méthode non permise"}');
  } catch (e) {
    return res.status(502).send('{"erreur":"stockage indisponible"}');
  }
}
