"""
Prépare les médicaments des autres pays que la France, embarqués dans l'application avec la base française et
cherchés avec elle, sans rien à ajouter : app/src/main/assets/pays/<code>.tsv.gz et leur index (sources,
licences, dates, empreintes) app/src/main/assets/pays/index.json. Le site en publie une copie (construire_site.py).

Usage :
    python -I outils/preparer_pays.py <dossier> [codes]    # par exemple CH ; tous les pays sans code

Le dossier, hors du dépôt, reçoit les fichiers officiels téléchargés par ce script, puis lus. Chaque
paquet a la forme du fichier français (bdpm.tsv.gz, voir preparer_bdpm.py) : lignes S et P, identifiants
préfixés par le code du pays (« CA-02242963 »), code-barres au format GTIN-13 quand le pays en publie un.

Sources et licences, vérifiées sur les pages officielles le 27/10/2026 :
- Belgique : SAMv2, la Source authentique des médicaments (AFMPS, CBIP, INAMI, SPF Économie), export complet
  du portail eSanté. Contrat de licence réutilisateur SAM accepté par l'éditeur le 27/10/2026 : source,
  logos des gestionnaires, version de SAMv2 et date affichés là où les données le sont, réutilisation
  signalée comme non officielle, informations recopiées sans traduction. Médicaments autorisés dont au
  moins une boîte est commercialisée ; noms, formes, voies et substances en français. Code-barres : le
  code produit de la directive « médicaments falsifiés » (GTIN-14), quand la boîte en porte un.
- Suisse : Swissmedic, « Daten von Human- und Tierarzneimitteln » (OGD.zip), publié sur opendata.swiss et
  au catalogue fédéral I14Y sous « Opendata OPEN : utilisation libre » (usage commercial compris, citation de
  la source recommandée), vérifié le 27/10/2026. Médicaments à usage humain autorisés, sans les tests
  d'allergie ni les produits radiopharmaceutiques ; Swissmedic ne publie pas la commercialisation. Noms tels
  qu'autorisés (souvent en allemand), formes et voies en français (tables de Swissmedic), substances sous
  leur nom latin de la pharmacopée. Code-barres : 7680 + numéro d'autorisation + code de la boîte + clé.
  Le serveur de Swissmedic refuse le client Python : télécharger d'abord OGD.zip (navigateur ou curl,
  adresse dans SWISSMEDIC) sous le nom <dossier>/ch-ogd.zip.
- Canada : Santé Canada, Base de données sur les produits pharmaceutiques (extrait « allfiles »),
  Licence du gouvernement ouvert - Canada. Produits à usage humain commercialisés ; noms, formes, voies et
  substances en français quand l'extrait les donne.
- Espagne : AEMPS, CIMA (API REST publique, listée parmi les données ouvertes de l'AEMPS : « libres
  d'utiliser, réutiliser et redistribuer », avec l'attribution de la source). Médicaments commercialisés ;
  noms en espagnol, formes et voies traduites quand la traduction est sûre. Code-barres : 847000 + code
  national + clé.
- États-Unis : FDA, répertoire NDC via openFDA, domaine public (CC0). Médicaments finis à usage humain
  (prescription, sans ordonnance, vaccins, dérivés du sang), sans l'homéopathie non approuvée ni les
  produits d'hygiène (savons, dentifrices, rouges à lèvres...). Les produits identiques de plusieurs
  reconditionneurs sont regroupés ; chaque boîte garde son code. Formes et voies traduites quand la
  traduction est sûre, sinon laissées en anglais.
"""
import datetime
import gzip
import hashlib
import io
import json
import os
import re
import sys
import time
import urllib.request
import zipfile

US_ = "\x1f"
RS = "\x1e"
RACINE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
SORTIE = os.path.join(RACINE, "app", "src", "main", "assets", "pays")


def propre(v):
    return " ".join(str(v).replace(US_, " ").replace(RS, " ").split())


def telecharger(adresse, chemin):
    if not os.path.exists(chemin):
        with urllib.request.urlopen(adresse, timeout=300) as r, open(chemin, "wb") as f:
            f.write(r.read())
    return chemin


def texte(brut):
    try:
        return brut.decode("utf-8")
    except UnicodeDecodeError:
        return brut.decode("cp1252")


def gtin13_upc(upc12):
    """Un UPC-A (12 chiffres) devient un GTIN-13 : un zéro devant, comme le lit un lecteur EAN."""
    return "0" + upc12


def cle_upc(chiffres11):
    s = sum(int(c) * (3 if i % 2 == 0 else 1) for i, c in enumerate(chiffres11))
    return str((10 - s % 10) % 10)


