package com.rachk02.pilulier.donnees

import com.rachk02.pilulier.domaine.Forme
import com.rachk02.pilulier.domaine.Horaire
import com.rachk02.pilulier.domaine.Repas
import java.time.LocalTime

/*
 * L'exemple, entièrement fictif (schema.js, EXEMPLE). Il n'est chargé que sur demande et ne décrit
 * personne : quatre médicaments courants, choisis pour montrer les cas de figure (deux prises par
 * jour, une cure qui se termine, des gouttes, un demi-comprimé à jeun).
 */
data class MedicamentExemple(
    val med: Medicament,
    val horaires: List<Horaire>,
    /** La cure se termine d'elle-même : fin = aujourd'hui + N jours. */
    val finApresJours: Long? = null,
)

private fun h(t: String, dose: Double) = Horaire(LocalTime.parse(t), dose)

private fun exemple(
    nom: String, dci: String, forme: Forme, dosage: String, couleur: Long, consignes: String,
    repas: Repas, notes: String, stock: Double, seuil: Double, prix: Double,
) = Medicament(
    profilId = 0, nom = nom, dci = dci, forme = forme, dosage = dosage, couleur = couleur,
    consignes = consignes, repas = repas, notes = notes, prescripteur = "Dr Martin",
    refOrdonnance = "Exemple", stock = stock, seuilAlerte = seuil, qteBoite = stock, prixBoite = prix,
)

val EXEMPLE_PROFIL = Profil(
    /* Un nom qui ne peut être celui de personne : un vrai « Jean Dupont » et un faux seraient
       impossibles à distinguer dans le sélecteur. */
    nom = "Exemple",
    relation = "Profil de démonstration",
    medecinNom = "Dr Martin", medecinTelephone = "00 00 00 00 00",
    pharmacieNom = "Pharmacie du Centre", pharmacieTelephone = "00 00 00 00 00",
    notes = "Profil d’exemple, à supprimer quand tu n’en as plus besoin.",
)

val EXEMPLE_MEDICAMENTS: List<MedicamentExemple> = listOf(
    MedicamentExemple(
        exemple("Paracétamol", "Paracétamol", Forme.COMPRIME, "500 mg", 0xFF2F5068,
            "1 comprimé matin et soir.", Repas.PEU_IMPORTE,
            "Exemple : un médicament pris deux fois par jour.", 20.0, 5.0, 500.0),
        listOf(h("08:00", 1.0), h("20:00", 1.0)),
    ),
    MedicamentExemple(
        exemple("Amoxicilline", "Amoxicilline", Forme.GELULE, "500 mg", 0xFF8A6218,
            "1 gélule 3 fois par jour, pendant 7 jours.", Repas.PEU_IMPORTE,
            "Exemple : une cure qui se termine toute seule à la date de fin.", 21.0, 6.0, 1200.0),
        listOf(h("08:00", 1.0), h("13:00", 1.0), h("20:00", 1.0)),
        /* Fin incluse : 7 jours pour 21 gélules à 3 par jour. L'ancien disait 7 et comptait 8. */
        finApresJours = 6,
    ),
    MedicamentExemple(
        exemple("Vitamine D", "Cholécalciférol", Forme.GOUTTES, "10 000 UI", 0xFF3D6630,
            "4 gouttes par jour au petit-déjeuner.", Repas.PENDANT,
            "Exemple : une forme qui se compte en gouttes.", 200.0, 30.0, 800.0),
        listOf(h("08:00", 4.0)),
    ),
    MedicamentExemple(
        exemple("Comprimé du soir", "", Forme.COMPRIME, "25 mg", 0xFF5D4A7A,
            "½ comprimé le soir, à jeun.", Repas.A_JEUN,
            "Exemple : un demi-comprimé, et une consigne de prise à jeun.", 30.0, 7.0, 900.0),
        listOf(h("21:00", 0.5)),
    ),
)
