"""
Prépare la base des médicaments embarquée (app/src/main/assets/bdpm.tsv.gz) à partir des fichiers
de la base de données publique des médicaments (https://base-donnees-publique.medicaments.gouv.fr).

Usage :
    python -I outils/preparer_bdpm.py <dossier des fichiers téléchargés> <date CIS> <date CIP> <date COMPO>

Les trois fichiers attendus dans le dossier : CIS_bdpm.txt, CIS_CIP_bdpm.txt, CIS_COMPO_bdpm.txt, tels
que téléchargés (page « Téléchargement » du site). Les dates sont celles que la page indique pour chaque
fichier (« Date de mise à jour »), au format JJ/MM/AAAA.

Les conditions de réutilisation demandent de ne pas altérer les données et d'en citer la source et la
date : on choisit des colonnes et on écarte des lignes, mais chaque valeur gardée est recopiée telle
quelle. Toute mise en forme (nom, forme, quantité) se fait dans l'application, à l'affichage.

Lignes gardées : spécialités dont l'autorisation est active et qui sont commercialisées, hors
homéopathie (des milliers de dilutions qui noieraient les suggestions) ; leurs présentations actives
encore commercialisées.

Format produit, UTF-8, une ligne par enregistrement, champs séparés par une tabulation :
    #source <nom de la base> <adresse>
    #maj <fichier> <date>
    S <cis> <dénomination> <forme pharmaceutique> <voies> <substances>
    P <cis> <cip13> <libellé de la présentation>
où <substances> est une liste « nom␟dosage » séparée par ␞ (caractères 0x1F et 0x1E, absents des
données). Pour une même substance, la fraction thérapeutique (FT), quand elle existe, remplace la
substance active (SA) : c'est elle que la boîte affiche (« 500 mg de paracétamol »).
"""
import gzip
import os
import sys

SOURCE = "Base de données publique des médicaments"
ADRESSE = "https://base-donnees-publique.medicaments.gouv.fr"
US = "\x1f"
RS = "\x1e"


def lignes(chemin, encodage):
    with open(chemin, encoding=encodage, newline="") as f:
        for ligne in f:
            ligne = ligne.rstrip("\r\n")
            if ligne:
                yield ligne.split("\t")


def propre(v):
    # Seuls les blancs de bord et les séparateurs internes sont touchés : la valeur reste la même.
    return " ".join(v.replace(US, " ").replace(RS, " ").split())


def main(dossier, date_cis, date_cip, date_compo):
    specialites = {}
    for c in lignes(os.path.join(dossier, "CIS_bdpm.txt"), "latin-1"):
        cis, denomination, forme, voies, statut, procedure, etat = c[:7]
        if statut.strip() != "Autorisation active" or etat.strip() != "Commercialisée":
            continue
        if "homéo" in procedure:
            continue
        specialites[cis] = (propre(denomination), propre(forme), propre(voies))

    # Par spécialité et numéro de liaison : la fraction thérapeutique l'emporte sur la substance active.
    compo = {}
    for c in lignes(os.path.join(dossier, "CIS_COMPO_bdpm.txt"), "latin-1"):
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
    # Une homéopathie peut passer par une procédure ordinaire : on la reconnaît alors à ses souches.
    for cis, liste in list(substances.items()):
        if all("HOMÉOPATHIQUE" in s.upper() for s in liste):
            del specialites[cis], substances[cis]

    presentations = []
    for c in lignes(os.path.join(dossier, "CIS_CIP_bdpm.txt"), "utf-8"):
        cis, _cip7, libelle, statut, etat, _date, cip13 = c[:7]
        if cis not in specialites:
            continue
        if statut.strip() != "Présentation active" or "arrêt" in etat.lower():
            continue
        presentations.append((cis, cip13.strip(), propre(libelle)))

    sortie = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "bdpm.tsv.gz")
    os.makedirs(os.path.dirname(sortie), exist_ok=True)
    # mtime fixé : le même jeu de fichiers donne le même octet près, et git ne voit pas de faux changement.
    with open(sortie, "wb") as brut, gzip.GzipFile(fileobj=brut, mode="wb", mtime=0) as gz:
        def ecrire(*champs):
            gz.write(("\t".join(champs) + "\n").encode("utf-8"))
        ecrire("#source", SOURCE, ADRESSE)
        ecrire("#maj", "CIS_bdpm.txt", date_cis)
        ecrire("#maj", "CIS_CIP_bdpm.txt", date_cip)
        ecrire("#maj", "CIS_COMPO_bdpm.txt", date_compo)
        for cis in sorted(specialites):
            d, f, v = specialites[cis]
            ecrire("S", cis, d, f, v, RS.join(substances.get(cis, [])))
        for cis, cip13, libelle in sorted(presentations):
            ecrire("P", cis, cip13, libelle)
    print(f"{len(specialites)} spécialités, {len(presentations)} présentations -> {os.path.normpath(sortie)} "
          f"({os.path.getsize(sortie) // 1024} Ko)")


if __name__ == "__main__":
    if len(sys.argv) != 5:
        sys.exit(__doc__)
    main(*sys.argv[1:])
