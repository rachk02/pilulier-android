"""
Prévient les moteurs qui suivent IndexNow (Bing, et par lui DuckDuckGo, Ecosia, Yandex, Seznam...) que les
pages du site ont changé, au lieu d'attendre leur passage. À lancer après chaque mise en ligne du site.

Usage :
    python -I outils/indexnow.py            # toutes les pages du plan du site construit (site/public/sitemap.xml)
    python -I outils/indexnow.py rappels    # seulement les pages nommées

La clé n'est pas un secret : elle est publiée sur le site (site/statique/<clé>.txt) pour prouver que
l'envoi vient du propriétaire. Changer de clé, c'est remplacer ce fichier et la constante ci-dessous.
"""
import json
import os
import re
import sys
import urllib.error
import urllib.request

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
PLAN = os.path.join(RACINE, "site", "public", "sitemap.xml")
SITE = "https://pilulier-inky.vercel.app"
CLE = "48b47133f4031dd2461024ff67d53f83"


def main(args):
    # Les accents s'affichent justes dans le terminal de Windows comme ailleurs.
    sys.stdout.reconfigure(encoding="utf-8")
    if args:
        adresses = [f"{SITE}/{'' if n in ('', 'index') else n}" for n in args]
    else:
        adresses = re.findall(r"<loc>([^<]+)</loc>", open(PLAN, encoding="utf-8").read())
    corps = {"host": SITE.split("//")[1], "key": CLE, "keyLocation": f"{SITE}/{CLE}.txt", "urlList": adresses}
    requete = urllib.request.Request("https://api.indexnow.org/indexnow", data=json.dumps(corps).encode("utf-8"),
                                     headers={"Content-Type": "application/json; charset=utf-8"}, method="POST")
    try:
        with urllib.request.urlopen(requete, timeout=30) as reponse:
            print(f"{len(adresses)} adresses envoyées : {reponse.status} (200 ou 202 : reçues)")
    except urllib.error.HTTPError as e:
        # 403 : clé introuvable sur le site (mettre le site en ligne d'abord) ; 422 : adresse hors du site.
        print(f"refus {e.code} : {e.read().decode('utf-8', 'replace')[:300]}")
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
