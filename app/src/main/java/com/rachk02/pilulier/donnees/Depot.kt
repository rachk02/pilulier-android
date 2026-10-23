package com.rachk02.pilulier.donnees

import androidx.room.withTransaction
import com.rachk02.pilulier.domaine.Carnets
import com.rachk02.pilulier.domaine.Dose
import com.rachk02.pilulier.domaine.Seuil
import com.rachk02.pilulier.domaine.StatutEnregistre
import com.rachk02.pilulier.domaine.TypeMesure
import com.rachk02.pilulier.domaine.seuilsDepuis
import com.rachk02.pilulier.domaine.arrondiDevise
import com.rachk02.pilulier.domaine.devise
import com.rachk02.pilulier.domaine.normaliserDevise
import com.rachk02.pilulier.domaine.deltaStock
import com.rachk02.pilulier.domaine.stockApres
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class ChoixTheme { AUTO, CLAIR, SOMBRE }

/** Le réglage « Taille du texte » de l'ancien ; « grande » est le défaut, l'utilisateur a plus de 65 ans. */
enum class TailleTexte(val echelle: Float) { NORMALE(0.88f), GRANDE(1f), TRES_GRANDE(1.18f) }

/** Les réglages, avec les valeurs par défaut de l'ancien. */
data class Reglages(
    val profilActif: Long? = null,
    val accueilli: Boolean = false,
    /** Au-delà, une prise sans réponse est comptée en retard. */
    val fenetreMinutes: Long = 90,
    /** Décompter le stock à chaque prise. */
    val stockAuto: Boolean = true,
    val theme: ChoixTheme = ChoixTheme.AUTO,
    val taille: TailleTexte = TailleTexte.GRANDE,
    val contraste: Boolean = false,
    val procheNom: String = "",
    /** Numéro WhatsApp, indicatif du pays compris. */
    val procheTel: String = "",
    /** Un code (« XOF ») ; les anciens réglages gardaient l'étiquette (« FCFA »), relue par [normaliserDevise]. */
    val devise: String = "XOF",
    /** Annoncer la prise à voix haute à l'heure du rappel. */
    val voix: Boolean = true,
    /** Un peu plus lent que la normale, comme l'ancien. */
    val debitVoix: Float = 0.9f,
    /** L'écran du patient : une prise à la fois, deux boutons, rien d'autre. */
    val modeSimple: Boolean = false,
    /** Quitter le mode simple demande trois secondes d'appui, pour n'en pas sortir par mégarde. */
    val sortieProtegee: Boolean = true,
    /** Écrire la glycémie en mmol/L plutôt qu'en g/L ; elle est toujours gardée en g/L. */
    val glycemieMmol: Boolean = false,
    /** Les seuils d'alerte des constantes, par profil : fixés par l'utilisateur, jamais d'office. */
    val seuils: Map<Long, Map<TypeMesure, Seuil>> = emptyMap(),
    /** Le nom de qui écrit les transmissions sur ce téléphone, repris d'une fois sur l'autre. */
    val signature: String = "",
) {
    companion object {
        const val PROFIL_ACTIF = "profil_actif"
        const val ACCUEILLI = "accueilli"
        const val FENETRE = "fenetre_rappel_min"
        const val STOCK_AUTO = "stock_auto"
        const val THEME = "theme"
        const val TAILLE = "taille_texte"
        const val CONTRASTE = "contraste"
        const val PROCHE_NOM = "proche_nom"
        const val PROCHE_TEL = "proche_tel"
        const val DEVISE = "devise"
        const val VOIX = "voix"
        const val DEBIT_VOIX = "debit_voix"
        const val MODE_SIMPLE = "mode_simple"
        const val SORTIE_PROTEGEE = "sortie_protegee"
        const val GLYCEMIE_MMOL = "glycemie_mmol"
        const val SIGNATURE = "signature"

        fun depuis(lignes: List<Reglage>): Reglages {
            val m = lignes.associate { it.cle to it.valeur }
            val d = Reglages()
            return Reglages(
                profilActif = m[PROFIL_ACTIF]?.toLongOrNull(),
                accueilli = m[ACCUEILLI]?.toBooleanStrictOrNull() ?: d.accueilli,
                fenetreMinutes = m[FENETRE]?.toLongOrNull() ?: d.fenetreMinutes,
                stockAuto = m[STOCK_AUTO]?.toBooleanStrictOrNull() ?: d.stockAuto,
                theme = ChoixTheme.entries.firstOrNull { it.name == m[THEME] } ?: d.theme,
                taille = TailleTexte.entries.firstOrNull { it.name == m[TAILLE] } ?: d.taille,
                contraste = m[CONTRASTE]?.toBooleanStrictOrNull() ?: d.contraste,
                procheNom = m[PROCHE_NOM] ?: d.procheNom,
                procheTel = m[PROCHE_TEL] ?: d.procheTel,
                devise = normaliserDevise(m[DEVISE]),
                voix = m[VOIX]?.toBooleanStrictOrNull() ?: d.voix,
                debitVoix = m[DEBIT_VOIX]?.toFloatOrNull() ?: d.debitVoix,
                modeSimple = m[MODE_SIMPLE]?.toBooleanStrictOrNull() ?: d.modeSimple,
                sortieProtegee = m[SORTIE_PROTEGEE]?.toBooleanStrictOrNull() ?: d.sortieProtegee,
                glycemieMmol = m[GLYCEMIE_MMOL]?.toBooleanStrictOrNull() ?: d.glycemieMmol,
                seuils = seuilsDepuis(m),
                signature = m[SIGNATURE] ?: d.signature,
            )
        }
    }
}

