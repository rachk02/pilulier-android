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
import subprocess
import sys

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "site"))
PAGES, STATIQUE, SORTIE = (os.path.join(RACINE, d) for d in ("pages", "statique", "public"))
APK_JSON = os.path.join(RACINE, "apk.json")

# L'adresse publique du site (celle que lit aussi l'application pour sa mise à jour). Vercel sert les pages
# sans « .html » (cleanUrls) : la canonique et le plan du site prennent cette forme-là.
SITE = "https://pilulier-inky.vercel.app"
# L'image de partage : un PNG à adresse absolue, que les réseaux savent afficher (le SVG, non), au format
# 1200 x 630 qu'ils attendent. Fabriquée par outils/image_partage.py.
IMAGE_PARTAGE = f"{SITE}/partage.png"
# La preuve de propriété pour Google Search Console (propriété « préfixe d'URL »), lue sur l'accueil. Pas un
# secret : elle ne fait que prouver que le site est à son propriétaire. La retirer fait perdre la vérification.
VERIFICATION_GOOGLE = "1iVmXWw3KS50bfub0qPZWtB2NxlEcb4MaZXRLwmedPg"


def adresse(nom):
    """L'adresse publique d'une page : la racine pour l'accueil, sinon le nom sans « .html »."""
    return f"{SITE}/" if nom == "index.html" else f"{SITE}/{nom[:-5]}"


def questions_reponses(corps):
    """Les questions d'une page (titres « question ») et leur réponse en texte, jusqu'au titre suivant."""
    def texte(fragment):
        texte = re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", fragment))).strip()
        return re.sub(r" ([.,)])", r"\1", texte)
    paires = re.findall(r'<h2 class="question">(.*?)</h2>(.*?)(?=<h2|<nav class="suite"|$)', corps, re.S)
    return [(texte(q), texte(r)) for q, r in paires if texte(r)]


def donnees_structurees(nom, meta, valeurs, corps):
    """Le JSON-LD de la page, tiré de ce que le site dit déjà : l'application sur l'accueil, le fil
    d'Ariane ailleurs, les questions et réponses de la page qui en a. Rien d'inventé : pas d'organisation
    ni d'avis, le site n'en déclare aucun."""
    if nom == "404.html":
        return ""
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
            fil.append((meta.get("sommaire") or meta["titre"].split(" | ")[0], adresse(nom)))
        blocs = [{"@context": "https://schema.org", "@type": "BreadcrumbList", "itemListElement": [
            {"@type": "ListItem", "position": i, "name": n, "item": u} for i, (n, u) in enumerate(fil, 1)]}]
        if paires := questions_reponses(corps):
            blocs.append({"@context": "https://schema.org", "@type": "FAQPage", "mainEntity": [
                {"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": r}} for q, r in paires]})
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


MOIS = ["janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre",
        "novembre", "décembre"]


def date_page(nom):
    """La date de dernière modification d'une page : celle de son dernier commit, la même sur toute machine.
    Une page modifiée et pas encore commitée, ou hors de git, prend la date du fichier."""
    chemin = os.path.join(PAGES, nom)
    try:
        sale = subprocess.run(["git", "status", "--porcelain", "--", chemin], capture_output=True, text=True,
                              check=True).stdout.strip()
        date = "" if sale else subprocess.run(["git", "log", "-1", "--format=%cs", "--", chemin], capture_output=True,
                                              text=True, check=True).stdout.strip()
    except (OSError, subprocess.CalledProcessError):
        date = ""
    return datetime.date.fromisoformat(date) if date else datetime.date.fromtimestamp(os.path.getmtime(chemin))


def date_en_clair(date):
    return f"{'1er' if date.day == 1 else date.day} {MOIS[date.month - 1]} {date.year}"


def plan_du_site(pages):
    """sitemap.xml : chaque page publique, datée de la dernière modification de sa source."""
    lignes = []
    for nom in pages:
        date = date_page(nom).isoformat()
        lignes.append(f"  <url><loc>{html.escape(adresse(nom))}</loc><lastmod>{date}</lastmod></url>")
    return ('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
            + "\n".join(lignes) + "\n</urlset>\n")