class Paquet:
    def __init__(self, code, nom, source, adresse, licence, maj):
        self.code, self.nom, self.source, self.adresse, self.licence, self.maj = code, nom, source, adresse, licence, maj
        self.lignes = []
        # Mentions exigées par une licence (version de la source, avertissement, logos), recopiées dans l'index.
        self.mentions = {}

    def s(self, ident, denomination, forme, voies, substances, procedure=None, etat="Commercialisée"):
        subst = RS.join(propre(n) + US_ + propre(d) for n, d in substances)
        self.lignes.append("\t".join(["S", f"{self.code}-{ident}", propre(denomination), propre(forme), propre(voies),
                                      subst, etat, "Autorisation active", propre(procedure or self.source)]))

    def p(self, ident, gtin, libelle):
        self.lignes.append("\t".join(["P", f"{self.code}-{ident}", gtin, propre(libelle)]))

    def ecrire(self):
        os.makedirs(SORTIE, exist_ok=True)
        nom = self.code.lower() + ".tsv.gz"
        tampon = io.BytesIO()
        with gzip.GzipFile(fileobj=tampon, mode="wb", mtime=0) as gz:
            entete = [f"#source\t{self.source}\t{self.adresse}", f"#pays\t{self.code}\t{self.nom}",
                      f"#licence\t{self.licence}", f"#majpays\t{self.code}\t{self.maj}"] + \
                     [f"#mention\t{k}\t{v if isinstance(v, str) else ' '.join(v)}" for k, v in self.mentions.items()]
            gz.write(("\n".join(entete + self.lignes) + "\n").encode("utf-8"))
        donnees = tampon.getvalue()
        with open(os.path.join(SORTIE, nom), "wb") as f:
            f.write(donnees)
        s = sum(1 for l in self.lignes if l.startswith("S\t"))
        p = len(self.lignes) - s
        print(f"{self.nom} : {s} médicaments, {p} boîtes, {len(donnees) // 1024} Ko")
        return {"code": self.code, "nom": self.nom, "fichier": nom, "octets": len(donnees),
                "sha256": hashlib.sha256(donnees).hexdigest(), "maj": self.maj, "medicaments": s,
                "source": self.source, "adresse": self.adresse, "licence": self.licence, **self.mentions}


# ------------------------------------------------------------------ CANADA

def canada(dossier):
    z = zipfile.ZipFile(telecharger("https://www.canada.ca/content/dam/hc-sc/documents/services/drug-product-database/allfiles.zip",
                                    os.path.join(dossier, "ca-allfiles.zip")))

    def table(nom):
        for l in texte(z.read(nom)).splitlines():
            if l.strip():
                yield [c.strip().strip('"') for c in re.split(r'","', l.strip()[1:-1])] if l.startswith('"') else l.split(",")

    drogues = {}
    for c in table("drug.txt"):
        # DRUG_CODE, catégorie, CLASS, DIN, BRAND_NAME, DESCRIPTOR, ..., CLASS_F, BRAND_NAME_F, DESCRIPTOR_F
        if c[2] != "Human":
            continue
        nom = c[12] if len(c) > 12 and c[12] else c[4]
        drogues[c[0]] = (c[3], nom, c[13] if len(c) > 13 and c[13] else c[5])
    formes, voies, substances, boites = {}, {}, {}, {}
    for c in table("form.txt"):
        formes.setdefault(c[0], []).append((c[3] or c[2]).lower())
    for c in table("route.txt"):
        voies.setdefault(c[0], []).append((c[3] or c[2]).lower())
    for c in table("ingred.txt"):
        # DRUG_CODE, code, INGREDIENT, ..., STRENGTH, STRENGTH_UNIT, STRENGTH_TYPE, DOSAGE_VALUE, BASE, DOSAGE_UNIT,
        # NOTES, INGREDIENT_F, STRENGTH_UNIT_F, STRENGTH_TYPE_F, DOSAGE_UNIT_F
        nom = c[11] if len(c) > 11 and c[11] else c[2]
        unite = c[12] if len(c) > 12 and c[12] else c[5]
        dose = f"{c[4]} {unite}".strip()
        if c[7]:
            dose += f" / {c[7]} {(c[14] if len(c) > 14 and c[14] else c[9])}".rstrip()
        substances.setdefault(c[0], []).append((nom, dose))
    for c in table("package.txt"):
        # DRUG_CODE, UPC, PACKAGE_SIZE_UNIT, PACKAGE_TYPE, PACKAGE_SIZE, PRODUCT_INFORMATION, UNIT_F, TYPE_F
        unite = c[6] if len(c) > 6 and c[6] else c[2]
        genre = c[7] if len(c) > 7 and c[7] else c[3]
        libelle = " ".join(x for x in [c[4], unite, genre] if x) or c[5]
        boites.setdefault(c[0], []).append((re.sub(r"\D", "", c[1]), libelle))

    p = Paquet("CA", "Canada", "Santé Canada, Base de données sur les produits pharmaceutiques",
               "https://www.canada.ca/fr/sante-canada/services/medicaments-produits-sante/medicaments/base-donnees-produits-pharmaceutiques.html",
               "Licence du gouvernement ouvert - Canada", datetime.date.today().strftime("%d/%m/%Y"))
    for code, (din, nom, descr) in sorted(drogues.items(), key=lambda kv: kv[1][0]):
        forme = ", ".join(formes.get(code, []))
        subst = substances.get(code, [])
        dosage = "/".join(d.split(" / ")[0] for _, d in subst) if len(subst) <= 3 else ""
        # Un nom qui porte déjà son dosage (« ALCON TEARS 0.5% ») ne le reçoit pas deux fois.
        if re.search(r"\d", nom):
            dosage = ""
        denomination = " ".join(x for x in [nom, descr, dosage] if x) + (f", {forme}" if forme else "")
        p.s(din, denomination, forme, "; ".join(voies.get(code, [])), subst)
        for i, (upc, libelle) in enumerate(boites.get(code, [])):
            gtin = gtin13_upc(upc) if len(upc) == 12 else (upc if len(upc) == 13 else f"{din}-{i}")
            p.p(din, gtin, libelle)
    return p.ecrire()


