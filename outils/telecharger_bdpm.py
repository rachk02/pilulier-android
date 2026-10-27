"""
Télécharge les fichiers de la base de données publique des médicaments dans un dossier hors du dépôt,
et note dans dates.txt la date de mise à jour que la page « Téléchargement » affiche pour chacun.

Usage :
    python -I outils/telecharger_bdpm.py <dossier>

Puis :
    python -I outils/preparer_bdpm.py <dossier>

Le fichier des informations importantes est produit à la demande par le site : sa date est celle du
téléchargement.
"""
import datetime
import html
import os
import re
import sys
import urllib.request

SITE = "https://base-donnees-publique.medicaments.gouv.fr"
FICHIERS = [
    "CIS_bdpm.txt", "CIS_CIP_bdpm.txt", "CIS_COMPO_bdpm.txt", "CIS_GENER_bdpm.txt", "CIS_CPD_bdpm.txt",
    "CIS_HAS_SMR_bdpm.txt", "HAS_LiensPageCT_bdpm.txt", "CIS_CIP_Dispo_Spec.txt", "CIS_MITM.txt",
]
INFOS = "CIS_InfoImportantes.txt"


def lire(adresse):
    with urllib.request.urlopen(adresse, timeout=120) as r:
        return r.read()


def main(dossier):
    os.makedirs(dossier, exist_ok=True)
    page = lire(SITE + "/telechargement").decode("utf-8", "replace")
    dates = {}
    # Le lien de chaque fichier porte, dans son texte, « (Date de mise à jour : JJ/MM/AAAA, N Ko) ».
    for m in re.finditer(r"href=\"/download/file/([^\"]+)\"(?:(?!</a>).)*?Date de mise [àa] jour : (\d\d/\d\d/\d{4})",
                         html.unescape(page), re.S):
        dates.setdefault(m.group(1), m.group(2))
    manquants = [f for f in FICHIERS if f not in dates]
    if manquants:
        sys.exit("Date introuvable dans la page pour : " + ", ".join(manquants))
    for f in FICHIERS:
        with open(os.path.join(dossier, f), "wb") as sortie:
            sortie.write(lire(SITE + "/download/file/" + f))
    with open(os.path.join(dossier, INFOS), "wb") as sortie:
        sortie.write(lire(SITE + "/download/" + INFOS))
    dates[INFOS] = datetime.date.today().strftime("%d/%m/%Y")
    with open(os.path.join(dossier, "dates.txt"), "w", encoding="utf-8", newline="\n") as sortie:
        for f in FICHIERS + [INFOS]:
            sortie.write(f"{f}\t{dates[f]}\n")
            print(f, dates[f])


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