def pour_les_llm(pages, guides):
    """llms.txt (format de llmstxt.org) : le résumé du site pour les assistants, tiré des en-têtes des pages,
    comme le plan du site. Une page ajoutée y apparaît d'elle-même."""
    def ligne(nom, meta):
        titre = meta.get("sommaire") or meta["titre"].split(" | ")[0]
        return f"- [{titre}]({adresse(nom)}): {meta['description']}"
    accueil = pages["index.html"][0]
    texte = ["# Pilulier", "", f"> {accueil['description']}", "",
             f"- [Accueil]({adresse('index.html')}): {accueil['titre']}"]
    texte += [ligne(n, m) for n, (m, _) in pages.items() if m["rubrique"] in ("installer", "documentation", "confidentialite")]
    for rubrique, titre in (("guides", "Guides"), ("docs", "Documentation technique")):
        texte += ["", f"## {titre}", ""] + [ligne(n, m) for n, m in guides if m["rubrique"] == rubrique]
    return "\n".join(texte) + "\n"


PAGE_INTROUVABLE = {"titre": "Page introuvable | Pilulier", "rubrique": "introuvable",
                    "description": "Cette adresse ne mène à aucune page du site du Pilulier."}
CORPS_INTROUVABLE = """<header class="titre-page"><div class="conteneur"><p class="etiquette">Erreur 404</p>
<h1>Page introuvable</h1><p>Cette adresse ne mène à aucune page du site. Elle a peut-être changé, ou contient une faute de frappe.</p></div></header>
<div class="conteneur introuvable">
<div class="boutons"><a class="bouton plein" href="index.html">Revenir à l’accueil</a>
<a class="bouton contour" href="installer.html#telecharger">Télécharger l’application</a></div>
<h2>Les pages les plus consultées</h2>
<ul><li><a href="demarrer.html">Premiers pas</a></li><li><a href="rappels.html">Les rappels</a></li>
<li><a href="installer.html">Installer l’APK</a></li><li><a href="questions.html">Questions fréquentes</a></li>
<li><a href="documentation.html">Toute la documentation</a></li></ul>
</div>"""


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


ASSETS = os.path.normpath(os.path.join(RACINE, "..", "app", "src", "main", "assets"))
BASES = os.path.join(ASSETS, "pays")

# Ce que les fichiers ne disent pas d'eux-mêmes : qui publie, ce qui est repris, et ce que permet le logo.
# Les chiffres, les dates et les empreintes sont lus dans les fichiers réellement publiés.
_ANSM = '<a href="https://ansm.sante.fr/"><img src="logos/ansm.jpg" width="301" height="79" loading="lazy" alt="ANSM, page d’accueil"></a>'
_LOGOS_SAM = ('<img src="logos/afmps.png" width="245" height="144" loading="lazy" alt="AFMPS"> '
              '<img src="logos/cbip.png" width="398" height="140" loading="lazy" alt="CBIP"> '
              '<img src="logos/inami.png" width="102" height="81" loading="lazy" alt="INAMI"> '
              '<img src="logos/spf_economie.png" width="500" height="99" loading="lazy" alt="SPF Économie">')