# --------------------------------------------------------------- ÉTATS-UNIS

FORMES_US = {
    "TABLET": "comprimé", "TABLET, FILM COATED": "comprimé pelliculé", "TABLET, COATED": "comprimé enrobé",
    "TABLET, CHEWABLE": "comprimé à croquer", "TABLET, EXTENDED RELEASE": "comprimé à libération prolongée",
    "TABLET, FILM COATED, EXTENDED RELEASE": "comprimé pelliculé à libération prolongée",
    "TABLET, DELAYED RELEASE": "comprimé gastro-résistant", "TABLET, ORALLY DISINTEGRATING": "comprimé orodispersible",
    "TABLET, EFFERVESCENT": "comprimé effervescent", "CAPSULE": "gélule", "CAPSULE, LIQUID FILLED": "capsule molle",
    "CAPSULE, EXTENDED RELEASE": "gélule à libération prolongée", "CAPSULE, DELAYED RELEASE": "gélule gastro-résistante",
    "CAPSULE, GELATIN COATED": "gélule", "INJECTION": "solution injectable", "INJECTION, SOLUTION": "solution injectable",
    "INJECTION, SUSPENSION": "suspension injectable", "INJECTION, SOLUTION, CONCENTRATE": "solution à diluer injectable",
    "INJECTION, POWDER, FOR SOLUTION": "poudre pour solution injectable",
    "INJECTION, POWDER, LYOPHILIZED, FOR SOLUTION": "poudre pour solution injectable", "SOLUTION": "solution",
    "SOLUTION/ DROPS": "solution en gouttes", "SUSPENSION/ DROPS": "suspension en gouttes", "SUSPENSION": "suspension",
    "SYRUP": "sirop", "CREAM": "crème", "OINTMENT": "pommade", "GEL": "gel", "LOTION": "lotion",
    "PATCH": "dispositif transdermique (patch)", "PATCH, EXTENDED RELEASE": "dispositif transdermique (patch)",
    "SUPPOSITORY": "suppositoire", "LOZENGE": "pastille", "POWDER": "poudre", "POWDER, FOR SUSPENSION": "poudre pour suspension buvable",
    "POWDER, FOR SOLUTION": "poudre pour solution", "SPRAY": "pulvérisation", "SPRAY, METERED": "pulvérisation doseuse",
    "AEROSOL, SPRAY": "aérosol", "AEROSOL, METERED": "aérosol doseur (inhalation)", "INHALANT": "poudre pour inhalation",
    "EMULSION": "émulsion", "GAS": "gaz", "GRANULE": "granulés", "LIQUID": "liquide",
}
VOIES_US = {
    "ORAL": "orale", "TOPICAL": "cutanée", "INTRAVENOUS": "intraveineuse", "INTRAMUSCULAR": "intramusculaire",
    "SUBCUTANEOUS": "sous-cutanée", "OPHTHALMIC": "ophtalmique", "RESPIRATORY (INHALATION)": "inhalée",
    "SUBLINGUAL": "sublinguale", "NASAL": "nasale", "TRANSDERMAL": "transdermique", "RECTAL": "rectale",
    "CUTANEOUS": "cutanée", "VAGINAL": "vaginale", "AURICULAR (OTIC)": "auriculaire", "BUCCAL": "buccale", "DENTAL": "dentaire",
}
EXCLUS_US = {"SOAP", "LIPSTICK", "STICK", "SHAMPOO", "CLOTH", "SWAB", "PASTE, DENTIFRICE", "GEL, DENTIFRICE",
             "MOUTHWASH", "RINSE", "KIT", "POWDER, DENTIFRICE", "SPONGE", "DRESSING", "SALVE", "TAMPON"}
