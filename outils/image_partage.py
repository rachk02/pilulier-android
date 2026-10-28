"""
Fabrique l'image de partage du site (site/statique/partage.png, 1200 x 630 px) : celle qu'affichent
WhatsApp, Facebook, LinkedIn ou X quand on partage un lien du Pilulier. Le logo, le titre de l'accueil et
une vraie capture de l'application, mis en page en HTML puis photographiés par Chrome sans fenêtre.

Usage :
    python -I outils/image_partage.py [chemin de chrome.exe]

Chrome tourne avec un profil temporaire à lui : il ne touche pas au Chrome ouvert de l'utilisateur.
"""
import os
import pathlib
import subprocess
import sys
import tempfile

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
STATIQUE = os.path.join(RACINE, "site", "statique")
SORTIE = os.path.join(STATIQUE, "partage.png")
CHROMES = [r"C:\Program Files\Google\Chrome\Application\chrome.exe",
           r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"]

LOGO = open(os.path.join(STATIQUE, "logo.svg"), encoding="utf-8").read().strip()
CAPTURE = pathlib.Path(STATIQUE, "captures", "rappel-clair.png").as_uri()

# Les couleurs et les textes sont ceux du site : papier kaki, encre, accent rouille ; le titre de l'accueil.
PAGE = f"""<!doctype html><html lang="fr"><head><meta charset="utf-8"><style>
html, body {{ margin: 0; width: 1200px; height: 630px; overflow: hidden; }}
body {{ background: #f4f0e2; color: #1e1c14; font-family: system-ui, "Segoe UI", Roboto, Arial, sans-serif;
  display: flex; align-items: center; }}
.texte {{ padding: 0 0 0 80px; width: 720px; }}
.marque {{ display: flex; align-items: center; gap: 22px; margin-bottom: 44px; }}
.tuile {{ display: grid; place-items: center; width: 96px; height: 96px; border-radius: 24px; background: #cdc499;
  box-shadow: inset 0 0 0 1px rgba(30,28,20,.12); }}
.tuile svg {{ width: 72%; height: 72%; }}
.nom {{ font-size: 44px; font-weight: 700; letter-spacing: -.01em; }}
h1 {{ font-size: 62px; line-height: 1.06; letter-spacing: -.025em; margin: 0 0 32px; font-weight: 700; }}
h1 em {{ font-style: normal; color: #8f3122; }}
p {{ margin: 0; font: 600 22px/1.4 ui-monospace, "Cascadia Mono", Consolas, monospace; letter-spacing: .04em;
  text-transform: uppercase; color: #4a4532; }}
.telephone {{ margin-left: auto; margin-right: 90px; align-self: flex-start; margin-top: 70px; width: 300px;
  border: 10px solid #1e1c14; border-bottom: 0; border-radius: 40px 40px 0 0; overflow: hidden; }}
.telephone img {{ display: block; width: 100%; }}
</style></head><body>
<div class="texte">
<div class="marque"><span class="tuile">{LOGO}</span><span class="nom">Pilulier</span></div>
<h1>Le bon médicament, à la bonne heure, <em>pour chaque personne.</em></h1>
<p>Application Android · gratuite</p>
</div>
<div class="telephone"><img src="{CAPTURE}" alt=""></div>
</body></html>
"""


def main(args):
    chrome = args[0] if args else next((c for c in CHROMES if os.path.isfile(c)), None)
    assert chrome, "Chrome ou Edge introuvable : donner son chemin en argument"
    with tempfile.TemporaryDirectory() as dossier:
        page = os.path.join(dossier, "partage.html")
        open(page, "w", encoding="utf-8").write(PAGE)
        subprocess.run([chrome, "--headless=new", f"--user-data-dir={os.path.join(dossier, 'profil')}",
                        "--hide-scrollbars", "--force-device-scale-factor=1", "--window-size=1200,630",
                        "--allow-file-access-from-files", f"--screenshot={SORTIE}", pathlib.Path(page).as_uri()],
                       check=True, capture_output=True, timeout=60)
    print(f"{SORTIE} ({os.path.getsize(SORTIE) // 1024} Ko)")


if __name__ == "__main__":
    main(sys.argv[1:])