SOURCES = {
    "BE": {
        "editeur": "SAMv2, la Source authentique des médicaments, gérée par l’Agence fédérale des médicaments et des "
                   "produits de santé (AFMPS), le Centre belge d’information pharmacothérapeutique (CBIP), l’Institut "
                   "national d’assurance maladie-invalidité (INAMI) et le SPF Économie.",
        "licence": 'Contrat de <a href="https://www.inami.fgov.be/SiteCollectionDocuments/accord_licence_reutilisation_software_20230608.docx">'
                   'licence réutilisateur de la base de données SAM</a>, accepté par l’éditeur du Pilulier : réutilisation '
                   'gratuite, en citant la source, les logos des gestionnaires, la version de SAMv2 et la date des données, '
                   'sans modifier les informations.',
        "repris": "Les médicaments autorisés dont au moins une boîte est commercialisée : nom, forme, voie "
                  "d’administration, substances actives et dosage, contenu de chaque boîte, en français, sans traduction. "
                  "Seules mises en forme : la dénomination réunit le nom et la forme, et les dosages sont écrits sans "
                  "zéros inutiles (5.0000 devient 5). Le code-barres d’une boîte est son code produit (directive européenne sur les "
                  "médicaments falsifiés), quand elle en porte un.",
        "logo": f'<p class="logos">{_LOGOS_SAM}</p><p class="discret">Logos affichés comme l’exige le contrat. Ceux du '
                f'CBIP et de l’INAMI viennent de leurs sites, celui de l’AFMPS du portail SAM, celui du SPF Économie de '
                f'Wikimedia Commons, où il est versé au domaine public.</p>',
    },
    "CA": {
        "editeur": "Santé Canada, Base de données sur les produits pharmaceutiques (extrait complet « allfiles »).",
        "licence": '<a href="https://ouvert.canada.ca/fr/licence-du-gouvernement-ouvert-canada">Licence du gouvernement '
                   'ouvert - Canada</a> : réutilisation libre, en citant la source.',
        "repris": "Les produits à usage humain commercialisés : nom, forme, voie, substances et dosage, en français quand "
                  "l’extrait les donne, sinon en anglais ; la dénomination réunit le nom, le dosage et la forme. L’extrait ne donne presque aucun code-barres : un médicament "
                  "canadien se retrouve par son nom.",
        "logo": '<p class="discret">Pas de logo : le mot-symbole « Canada » et les symboles du gouvernement du Canada sont '
                'protégés et ne s’emploient qu’avec sa permission (<a href="https://www.canada.ca/en/government/system/'
                'government-communications/federal-identity-requirements/legal-protection-official-symbols-government-canada.html">'
                'protection juridique des symboles officiels</a>).</p>',
    },
    "ES": {
        "editeur": "Agence espagnole des médicaments et des produits de santé (AEMPS), Centro de Información online de "
                   "Medicamentos (CIMA), par son interface publique.",
        "licence": '<a href="https://sede.aemps.gob.es/datos-abiertos/">Données ouvertes de l’AEMPS</a> : libres '
                   'd’utilisation, de réutilisation et de redistribution, en citant la source.',
        "repris": "Les médicaments commercialisés : nom (en espagnol), substances et dosage, contenu des boîtes ; la forme et "
                  "la voie sont traduites en français quand la traduction est sûre, sinon laissées en espagnol. Le "
                  "code-barres d’une boîte est 847000 suivi de son code national et d’une clé.",
        "logo": '<p class="discret">Pas de logo : nous n’avons trouvé aucune condition publiée par l’AEMPS qui en autorise l’usage par un '
                'tiers.</p>',
    },
    "CH": {
        "editeur": "Swissmedic, Institut suisse des produits thérapeutiques, données des médicaments à usage humain et "
                   "vétérinaire (fichier mensuel OGD.zip).",
        "licence": '<a href="https://opendata.swiss/de/dataset/daten-von-human-und-tierarzneimitteln">Opendata OPEN : '
                   'utilisation libre</a> (opendata.swiss et catalogue fédéral I14Y), usage commercial compris ; la '
                   'citation de la source est recommandée.',
        "repris": "Les médicaments à usage humain autorisés, sans les tests d’allergie ni les produits "
                  "radiopharmaceutiques : nom tel qu’autorisé (souvent en allemand), forme et voie en français (tables de "
                  "Swissmedic), substances actives sous leur nom latin de la pharmacopée avec leur quantité, contenu des "
                  "boîtes. Swissmedic ne publie pas si un médicament est commercialisé, seulement s’il est autorisé. Le "
                  "code-barres d’une boîte est 7680 suivi du numéro d’autorisation, du code de la boîte et d’une clé.",
        "logo": '<p class="discret">Pas de logo : les <a href="https://www.swissmedic.ch/fr/impressum.html">'
                'conditions d’utilisation de Swissmedic</a> réservent son nom, son logo et son identité visuelle.</p>',
    },
    "US": {
        "editeur": "Food and Drug Administration (FDA), répertoire national des codes de médicaments (NDC), par openFDA.",
        "licence": '<a href="https://open.fda.gov/license/">Domaine public (CC0)</a>.',
        "repris": "Les médicaments finis à usage humain (sur ordonnance, sans ordonnance, vaccins, dérivés du sang), sans "
                  "l’homéopathie non approuvée ni les produits d’hygiène. Les produits identiques de plusieurs "
                  "reconditionneurs sont regroupés ; chaque boîte garde son code. La forme et la voie sont traduites en "
                  "français quand la traduction est sûre, sinon laissées en anglais.",
        "logo": '<p class="discret">Pas de logo : le nom et les logos de la FDA sont réservés à son usage officiel '
                '(<a href="https://www.fda.gov/about-fda/website-policies/fda-name-and-logo-policy">politique de la FDA</a>).</p>',
    },
}


