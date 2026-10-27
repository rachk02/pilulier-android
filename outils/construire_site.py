"""
Construit le site du Pilulier (page d'accueil, guides, téléchargement de l'APK) dans site/public/.

Usage :
    python -I outils/construire_site.py                 # pages seules
    python -I outils/construire_site.py --apk <fichier.apk> <version> <Android minimal>
        # copie aussi l'APK signée dans site/public/telechargement/ et note sa taille, son empreinte
        # SHA-256 et sa date dans site/apk.json, repris par les pages

Les pages s'écrivent dans site/pages/ : du HTML seul (le contenu de la page), précédé d'un en-tête :
    <!--
    titre: Le titre de l'onglet
    description: Une phrase pour les moteurs de recherche
    rubrique: accueil | installer | guides | confidentialite
    ordre: 3            (guides seulement : leur place dans le sommaire)
    sommaire: Rappels   (guides seulement : le nom court dans le sommaire)
    -->
Dans le contenu, {{apk.version}}, {{apk.taille}}, {{apk.sha256}}, {{apk.date}}, {{apk.android}} et
{{apk.fichier}} sont remplacés par les valeurs de l'APK publiée.
"""
import datetime
import hashlib
import html
import json
import os
import re
import shutil
import sys

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "site"))
PAGES, STATIQUE, SORTIE = (os.path.join(RACINE, d) for d in ("pages", "statique", "public"))
APK_JSON = os.path.join(RACINE, "apk.json")

# L'adresse publique du site (celle que lit aussi l'application pour sa mise à jour). Vercel sert les pages
# sans « .html » (cleanUrls) : la canonique et le plan du site prennent cette forme-là.
SITE = "https://pilulier-inky.vercel.app"
# L'image de partage : un PNG à adresse absolue, que les réseaux savent afficher (le SVG, non).
IMAGE_PARTAGE = f"{SITE}/icone-512.png"
# La preuve de propriété pour Google Search Console (propriété « préfixe d'URL »), lue sur l'accueil. Pas un
# secret : elle ne fait que prouver que le site est à son propriétaire. La retirer fait perdre la vérification.
VERIFICATION_GOOGLE = "1iVmXWw3KS50bfub0qPZWtB2NxlEcb4MaZXRLwmedPg"


def adresse(nom):
    """L'adresse publique d'une page : la racine pour l'accueil, sinon le nom sans « .html »."""
    return f"{SITE}/" if nom == "index.html" else f"{SITE}/{nom[:-5]}"


def donnees_structurees(nom, meta, valeurs):
    """Le JSON-LD de la page, tiré de ce que le site dit déjà : l'application sur l'accueil, le fil
    d'Ariane ailleurs. Rien d'inventé : pas d'organisation ni d'avis, le site n'en déclare aucun."""
    if nom == "index.html":
        appli = {
            "@context": "https://schema.org", "@type": "SoftwareApplication", "name": "Pilulier",
            "url": adresse(nom), "description": meta["description"], "operatingSystem": f"Android {valeurs['android']} ou plus récent",
            "applicationCategory": "MedicalApplication", "inLanguage": "fr", "image": IMAGE_PARTAGE,
            "offers": {"@type": "Offer", "price": "0", "priceCurrency": "EUR"},
        }
        if valeurs.get("version") not in (None, "à venir"):
            appli["softwareVersion"] = valeurs["version"]
            appli["downloadUrl"] = f"{SITE}/{valeurs['fichier']}"
        site = {"@context": "https://schema.org", "@type": "WebSite", "name": "Pilulier", "url": adresse(nom), "inLanguage": "fr"}
        blocs = [appli, site]
    else:
        fil = [("Accueil", adresse("index.html"))]
        if meta["rubrique"] == "guides":
            fil.append(("Guides", adresse("demarrer.html")))
        elif meta["rubrique"] == "docs":
            fil.append(("Documentation", adresse("documentation.html")))
        if adresse(nom) != fil[-1][1]:
            fil.append((meta.get("sommaire") or meta["titre"].split(" · ")[0], adresse(nom)))
        blocs = [{"@context": "https://schema.org", "@type": "BreadcrumbList", "itemListElement": [
            {"@type": "ListItem", "position": i, "name": n, "item": u} for i, (n, u) in enumerate(fil, 1)]}]
    # « </ » ne doit pas fermer la balise script : on l'échappe dans le JSON.
    return "".join('<script type="application/ld+json">' + json.dumps(b, ensure_ascii=False).replace("</", "<\\/")
                   + "</script>\n" for b in blocs)