/*
 * Le dépôt écrit ; le domaine décide. Toute écriture qui touche à la fois une prise et un stock passe
 * par une transaction, pour qu'un comprimé ne soit jamais décompté sans que la prise soit notée.
 */
class Depot(private val base: BaseDePilulier, val photos: Photos? = null) {

    val reglages: Flow<Reglages> = base.reglages().observer().map(Reglages::depuis)
    val profils: Flow<List<Profil>> = base.profils().observer()

    fun medicaments(profilId: Long) = base.medicaments().observer(profilId)
    fun mesures(profilId: Long) = base.mesures().observer(profilId)
    fun symptomes(profilId: Long) = base.symptomes().observer(profilId)
    fun plans(profilId: Long) = base.plans().observer(profilId)
    fun prises(profilId: Long) = base.prises().observer(profilId)

    suspend fun regler(cle: String, valeur: String) = base.reglages().ecrire(Reglage(cle, valeur))

    /* --------------------------------------------------------------- DEVISE */

    /** Les prix enregistrés, du plus cher au moins cher : l'aperçu de la conversion montre de vrais prix. */
    suspend fun medicamentsSaisis(): List<Medicament> = base.medicaments().tous()

    suspend fun prixDuDossier(): List<Double> = base.medicaments().avecPrix().mapNotNull { it.prixBoite }.sortedDescending()

    /**
     * Change de devise ; avec un [facteur], convertit tous les prix, tous profils confondus, dans la même
     * transaction. Le facteur vient de l'appelant, pour qu'un taux corrigé à la main soit respecté.
     * Rend le nombre de prix convertis.
     */
    suspend fun changerDevise(code: String, facteur: Double?): Int = base.withTransaction {
        var n = 0
        if (facteur != null && facteur > 0) {
            val dec = devise(code).decimales
            for (m in base.medicaments().avecPrix()) {
                base.medicaments().majPrix(m.id, arrondiDevise(m.prixBoite!! * facteur, dec)); n++
            }
        }
        regler(Reglages.DEVISE, normaliserDevise(code))
        n
    }

    /* ------------------------------------------------------------- RAPPELS */

    /** Tous les carnets à la fois : les rappels sonnent pour chaque profil, pas seulement celui ouvert. */
    suspend fun carnets(): Carnets {
        val c = base.copie()
        return Carnets(c.profils(), c.medicaments(), c.plans(), c.prises(), Reglages.depuis(c.reglages()).fenetreMinutes)
    }

    suspend fun reglagesActuels(): Reglages = Reglages.depuis(base.copie().reglages())

    /** Les constantes et le ressenti de tous les carnets, pour le compte rendu du suivi à distance. */
    suspend fun pourLeSuivi(): Pair<List<Mesure>, List<Symptome>> = base.copie().let { it.mesures() to it.symptomes() }

    /** Émet à chaque écriture qui change ce que voit un proche : prises, horaires, constantes, ressenti. */
    fun changementsDuSuivi(): Flow<Set<String>> =
        base.invalidationTracker.createFlow("profils", "medicaments", "plans", "prises", "mesures", "symptomes")

    /** Émet à chaque écriture qui peut changer un horaire : le réarmement s'y accroche, en un seul endroit. */
    fun changements(): Flow<Set<String>> =
        base.invalidationTracker.createFlow("profils", "medicaments", "plans", "prises", "reglages")