def _lignes(chemin):
    import gzip
    with gzip.open(chemin, "rt", encoding="utf-8") as f:
        return f.read().splitlines()


def sources_medicaments():
    """Les sources des médicaments, chiffres, dates et empreintes lus dans les fichiers embarqués et publiés."""
    def nombre(n):
        return f"{n:,}".replace(",", " ")

    def bloc(titre, ident, lignes_def):
        lignes = "".join(f"<tr><th scope=\"row\">{k}</th><td>{v}</td></tr>" for k, v in lignes_def if v)
        return f'<h2 id="{ident}">{titre}</h2>\n<div class="tableau"><table>{lignes}</table></div>\n'

    recherche = _lignes(os.path.join(ASSETS, "bdpm.tsv.gz"))
    fiches = _lignes(os.path.join(ASSETS, "bdpm_fiches.tsv.gz"))
    majs = [l.split("\t")[1:3] for l in recherche + fiches if l.startswith("#maj\t")]
    s = sum(1 for l in recherche if l.startswith("S\t"))
    p = sum(1 for l in recherche if l.startswith("P\t"))
    morceaux = [bloc("France", "france", [
        ("Source", "Base de données publique des médicaments, mise en œuvre par l’Agence nationale de sécurité du "
                   "médicament et des produits de santé (ANSM), en liaison avec la Haute Autorité de santé (HAS) et "
                   "l’Union nationale des caisses d’assurance maladie (UNCAM)."),
        ("Adresse", '<a href="https://base-donnees-publique.medicaments.gouv.fr">base-donnees-publique.medicaments.gouv.fr</a>'),
        ("Licence", '<a href="https://www.etalab.gouv.fr/licence-ouverte-open-licence/">Licence ouverte Etalab 2.0</a> ; '
                    'les informations ne sont pas altérées, et leur source et leur date sont citées.'),
        ("Contenu", f"{nombre(s)} médicaments et {nombre(p)} boîtes : tous ceux de la base, y compris ceux dont la vente "
                    "s’est arrêtée depuis moins de deux ans et l’homéopathie, classés après les médicaments vendus. Pour "
                    "la fiche d’un médicament : laboratoire, conditions de délivrance, remboursement et prix, génériques, "
                    "ruptures et disponibilité, informations de sécurité, avis de la HAS sur le service médical rendu. "
                    "Chaque valeur est recopiée telle quelle."),
        ("Fichiers et dates", "<br>".join(f"{html.escape(f)} : {html.escape(d)}" for f, d in majs)),
        ("Logo", f'<p class="logos">{_ANSM}</p><p class="discret">Le logo de l’ANSM ne sert ici que de lien vers sa page '
                 f'd’accueil, seul usage que ses mentions légales autorisent sans demande.</p>'),
    ])]
    index = json.load(open(os.path.join(BASES, "index.json"), encoding="utf-8"))["paquets"]
    for o in sorted(index, key=lambda o: o["nom"]):
        texte = SOURCES.get(o["code"], {})
        paquet = _lignes(os.path.join(BASES, o["fichier"]))
        boites = sum(1 for l in paquet if l.startswith("P\t"))
        morceaux.append(bloc(html.escape(o["nom"]), o["code"].lower(), [
            ("Source", texte.get("editeur") or html.escape(o["source"])),
            ("Adresse", f'<a href="{html.escape(o["adresse"])}">{html.escape(o["adresse"].split("//")[-1].rstrip("/"))}</a>'),
            ("Version", html.escape(o.get("version", ""))),
            ("Licence", texte.get("licence") or html.escape(o["licence"])),
            ("Contenu", f"{nombre(o['medicaments'])} médicaments et {nombre(boites)} boîtes. " + texte.get("repris", "")),
            ("Date des données", html.escape(o["maj"])),
            ("Fichier", f'<a href="bases/{html.escape(o["fichier"])}">{html.escape(o["fichier"])}</a>, '
                        f'{nombre(o["octets"])} octets, SHA-256 <code>{html.escape(o["sha256"])}</code>'),
            ("Avertissement", html.escape(o.get("avertissement", ""))),
            ("Logo", texte.get("logo", "")),
        ]))
    return "\n".join(morceaux)


