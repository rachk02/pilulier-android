package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.donnees.Symptome
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * Les textes que l'on envoie à quelqu'un (bulletin.js de l'ancien). Le proche n'habite pas forcément
 * avec la personne : un message clair, parti par n'importe quelle messagerie, est le lien le plus
 * robuste qui existe, et rien ne quitte le téléphone sans un geste explicite.
 *
 * Aucun emoji : ils ne se rendent pas pareil d'un téléphone à l'autre et un lecteur d'écran ne les lit
 * pas. Des carrés à la place : plein = pris, hachuré = sauté, vide = à venir, triangle = oublié.
 */
object Marques {
    const val PRIS = '■'
    const val OUBLIE = '▲'
    const val SAUTE = '▨'
    const val A_VENIR = '□'

    fun de(s: Statut): Char = when (s) {
        Statut.PRIS -> PRIS
        Statut.EN_RETARD -> OUBLIE
        Statut.SAUTE -> SAUTE
        Statut.A_VENIR, Statut.A_PRENDRE -> A_VENIR
    }

    /** Relit le statut d'une ligne déjà fabriquée : l'aperçu ne peut pas dire autre chose que l'envoi. */
    fun statutDeLigne(ligne: String): Statut? = when (ligne.trimStart().firstOrNull()) {
        PRIS -> Statut.PRIS
        OUBLIE -> Statut.EN_RETARD
        SAUTE -> Statut.SAUTE
        A_VENIR -> Statut.A_VENIR
        else -> null
    }
}

/* L'ancien traçait ses séparateurs au tiret cadratin ; un tiret simple survit aussi bien au copier-coller. */
private val FILET = "-".repeat(22)
private val COURTE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", LANGUE)
private val COMPLETE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", LANGUE)

private fun heureDe(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone).toLocalTime().format(HH_MM)
private fun pluriel(n: Int, mot: String) = if (n > 1) "$n ${mot}s" else "$n $mot"

/** Ce dont un bulletin a besoin, réuni par l'appelant (et fabriqué à la main dans les tests). */
data class Dossier(
    val profil: Profil,
    val aujourdhui: LocalDate,
    val dosesDe: (LocalDate) -> List<Dose>,
    val unite: (Forme) -> String,
    val symptomes: List<Symptome> = emptyList(),
    val mesures: List<Mesure> = emptyList(),
    val stocks: List<EtatStock> = emptyList(),
    val serie: Int = 0,
    val zone: ZoneId = ZoneId.systemDefault(),
)

/* ------------------------------------------------------------ LE JOUR */
fun bulletinDuJour(d: Dossier): String {
    val doses = d.dosesDe(d.aujourdhui)
    val l = mutableListOf("PILULIER · ${d.profil.nom}", d.aujourdhui.format(COMPLETE).replaceFirstChar { it.titlecase(LANGUE) }, FILET)
    if (doses.isEmpty()) { l += "Aucune prise prévue ce jour."; return l.joinToString("\n") }

    val oubliees = doses.count { it.statut == Statut.EN_RETARD }
    val sautees = doses.count { it.statut == Statut.SAUTE }
    val attente = doses.count { it.statut == Statut.A_VENIR || it.statut == Statut.A_PRENDRE }
    l += "Prises validées : ${doses.count { it.statut == Statut.PRIS }} / ${doses.size}"
    if (oubliees > 0) l += "Oubliées : $oubliees   (!)"
    if (sautees > 0) l += "Sautées volontairement : $sautees"
    if (attente > 0) l += "Encore à prendre : $attente"
    l += ""
    for (x in doses) {
        val a = if (x.statut == Statut.PRIS) x.prise?.priseA?.let { " (pris à ${heureDe(it, d.zone)})" } ?: "" else ""
        l += "${Marques.de(x.statut)} ${x.heure.format(HH_MM)}  ${"${x.med.nom} ${x.med.dosage}".trim()} : " +
            "${formatDose(x.quantite)} ${d.unite(x.med.forme)}$a"
    }

    val debut = d.aujourdhui.atStartOfDay(d.zone).toInstant().toEpochMilli()
    val ressenti = bilanSymptomes(d.symptomes, debut)
    if (ressenti.isNotEmpty()) {
        l += ""; l += "Ressenti signalé aujourd’hui :"
        ressenti.forEach { l += "- ${libelleSymptome(it.cle)}${if (it.fois > 1) " (${it.fois}x)" else ""}" }
    }
    val bas = d.stocks.filter { it.urgent }
    if (bas.isNotEmpty()) {
        l += ""; l += "Stock à surveiller :"
        bas.forEach { l += "- ${it.med.nom} : ${pluriel(it.restants ?: 0, "jour")} restant${if ((it.restants ?: 0) > 1) "s" else ""}" }
    }
    l += ""; l += FILET
    l += "${Marques.PRIS} pris   ${Marques.OUBLIE} oublié   ${Marques.SAUTE} sauté   ${Marques.A_VENIR} à venir"
    l += "Envoyé depuis Pilulier."
    return l.joinToString("\n")
}

/* --------------------------------------------------------- LA SEMAINE */
fun bilanDeLaSemaine(d: Dossier): String {
    val o = observance(d.aujourdhui, 7, d.dosesDe)
    val l = mutableListOf("PILULIER · ${d.profil.nom}", "Bilan de la semaine", FILET)
    l += "Observance : ${o.taux?.let { "$it%" } ?: "-"} (${o.prises}/${o.total} prises)"
    if (o.oubliees > 0) l += "Oubliées : ${o.oubliees}"
    if (d.serie > 0) l += "Série sans oubli : ${pluriel(d.serie, "jour")}"
    l += ""
    for (i in 6 downTo 0) {
        val jour = d.aujourdhui.minusDays(i.toLong())
        val liste = d.dosesDe(jour)
        if (liste.isEmpty()) continue
        val jugees = liste.filter { it.statut != Statut.A_VENIR && it.statut != Statut.A_PRENDRE }
        val prises = jugees.count { it.statut == Statut.PRIS }
        val barre = "▮".repeat(prises) + "▯".repeat((jugees.size - prises).coerceAtLeast(0))
        l += "${jour.format(COURTE).padEnd(9)} $barre $prises/${if (jugees.isNotEmpty()) jugees.size else liste.size}"
    }
    /* Ce qui est oublié le plus souvent : l'information la plus utile à qui veut aider. */
    val oublis = (6 downTo 0).flatMap { d.dosesDe(d.aujourdhui.minusDays(it.toLong())) }
        .filter { it.statut == Statut.EN_RETARD }
        .groupingBy { "${it.med.nom} de ${it.heure.format(HH_MM)}" }.eachCount()
        .entries.sortedByDescending { it.value }.take(3)
    if (oublis.isNotEmpty()) {
        l += ""; l += "Le plus souvent oublié :"
        oublis.forEach { l += "- ${it.key} : ${it.value} fois" }
    }
    val depuis = d.aujourdhui.minusDays(6).atStartOfDay(d.zone).toInstant().toEpochMilli()
    val ressenti = bilanSymptomes(d.symptomes, depuis)
    if (ressenti.isNotEmpty()) {
        l += ""; l += "Ressenti de la semaine :"
        ressenti.take(5).forEach { l += "- ${libelleSymptome(it.cle)} : ${it.fois} fois" }
    }
    val mesures = d.mesures.filter { it.le >= depuis }.sortedByDescending { it.le }.take(5)
    if (mesures.isNotEmpty()) {
        l += ""; l += "Dernières constantes :"
        mesures.forEach {
            val jour = Instant.ofEpochMilli(it.le).atZone(d.zone).toLocalDate().format(COURTE)
            l += "- $jour ${it.type.name.lowercase().replaceFirstChar { c -> c.titlecase() }} : ${formatMesure(it)}"
        }
    }
    l += ""; l += FILET; l += "Envoyé depuis Pilulier."
    return l.joinToString("\n")
}

/* ------------------------------------------------------- LA PHARMACIE */
fun listePourLaPharmacie(d: Dossier, liste: ListePharmacie, devise: String): String {
    val l = mutableListOf("PILULIER · ${d.profil.nom}", "Liste pour la pharmacie", "Pour ${liste.jours} jours de traitement", FILET)
    if (liste.articles.isEmpty()) { l += "Rien à racheter pour le moment."; return l.joinToString("\n") }
    for (a in liste.articles) {
        l += "- ${"${a.med.nom} ${a.med.dosage}".trim()}"
        l += "  ${pluriel(a.boites, "boîte")} (${a.besoin} ${d.unite(a.med.forme)})" +
            (a.cout?.let { " : ${montant(it, devise)}" } ?: "")
    }
    if (liste.total > 0) { l += ""; l += "Total estimé : ${montant(liste.total, devise)}" }
    if (d.profil.medecinNom.isNotBlank()) { l += ""; l += "Ordonnance : ${d.profil.medecinNom}" }
    l += FILET
    return l.joinToString("\n")
}

/** Le franc CFA n'a pas de centimes ; les milliers se séparent d'une espace insécable fine. */
fun montant(v: Double, devise: String): String {
    val entier = devise.uppercase() in setOf("FCFA", "XOF", "XAF")
    val t = if (entier) String.format(java.util.Locale.FRENCH, "%,.0f", v)
    else String.format(java.util.Locale.FRENCH, "%,.2f", v)
    return "$t $devise"
}