    /* --------------------------------------------------------------- PROFILS */

    suspend fun creerProfil(nom: String, relation: String): Long {
        val id = base.profils().inserer(Profil(nom = nom.trim(), relation = relation))
        regler(Reglages.PROFIL_ACTIF, id.toString())
        return id
    }

    suspend fun renommerProfil(id: Long, nom: String, relation: String) {
        val p = base.profils().parId(id) ?: return
        base.profils().maj(p.copy(nom = nom.trim(), relation = relation))
    }

    suspend fun terminerAccueil() = regler(Reglages.ACCUEILLI, "true")

    suspend fun choisirProfil(id: Long) = regler(Reglages.PROFIL_ACTIF, id.toString())

    /** Nouveau profil si [p] n'a pas d'identifiant ; il devient alors le carnet ouvert. */
    suspend fun enregistrerProfil(p: Profil): Long =
        if (p.id == 0L) base.profils().inserer(p).also { choisirProfil(it) }
        else p.id.also { base.profils().maj(p) }

    /** Médicaments, prises, constantes et ressenti partent avec lui (clés en cascade). */
    suspend fun supprimerProfil(id: Long) {
        val p = base.profils().parId(id) ?: return
        base.profils().supprimer(p)
    }

    /* ------------------------------------------------------------- SUIVI */

    suspend fun noterMesure(m: Mesure) = base.mesures().inserer(m)
    suspend fun supprimerMesure(id: Long) = base.mesures().supprimer(id)
    fun transmissions(profilId: Long) = base.transmissions().observer(profilId)
    suspend fun transmissionsDepuis(depuis: Long) = base.transmissions().depuis(depuis)
    suspend fun noterTransmission(t: Transmission) = base.transmissions().inserer(t)
    suspend fun supprimerTransmission(id: Long) = base.transmissions().supprimer(id)

    suspend fun noterSymptome(s: Symptome) = base.symptomes().inserer(s)
    suspend fun supprimerSymptome(id: Long) = base.symptomes().supprimer(id)

    /* ----------------------------------------------------------- DONNÉES */

    suspend fun exporter(): String {
        val c = base.copie()
        val meds = c.medicaments()
        /* Les photos des boîtes et celles des personnes : sans ces dernières, un portrait revenait vide. */
        val images = (meds.flatMap { listOf(it.photo, it.photoDos) } +
            c.profils().filter { it.avatarType == "photo" }.map { it.avatarValeur }).filter { it.isNotBlank() }.distinct()
            .mapNotNull { n -> photos?.lire(n)?.let { n to it } }.toMap()
        return Sauvegarde.exporter(Contenu(c.profils(), meds, c.plans(), c.prises(), c.mouvements(),
            c.reglages(), c.mesures(), c.symptomes(), images, c.transmissions()))
    }

    /**
     * Remplace tout le carnet. Le fichier est lu en entier avant que rien ne soit effacé : une
     * sauvegarde illisible laisse les données en place.
     */
    suspend fun restaurer(texte: String) {
        val c = Sauvegarde.importer(texte)
        base.withTransaction {
            viderTables()
            val d = base.copie()
            d.profils(c.profils); d.medicaments(c.medicaments); d.plans(c.plans); d.prises(c.prises)
            d.mouvements(c.mouvements); d.reglages(c.reglages); d.mesures(c.mesures); d.symptomes(c.symptomes)
            d.transmissions(c.transmissions)
        }
        c.photos.forEach { (n, o) -> photos?.ecrire(o, n) }
        menagePhotos()
    }

    /** Remet l'application à zéro : le premier lancement revient. */
    suspend fun toutEffacer() {
        base.withTransaction { viderTables() }
        menagePhotos()
    }

    /* Dans une transaction, clearAllTables() est interdit : on vide les tables une à une, les enfants
       partant avec leurs parents par les cascades. */
    private fun viderTables() {
        val db = base.openHelper.writableDatabase
        for (t in listOf("prises", "mouvements_stock", "plans", "medicaments", "mesures", "symptomes", "transmissions", "profils", "reglages")) {
            db.execSQL("DELETE FROM $t")
        }
    }