TYPES_US = {"HUMAN PRESCRIPTION DRUG", "HUMAN OTC DRUG", "VACCINE", "PLASMA DERIVATIVE"}


def etats_unis(dossier):
    z = zipfile.ZipFile(telecharger("https://download.open.fda.gov/drug/ndc/drug-ndc-0001-of-0001.json.zip",
                                    os.path.join(dossier, "us-ndc.zip")))
    donnees = json.loads(z.read(z.namelist()[0]))
    maj = datetime.date.fromisoformat(donnees["meta"]["last_updated"]).strftime("%d/%m/%Y")
    groupes = {}
    for r in donnees["results"]:
        forme_en = r.get("dosage_form", "")
        if not r.get("finished") or r.get("product_type") not in TYPES_US or forme_en in EXCLUS_US \
                or "HOMEOPATHIC" in (r.get("marketing_category") or ""):
            continue
        # « 10 mg/1 » : 10 mg par unité (comprimé, gélule) ; le « /1 » n'apprend rien au lecteur.
        subst = tuple((a.get("name", ""), re.sub(r"/1$", "", a.get("strength", ""))) for a in r.get("active_ingredients", []))
        cle = (r.get("brand_name", "").upper(), tuple(sorted(subst)), forme_en)
        g = groupes.setdefault(cle, {"r": r, "subst": subst, "boites": []})
        for b in r.get("packaging", []):
            chiffres = re.sub(r"\D", "", b.get("package_ndc", ""))
            if len(chiffres) != 10:
                continue
            upc = "3" + chiffres
            libelle = re.sub(r"\s*\([0-9-]+\)", "", b.get("description", "")).split(" / ")[-1]
            g["boites"].append((gtin13_upc(upc + cle_upc(upc)), libelle))

    p = Paquet("US", "États-Unis", "FDA, répertoire NDC (openFDA)", "https://open.fda.gov/data/ndc/",
               "Domaine public (CC0), openFDA", maj)
    for i, (cle, g) in enumerate(sorted(groupes.items())):
        r = g["r"]
        forme_en = cle[2]
        forme = FORMES_US.get(forme_en, forme_en.lower())
        nom = r.get("brand_name") or r.get("generic_name", "")
        dosage = "/".join(s for _, s in g["subst"]) if 0 < len(g["subst"]) <= 3 and not re.search(r"\d", nom) else ""
        voies = "; ".join(VOIES_US.get(v, v.lower()) for v in r.get("route", []))
        p.s(r.get("product_ndc", str(i)).replace("-", ""), " ".join(x for x in [nom, dosage] if x) + f", {forme}",
            forme, voies, g["subst"])
        for gtin, libelle in dict(g["boites"]).items():
            p.p(r.get("product_ndc", str(i)).replace("-", ""), gtin, libelle)
    return p.ecrire()


# ------------------------------------------------------------------ ESPAGNE