def controler(nom, meta, page):
    """La liste de contrôle du référencement, vérifiée sur la page construite : ce qui manque est signalé."""
    alertes = []
    if not 30 <= len(meta["titre"]) <= 65:
        alertes.append(f"titre de {len(meta['titre'])} caractères (viser environ 60)")
    if not 110 <= len(meta["description"]) <= 165:
        alertes.append(f"description de {len(meta['description'])} caractères (viser environ 150)")
    corps = page[page.index("<main>"):page.index("</main>")]
    niveaux = [int(n) for n in re.findall(r"<h([1-6])[\s>]", corps)]
    if niveaux.count(1) != 1:
        alertes.append(f"{niveaux.count(1)} titres h1 (il en faut un seul)")
    for avant, apres in zip(niveaux, niveaux[1:]):
        if apres > avant + 1:
            alertes.append(f"saut de titre h{avant} vers h{apres}")
            break
    if "noindex" in page:
        alertes.append("noindex sur une page publique")
    return [f"{nom} : {a}" for a in alertes]


def plan_du_site(pages):
    """sitemap.xml : chaque page publique, datée de la dernière modification de sa source."""
    lignes = []
    for nom in pages:
        date = datetime.date.fromtimestamp(os.path.getmtime(os.path.join(PAGES, nom))).isoformat()
        lignes.append(f"  <url><loc>{html.escape(adresse(nom))}</loc><lastmod>{date}</lastmod></url>")
    return ('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
            + "\n".join(lignes) + "\n</urlset>\n")


# Le site public est ouvert ; le relais du suivi à distance (/api/) n'a rien à indexer.
ROBOTS = f"User-agent: *\nAllow: /\nDisallow: /api/\n\nSitemap: {SITE}/sitemap.xml\n"

# Le vrai logo, tiré du dessin de l'application par outils/logo_svg.py : la gélule dans ses repères de coupe,
# encre sur papier kaki, comme l'icône du téléphone. Mis en ligne dans la page pour suivre la couleur.
_LOGO = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "site", "statique", "logo.svg"),
             encoding="utf-8").read().strip().replace('role="img" aria-label="Pilulier"', 'aria-hidden="true"')
ICONE = f'<span class="tuile">{_LOGO}</span>'
# La feuille de style, écrite dans chaque page : 6 Ko, et un aller-retour réseau de moins avant le premier
# affichage sur mobile (la politique de sécurité du site autorise les styles en ligne).
STYLE = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "site", "statique", "style.css"),
             encoding="utf-8").read().strip()
FLECHE_BAS = ('<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" '
              'stroke-linejoin="round" aria-hidden="true"><path d="M12 4v11M7 10l5 5 5-5M5 20h14"/></svg>')
BURGER = ('<svg class="ouvrir" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" '
          'aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h16"/></svg><svg class="fermer" viewBox="0 0 24 24" fill="none" '
          'stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>')

# La barre : ce qu'on cherche en arrivant, dans l'ordre où on le cherche.
NAV = [("index.html#fonctions", "fonctions", "Fonctionnalités"), ("index.html#pour-qui", "pour-qui", "Pour qui"),
       ("demarrer.html", "guides", "Guides"), ("documentation.html", "documentation", "Documentation"),
       ("transparence.html", "docs", "Transparence"),
       ("index.html#questions", "questions", "Questions")]

PIED = [
    ("Produit", [("index.html#fonctions", "Fonctionnalités"), ("index.html#pour-qui", "Pour qui"),
                 ("index.html#confiance", "Sécurité"), ("installer.html", "Télécharger")]),
    ("Guides", [("demarrer.html", "Premiers pas"), ("rappels.html", "Les rappels"), ("medicaments.html", "Les médicaments"),
                ("constantes.html", "Les constantes"), ("suivi.html", "Le suivi"),
                ("aidants.html", "Aidants et soignants")]),
    ("Aide", [("installer.html", "Installer l’APK"), ("sauvegarde.html", "Sauvegarde"), ("verrouillage.html", "Verrouillage"),
              ("questions.html", "Questions fréquentes")]),
    ("Transparence", [("documentation.html", "Toute la documentation"), ("transparence.html", "Données et serveur"), ("securite.html", "Sécurité et vérification"),
                      ("technique.html", "Fiche technique"), ("versions.html", "Versions"),
                      ("confidentialite.html", "Confidentialité")]),
]


