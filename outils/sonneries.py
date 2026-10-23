"""
Fabrique les sonneries du Pilulier (app/src/main/res/raw/sonnerie_*.wav) à partir de leurs partitions,
reprises note pour note de l'ancien Pilulier (public/js/sound.js, RINGTONES) : mêmes notes, mêmes formes
d'onde, même attaque de 12 ms, même extinction exponentielle, même durée de boucle.

Usage :
    python -I outils/sonneries.py

L'ancien les jouait en direct (Web Audio). Ici elles sont rendues une fois en fichiers, parce que la
notification d'Android ne sait jouer qu'un fichier : c'est la seule façon que la même sonnerie passe
par la notification et par l'écran de rappel. Chaque fichier dure exactement une boucle et se reprend
sans couture : ce qui dépasse la fin d'un cycle est replié sur son début, comme le cycle suivant le
recouvrait dans l'ancien. Python seul, sans dépendance.
"""
import math
import os
import struct

TAUX = 22050  # Hz : assez pour la note la plus aiguë (sol 6, 1568 Hz) et ses premières harmoniques
SORTIE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "raw"))

N = dict(C4=261.63, D4=293.66, E4=329.63, F4=349.23, G4=392.00, A4=440.00, B4=493.88,
         C5=523.25, D5=587.33, E5=659.25, F5=698.46, G5=783.99, A5=880.00, B5=987.77,
         C6=1046.50, D6=1174.66, E6=1318.51, G6=1567.98)

# [fréquence, début (s), durée (s), volume (0,22 si absent)] : copie de sound.js.
SONNERIES = {
    "carillon": (3.2, "sine", [[N["E5"], 0, 1.1], [N["C5"], .42, 1.2], [N["G5"], .84, 1.6], [N["C6"], 1.26, 2.0]]),
    "goutte": (2.4, "triangle", [[N["A5"], 0, .34], [N["E5"], .22, .34], [N["A4"], .44, .5], [N["E5"], 1.2, .34],
                                 [N["A5"], 1.42, .6]]),
    "kora": (3.6, "triangle", [[N["D5"], 0, .6], [N["F5"], .2, .6], [N["A5"], .4, .7], [N["C6"], .6, .9], [N["A5"], 1.1, .7],
                               [N["F5"], 1.4, .8], [N["D5"], 1.8, 1.2], [N["A4"], 2.2, 1.4]]),
    "douce": (5.0, "sine", [[N["C4"], 0, 2.6, .16], [N["G4"], .3, 2.6, .14], [N["E5"], .6, 2.8, .10], [N["C5"], 2.6, 2.4, .12]]),
    "reveil": (2.0, "square", [[N["A5"], 0, .13, .30], [N["A5"], .2, .13, .30], [N["A5"], .4, .13, .30],
                               [N["E5"], .7, .13, .30], [N["E5"], .9, .13, .30], [N["E5"], 1.1, .2, .30]]),
    "urgence": (1.8, "sawtooth", [[N["C5"], 0, .42, .22], [N["G5"], .4, .42, .22], [N["C6"], .8, .5, .24],
                                  [N["G5"], 1.25, .3, .18]]),
}

TABLE = 4096


def periode(forme, frequence):
    """Une période de l'onde, à bande limitée comme les oscillateurs de Web Audio : on n'additionne que les
    harmoniques sous la moitié du taux d'échantillonnage, sans quoi l'onde carrée crisserait."""
    if forme == "sine":
        return [math.sin(2 * math.pi * i / TABLE) for i in range(TABLE)]
    harmoniques = int((TAUX / 2) // frequence)
    t = [0.0] * TABLE
    for n in range(1, harmoniques + 1):
        if forme == "square" and n % 2 == 1:
            a = 4 / (math.pi * n)
        elif forme == "triangle" and n % 2 == 1:
            a = 8 / (math.pi ** 2 * n * n) * (-1) ** ((n - 1) // 2)
        elif forme == "sawtooth":
            a = 2 / (math.pi * n) * (-1) ** (n + 1)
        else:
            continue
        for i in range(TABLE):
            t[i] += a * math.sin(2 * math.pi * n * i / TABLE)
    return t


def rendre(boucle, forme, notes):
    longueur = int(round(boucle * TAUX))
    son = [0.0] * longueur
    for note in notes:
        frequence, debut, duree = note[0], note[1], note[2]
        volume = note[3] if len(note) > 3 else 0.22
        onde = periode(forme, frequence)
        attaque = 0.012
        i0 = int(round(debut * TAUX))
        n = int(duree * TAUX)
        for k in range(n):
            t = k / TAUX
            # Les rampes exponentielles de l'ancien : de 0,0001 au volume en 12 ms, puis jusqu'à 0,0001.
            if t < attaque:
                g = 0.0001 * (max(0.001, volume) / 0.0001) ** (t / attaque)
            else:
                g = max(0.001, volume) * (0.0001 / max(0.001, volume)) ** ((t - attaque) / max(1e-6, duree - attaque))
            phase = (frequence * t * TABLE) % TABLE
            son[(i0 + k) % longueur] += g * onde[int(phase)]
    # Le maître de l'ancien (0,8), puis à la pleine échelle : une alarme doit s'entendre, le volume des
    # alarmes du téléphone règle le reste.
    crete = max(abs(x) for x in son) or 1
    return [x / crete * 0.89 for x in son]


def ecrire_wav(chemin, son):
    donnees = b"".join(struct.pack("<h", int(max(-1, min(1, x)) * 32767)) for x in son)
    with open(chemin, "wb") as f:
        f.write(b"RIFF" + struct.pack("<I", 36 + len(donnees)) + b"WAVE")
        f.write(b"fmt " + struct.pack("<IHHIIHH", 16, 1, 1, TAUX, TAUX * 2, 2, 16))
        f.write(b"data" + struct.pack("<I", len(donnees)) + donnees)


def main():
    os.makedirs(SORTIE, exist_ok=True)
    for nom, (boucle, forme, notes) in SONNERIES.items():
        chemin = os.path.join(SORTIE, f"sonnerie_{nom}.wav")
        ecrire_wav(chemin, rendre(boucle, forme, notes))
        print(f"{os.path.basename(chemin)} : {boucle} s, {os.path.getsize(chemin) // 1024} Ko")


if __name__ == "__main__":
    main()
