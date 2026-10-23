package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.donnees.Symptome
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * Le compte rendu que publie le téléphone de la personne suivie (sync.js, buildReport). Ce n'est pas la
 * base : seulement ce qu'un proche a besoin de voir pour veiller. Les prises du jour, la semaine, le stock
 * à racheter, le ressenti et les constantes récentes, et les alertes. Ni ordonnance, ni photo, ni note.
 * Il est chiffré avant de partir (reseau/Liaison.kt).
 */
fun compteRendu(
    profil: Profil,
    carnets: Carnets,
    mesures: List<Mesure>,
    symptomes: List<Symptome>,
    seuils: Map<TypeMesure, Seuil>,
    unite: (Forme) -> String,
    maintenant: LocalDateTime = LocalDateTime.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): JsonObject {
    val aujourdhui = maintenant.toLocalDate()
    val dosesDe = { d: java.time.LocalDate -> carnets.dosesDe(profil.id, d, maintenant) }
    val doses = dosesDe(aujourdhui)
    val semaine = serieObservance(aujourdhui, 7, dosesDe)
    val o = observance(aujourdhui, 7, dosesDe)
    val meds = carnets.meds.filter { it.profilId == profil.id }
    val stocks = etatsDuStock(meds, { id -> carnets.plans.filter { it.medId == id } }, aujourdhui)
    val depuis = aujourdhui.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
    val ressenti = bilanSymptomes(symptomes.filter { it.profilId == profil.id }, depuis)
    val recentes = mesures.filter { it.profilId == profil.id && it.le >= depuis }.sortedByDescending { it.le }.take(8)

    val alertes = buildList {
        for (b in ressenti) if (b.cle in DRAPEAUX_ROUGES) add("Signe à ne pas laisser passer : ${libelleSymptome(b.cle)}.")
        for (m in recentes) if (depassements(m, seuils[m.type]).isNotEmpty()) add("${m.type.mot.replaceFirstChar { it.uppercase() }} hors du seuil fixé : ${formatMesure(m)}.")
        val retard = doses.count { it.statut == Statut.EN_RETARD }
        if (retard > 0) add(if (retard == 1) "Une prise en retard aujourd’hui." else "$retard prises en retard aujourd’hui.")
        for (s in stocks) if (s.urgent) add("${s.med.nom} : stock pour ${s.restants ?: 0} jour(s).")
    }

    return buildJsonObject {
        put("at", System.currentTimeMillis())
        put("jour", aujourdhui.toString())
        put("fenetre", carnets.fenetreMinutes)
        putJsonObject("profil") {
            put("nom", profil.nom); put("relation", profil.relation); put("sexe", profil.sexe)
            put("naissance", profil.naissance?.toString())
            /* Une photo ne voyage pas : le proche voit le visage dessiné ou les initiales. */
            put("avatarType", if (profil.avatarType == "photo") "initials" else profil.avatarType)
            put("avatarValeur", if (profil.avatarType == "photo") "" else profil.avatarValeur)
            put("medecinNom", profil.medecinNom); put("medecinTelephone", profil.medecinTelephone)
        }
        putJsonArray("doses") {
            for (d in doses) addJsonObject {
                put("heure", d.heure.format(HH_MM)); put("nom", d.med.nom); put("dosage", d.med.dosage)
                put("dose", "${formatDose(d.quantite)} ${unite(d.med.forme)}"); put("statut", d.statut.name)
                d.prise?.priseA?.let { put("priseA", it) }
            }
        }
        putJsonArray("semaine") {
            for (j in semaine) addJsonObject { put("jour", j.date.toString()); put("prevues", j.prevues); put("jugees", j.jugees); put("prises", j.prises) }
        }
        putJsonObject("observance") { put("prises", o.prises); put("oubliees", o.oubliees); put("sautees", o.sautees); put("total", o.total) }
        putJsonArray("stocks") { for (s in stocks) addJsonObject { put("nom", s.med.nom); put("jours", s.restants); put("urgent", s.urgent) } }
        putJsonArray("ressenti") {
            for (b in ressenti) addJsonObject {
                put("libelle", libelleSymptome(b.cle)); put("fois", b.fois); put("dernier", b.dernier); put("alerte", b.cle in DRAPEAUX_ROUGES)
            }
        }
        putJsonArray("mesures") {
            for (m in recentes) addJsonObject {
                put("libelle", m.type.mot); put("valeur", formatMesure(m)); put("le", m.le); put("hors", depassements(m, seuils[m.type]).isNotEmpty())
            }
        }
        putJsonArray("alertes") { alertes.forEach { add(it) } }
    }
}
