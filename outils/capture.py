"""
Prépare une capture d'écran du téléphone pour le site : retire la barre d'état (heure, icônes des
notifications de l'appareil d'essai) et réduit l'image de moitié. Python seul, sans dépendance.

Usage :
    python -I outils/capture.py <capture.png> <sortie.png> [hauteur de la barre en pixels, 80 par défaut]

Les captures viennent de « adb exec-out screencap -p » : PNG 8 bits, RGB ou RGBA, non entrelacé.
"""
import struct
import sys
import zlib


def lire_png(chemin):
    with open(chemin, "rb") as f:
        donnees = f.read()
    assert donnees[:8] == b"\x89PNG\r\n\x1a\n", "pas un PNG"
    pos, idat, entete = 8, b"", None
    while pos < len(donnees):
        longueur, genre = struct.unpack(">I4s", donnees[pos:pos + 8])
        corps = donnees[pos + 8:pos + 8 + longueur]
        if genre == b"IHDR":
            entete = struct.unpack(">IIBBBBB", corps)
        elif genre == b"IDAT":
            idat += corps
        pos += 12 + longueur
    largeur, hauteur, profondeur, couleur, _, _, entrelace = entete
    assert profondeur == 8 and couleur in (2, 6) and entrelace == 0, "format de capture inattendu"
    octets = 4 if couleur == 6 else 3
    brut = zlib.decompress(idat)
    pas = largeur * octets
    lignes, precedente, i = [], bytearray(pas), 0
    for _ in range(hauteur):
        filtre = brut[i]; ligne = bytearray(brut[i + 1:i + 1 + pas]); i += 1 + pas
        for x in range(pas):
            a = ligne[x - octets] if x >= octets else 0
            b = precedente[x]
            c = precedente[x - octets] if x >= octets else 0
            if filtre == 1: ligne[x] = (ligne[x] + a) & 255
            elif filtre == 2: ligne[x] = (ligne[x] + b) & 255
            elif filtre == 3: ligne[x] = (ligne[x] + (a + b) // 2) & 255
            elif filtre == 4:
                p = a + b - c; pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                ligne[x] = (ligne[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        lignes.append(ligne); precedente = ligne
    return largeur, hauteur, octets, lignes


def ecrire_png(chemin, largeur, hauteur, lignes):
    def bloc(genre, corps):
        return struct.pack(">I", len(corps)) + genre + corps + struct.pack(">I", zlib.crc32(genre + corps) & 0xFFFFFFFF)
    brut = b"".join(b"\x00" + bytes(l) for l in lignes)
    with open(chemin, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n")
        f.write(bloc(b"IHDR", struct.pack(">IIBBBBB", largeur, hauteur, 8, 2, 0, 0, 0)))
        f.write(bloc(b"IDAT", zlib.compress(brut, 9)))
        f.write(bloc(b"IEND", b""))


def main(entree, sortie, barre=80):
    largeur, hauteur, octets, lignes = lire_png(entree)
    lignes = lignes[barre:]
    hauteur -= barre
    # Moitié de la taille : moyenne de chaque carré de 2 x 2 pixels, sans la transparence.
    l2, h2 = largeur // 2, hauteur // 2
    out = []
    for y in range(h2):
        a, b = lignes[2 * y], lignes[2 * y + 1]
        ligne = bytearray(l2 * 3)
        for x in range(l2):
            for k in range(3):
                i, j = 2 * x * octets + k, (2 * x + 1) * octets + k
                ligne[3 * x + k] = (a[i] + a[j] + b[i] + b[j] + 2) // 4
        out.append(ligne)
    ecrire_png(sortie, l2, h2, out)
    print(f"{sortie} : {l2} x {h2}")


if __name__ == "__main__":
    if len(sys.argv) not in (3, 4):
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) == 4 else 80)
