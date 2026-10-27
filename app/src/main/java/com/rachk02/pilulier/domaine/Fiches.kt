package com.rachk02.pilulier.domaine

import java.time.LocalDate

/*
 * Ce que la base publique des médicaments dit d'une spécialité, au-delà du nom : laboratoire, conditions
 * de délivrance, remboursement, génériques, ruptures, informations de sécurité, avis de la HAS. Préparé par
 * outils/preparer_bdpm.py dans un fichier à part (bdpm_fiches.tsv), lu à la première fiche ouverte : la
 * recherche, qui tourne à chaque lettre, n'en porte pas le poids.
 *
 * Valeurs de la base telles quelles. Rien ici ne décide d'un traitement : l'écran montre, date et source
 * à l'appui, et renvoie au pharmacien ou au médecin.
 */

/** Une boîte : son statut, son remboursement et son prix, tels que la base les donne. */
data class DetailBoite(val cip13: String, val statut: String, val etat: String, val taux: String, val prix: String)

/** Une fiche « Disponibilité » de l'ANSM. [cip13] vide : toutes les boîtes de la spécialité. */
data class Disponibilite(
    val cip13: String, val code: String, val libelle: String,
    val debut: String, val miseAJour: String, val remise: String, val lien: String,
) {
    /** Rupture ou tension en cours, ou arrêt ; une remise à disposition n'est qu'une information. */
    val alerte: Boolean get() = code != "4"
}

data class InfoSecurite(val texte: String, val lien: String, val debut: String, val fin: String)

data class AvisHas(val date: String, val valeur: String, val lien: String)

data class Fiche(
    val titulaires: String,
    val surveillanceRenforcee: Boolean,
    val dateAmm: String,
    /** Le groupe générique et ses membres (CIS, type : 0 princeps, 1 générique, 2 par complémentarité, 4 substituable). */
    val groupe: String?,
    val type: String?,
    val membres: List<Pair<String, String>>,
    val conditions: List<String>,
    val disponibilites: List<Disponibilite>,
    val infos: List<InfoSecurite>,
    val atc: String?,
    val interetMajeur: Boolean,
    val smr: AvisHas?,
)

class Fiches private constructor(
    private val titulaires: Map<String, List<String>>,
    private val boites: Map<String, DetailBoite>,
    private val groupeDe: Map<String, Pair<String, String>>,
    private val groupes: Map<String, List<Pair<String, String>>>,
    private val libelles: Map<String, String>,
    private val conditions: Map<String, List<String>>,
    private val disponibilites: Map<String, List<Disponibilite>>,
    private val infos: Map<String, List<Triple<String, String, String>>>,
    private val textes: Map<String, Pair<String, String>>,
    private val mitm: Map<String, String>,
    private val smr: Map<String, AvisHas>,
    /** Les dates de mise à jour, fichier par fichier : JJ/MM/AAAA. */
    val majs: Map<String, String>,
) {
    fun boite(cip13: String): DetailBoite? = boites[cip13]

    /**
     * La fiche d'une spécialité. Les informations de sécurité dont la période est finie, ou pas encore
     * ouverte, sont écartées à la lecture, d'après [aujourdhui] : le fichier vit plus longtemps qu'elles.
     */
    fun de(cis: String, aujourdhui: LocalDate): Fiche {
        val t = titulaires[cis].orEmpty()
        val g = groupeDe[cis]
        val jour = aujourdhui.toString()
        return Fiche(
            titulaires = t.getOrElse(0) { "" },
            surveillanceRenforcee = t.getOrElse(1) { "" } == "Oui",
            dateAmm = t.getOrElse(2) { "" },
            groupe = g?.first?.let { libelles[it] },
            type = g?.second,
            membres = g?.let { groupes[it.first].orEmpty().filter { m -> m.first != cis } }.orEmpty(),
            conditions = conditions[cis].orEmpty(),
            disponibilites = disponibilites[cis].orEmpty(),
            infos = infos[cis].orEmpty().mapNotNull { (n, debut, fin) ->
                val (texte, lien) = textes[n] ?: return@mapNotNull null
                /* Dates au format AAAA-MM-JJ dans ce fichier : elles se comparent comme du texte. */
                if ((debut.isNotEmpty() && debut > jour) || (fin.isNotEmpty() && fin < jour)) null
                else InfoSecurite(texte, lien, debut, fin)
            }.distinct(),
            atc = mitm[cis]?.takeIf { it.isNotBlank() },
            interetMajeur = cis in mitm,
            smr = smr[cis],
        )
    }

    companion object {
        /** Lit le fichier préparé ; une ligne mal formée est ignorée plutôt que de tout refuser. */
        fun lire(lignes: Sequence<String>): Fiches {
            val titulaires = HashMap<String, List<String>>()
            val boites = HashMap<String, DetailBoite>()
            val groupeDe = HashMap<String, Pair<String, String>>()
            val groupes = HashMap<String, MutableList<Pair<String, String>>>()
            val libelles = HashMap<String, String>()
            val conditions = HashMap<String, MutableList<String>>()
            val disponibilites = HashMap<String, MutableList<Disponibilite>>()
            val infos = HashMap<String, MutableList<Triple<String, String, String>>>()
            val textes = HashMap<String, Pair<String, String>>()
            val mitm = HashMap<String, String>()
            val smr = HashMap<String, AvisHas>()
            val majs = LinkedHashMap<String, String>()
            for (l in lignes) {
                val c = l.split('\t')
                fun v(i: Int) = c.getOrElse(i) { "" }
                when (c[0]) {
                    "#maj" -> if (c.size >= 3) majs[c[1]] = c[2]
                    "T" -> if (c.size >= 3) titulaires[c[1]] = c.drop(2)
                    "X" -> if (c.size >= 2) boites[c[1]] = DetailBoite(c[1], v(2), v(3), v(4), v(5))
                    "G" -> if (c.size >= 4) {
                        groupeDe[c[1]] = c[2] to c[3]
                        groupes.getOrPut(c[2]) { mutableListOf() } += c[1] to c[3]
                    }
                    "GL" -> if (c.size >= 3) libelles[c[1]] = c[2]
                    "C" -> if (c.size >= 3) conditions.getOrPut(c[1]) { mutableListOf() } += c[2]
                    "D" -> if (c.size >= 4) disponibilites.getOrPut(c[1]) { mutableListOf() } +=
                        Disponibilite(v(2), v(3), v(4), v(5), v(6), v(7), v(8))
                    "I" -> if (c.size >= 3) infos.getOrPut(c[1]) { mutableListOf() } += Triple(c[2], v(3), v(4))
                    "IL" -> if (c.size >= 4) textes[c[1]] = c[2] to c[3]
                    "M" -> if (c.size >= 2) mitm[c[1]] = v(2)
                    "H" -> if (c.size >= 4) smr[c[1]] = AvisHas(c[2], c[3], v(4))
                }
            }
            return Fiches(titulaires, boites, groupeDe, groupes, libelles, conditions, disponibilites,
                infos, textes, mitm, smr, majs)
        }
    }
}

/** « 20200401 » → « 01/04/2020 » ; « 2021-11-16 » → « 16/11/2021 » ; une date déjà en JJ/MM/AAAA reste telle. */
fun dateDeLaBase(d: String): String = when {
    Regex("\\d{8}").matches(d) -> "${d.substring(6, 8)}/${d.substring(4, 6)}/${d.substring(0, 4)}"
    Regex("\\d{4}-\\d{2}-\\d{2}").matches(d) -> d.split('-').reversed().joinToString("/")
    else -> d
}
