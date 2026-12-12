"""Copies WebP des captures du site (site/statique/captures/*.png -> .webp), plus légères que le PNG.

Le site sert le WebP aux navigateurs qui le lisent et garde le PNG pour les autres (construire_site.py,
fonction en_webp). À relancer quand une capture change. Demande Pillow (py -3.13 outils/webp.py).
"""
from pathlib import Path

from PIL import Image

DOSSIER = Path(__file__).resolve().parent.parent / "site" / "statique" / "captures"

avant = apres = 0
for png in sorted(DOSSIER.glob("*.png")):
    webp = png.with_suffix(".webp")
    Image.open(png).save(webp, "WEBP", quality=86, method=6)
    avant += png.stat().st_size
    apres += webp.stat().st_size
print(f"{len(list(DOSSIER.glob('*.webp')))} captures : PNG {avant // 1024} Ko, WebP {apres // 1024} Ko")