def lire_page(chemin):
    texte = open(chemin, encoding="utf-8").read()
    m = re.match(r"\s*<!--(.*?)-->\s*", texte, re.S)
    assert m, f"en-tête manquant : {chemin}"
    meta = {}
    for ligne in m.group(1).strip().splitlines():
        cle, _, valeur = ligne.partition(":")
        meta[cle.strip()] = valeur.strip()
    return meta, texte[m.end():]


def entete_guide(corps):
    """Le titre, le chapô et le numéro d'un guide, sortis du corps pour la bande de titre."""
    m = re.match(r'\s*(?:<p class="micro">(.*?)</p>\s*)?<h1>(.*?)</h1>\s*(?:<p>(.*?)</p>)?', corps, re.S)
    if not m:
        return "", "", "", corps
    return m.group(1) or "", m.group(2), m.group(3) or "", corps[m.end():]


def index_documentation(guides):
    """La page de toute la documentation : chaque guide et chaque document, avec sa description, tirés des
    en-têtes des pages. Une page ajoutée y apparaît d'elle-même."""
    def bloc(rubrique, titre, chapo):
        cartes = "".join(
            f'<a class="doc-carte" href="{n}"><span class="doc-num">{i}</span><strong>{html.escape(m["sommaire"])}</strong>'
            f'<span>{html.escape(m["description"])}</span></a>'
            for i, (n, m) in enumerate((g for g in guides if g[1]["rubrique"] == rubrique), 1))
        return f'<section class="doc-bloc"><h2>{titre}</h2><p>{chapo}</p><div class="doc-cartes">{cartes}</div></section>'
    return (bloc("guides", "Les guides", "Se servir du Pilulier, écran par écran : pour la personne qui prend ses médicaments, "
                 "pour la famille et pour les soignants.")
            + bloc("docs", "La documentation technique", "Ce qui sort du téléphone et ce qui n’en sort pas, la sécurité, "
                   "la composition de l’application et l’historique des versions : de quoi tout vérifier soi-même."))


