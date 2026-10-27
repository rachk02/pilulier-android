"""
Prépare la base des médicaments embarquée à partir des fichiers de la base de données publique des
médicaments (https://base-donnees-publique.medicaments.gouv.fr) : app/src/main/assets/bdpm.tsv.gz pour
la recherche et le code-barres, app/src/main/assets/bdpm_fiches.tsv.gz pour la fiche d'un médicament.

Usage :
    python -I outils/telecharger_bdpm.py <dossier>   # les fichiers et leurs dates, hors du dépôt
    python -I outils/preparer_bdpm.py <dossier>

Le dossier contient les fichiers tels que téléchargés et dates.txt (« fichier<tab>JJ/MM/AAAA », la date
que la page « Téléchargement » donne pour chacun), écrit par telecharger_bdpm.py.

Les conditions de réutilisation demandent de ne pas altérer les données et d'en citer la source et la
date : on choisit des colonnes et on écarte des lignes, mais chaque valeur gardée est recopiée telle
quelle. Toute mise en forme (nom, forme, quantité) se fait dans l'application, à l'affichage. Seule
exception : le lien des informations importantes, donné en HTML, dont on garde le texte et l'adresse.

Toutes les spécialités du fichier sont gardées (la base y laisse deux ans celles dont la vente s'est
arrêtée : une boîte encore dans l'armoire se reconnaît), homéopathie comprise ; l'application les classe
après les médicaments commercialisés. Toutes leurs présentations sont gardées.

Les fichiers non UTF-8 de la base sont en Windows-1252 (apostrophe ’ = 0x92), pas en Latin-1.

bdpm.tsv.gz, UTF-8, une ligne par enregistrement, champs séparés par une tabulation :
    #source <nom de la base> <adresse>
    #maj <fichier> <date>
    S <cis> <dénomination> <forme> <voies> <substances> <état de commercialisation> <statut de l'AMM> <procédure>
    P <cis> <cip13> <libellé de la présentation>
où <substances> est une liste « nom␟dosage » séparée par ␞ (caractères 0x1F et 0x1E, absents des
données). Pour une même substance, la fraction thérapeutique (FT), quand elle existe, remplace la
substance active (SA) : c'est elle que la boîte affiche (« 500 mg de paracétamol »).

bdpm_fiches.tsv.gz, même forme :
    #maj <fichier> <date>
    T <cis> <titulaire(s)> <surveillance renforcée> <date d'AMM> <statut BDM>
    X <cip13> <statut de la présentation> <état de commercialisation> <taux de remboursement> <prix public>
    G <cis> <groupe générique> <type>                    GL <groupe> <libellé du groupe>
    C <cis> <condition de prescription ou de délivrance>
    D <cis> <cip13 ou vide> <code> <libellé> <début> <mise à jour> <remise à disposition> <lien ANSM>
    I <cis> <n> <début> <fin>                            IL <n> <texte> <lien>
    M <cis> <code ATC> <date de publication>             (médicament d'intérêt thérapeutique majeur)
    H <cis> <date de l'avis> <valeur du SMR> <lien HAS>  (le plus récent avis de SMR)
"""
import gzip
import html
import os
import re
import sys

SOURCE = "Base de données publique des médicaments"
ADRESSE = "https://base-donnees-publique.medicaments.gouv.fr"
US = "\x1f"
RS = "\x1e"
ACTIFS = ["CIS_bdpm.txt", "CIS_CIP_bdpm.txt", "CIS_COMPO_bdpm.txt"]
FICHES = ["CIS_GENER_bdpm.txt", "CIS_CPD_bdpm.txt", "CIS_HAS_SMR_bdpm.txt", "HAS_LiensPageCT_bdpm.txt",
          "CIS_CIP_Dispo_Spec.txt", "CIS_MITM.txt", "CIS_InfoImportantes.txt"]


def lignes(chemin):
    brut = open(chemin, "rb").read()
    try:
        texte = brut.decode("utf-8")
    except UnicodeDecodeError:
        texte = brut.decode("cp1252")
    for ligne in texte.splitlines():
        if ligne.strip():
            yield ligne.split("\t")


def propre(v):
    # Seuls les blancs de bord et les séparateurs internes sont touchés : la valeur reste la même.
    return " ".join(v.replace(US, " ").replace(RS, " ").split())


class Liste(str):
    """Un champ déjà composé avec ses séparateurs ␟ et ␞ : écrit tel quel."""


def ecrivain(nom):
    sortie = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", nom)
    os.makedirs(os.path.dirname(sortie), exist_ok=True)
    brut = open(sortie, "wb")
    # mtime fixé : le même jeu de fichiers donne le même octet près, et git ne voit pas de faux changement.
    gz = gzip.GzipFile(fileobj=brut, mode="wb", mtime=0)

    def ecrire(*champs):
        gz.write(("\t".join(c if isinstance(c, Liste) else propre(c) for c in champs) + "\n").encode("utf-8"))

    def fermer():
        gz.close(); brut.close()
        return os.path.normpath(sortie), os.path.getsize(sortie) // 1024
    return ecrire, fermer