FORMES_ES = {
    "COMPRIMIDO": "comprimé", "COMPRIMIDO RECUBIERTO CON PELÍCULA": "comprimé pelliculé", "COMPRIMIDO RECUBIERTO": "comprimé enrobé",
    "COMPRIMIDO EFERVESCENTE": "comprimé effervescent", "COMPRIMIDO BUCODISPERSABLE": "comprimé orodispersible",
    "COMPRIMIDO DE LIBERACIÓN PROLONGADA": "comprimé à libération prolongée", "COMPRIMIDO GASTRORRESISTENTE": "comprimé gastro-résistant",
    "COMPRIMIDO MASTICABLE": "comprimé à croquer", "CÁPSULA": "gélule", "CÁPSULA DURA": "gélule", "CÁPSULA BLANDA": "capsule molle",
    "CÁPSULA DURA GASTRORRESISTENTE": "gélule gastro-résistante", "CÁPSULA DURA DE LIBERACIÓN PROLONGADA": "gélule à libération prolongée",
    "SOLUCIÓN INYECTABLE": "solution injectable", "SOLUCIÓN INYECTABLE EN JERINGA PRECARGADA": "solution injectable en seringue préremplie",
    "SOLUCIÓN INYECTABLE EN PLUMA PRECARGADA": "solution injectable en stylo prérempli", "SUSPENSIÓN INYECTABLE": "suspension injectable",
    "POLVO PARA SOLUCIÓN INYECTABLE": "poudre pour solution injectable", "SOLUCIÓN ORAL": "solution buvable", "SUSPENSIÓN ORAL": "suspension buvable",
    "GOTAS ORALES EN SOLUCIÓN": "solution buvable en gouttes", "JARABE": "sirop", "CREMA": "crème", "POMADA": "pommade", "GEL": "gel",
    "COLIRIO EN SOLUCIÓN": "collyre en solution", "PARCHE TRANSDÉRMICO": "dispositif transdermique (patch)", "SUPOSITORIO": "suppositoire",
    "GRANULADO": "granulés", "GRANULADO EFERVESCENTE": "granulés effervescents", "POLVO PARA SUSPENSIÓN ORAL": "poudre pour suspension buvable",
    "POLVO PARA SOLUCIÓN ORAL": "poudre pour solution buvable", "SOLUCIÓN PARA PERFUSIÓN": "solution pour perfusion",
    "SUSPENSIÓN PARA PULVERIZACIÓN NASAL": "suspension pour pulvérisation nasale", "POLVO PARA INHALACIÓN": "poudre pour inhalation",
    "SUSPENSIÓN PARA INHALACIÓN EN ENVASE A PRESIÓN": "suspension pour inhalation en flacon pressurisé", "LOCIÓN": "lotion",
    "COMPRIMIDO DISPERSABLE": "comprimé dispersible", "CONCENTRADO PARA SOLUCIÓN PARA PERFUSIÓN": "solution à diluer pour perfusion",
    "POLVO Y DISOLVENTE PARA SOLUCIÓN INYECTABLE": "poudre et solvant pour solution injectable",
    "POLVO PARA SOLUCIÓN PARA PERFUSIÓN": "poudre pour solution pour perfusion", "EMULSIÓN CUTÁNEA": "émulsion cutanée",
}
VOIES_ES = {
    "VÍA ORAL": "orale", "VÍA INTRAVENOSA": "intraveineuse", "VÍA INTRAMUSCULAR": "intramusculaire", "VÍA SUBCUTÁNEA": "sous-cutanée",
    "VÍA CUTÁNEA": "cutanée", "VÍA OFTÁLMICA": "ophtalmique", "VÍA INHALATORIA": "inhalée", "VÍA NASAL": "nasale", "VÍA RECTAL": "rectale",
    "VÍA VAGINAL": "vaginale", "VÍA TRANSDÉRMICA": "transdermique", "VÍA SUBLINGUAL": "sublinguale", "VÍA ÓTICA": "auriculaire",
    "VÍA BUCAL": "buccale", "VÍA BUCOFARÍNGEA": "buccale", "USO CUTÁNEO": "cutanée", "USO OFTÁLMICO": "ophtalmique",
    "USO NASAL": "nasale", "USO ÓTICO": "auriculaire", "USO BUCAL": "buccale",
}


def cima(dossier, quoi):
    """Les pages de l'API REST de la CIMA (service public prévu pour l'accès automatique), une pause entre chaque."""
    cache = os.path.join(dossier, f"es-{quoi}.json")
    if os.path.exists(cache):
        return json.load(open(cache, encoding="utf-8"))
    tout, page = [], 1
    while True:
        with urllib.request.urlopen(f"https://cima.aemps.es/cima/rest/{quoi}?comerc=1&pagina={page}", timeout=120) as r:
            d = json.loads(r.read().decode("utf-8"))
        tout += d.get("resultados", [])
        if page * d.get("tamanioPagina", 200) >= d.get("totalFilas", 0):
            break
        page += 1
        time.sleep(0.5)
    json.dump(tout, open(cache, "w", encoding="utf-8"), ensure_ascii=False)
    return tout