def gabarit(nom, meta, corps, guides, valeurs):
    corps = corps.replace("{{logo}}", ICONE).replace("{{logo_brut}}", _LOGO)
    if "{{index_documentation}}" in corps:
        corps = corps.replace("{{index_documentation}}", index_documentation(guides))
    rubrique = meta["rubrique"]
    liens = "".join(
        f'<li><a href="{lien}"{" aria-current=\"page\"" if r == rubrique else ""}>{titre}</a></li>' for lien, r, titre in NAV)
    liens_menu = "".join(f'<a href="{lien}">{titre}</a>' for lien, _, titre in NAV)
    if rubrique in ("guides", "docs"):
        guides = [g for g in guides if g[1]["rubrique"] == rubrique]
        numero, titre, chapo, reste = entete_guide(corps)
        ordre = [n for n, _ in guides]
        i = ordre.index(nom)
        sommaire = "".join(
            f'<li><a href="{n}"{" aria-current=\"page\"" if n == nom else ""}>{html.escape(m["sommaire"])}</a></li>'
            for n, m in guides)
        avant = f'<a href="{ordre[i-1]}"><small>Précédent</small>{html.escape(guides[i-1][1]["sommaire"])}</a>' if i > 0 else ""
        apres = (f'<a class="apres" href="{ordre[i+1]}"><small>Suivant</small>{html.escape(guides[i+1][1]["sommaire"])}</a>'
                 if i + 1 < len(ordre) else "")
        corps = (f'<header class="titre-page"><div class="conteneur"><p class="etiquette">{numero or "Guide"}</p>'
                 f'<h1>{titre}</h1>{f"<p>{chapo}</p>" if chapo else ""}</div></header>'
                 f'<div class="conteneur guide"><nav class="sommaire" aria-label="Sommaire"><details open>'
                 f'<summary>{"Tous les guides" if rubrique == "guides" else "Toute la documentation"}</summary><ul>{sommaire}</ul></details></nav>'
                 f'<article class="article">{reste}<nav class="suite" aria-label="Guides voisins">{avant}{apres}</nav></article></div>')
    pied = "".join(
        f'<div><h2>{t}</h2><ul>{"".join(f"<li><a href=\"{l}\">{x}</a></li>" for l, x in ls)}</ul></div>' for t, ls in PIED)
    return f"""<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{html.escape(meta["titre"])}</title>
<meta name="description" content="{html.escape(meta["description"])}">
<link rel="canonical" href="{adresse(nom)}">
<meta property="og:site_name" content="Pilulier">
<meta property="og:locale" content="fr_FR">
<meta property="og:title" content="{html.escape(meta["titre"])}">
<meta property="og:description" content="{html.escape(meta["description"])}">
<meta property="og:type" content="website">
<meta property="og:url" content="{adresse(nom)}">
<meta property="og:image" content="{IMAGE_PARTAGE}">
<meta property="og:image:width" content="512">
<meta property="og:image:height" content="512">
<meta property="og:image:alt" content="L’icône du Pilulier : une gélule dans ses repères de coupe">
<meta name="twitter:card" content="summary">
<meta name="twitter:title" content="{html.escape(meta["titre"])}">
<meta name="twitter:description" content="{html.escape(meta["description"])}">
<meta name="twitter:image" content="{IMAGE_PARTAGE}">
{donnees_structurees(nom, meta, valeurs)}{f'<meta name="google-site-verification" content="{VERIFICATION_GOOGLE}">{chr(10)}' if nom == "index.html" else ""}
<meta name="theme-color" content="#f4f0e2" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#12110b" media="(prefers-color-scheme: dark)">
<link rel="icon" href="favicon.ico?v=4" sizes="32x32">
<link rel="icon" href="favicon.svg?v=4" type="image/svg+xml">
<link rel="apple-touch-icon" href="apple-touch-icon.png?v=4">
<link rel="manifest" href="site.webmanifest">
<link rel="mask-icon" href="favicon.svg" color="#1e1c14">
<style>{STYLE}</style>
</head>
<body>
<header class="barre"><div class="conteneur">
<a class="logo" href="index.html" aria-label="Pilulier, accueil">{ICONE}<span>Pilulier</span></a>
<ul class="liens">{liens}</ul>
<div class="actions">
<a class="bouton discret" href="installer.html">Installer</a>
<a class="bouton plein petit" href="installer.html#telecharger">{FLECHE_BAS}Télécharger</a>
</div>
<details class="menu"><summary aria-label="Menu">{BURGER}</summary>
<nav aria-label="Menu">{liens_menu}<a href="installer.html">Installer</a>
<a class="bouton plein" href="installer.html#telecharger">{FLECHE_BAS}Télécharger l’APK</a></nav></details>
</div></header>
<main>
{corps}
</main>
<footer class="pied"><div class="conteneur">
<div class="colonnes">
<div class="presentation"><a class="logo" href="index.html">{ICONE}<span>Pilulier</span></a>
<p>Le carnet de prises de médicaments pour Android. Gratuit, sans compte, sans publicité.</p></div>
{pied}
</div>
<div class="mention"><span>Le Pilulier aide à ne rien oublier. Il ne remplace ni l’ordonnance, ni l’avis du médecin ou du pharmacien.</span>
<span>Aucun cookie · aucune mesure d’audience</span></div>
</div></footer>
<script src="menu.js" defer></script>
</body>
</html>
"""