ARCHIVE = "pilulier-medicaments.zip"
_LOGOS_ARCHIVE = ("afmps", "cbip", "inami", "spf_economie")


def _substances(champ):
    """« nom␟dosage␞nom␟dosage » des fichiers internes → « nom : dosage ; nom : dosage », lisible par tous."""
    return " ; ".join(" : ".join(x for x in s.split("\x1f") if x) for s in champ.split("\x1e") if s)


def base_complete():
    """Toutes les bases en une archive (France et chaque pays), avec un LISEZMOI qui dit tout ce que les licences
    demandent de transmettre. Construite à chaque fois, octet pour octet la même pour les mêmes fichiers.
    Rend le fragment HTML de la page des sources."""
    import io
    import zipfile
    recherche = _lignes(os.path.join(ASSETS, "bdpm.tsv.gz"))
    fiches = _lignes(os.path.join(ASSETS, "bdpm_fiches.tsv.gz"))
    index = sorted(json.load(open(os.path.join(BASES, "index.json"), encoding="utf-8"))["paquets"], key=lambda o: o["nom"])
    medicaments = ["pays\tidentifiant\tdenomination\tforme\tvoies\tsubstances\tetat\tstatut_autorisation\tprocedure"]
    boites = ["pays\tidentifiant\tcode_barres\tlibelle"]
    comptes = {}

    def verser(code, lignes):
        n = 0
        for l in lignes:
            c = l.split("\t")
            if c[0] == "S":
                c += [""] * (9 - len(c))
                medicaments.append("\t".join([code, c[1], c[2], c[3], c[4], _substances(c[5]), c[6], c[7], c[8]]))
                n += 1
            elif c[0] == "P":
                boites.append("\t".join([code, c[1], c[2], c[3]]))
        comptes[code] = n

    verser("FR", recherche)
    for o in index:
        verser(o["code"], _lignes(os.path.join(BASES, o["fichier"])))
    majs = [l.split("\t")[1:3] for l in recherche + fiches if l.startswith("#maj\t")]
    lisez = [
        "Base des médicaments du Pilulier, copie complète",
        "",
        "Les médicaments que l'application Pilulier propose à la saisie, toutes sources réunies. Les valeurs sont",
        "celles des sources, avec ces seules exceptions : la forme et la voie traduites en français quand la",
        "traduction est sûre (Espagne, États-Unis) ; la dénomination composée du nom, du dosage et de la forme",
        "(Belgique, Canada) ; les dosages belges écrits sans zéros inutiles (5.0000 devient 5) ; le nom latin des",
        "substances suisses avec une majuscule initiale. Des médicaments ont",
        "été écartés selon les filtres décrits sur https://pilulier-inky.vercel.app/sources.",
        "Aucun des organismes cités n'a approuvé le Pilulier",
        "ni cette copie. Les informations sont générales : à vérifier sur la boîte, avec l'ordonnance, le médecin ou",
        "le pharmacien.",
        "",
        "Fichiers (UTF-8, champs séparés par une tabulation, première ligne = noms des colonnes) :",
        "- medicaments.tsv : pays (FR, BE, CA, ES, US), identifiant (France : code CIS ; ailleurs, préfixé par le pays),",
        "  dénomination, forme, voies, substances (« nom : dosage », séparées par « ; »), état de commercialisation,",
        "  statut de l'autorisation, procédure (pour un autre pays : sa source, ou « homéopathie »).",
        "- boites.tsv : pays, identifiant du médicament, code-barres (France : CIP13 ; ailleurs, GTIN-13 quand la",
        "  source en donne un, sinon un code interne), libellé de la boîte.",
        "- france_fiches.tsv : la fiche des médicaments français, au format décrit en tête de",
        "  outils/preparer_bdpm.py (laboratoire, délivrance, remboursement, génériques, ruptures, sécurité, HAS).",
        "- logos/ : les logos des gestionnaires de la base belge, que son contrat demande d'afficher.",
        "",
        "Sources, licences et dates",
        "",
        f"France ({comptes['FR']} médicaments)",
        "  Base de données publique des médicaments, mise en œuvre par l'ANSM, en liaison avec la HAS et l'UNCAM.",
        "  https://base-donnees-publique.medicaments.gouv.fr",
        "  Licence ouverte Etalab 2.0 : réutilisation libre, sans altérer les informations, en citant la source et",
        "  la date de mise à jour.",
        "  Dates : " + ", ".join(f"{f} {d}" for f, d in majs),
    ]
    for o in index:
        lisez += ["", f"{o['nom']} ({comptes[o['code']]} médicaments)", f"  {o['source']}", f"  {o['adresse']}",
                  f"  Licence : {o['licence']}", f"  Date des données : {o['maj']}"]
        if o.get("version"):
            lisez.append(f"  Version : {o['version']}")
        if o.get("avertissement"):
            lisez.append(f"  {o['avertissement']}")
        if o["code"] == "BE":
            lisez += [
                "  Contrat de licence réutilisateur de la base de données SAM :",
                "  https://www.inami.fgov.be/SiteCollectionDocuments/accord_licence_reutilisation_software_20230608.docx",
                "  Qui réutilise ces données belges devient à son tour preneur de licence et doit en respecter les",
                "  termes : accepter le contrat, citer la source, afficher les logos des gestionnaires (AFMPS, CBIP,",
                "  INAMI, SPF Économie, dossier logos/), la version de SAMv2 et la date des données à un endroit",
                "  clairement visible, ne pas modifier les informations, signaler que la réutilisation n'est pas",
                "  officielle, et imposer ce même contrat à qui il les transmet.",
            ]
    lisez += ["", "Le détail de chaque source et de ce qui en est repris : https://pilulier-inky.vercel.app/sources", ""]

    contenu = [("LISEZMOI.txt", "\n".join(lisez)), ("medicaments.tsv", "\n".join(medicaments) + "\n"),
               ("boites.tsv", "\n".join(boites) + "\n"),
               ("france_fiches.tsv", "\n".join(fiches) + "\n")]
    tampon = io.BytesIO()
    with zipfile.ZipFile(tampon, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for nom, texte in contenu:
            z.writestr(zipfile.ZipInfo(nom, (1980, 1, 1, 0, 0, 0)), texte.encode("utf-8"), zipfile.ZIP_DEFLATED)
        for logo in _LOGOS_ARCHIVE:
            z.writestr(zipfile.ZipInfo(f"logos/{logo}.png", (1980, 1, 1, 0, 0, 0)),
                       open(os.path.join(STATIQUE, "logos", f"{logo}.png"), "rb").read(), zipfile.ZIP_STORED)
    donnees = tampon.getvalue()
    os.makedirs(os.path.join(SORTIE, "bases"), exist_ok=True)
    open(os.path.join(SORTIE, "bases", ARCHIVE), "wb").write(donnees)
    total = sum(comptes.values())
    taille = f"{len(donnees) / 1_048_576:.1f}".replace(".", ",")
    return (f'<p><a class="bouton plein" href="bases/{ARCHIVE}">Télécharger la base complète</a></p>\n'
            f'<p>{ARCHIVE}, {taille} Mo : {f"{total:,}".replace(",", " ")} médicaments '
            f'({", ".join(f"{c} {n}" for c, n in comptes.items())}) et {f"{len(boites) - 1:,}".replace(",", " ")} boîtes, '
            f'avec la fiche des médicaments français, les logos de la base belge et un fichier LISEZMOI qui décrit le '
            f'format, les sources, les licences et les dates. SHA-256 <code>{hashlib.sha256(donnees).hexdigest()}</code>.</p>\n'
            f'<p>Chaque partie garde la licence de sa source, détaillée plus bas. La partie belge est soumise au contrat de '
            f'licence réutilisateur SAM : la télécharger pour la réutiliser, c’est en accepter les termes (citer la source, '
            f'afficher les logos des gestionnaires, la version de SAMv2 et la date, ne pas modifier les informations, '
            f'signaler que la réutilisation n’est pas officielle).</p>')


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
    if "{{base_complete}}" in corps:
        corps = corps.replace("{{base_complete}}", base_complete())
    if "{{sources_medicaments}}" in corps:
        corps = corps.replace("{{sources_medicaments}}", sources_medicaments())
    if "{{index_documentation}}" in corps:
        corps = corps.replace("{{index_documentation}}", index_documentation(guides))
    rubrique = meta["rubrique"]
    liens = "".join(
        f'<li><a href="{lien}"{" aria-current=\"page\"" if r == rubrique else ""}>{titre}</a></li>' for lien, r, titre in NAV)
    liens_menu = "".join(f'<a href="{lien}">{titre}</a>' for lien, _, titre in NAV)
    if rubrique in ("guides", "docs"):
        guides = [g for g in guides if g[1]["rubrique"] == rubrique]
        numero, titre, chapo, reste = entete_guide(corps)
        maj = date_page(nom)
        ordre = [n for n, _ in guides]
        i = ordre.index(nom)
        sommaire = "".join(
            f'<li><a href="{n}"{" aria-current=\"page\"" if n == nom else ""}>{html.escape(m["sommaire"])}</a></li>'
            for n, m in guides)
        avant = f'<a href="{ordre[i-1]}"><small>Précédent</small>{html.escape(guides[i-1][1]["sommaire"])}</a>' if i > 0 else ""
        apres = (f'<a class="apres" href="{ordre[i+1]}"><small>Suivant</small>{html.escape(guides[i+1][1]["sommaire"])}</a>'
                 if i + 1 < len(ordre) else "")
        corps = (f'<header class="titre-page"><div class="conteneur"><p class="etiquette">{numero or "Guide"}</p>'
                 f'<h1>{titre}</h1>{f"<p>{chapo}</p>" if chapo else ""}'
                 f'<p class="mise-a-jour">Mis à jour le <time datetime="{maj.isoformat()}">{date_en_clair(maj)}</time></p>'
                 f'</div></header>'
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
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="Le Pilulier : le bon médicament, à la bonne heure, et l’écran de rappel de l’application">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="{html.escape(meta["titre"])}">
<meta name="twitter:description" content="{html.escape(meta["description"])}">
<meta name="twitter:image" content="{IMAGE_PARTAGE}">
{donnees_structurees(nom, meta, valeurs, corps)}{f'<meta name="google-site-verification" content="{VERIFICATION_GOOGLE}">{chr(10)}' if nom == "index.html" else ""}
<meta name="theme-color" content="#f4f0e2" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#12110b" media="(prefers-color-scheme: dark)">
<!-- Icône PNG en premier, chemin depuis la racine : WhatsApp l'affiche à côté de l'adresse dans l'aperçu
     d'un lien (il ne lit ni le .ico ni le SVG). -->
<link rel="icon" href="/icone-192.png" type="image/png" sizes="192x192">
<link rel="apple-touch-icon" href="/apple-touch-icon.png" sizes="180x180">
<link rel="icon" href="/favicon.svg?v=4" type="image/svg+xml">
<link rel="icon" href="/favicon.ico?v=4" sizes="32x32">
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


def en_webp(page):
    """Sert la copie WebP d'une capture (outils/webp.py) aux navigateurs qui la lisent, le PNG aux autres."""
    def existe(nom):
        return os.path.isfile(os.path.join(STATIQUE, "captures", nom + ".webp"))

    def source(m):
        nom, reste = m.group(1), m.group(2)
        if not existe(nom):
            return m.group(0)
        return f'<source srcset="captures/{nom}.webp" type="image/webp"{reste}>' + m.group(0)

    def image(m, seule):
        nom = m.group(1)
        if not existe(nom):
            return m.group(0)
        webp = f'<source srcset="captures/{nom}.webp" type="image/webp">'
        return f"<picture>{webp}{m.group(0)}</picture>" if seule else webp + m.group(0)

    def dans_picture(m):
        bloc = re.sub(r'<source srcset="captures/([a-z0-9-]+)\.png"([^>]*)>', source, m.group(0))
        return re.sub(r'<img src="captures/([a-z0-9-]+)\.png"[^>]*>', lambda x: image(x, False), bloc)

    morceaux = re.split(r"(<picture>.*?</picture>)", page, flags=re.S)
    return "".join(dans_picture(re.match(r".*", m, re.S)) if m.startswith("<picture>")
                   else re.sub(r'<img src="captures/([a-z0-9-]+)\.png"[^>]*>', lambda x: image(x, True), m)
                   for m in morceaux)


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
    # Une copie publique des fichiers des autres pays, ceux-là mêmes que l'application embarque.
    os.makedirs(os.path.join(SORTIE, "bases"), exist_ok=True)
    for f in os.listdir(BASES):
        shutil.copyfile(os.path.join(BASES, f), os.path.join(SORTIE, "bases", f))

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
        page = en_webp(page)
        alertes += controler(nom, meta, page)
        open(os.path.join(SORTIE, nom), "w", encoding="utf-8", newline="\n").write(page)
    # La page des adresses inconnues, que Vercel sert d'elle-même avec le code 404 : hors du plan du site,
    # non indexée, sans canonique, et ses liens partent de la racine puisqu'elle s'affiche à n'importe quelle adresse.
    page = gabarit("404.html", PAGE_INTROUVABLE, CORPS_INTROUVABLE, guides, valeurs)
    page = re.sub(r'<link rel="canonical"[^>]*>', '<meta name="robots" content="noindex">', page)
    page = re.sub(r'<meta property="og:url"[^>]*>\n', "", page)
    page = re.sub(r'href="([a-z0-9-]+)\.html(#[^"]*)?"',
                  lambda m: f'href="{"/" if m.group(1) == "index" else m.group(1)}{m.group(2) or ""}"', page)
    page = re.sub(r'(href|src)="(?![a-z]+:|/|#)', r'\1="/', page)
    open(os.path.join(SORTIE, "404.html"), "w", encoding="utf-8", newline="\n").write(page)
    open(os.path.join(SORTIE, "sitemap.xml"), "w", encoding="utf-8", newline="\n").write(plan_du_site(pages))
    open(os.path.join(SORTIE, "robots.txt"), "w", encoding="utf-8", newline="\n").write(ROBOTS)
    open(os.path.join(SORTIE, "llms.txt"), "w", encoding="utf-8", newline="\n").write(pour_les_llm(pages, guides))
    print(f"{len(pages)} pages -> {SORTIE}" + (f" (APK {valeurs['version']}, {valeurs['taille']})" if info else " (sans APK)"))
    for a in alertes:
        print("  référencement :", a)


if __name__ == "__main__":
    main(sys.argv[1:])
