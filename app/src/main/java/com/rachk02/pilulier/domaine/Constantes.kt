package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Mesure

/*
 * Les constantes : seuils d'alerte propres à chaque personne, glycémie en g/L ou en mmol/L, IMC.
 *
 * Un seuil est fixé par l'utilisateur, avec son médecin : l'application ne décide pas qu'une valeur est
 * mauvaise. Elle propose des repères usuels chez l'adulte, d'une tape, et dit qu'ils sont à adapter ;
 * une fois un seuil posé, elle signale ce qui en sort, sans rien conclure.
 */

/** Les bornes d'une constante. Pour la tension, [bas]/[haut] portent sur la haute (systolique), [bas2]/[haut2] sur la basse. */
data class Seuil(val bas: Double? = null, val haut: Double? = null, val bas2: Double? = null, val haut2: Double? = null) {
    val vide: Boolean get() = bas == null && haut == null && bas2 == null && haut2 == null

    fun encoder(): String = listOf(bas, haut, bas2, haut2).joinToString(";") { it?.toString().orEmpty() }

    companion object {
        fun decoder(texte: String?): Seuil? {
            val p = texte?.split(';') ?: return null
            fun v(i: Int) = p.getOrNull(i)?.toDoubleOrNull()
            return Seuil(v(0), v(1), v(2), v(3)).takeIf { !it.vide }
        }
    }
}

/** La clé de réglage d'un seuil : « seuil.<profil>.<constante> ». */
fun cleSeuil(profilId: Long, type: TypeMesure) = "seuil.$profilId.${type.name}"

/** Les seuils de chaque profil, lus parmi tous les réglages. */
fun seuilsDepuis(reglages: Map<String, String>): Map<Long, Map<TypeMesure, Seuil>> =
    reglages.mapNotNull { (cle, valeur) ->
        val p = cle.split('.')
        if (p.size != 3 || p[0] != "seuil") return@mapNotNull null
        val profil = p[1].toLongOrNull() ?: return@mapNotNull null
        val type = TypeMesure.entries.firstOrNull { it.name == p[2] } ?: return@mapNotNull null
        Seuil.decoder(valeur)?.let { Triple(profil, type, it) }
    }.groupBy({ it.first }, { it.second to it.third }).mapValues { (_, l) -> l.toMap() }

/*
 * Des repères usuels chez l'adulte au repos, proposés d'une tape et jamais appliqués d'office. Ils ne
 * conviennent pas à tous (un enfant, une maladie chronique, un traitement) : l'écran le dit.
 */
val REPERES_ADULTE: Map<TypeMesure, Seuil> = mapOf(
    TypeMesure.TENSION to Seuil(bas = 90.0, haut = 140.0, bas2 = 60.0, haut2 = 90.0),
    TypeMesure.POULS to Seuil(bas = 50.0, haut = 100.0),
    TypeMesure.SATURATION to Seuil(bas = 94.0),
    TypeMesure.TEMPERATURE to Seuil(bas = 36.0, haut = 38.0),
    TypeMesure.RESPIRATION to Seuil(bas = 12.0, haut = 20.0),
    TypeMesure.GLYCEMIE to Seuil(bas = 0.7, haut = 1.8),
    TypeMesure.DOULEUR to Seuil(haut = 3.0),
)

/** Le sens d'un dépassement, et la borne franchie (dans l'unité de la constante). */
enum class Sens { TROP_BAS, TROP_HAUT }
data class Depassement(val sens: Sens, val borne: Double, val secondaire: Boolean = false)

/** Ce qui sort des seuils dans un relevé ; vide s'il n'y a pas de seuil ou si tout y est. */
fun depassements(m: Mesure, s: Seuil?): List<Depassement> {
    s ?: return emptyList()
    val r = mutableListOf<Depassement>()
    s.bas?.let { if (m.v1 < it) r += Depassement(Sens.TROP_BAS, it) }
    s.haut?.let { if (m.v1 > it) r += Depassement(Sens.TROP_HAUT, it) }
    if (m.type == TypeMesure.TENSION) m.v2?.let { v2 ->
        s.bas2?.let { if (v2 < it) r += Depassement(Sens.TROP_BAS, it, secondaire = true) }
        s.haut2?.let { if (v2 > it) r += Depassement(Sens.TROP_HAUT, it, secondaire = true) }
    }
    return r
}