def apk(chemin, version, android):
    os.makedirs(os.path.join(SORTIE, "telechargement"), exist_ok=True)
    nom = f"pilulier-{version}.apk"
    shutil.copyfile(chemin, os.path.join(SORTIE, "telechargement", nom))
    octets = open(chemin, "rb").read()
    info = {
        "fichier": f"telechargement/{nom}", "version": version, "android": android,
        "taille": f"{len(octets) / 1_048_576:.1f} Mo".replace(".", ","),
        "sha256": hashlib.sha256(octets).hexdigest(),
        "date": datetime.date.today().strftime("%d/%m/%Y"),
    }
    info.update(empreintes(chemin))
    json.dump(info, open(APK_JSON, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    return info


def outil_android(nom):
    """apksigner et aapt2 du SDK Android le plus récent installé."""
    sdk = os.environ.get("ANDROID_HOME") or os.path.join(os.path.expanduser("~"), "AppData", "Local", "Android", "Sdk")
    dossiers = sorted(os.listdir(os.path.join(sdk, "build-tools")))
    base = os.path.join(sdk, "build-tools", dossiers[-1], nom)
    return next(c for c in (base + ".bat", base + ".exe", base) if os.path.isfile(c))


def empreintes(chemin):
    """Ce que la documentation affirme de l'APK, lu dans l'APK même : certificat, schémas, permissions."""
    import subprocess
    sig = subprocess.run([outil_android("apksigner"), "verify", "-v", "--print-certs", chemin],
                         capture_output=True, text=True, check=True).stdout
    def champ(motif):
        m = re.search(motif, sig)
        return m.group(1).strip() if m else ""
    schemas = [v for v in ("v1", "v2", "v3", "v3.1", "v4")
               if re.search(rf"Verified using {re.escape(v)} scheme[^:]*: true", sig)]
    perm = subprocess.run([outil_android("aapt2"), "dump", "permissions", chemin], capture_output=True, text=True,
                          check=True).stdout
    permissions = [m for m in re.findall(r"uses-permission: name='([^']+)'", perm) if not m.endswith("NOT_EXPORTED_PERMISSION")]
    badge = subprocess.run([outil_android("aapt2"), "dump", "badging", chemin], capture_output=True, text=True, check=True).stdout
    return {
        "certificat": champ(r"Signer #1 certificate SHA-256 digest: (\S+)"),
        "cle_publique": champ(r"Signer #1 public key SHA-256 digest: (\S+)"),
        "cle": champ(r"Signer #1 key algorithm: (\S+)") + " " + champ(r"Signer #1 key size \(bits\): (\d+)") + " bits",
        "sujet": champ(r"Signer #1 certificate DN: (.+)"),
        "schemas": ", ".join(schemas),
        "permissions": ", ".join(p.replace("android.permission.", "") for p in permissions),
        "debogable": "oui" if "application-debuggable" in badge else "non",
        "internet": "oui" if any(p.endswith(".INTERNET") for p in permissions) else "non",
        "code": (re.search(r"versionCode='(\d+)'", badge) or [None, ""])[1],
    }


def main(args):
    info = None
    if args[:1] == ["--apk"]:
        info = apk(args[1], args[2], args[3])
    elif os.path.isfile(APK_JSON):
        info = json.load(open(APK_JSON, encoding="utf-8"))
    valeurs = info or {"fichier": "installer.html", "version": "à venir", "android": "8.0", "taille": "-",
                       "sha256": "publiée avec l’APK", "date": "-"}
    valeurs = {**{k: "-" for k in ("certificat", "cle_publique", "cle", "sujet", "schemas", "permissions", "debogable",
                                  "internet")}, **valeurs}

    os.makedirs(SORTIE, exist_ok=True)
    for f in os.listdir(STATIQUE):
        source, cible = os.path.join(STATIQUE, f), os.path.join(SORTIE, f)
        if os.path.isdir(source):
            shutil.copytree(source, cible, dirs_exist_ok=True)
        else:
            shutil.copyfile(source, cible)

    # Ce que l'application lit pour savoir si une version plus récente existe : un fichier public, le même
    # pour tous, sans rien qui dépende de qui le demande. Le numéro de version (versionCode) est lu dans l'APK.
    if info and info.get("code"):
        json.dump({"versionCode": int(info["code"]), "version": info["version"], "android": info["android"],
                   "date": info["date"], "sha256": info["sha256"], "page": "installer.html"},
                  open(os.path.join(SORTIE, "version.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=2)

    pages = {n: lire_page(os.path.join(PAGES, n)) for n in sorted(os.listdir(PAGES)) if n.endswith(".html")}
    guides = sorted(((n, m) for n, (m, _) in pages.items() if m["rubrique"] in ("guides", "docs")),
                    key=lambda x: (x[1]["rubrique"], int(x[1]["ordre"])))
    alertes = []
    for nom, (meta, corps) in pages.items():
        corps = re.sub(r"\{\{apk\.(\w+)\}\}", lambda m: html.escape(str(valeurs[m.group(1)])), corps)
        page = gabarit(nom, meta, corps, guides, valeurs)
        # Les liens internes vont droit à l'adresse canonique : « rappels.html » serait redirigé (308) vers
        # « rappels » à chaque clic, et l'accueil se dit « / ».
        page = re.sub(r'href="([a-z0-9-]+)\.html(#[^"]*)?"',
                      lambda m: f'href="{"/" if m.group(1) == "index" else m.group(1)}{m.group(2) or ""}"', page)
        alertes += controler(nom, meta, page)
        open(os.path.join(SORTIE, nom), "w", encoding="utf-8", newline="\n").write(page)
    open(os.path.join(SORTIE, "sitemap.xml"), "w", encoding="utf-8", newline="\n").write(plan_du_site(pages))
    open(os.path.join(SORTIE, "robots.txt"), "w", encoding="utf-8", newline="\n").write(ROBOTS)
    print(f"{len(pages)} pages -> {SORTIE}" + (f" (APK {valeurs['version']}, {valeurs['taille']})" if info else " (sans APK)"))
    for a in alertes:
        print("  référencement :", a)


if __name__ == "__main__":
    main(sys.argv[1:])
