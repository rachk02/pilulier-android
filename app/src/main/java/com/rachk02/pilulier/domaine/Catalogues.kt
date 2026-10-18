package com.rachk02.pilulier.domaine

import androidx.annotation.StringRes
import com.rachk02.pilulier.R
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/* Les catalogues de l'ancien Pilulier (schema.js : FORMS, FOOD_RULES). Le texte vit dans strings.xml. */

enum class Forme(@StringRes val libelle: Int, @StringRes val unite: Int) {
    COMPRIME(R.string.forme_comprime, R.string.unite_comprime),
    GELULE(R.string.forme_gelule, R.string.unite_gelule),
    SIROP(R.string.forme_sirop, R.string.unite_sirop),
    GOUTTES(R.string.forme_gouttes, R.string.unite_gouttes),
    INJECTION(R.string.forme_injection, R.string.unite_injection),
    INHALATEUR(R.string.forme_inhalateur, R.string.unite_inhalateur),
    PATCH(R.string.forme_patch, R.string.unite_patch),
    SACHET(R.string.forme_sachet, R.string.unite_sachet),
    SUPPOSITOIRE(R.string.forme_suppositoire, R.string.unite_suppositoire),
    CREME(R.string.forme_creme, R.string.unite_creme),
}

enum class Repas(@StringRes val libelle: Int) {
    PEU_IMPORTE(R.string.repas_peu_importe),
    AVANT(R.string.repas_avant),
    PENDANT(R.string.repas_pendant),
    APRES(R.string.repas_apres),
    A_JEUN(R.string.repas_a_jeun),
}

enum class TypePlan(@StringRes val libelle: Int) {
    QUOTIDIEN(R.string.plan_quotidien),
    CERTAINS_JOURS(R.string.plan_certains_jours),
    INTERVALLE(R.string.plan_intervalle),
    CYCLE(R.string.plan_cycle),
    /** « Si besoin » : aucune occurrence programmée, donc aucun rappel. */
    SI_BESOIN(R.string.plan_si_besoin),
}

/** Ce qui est écrit en base. « À venir », « c'est l'heure » et « en retard » se calculent. */
enum class StatutEnregistre { PRIS, SAUTE }

/** Une heure de prise et sa dose, en unités de la forme (0,5 = un demi-comprimé). */
data class Horaire(val heure: LocalTime, val dose: Double) {
    val texte: String get() = heure.format(HH_MM)
}

val HH_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