    /**
     * Dépose les exemples choisis dans un carnet existant, ou crée le profil « Exemple » quand il
     * n'y en a aucun. Jamais appelé sans un geste de l'utilisateur.
     */
    suspend fun chargerExemple(profilId: Long?, choix: Set<String>, aujourdhui: LocalDate = LocalDate.now()) {
        base.withTransaction {
            val cible = profilId ?: base.profils().inserer(EXEMPLE_PROFIL).also {
                regler(Reglages.PROFIL_ACTIF, it.toString())
            }
            for (e in EXEMPLE_MEDICAMENTS.filter { it.med.nom in choix }) {
                val med = e.med.copy(
                    profilId = cible, debut = aujourdhui,
                    fin = e.finApresJours?.let { aujourdhui.plusDays(it) },
                )
                val id = base.medicaments().inserer(med)
                base.plans().inserer(listOf(Plan(medId = id, profilId = cible, horaires = e.horaires,
                    ancre = aujourdhui)))
            }
        }
    }

    /* ----------------------------------------------------------- MEDICAMENTS */

    /** Enregistre un médicament et remplace intégralement ses plans ; l'historique des prises reste. */
    /*
     * Les plans sont remplacés, les prises restent : elles tiennent au médicament et au créneau, pas au plan.
     * Dans l'ancien, une prise tenait au plan, et modifier un médicament effaçait son historique.
     */
    suspend fun enregistrerMedicament(med: Medicament, plans: List<Plan>): Long {
        val id = base.withTransaction {
            val id = if (med.id == 0L) base.medicaments().inserer(med)
            else med.id.also { base.medicaments().maj(med) }
            base.plans().supprimerDuMedicament(id)
            base.plans().inserer(plans.map {
                it.copy(id = 0, medId = id, profilId = med.profilId,
                    ancre = it.ancre ?: med.debut ?: LocalDate.now())
            })
            id
        }
        /* Une photo remplacée n'est plus citée : son fichier part. */
        menagePhotos()
        return id
    }

    private suspend fun menagePhotos() { photos?.menage(base.medicaments().photos()) }

    suspend fun medicament(id: Long) = base.medicaments().parId(id)
    suspend fun plansDe(medId: Long) = base.plans().duMedicament(medId)

    /** Les plans, les prises et les mouvements de stock partent avec lui (clés en cascade). */
    suspend fun supprimerMedicament(id: Long) {
        base.medicaments().supprimer(id)
        menagePhotos()
    }

    /* ---------------------------------------------------------------- PRISES */

    suspend fun marquerPris(dose: Dose, quand: LocalDateTime = LocalDateTime.now(), stockAuto: Boolean) =
        repondre(dose, StatutEnregistre.PRIS, quand, stockAuto)

    suspend fun marquerSaute(dose: Dose, stockAuto: Boolean) =
        repondre(dose, StatutEnregistre.SAUTE, null, stockAuto)

    suspend fun annuler(dose: Dose, stockAuto: Boolean) = repondre(dose, null, null, stockAuto)

    private suspend fun repondre(
        dose: Dose, statut: StatutEnregistre?, quand: LocalDateTime?, stockAuto: Boolean,
    ) = base.withTransaction {
        /* Relire en base : l'écran peut avoir une image en retard d'un appui. */
        val avant = base.prises().trouver(dose.med.id, dose.creneau)
        val med = base.medicaments().parId(dose.med.id) ?: return@withTransaction
        if (statut == null) {
            avant?.let { base.prises().supprimer(it.id) }
        } else {
            base.prises().ecrire(Prise(
                id = avant?.id ?: 0, profilId = med.profilId, medId = med.id, planId = dose.plan.id,
                creneau = dose.creneau, prevuA = millis(dose.prevu), statut = statut,
                priseA = quand?.let(::millis), dose = dose.quantite,
            ))
        }
        val delta = deltaStock(avant?.statut, statut, dose.quantite, stockAuto, med.stock != null)
        if (delta != null && med.stock != null) {
            /* Le mouvement note ce qui a vraiment bougé, pas la dose : une boîte vide ne descend pas sous
               zéro, et annuler une prise faite à vide ne doit pas faire apparaître un comprimé (défaut de
               l'ancien). L'annulation rend exactement ce que la prise avait retiré. */
            val bouge = if (delta < 0) stockApres(med.stock, delta) - med.stock
            else -(base.stock().dernierePrise(med.id, dose.creneau)?.delta ?: -delta)
            base.medicaments().majStock(med.id, stockApres(med.stock, bouge))
            base.stock().inserer(MouvementStock(
                medId = med.id, profilId = med.profilId, delta = bouge,
                raison = if (delta < 0) "prise" else "annulation", note = dose.creneau,
            ))
        }
    }

    private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