def espagne(dossier):
    medicaments = cima(dossier, "medicamentos")
    presentations = cima(dossier, "presentaciones")
    p = Paquet("ES", "Espagne", "AEMPS, Centro de Información online de Medicamentos (CIMA)", "https://cima.aemps.es",
               "Données ouvertes de l'AEMPS, réutilisables en citant la source", datetime.date.today().strftime("%d/%m/%Y"))
    substances = {}
    for pr in presentations:
        if pr.get("principiosActivos") and pr["nregistro"] not in substances:
            substances[pr["nregistro"]] = [(a.get("nombre", ""), f"{a.get('cantidad', '')} {a.get('unidad', '')}".strip())
                                           for a in sorted(pr["principiosActivos"], key=lambda a: a.get("orden", 0))]
    for m in sorted(medicaments, key=lambda m: m["nregistro"]):
        if not m.get("comerc"):
            continue
        forme_es = (m.get("formaFarmaceutica") or {}).get("nombre", "")
        forme = FORMES_ES.get(forme_es.upper(), forme_es.lower())
        voies = "; ".join(VOIES_ES.get(v.get("nombre", "").upper(), v.get("nombre", "").lower()) for v in m.get("viasAdministracion", []))
        p.s(m["nregistro"], m.get("nombre", ""), forme, voies, substances.get(m["nregistro"], []))
    connus = {m["nregistro"] for m in medicaments if m.get("comerc")}
    for pr in sorted(presentations, key=lambda x: (x["nregistro"], x.get("cn", ""))):
        cn = re.sub(r"\D", "", pr.get("cn", ""))
        if pr["nregistro"] not in connus or len(cn) != 6:
            continue
        # Le code-barres d'une boîte espagnole : 847000 + code national à 6 chiffres + clé.
        douze = "847000" + cn
        cle = str((10 - sum(int(c) * (1 if i % 2 == 0 else 3) for i, c in enumerate(douze)) % 10) % 10)
        p.p(pr["nregistro"], douze + cle, pr.get("nombre", "").split(", ")[-1])
    return p.ecrire()


# ------------------------------------------------------------------ BELGIQUE

SAM = "https://www.vas.ehealth.fgov.be/websamcivics/samcivics/download/"
NS_E = "{urn:be:fgov:ehealth:samws:v2:export}"
NS_C = "{urn:be:fgov:ehealth:samws:v2:actual:common}"
NS_R = "{urn:be:fgov:ehealth:samws:v2:refdata}"
NS_FR = "{urn:be:fgov:ehealth:samws:v2:core}Fr"


def en_vigueur(element, jour):
    """La période (« Data from=... to=... ») valable ce jour-là, ou rien."""
    for d in element.findall(NS_E + "Data"):
        if d.get("from", "") <= jour and (not d.get("to") or d.get("to") >= jour):
            return d
    return None


def fr(element, chemin):
    e = element.find(chemin) if element is not None else None
    return (e.findtext(NS_FR) or "").strip() if e is not None else ""


def nombre(v):
    return v.rstrip("0").rstrip(".") if "." in v else v


