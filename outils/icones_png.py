"""
Fabrique les icônes en image du site, que certains navigateurs et l'écran d'accueil des téléphones
demandent au lieu du SVG : favicon.ico (16, 32, 48 px), apple-touch-icon.png (180 px), icone-192.png et
icone-512.png. Python seul, sans bibliothèque d'image.

Usage :
    python -I outils/icones_png.py

Les dessins sont ceux de l'application, sans retouche :
    la gélule de l'icône des notifications (ic_notification.xml), à toutes les tailles : onglet du
    navigateur comme écran d'accueil.
Encre sur papier kaki, coins arrondis, comme l'icône du téléphone : lisible sur un onglet clair ou sombre.
Les tracés n'ont que des segments (commandes M et L) : chaque trait est peint segment par segment, avec
un bord adouci par la distance au segment.
"""
import math
import os
import re
import struct
import zlib
import xml.etree.ElementTree as ET

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
DESSINS = os.path.join(RACINE, "app", "src", "main", "res", "drawable")
SORTIE = os.path.join(RACINE, "site", "statique")
A = "{http://schemas.android.com/apk/res/android}"
KAKI = (0xCD, 0xC4, 0x99)
ENCRE = (0x1E, 0x1C, 0x14)


def traits(fichier):
    """Les traits du dessin : (points, épaisseur, opacité), dans le repère du dessin, rotations appliquées."""
    out = []

    def parcourir(noeud, rot):
        for e in noeud:
            if e.tag == "group":
                r = rot
                if e.get(A + "rotation"):
                    r = rot + [(math.radians(float(e.get(A + "rotation"))), float(e.get(A + "pivotX", "0")),
                                float(e.get(A + "pivotY", "0")))]
                parcourir(e, r)
            elif e.tag == "path":
                pts = []
                for x, y in re.findall(r"[ML]\s*(-?[\d.]+)[ ,](-?[\d.]+)", e.get(A + "pathData")):
                    x, y = float(x), float(y)
                    for a, px, py in reversed(rot):
                        dx, dy = x - px, y - py
                        x, y = px + dx * math.cos(a) - dy * math.sin(a), py + dx * math.sin(a) + dy * math.cos(a)
                    pts.append((x, y))
                out.append((pts, float(e.get(A + "strokeWidth", "1")), float(e.get(A + "strokeAlpha", "1"))))

    parcourir(ET.parse(os.path.join(DESSINS, fichier)).getroot(), [])
    return out


def peindre(taille, dessin, cadre, marge_trait=1.0, papier=True):
    """Une image carrée : le papier kaki aux coins arrondis, puis les traits à l'encre. Sans [papier],
    la gélule seule sur fond transparent, comme l'icône des notifications.
    [cadre] : (x0, y0, côté) de la zone du dessin à faire tenir dans l'image."""
    x0, y0, cote = cadre
    k = taille / cote
    rouge = [[0.0] * taille for _ in range(taille)]  # couverture d'encre, 0 à 1
    for pts, w, op in dessin:
        rayon = max(0.6, w * k * marge_trait / 2)
        couverture = {}
        for (ax, ay), (bx, by) in zip(pts, pts[1:]):
            ax, ay, bx, by = (ax - x0) * k, (ay - y0) * k, (bx - x0) * k, (by - y0) * k
            for py in range(max(0, int(min(ay, by) - rayon - 1)), min(taille, int(max(ay, by) + rayon + 2))):
                for px in range(max(0, int(min(ax, bx) - rayon - 1)), min(taille, int(max(ax, bx) + rayon + 2))):
                    cx, cy = px + .5, py + .5
                    vx, vy = bx - ax, by - ay
                    t = 0.0 if vx == vy == 0 else max(0.0, min(1.0, ((cx - ax) * vx + (cy - ay) * vy) / (vx * vx + vy * vy)))
                    d = math.hypot(cx - (ax + t * vx), cy - (ay + t * vy))
                    c = max(0.0, min(1.0, rayon - d + .5))
                    if c > couverture.get((px, py), 0):
                        couverture[(px, py)] = c
        for (px, py), c in couverture.items():
            a = c * op
            rouge[py][px] = rouge[py][px] + a * (1 - rouge[py][px])
    # Le papier : un carré aux coins arrondis (22 % du côté), bord adouci.
    r = taille * .22
    lignes = []
    for py in range(taille):
        ligne = bytearray()
        for px in range(taille):
            cx, cy = px + .5, py + .5
            qx = max(r - cx, 0, cx - (taille - r)); qy = max(r - cy, 0, cy - (taille - r))
            fond = max(0.0, min(1.0, r - math.hypot(qx, qy) + .5)) if qx and qy else 1.0
            e = rouge[py][px]
            if papier:
                couleur = [round(KAKI[i] * (1 - e) + ENCRE[i] * e) for i in range(3)]
                ligne += bytes(couleur) + bytes([round(255 * fond)])
            else:
                ligne += bytes(ENCRE) + bytes([round(255 * e)])
        lignes.append(ligne)
    return lignes


def png(lignes):
    taille = len(lignes)
    def bloc(genre, corps):
        return struct.pack(">I", len(corps)) + genre + corps + struct.pack(">I", zlib.crc32(genre + corps) & 0xFFFFFFFF)
    brut = b"".join(b"\x00" + bytes(l) for l in lignes)
    return (b"\x89PNG\r\n\x1a\n" + bloc(b"IHDR", struct.pack(">IIBBBBB", taille, taille, 8, 6, 0, 0, 0))
            + bloc(b"IDAT", zlib.compress(brut, 9)) + bloc(b"IEND", b""))


def ico(images):
    """Un .ico qui contient des PNG (accepté par tous les navigateurs actuels)."""
    tete = struct.pack("<HHH", 0, 1, len(images))
    entrees, corps, decalage = b"", b"", 6 + 16 * len(images)
    for taille, donnees in images:
        entrees += struct.pack("<BBBBHHII", taille % 256, taille % 256, 0, 0, 1, 32, len(donnees), decalage)
        corps += donnees
        decalage += len(donnees)
    return tete + entrees + corps


def main():
    gelule = traits("ic_notification.xml")
    # La gélule tient dans le carré 14..86 ; un peu de marge autour pour les petites tailles.
    cadre_gelule = (8, 8, 84)
    # L'onglet : la gélule seule, sans fond, comme l'icône des notifications du téléphone.
    images = [(t, png(peindre(t, gelule, cadre_gelule, marge_trait=1.0 if t >= 32 else 1.25, papier=False))) for t in (16, 32, 48)]
    open(os.path.join(SORTIE, "favicon.ico"), "wb").write(ico(images))
    # Toutes les tailles portent la même gélule : un navigateur qui choisit la plus grande ne doit pas
    # montrer autre chose que l'icône des notifications.
    for nom, t in (("apple-touch-icon.png", 180), ("icone-192.png", 192), ("icone-512.png", 512)):
        open(os.path.join(SORTIE, nom), "wb").write(png(peindre(t, gelule, (2, 2, 96))))
    for nom in ("favicon.ico", "apple-touch-icon.png", "icone-192.png", "icone-512.png"):
        print(f"{nom} : {os.path.getsize(os.path.join(SORTIE, nom)) // 1024} Ko")


if __name__ == "__main__":
    main()