def main(dossier):
    dates = dict(l[:2] for l in lignes(os.path.join(dossier, "dates.txt")))
    f = lambda nom: os.path.join(dossier, nom)

    specialites = {}
    titulaires = {}
    for c in lignes(f("CIS_bdpm.txt")):
        cis, denomination, forme, voies, statut, procedure, etat, date_amm, statut_bdm, _eu, titulaire, surveillance = c[:12]
        specialites[cis] = (denomination, forme, voies, etat, statut, procedure)
        titulaires[cis] = (titulaire, surveillance, date_amm, statut_bdm)

    # Par spécialité et numéro de liaison : la fraction thérapeutique l'emporte sur la substance active.
    compo = {}
    for c in lignes(f("CIS_COMPO_bdpm.txt")):
        cis, _element, _code, substance, dosage, _reference, nature, liaison = c[:8]
        if cis not in specialites:
            continue
        cle = (cis, liaison.strip())
        nature = nature.strip()
        if nature == "SA" and cle in compo and compo[cle][0] == "FT":
            continue
        compo[cle] = (nature, propre(substance), propre(dosage))
    substances = {}
    for (cis, liaison), (_n, substance, dosage) in sorted(compo.items(), key=lambda kv: (kv[0][0], int(kv[0][1] or 0))):
        substances.setdefault(cis, []).append(substance + US + dosage)

    presentations, details = [], []
    for c in lignes(f("CIS_CIP_bdpm.txt")):
        cis, _cip7, libelle, statut, etat, _date, cip13, _agrement, taux, _prix, prix_public = c[:11]
        if cis not in specialites:
            continue
        presentations.append((cis, cip13.strip(), libelle))
        details.append((cip13.strip(), statut, etat, taux, prix_public))

    ecrire, fermer = ecrivain("bdpm.tsv.gz")
    ecrire("#source", SOURCE, ADRESSE)
    for nom in ACTIFS:
        ecrire("#maj", nom, dates[nom])
    for cis in sorted(specialites):
        d, fo, v, etat, statut, procedure = specialites[cis]
        # Les champs vides en fin de ligne sont gardés : le nombre de colonnes ne varie pas.
        ecrire("S", cis, d, fo, v, Liste(RS.join(substances.get(cis, []))), etat, statut, procedure)
    for cis, cip13, libelle in sorted(presentations):
        ecrire("P", cis, cip13, libelle)
    chemin, ko = fermer()
    print(f"{len(specialites)} spécialités, {len(presentations)} présentations -> {chemin} ({ko} Ko)")

    ecrire, fermer = ecrivain("bdpm_fiches.tsv.gz")
    ecrire("#source", SOURCE, ADRESSE)
    for nom in FICHES:
        if nom != "HAS_LiensPageCT_bdpm.txt":
            ecrire("#maj", nom, dates[nom])
    for cis in sorted(titulaires):
        ecrire("T", cis, *titulaires[cis])
    for d in sorted(details):
        ecrire("X", *d)

    libelles = {}
    for c in lignes(f("CIS_GENER_bdpm.txt")):
        groupe, libelle, cis, type_, _tri = c[:5]
        if cis in specialites:
            libelles[groupe] = libelle
            ecrire("G", cis, groupe, type_)
    for groupe in sorted(libelles, key=int):
        ecrire("GL", groupe, libelles[groupe])

    for c in lignes(f("CIS_CPD_bdpm.txt")):
        if c[0] in specialites and len(c) > 1:
            ecrire("C", c[0], c[1])

    for c in lignes(f("CIS_CIP_Dispo_Spec.txt")):
        if c[0] in specialites:
            ecrire("D", *c[:8])

    # Une même information de sécurité vaut souvent pour des dizaines de spécialités : écrite une fois.
    infos = {}
    for c in lignes(f("CIS_InfoImportantes.txt")):
        cis, debut, fin, lien_html = c[:4]
        if cis not in specialites:
            continue
        m = re.search(r"href=['\"]([^'\"]+)['\"][^>]*>(.*?)</a>", lien_html, re.S)
        if not m:
            continue
        cle = (html.unescape(re.sub(r"<[^>]+>", "", m.group(2))), m.group(1))
        n = infos.setdefault(cle, len(infos))
        ecrire("I", cis, str(n), debut, fin)
    for (texte, lien), n in sorted(infos.items(), key=lambda kv: kv[1]):
        ecrire("IL", str(n), texte, lien)

    for c in lignes(f("CIS_MITM.txt")):
        if c[0] in specialites:
            ecrire("M", c[0], c[1], c[5])

    liens = {c[0]: c[1] for c in lignes(f("HAS_LiensPageCT_bdpm.txt")) if len(c) > 1}
    smr = {}
    for c in lignes(f("CIS_HAS_SMR_bdpm.txt")):
        cis, dossier_has, _motif, date, valeur = c[:5]
        if cis in specialites and (cis not in smr or date > smr[cis][0]):
            smr[cis] = (date, valeur, liens.get(dossier_has, ""))
    for cis in sorted(smr):
        ecrire("H", cis, *smr[cis])
    chemin, ko = fermer()
    print(f"fiches : {len(infos)} informations de sécurité, {len(libelles)} groupes génériques -> {chemin} ({ko} Ko)")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