def belgique(dossier):
    import xml.etree.ElementTree as ET
    with urllib.request.urlopen(SAM + "samv2-full-getLastVersion?xsd=6", timeout=120) as r:
        version = r.read().decode("ascii").strip()
    z = zipfile.ZipFile(telecharger(f"{SAM}samv2-download?type=FULL&xsd=6&version={version}",
                                    os.path.join(dossier, f"be-sam-{version}.zip")))
    nom = next(n for n in z.namelist() if n.startswith("AMP-"))
    jour = datetime.date.today().isoformat()
    meds, export = [], ""
    # 1,6 Go de XML : lu au fil de l'eau, chaque médicament effacé une fois lu.
    for evenement, e in ET.iterparse(z.open(nom), events=("start", "end")):
        if evenement == "start":
            if not export:
                export = e.get("SamId", "")
            continue
        if e.tag != NS_E + "Amp":
            continue
        d = en_vigueur(e, jour)
        if d is not None and d.findtext(NS_C + "Status") == "AUTHORIZED":
            formes, voies, substances = [], [], []
            for comp in e.findall(NS_E + "AmpComponent"):
                cd = en_vigueur(comp, jour)
                if cd is None:
                    continue
                formes += [fr(f, NS_R + "Name") for f in cd.findall(NS_E + "PharmaceuticalForm")]
                voies += [fr(v, NS_R + "Name") for v in cd.findall(NS_E + "RouteOfAdministration")]
                for ing in comp.findall(NS_E + "RealActualIngredient"):
                    idd = en_vigueur(ing, jour)
                    if idd is None or idd.findtext(NS_C + "Type") != "ACTIVE_SUBSTANCE":
                        continue
                    q = idd.find(NS_C + "Strength/" + NS_C + "Quantity")
                    dose = f"{nombre(q.text.strip())} {q.get('unit', '')}".strip() if q is not None and q.text else ""
                    substances.append((fr(idd.find(NS_E + "Substance"), NS_R + "Name"), dose))
            boites = []
            for ampp in e.findall(NS_E + "Ampp"):
                ad = en_vigueur(ampp, jour)
                com = ampp.find(NS_E + "Commercialization")
                if ad is None or ad.findtext(NS_C + "Status") != "AUTHORIZED" or com is None or en_vigueur(com, jour) is None:
                    continue
                gtin = re.sub(r"\D", "", ad.findtext(NS_C + "FMDProductCode") or "")
                cnk = next((x.get("code") for x in ampp.findall(NS_E + "Dmpp") if x.get("codeType") == "CNK"), "")
                boites.append((gtin, cnk or ampp.get("ctiExtended", ""), fr(ad, NS_C + "PackDisplayValue")))
            if boites:
                meds.append((e.get("code"), fr(d, NS_C + "Name"), formes, voies, substances,
                             d.findtext(NS_C + "MedicineType") or "", boites))
        e.clear()
    date = export[2:10]
    p = Paquet("BE", "Belgique", "SAMv2, Source authentique des médicaments (AFMPS, CBIP, INAMI, SPF Économie)",
               "https://www.samportal.be", "Contrat de licence réutilisateur SAM", f"{date[6:8]}/{date[4:6]}/{date[0:4]}")
    p.mentions = {"version": f"SAMv2 {version} ({export})",
                  "avertissement": "Réutilisation non officielle, qui n'a pas été approuvée par les gestionnaires de SAM.",
                  "logos": ["afmps", "cbip", "inami", "spf_economie"]}
    for code, nom_fr, formes, voies, substances, genre, boites in sorted(meds, key=lambda m: m[0]):
        forme = ", ".join(dict.fromkeys(f for f in formes if f))
        p.s(code, nom_fr + (f", {forme}" if forme else ""), forme, "; ".join(dict.fromkeys(v for v in voies if v)),
            substances, "homéopathie" if genre == "HOMEOPATHIC" else None)
        for gtin, cnk, libelle in boites:
            # Le GTIN-14 de la boîte ; l'application le cherche sans son zéro de tête, comme un GTIN-13.
            cle = gtin[1:] if len(gtin) == 14 and gtin.startswith("0") else (gtin or f"CNK{cnk}")
            p.p(code, cle, libelle)
    return p.ecrire()


# ------------------------------------------------------------------ SUISSE

SWISSMEDIC = "https://ogd.swissmedic.cloud/ogd-arzneimittel/Daten/OGD.zip"
# Hors traitement à domicile : tests d'allergie pour le diagnostic et produits radiopharmaceutiques.
EXCLUS_CH = {"ALD", "R"}
UNITES_CH = {"MG": "mg", "G": "g", "UG": "µg", "ML": "ml", "UI": "UI", "U": "U", "MMOL": "mmol"}


def gtin_ch(numero, boite):
    """7680, le numéro d'autorisation Swissmedic (5 chiffres), le code de la boîte (3 chiffres), la clé EAN-13."""
    douze = "7680" + numero.zfill(5) + boite.zfill(3)
    s = sum(int(c) * (1 if i % 2 == 0 else 3) for i, c in enumerate(douze))
    return douze + str((10 - s % 10) % 10)