/* ---------------------------------------------------------- GLYCÉMIE */

/** 1 g/L de glucose vaut 5,55 mmol/L (masse molaire 180,16 g/mol). */
const val MMOL_PAR_G_L = 5.551

/** Une valeur de constante dans l'unité d'affichage choisie ; seule la glycémie change. */
fun versAffichage(type: TypeMesure, v: Double, mmol: Boolean): Double =
    if (type == TypeMesure.GLYCEMIE && mmol) v * MMOL_PAR_G_L else v

fun depuisAffichage(type: TypeMesure, v: Double, mmol: Boolean): Double =
    if (type == TypeMesure.GLYCEMIE && mmol) v / MMOL_PAR_G_L else v

fun uniteAffichee(type: TypeMesure, mmol: Boolean): String = if (type == TypeMesure.GLYCEMIE && mmol) "mmol/L" else type.unite

fun decimalesAffichees(type: TypeMesure, mmol: Boolean): Int = if (type == TypeMesure.GLYCEMIE && mmol) 1 else type.decimales

/** Une valeur seule, dans l'unité d'affichage, sans son unité : « 6,1 », « 1,1 ». */
fun nombreAffiche(type: TypeMesure, v: Double, mmol: Boolean): String =
    nombreMesure(versAffichage(type, v, mmol), decimalesAffichees(type, mmol))

/* ---------------------------------------------------------- IMC */

/** L'indice de masse corporelle, ou nul sans taille ou poids plausibles. */
fun imc(poidsKg: Double?, tailleCm: Double?): Double? {
    if (poidsKg == null || tailleCm == null || tailleCm < 40 || poidsKg <= 0) return null
    val m = tailleCm / 100
    return poidsKg / (m * m)
}

/** La classe de l'OMS chez l'adulte ; elle ne vaut ni pour l'enfant, ni pour la femme enceinte. */
enum class Corpulence { MAIGREUR, NORMALE, SURPOIDS, OBESITE }

fun corpulence(imc: Double): Corpulence = when {
    imc < 18.5 -> Corpulence.MAIGREUR
    imc < 25 -> Corpulence.NORMALE
    imc < 30 -> Corpulence.SURPOIDS
    else -> Corpulence.OBESITE
}

/* ---------------------------------------------------------- EXPORT */

/**
 * Les relevés en tableau (CSV, point-virgule, comme l'attend un tableur réglé en français) : une ligne
 * par relevé, du plus ancien au plus récent, valeurs avec la virgule décimale. La tension occupe trois
 * colonnes (haute, basse, pouls) ; les autres constantes n'en remplissent qu'une.
 */
fun tableauConstantes(nom: String, mesures: List<Mesure>, libelle: (TypeMesure) -> String, mmol: Boolean,
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
    fun champ(t: String) = if (t.any { it == ';' || it == '"' || it == '\n' }) "\"" + t.replace("\"", "\"\"") + "\"" else t
    val l = mutableListOf("Personne;Date;Heure;Constante;Valeur;Valeur 2;Pouls;Unité;Note")
    for (m in mesures.sortedBy { it.le }) {
        val quand = java.time.Instant.ofEpochMilli(m.le).atZone(zone)
        val tension = m.type == TypeMesure.TENSION
        l += listOf(
            champ(nom), quand.toLocalDate().toString(), quand.toLocalTime().format(HH_MM), champ(libelle(m.type)),
            nombreAffiche(m.type, m.v1, mmol),
            if (tension) nombreMesure(m.v2, 0) else "",
            if (tension) nombreMesure(m.v3, 0) else "",
            uniteAffichee(m.type, mmol), champ(m.note),
        ).joinToString(";")
    }
    /* Le BOM : sans lui, un tableur sous Windows lit les accents de travers. */
    return "﻿" + l.joinToString("\r\n") + "\r\n"
}
