"""
Tire le logo du Pilulier (la gélule dans ses repères de coupe) du dessin de l'application, pour le site :
la même marque partout, sans la redessiner.

Usage :
    python -I outils/logo_svg.py

Écrit dans site/statique/ :
    logo.svg        la marque seule, au trait de la couleur du texte (currentColor), pour la barre et le pied
    icone.svg       l'icône d'onglet : la marque, encre sur papier kaki, coins arrondis
    apple-touch-icon.png n'est pas produit : un PNG demande un moteur de rendu, et l'icône SVG suffit aux
    navigateurs récents.
"""
import os
import xml.etree.ElementTree as ET

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
SOURCE = os.path.join(RACINE, "app", "src", "main", "res", "drawable", "ic_launcher_foreground.xml")
SORTIE = os.path.join(RACINE, "site", "statique")
A = "{http://schemas.android.com/apk/res/android}"


def traits(noeud, encre):
    """Les chemins, groupes compris, en SVG. Le groupe extérieur (mise à l'échelle de l'icône) est sauté :
    il ne sert qu'à placer la marque dans la zone sûre d'Android."""
    out = []
    for e in noeud:
        if e.tag == "group":
            rot = e.get(A + "rotation")
            if rot:
                tr = f'rotate({rot} {e.get(A + "pivotX", "0")} {e.get(A + "pivotY", "0")})'
                out.append(f'<g transform="{tr}">' + "".join(traits(e, encre)) + "</g>")
            else:
                out.extend(traits(e, encre))
        elif e.tag == "path":
            alpha = e.get(A + "strokeAlpha")
            out.append(
                f'<path d="{e.get(A + "pathData")}" stroke="{encre}" stroke-width="{e.get(A + "strokeWidth", "1")}"'
                + (f' stroke-opacity="{alpha}"' if alpha else "") + "/>")
    return out


def main():
    racine = ET.parse(SOURCE).getroot()
    commun = 'fill="none" stroke-linecap="round" stroke-linejoin="round"'
    marque = "".join(traits(racine, "currentColor"))
    logo = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="4 4 92 92" {commun} role="img" aria-label="Pilulier">'
            f"{marque}</svg>\n")
    encre = "".join(traits(racine, "#1e1c14"))
    icone = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="-8 -8 116 116" {commun}>'
             f'<rect x="-8" y="-8" width="116" height="116" rx="24" fill="#cdc499" stroke="none"/>{encre}</svg>\n')
    for nom, texte in (("logo.svg", logo), ("icone.svg", icone)):
        open(os.path.join(SORTIE, nom), "w", encoding="utf-8", newline="\n").write(texte)
    print(f"logo.svg et icone.svg -> {SORTIE}")


if __name__ == "__main__":
    main()