def suisse(dossier):
    import xml.etree.ElementTree as ET
    z = zipfile.ZipFile(telecharger(SWISSMEDIC, os.path.join(dossier, "ch-ogd.zip")))

    def lignes(nom, balise):
        for _, e in ET.iterparse(z.open(nom)):
            if e.tag.split("}")[-1] == balise:
                yield {c.tag: (c.text or "").strip() for c in e}
                e.clear()

    export = next(lignes("OGD-Export-Datum.XML", "DATUM"))["EXPORT_DATUM"]
    codes = {}
    for r in lignes("OGD-User-Defined-Codes.XML", "UDC"):
        if r["SPRACH_CODE"] == "F":
            codes[(r["USER_DEFINED_CODE"], r["CODE_VALUE"])] = r["BESCHREIBUNG_2"] or r["BESCHREIBUNG_1"]
    noms = {}
    for r in lignes("OGD-Stoff-Synonyme.XML", "SYNONYME"):
        if r["SYNONYM_CODE"] == "LN" and r["STOFF_ID"] not in noms:
            noms[r["STOFF_ID"]] = r["STOFFSYNONYM"]
    preparations = {r["ZULASSUNGSNUMMER"]: r for r in lignes("OGD-Praeparate.XML", "PRAEPARAT")
                    if r["VERWENDUNG"] == "HAM" and r["ZULASSUNGSSTATUS"] == "Z" and r["HEILMITTEL_CODE"] not in EXCLUS_CH}
    sequences = {(r["ZULASSUNGSNUMMER"], r["SEQUENZNUMMER"]): r for r in lignes("OGD-Sequenzen.XML", "SEQUENZ")
                 if r["ZULASSUNGSSTATUS"] == "Z" and r["ZULASSUNGSNUMMER"] in preparations}
    voies = {}
    for r in lignes("OGD-Applikationsarten pro Sequenz.XML", "APPLIKATIONSART"):
        v = codes.get(("ROUTE_ADMIN", r["APPLIKATIONSART_CODE"]))
        if v:
            voies.setdefault((r["ZULASSUNGSNUMMER"], r["SEQUENZNUMMER"]), []).append(v[:1].lower() + v[1:])
    substances = {}
    for r in lignes("OGD-Deklarationen.XML", "DEKLARATION"):
        cle = (r["ZULASSUNGSNUMMER"], r["SEQUENZNUMMER"])
        if cle not in sequences or r["STOFFKATEGORIE"] != "WIRKS" or r["STOFF_ID"] not in noms:
            continue
        deja = substances.setdefault(cle, {})
        if r["STOFF_ID"] in deja:
            continue
        unite = UNITES_CH.get(r["MENGEN_EINHEIT"]) or codes.get(("UNIT", r["MENGEN_EINHEIT"]), "")
        quantite = f"{r['MENGE'].replace('.', ',')} {unite}".strip() if r["MENGE"] else ""
        nom = noms[r["STOFF_ID"]]
        deja[r["STOFF_ID"]] = (nom[:1].upper() + nom[1:], quantite)
    boites = {}
    for r in lignes("OGD-Packungen.XML", "PACKUNG"):
        cle = (r["ZULASSUNGSNUMMER"], r["SEQUENZNUMMER"])
        if r["ZULASSUNGSSTATUS"] == "Z" and cle in sequences and r["PACKUNGSCODE"].isdigit():
            unite = codes.get(("PACKAGE_UNIT", r["PACKUNGSEINHEIT"]), r["PACKUNGSEINHEIT"].lower())
            boites.setdefault(cle, []).append((r["PACKUNGSCODE"], f"{r['PACKUNGSGROESSE'].replace('.', ',')} {unite}".strip()))

    j, m, a = export[8:10], export[5:7], export[:4]
    p = Paquet("CH", "Suisse", "Swissmedic, données des médicaments à usage humain et vétérinaire",
               "https://opendata.swiss/de/dataset/daten-von-human-und-tierarzneimitteln",
               "Opendata OPEN : utilisation libre (opendata.swiss)", f"{j}/{m}/{a}")
    for (numero, sequence), s in sequences.items():
        pr = preparations[numero]
        forme = codes.get(("DF", pr["ARZNEIFORM"]), "")
        # Swissmedic ne publie que l'autorisation, pas la commercialisation : l'état reste vide.
        p.s(f"{numero}-{sequence}", s["SEQUENZNAME"] or pr["PRAEPARATENAME"], forme[:1].lower() + forme[1:],
            "; ".join(voies.get((numero, sequence), [])), list(substances.get((numero, sequence), {}).values()),
            "homéopathie" if pr["HEILMITTEL_CODE"] == "H" else None, etat="")
        for code, libelle in boites.get((numero, sequence), []):
            if len(numero) <= 5 and len(code) <= 3:
                p.p(f"{numero}-{sequence}", gtin_ch(numero, code), libelle)
    return p.ecrire()


PAYS = {"CA": canada, "US": etats_unis, "ES": espagne, "BE": belgique, "CH": suisse}


def main(dossier, codes):
    """Refait les pays demandés (tous par défaut) ; les autres gardent leur entrée de l'index."""
    os.makedirs(dossier, exist_ok=True)
    chemin = os.path.join(SORTIE, "index.json")
    anciens = {o["code"]: o for o in json.load(open(chemin, encoding="utf-8"))["paquets"]} if os.path.exists(chemin) else {}
    index = [PAYS[c](dossier) if c in codes else anciens[c] for c in PAYS if c in codes or c in anciens]
    with open(chemin, "w", encoding="utf-8", newline="\n") as f:
        json.dump({"version": 1, "paquets": index}, f, ensure_ascii=False, indent=1)
        f.write("\n")


if __name__ == "__main__":
    if len(sys.argv) < 2 or any(c not in PAYS for c in sys.argv[2:]):
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2:] or list(PAYS))
