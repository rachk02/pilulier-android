package com.rachk02.pilulier.ui

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rachk02.pilulier.R
import com.rachk02.pilulier.donnees.Depot
import com.rachk02.pilulier.donnees.EXEMPLE_MEDICAMENTS
import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.SauvegardeIllisible
import com.rachk02.pilulier.donnees.Symptome
import com.rachk02.pilulier.domaine.BilanSymptome
import com.rachk02.pilulier.domaine.Ecart
import com.rachk02.pilulier.domaine.EtatStock
import com.rachk02.pilulier.domaine.JourObservance
import com.rachk02.pilulier.domaine.ObservanceMedicament
import com.rachk02.pilulier.domaine.SymptomeConnu
import com.rachk02.pilulier.domaine.bilanSymptomes
import com.rachk02.pilulier.domaine.ecartsDePrise
import com.rachk02.pilulier.domaine.etatsDuStock
import com.rachk02.pilulier.domaine.observanceParMedicament
import com.rachk02.pilulier.domaine.serieObservance
import com.rachk02.pilulier.domaine.symptomesSurveilles
import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Prise
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.donnees.Reglages
import com.rachk02.pilulier.domaine.Dose
import com.rachk02.pilulier.domaine.Groupe
import com.rachk02.pilulier.domaine.Observance
import com.rachk02.pilulier.domaine.observance
import com.rachk02.pilulier.domaine.Prochaine
import com.rachk02.pilulier.domaine.Repere
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.dosesDuJour
import com.rachk02.pilulier.domaine.groupesParHeure
import com.rachk02.pilulier.domaine.joursRestants
import com.rachk02.pilulier.domaine.parNom
import com.rachk02.pilulier.domaine.prochaineDose
import com.rachk02.pilulier.domaine.repereDuJour
import com.rachk02.pilulier.domaine.serieSansOubli
import com.rachk02.pilulier.domaine.stockBas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Un message bref, résolu par l'écran pour rester dans la langue de l'appareil. */
data class Message(@StringRes val texte: Int = 0, @PluralsRes val pluriel: Int = 0, val n: Int = 0, val texteLibre: String? = null)

data class LigneTraitement(
    val med: Medicament,
    val plans: List<Plan>,
    val joursRestants: Int?,
    val stockBas: Boolean,
)

data class EtatApp(
    val reglages: Reglages,
    val profils: List<Profil>,
    val profil: Profil?,
    val date: LocalDate,
    val maintenant: LocalDateTime,
    val doses: List<Dose>,
    val groupes: List<Groupe>,
    val repere: Repere?,
    val prochaine: Prochaine?,
    val serie: Int,
    val traitement: List<LigneTraitement>,
    val plans: List<Plan>,
    /** Les prises de n'importe quel jour, pour le calendrier. */
    val dosesDe: (LocalDate) -> List<Dose>,
    val observance30: Observance,
    val mesures: List<Mesure>,
    val symptomes: List<Symptome>,
    val suivi: EtatSuivi,
) {
    val estAujourdhui: Boolean get() = date == maintenant.toLocalDate()
    val stocksBas: List<Medicament> get() = traitement.filter { it.stockBas }.map { it.med }
}

/** Ce que montre l'onglet Suivi, calculé sur la période choisie (7, 14, 30 ou 90 jours). */
data class EtatSuivi(
    val periode: Int,
    val observance: Observance,
    val prevues: Int,
    val serie: List<JourObservance>,
    val ecarts: List<Ecart>,
    val parMedicament: List<ObservanceMedicament>,
    val stocks: List<EtatStock>,
    val ressenti30: List<BilanSymptome>,
    val surveilles: List<SymptomeConnu>,
)

private data class Donnees(
    val reglages: Reglages,
    val profils: List<Profil>,
    val profil: Profil?,
    val meds: List<Medicament> = emptyList(),
    val plans: List<Plan> = emptyList(),
    val prises: List<Prise> = emptyList(),
    val mesures: List<Mesure> = emptyList(),
    val symptomes: List<Symptome> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class PilulierViewModel(
    private val depot: Depot,
    /* Les liaisons du suivi à distance d'un carnet qui disparaît (nul : toutes) ; fournies par l'activité. */
    private val oublierLiaisons: suspend (Long?) -> Unit = {},
) : ViewModel() {

    /* Le statut d'une prise dépend de l'heure : « à prendre » devient « en retard » sans que rien
       ne change en base. On relit donc l'horloge régulièrement. */
    private val horloge = flow {
        while (true) {
            emit(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES))
            delay(20_000)
        }
    }

    /** Nul = aujourd'hui, pour que l'écran suive le passage de minuit. */
    private val jourChoisi = MutableStateFlow<LocalDate?>(null)

    private val _messages = MutableSharedFlow<Message>(extraBufferCapacity = 4)
    val messages: SharedFlow<Message> = _messages

    private val donnees = combine(depot.reglages, depot.profils) { r, ps -> r to ps }
        .flatMapLatest { (r, ps) ->
            val p = ps.firstOrNull { it.id == r.profilActif } ?: ps.firstOrNull()
            if (p == null) flowOf(Donnees(r, ps, null))
            else combine(
                depot.medicaments(p.id), depot.plans(p.id), depot.prises(p.id), depot.mesures(p.id), depot.symptomes(p.id),
            ) { m, pl, pr, me, sy -> Donnees(r, ps, p, m.sortedWith(parNom), pl, pr, me, sy) }
        }

    private val periode = MutableStateFlow(14)

    /** Les réglages seuls, pour le thème : il s'applique dès l'ouverture, premier lancement compris. */
    val reglages: StateFlow<Reglages?> = depot.reglages.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val etat: StateFlow<EtatApp?> = combine(donnees, horloge, jourChoisi, periode) { d, maintenant, jour, n ->
        val t0 = System.nanoTime()
        calculer(d, maintenant, jour ?: maintenant.toLocalDate(), n).also {
            android.util.Log.i("PilulierMesure", "etat calcule en ${(System.nanoTime() - t0) / 1_000_000} ms, depuis le geste ${if (geste > 0) (System.nanoTime() - geste) / 1_000_000 else -1} ms")
        }
    }.flowOn(Dispatchers.Default) /* la série remonte jusqu'à un an : hors du fil de l'écran */
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun calculer(d: Donnees, maintenant: LocalDateTime, date: LocalDate, periode: Int): EtatApp {
        /* Un jour n'est calculé qu'une fois par état : la série, l'observance et le calendrier se
           recouvrent largement. */
        val memoire = java.util.concurrent.ConcurrentHashMap<LocalDate, List<Dose>>()
        val dosesDe = { jour: LocalDate ->
            memoire.getOrPut(jour) { dosesDuJour(jour, d.meds, d.plans, d.prises, maintenant, d.reglages.fenetreMinutes) }
        }
        val doses = dosesDe(date)
        val groupes = groupesParHeure(doses)
        val aujourdhui = maintenant.toLocalDate()
        val estAujourdhui = date == aujourdhui
        val plansParMed = d.plans.groupBy { it.medId }
        return EtatApp(
            reglages = d.reglages, profils = d.profils, profil = d.profil,
            date = date, maintenant = maintenant, doses = doses, groupes = groupes,
            repere = if (estAujourdhui) repereDuJour(groupes) else null,
            prochaine = if (estAujourdhui) prochaineDose((0L..2L).map { dosesDe(aujourdhui.plusDays(it)) }, maintenant) else null,
            serie = serieSansOubli(aujourdhui, dosesDe),
            traitement = d.meds.filter { !it.archive }.map { m ->
                val pl = plansParMed[m.id].orEmpty().filter { it.actif }
                LigneTraitement(m, pl, joursRestants(m, pl), stockBas(m, pl))
            },
            plans = d.plans,
            dosesDe = dosesDe,
            observance30 = observance(aujourdhui, 30, dosesDe),
            mesures = d.mesures,
            symptomes = d.symptomes,
            suivi = EtatSuivi(
                periode = periode,
                observance = observance(aujourdhui, periode, dosesDe),
                prevues = (0 until periode).sumOf { dosesDe(aujourdhui.minusDays(it.toLong())).size },
                serie = serieObservance(aujourdhui, periode, dosesDe),
                ecarts = ecartsDePrise(aujourdhui, periode, dosesDe),
                parMedicament = observanceParMedicament(aujourdhui, periode, dosesDe),
                stocks = etatsDuStock(d.meds, { plansParMed[it].orEmpty() }, aujourdhui),
                ressenti30 = bilanSymptomes(d.symptomes,
                    aujourdhui.minusDays(29).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
                surveilles = symptomesSurveilles(d.meds),
            ),
        )
    }

    private val stockAuto get() = etat.value?.reglages?.stockAuto ?: true

    private fun dire(m: Message) { _messages.tryEmit(m) }

    /* ------------------------------------------------------------------ JOUR */

    fun changerJour(d: LocalDate) {
        jourChoisi.value = if (d == LocalDate.now()) null else d
    }

    /* ---------------------------------------------------------------- PRISES */

    /** La case : pris si ce n'était pas le cas, sinon la réponse est annulée. */
    @Volatile private var geste = 0L

    fun basculer(dose: Dose) = viewModelScope.launch {
        geste = System.nanoTime()
        if (dose.statut == Statut.PRIS) depot.annuler(dose, stockAuto)
        else depot.marquerPris(dose, stockAuto = stockAuto)
        android.util.Log.i("PilulierMesure", "ecriture finie en ${(System.nanoTime() - geste) / 1_000_000} ms")
    }

    fun marquerPris(dose: Dose, heure: LocalTime? = null) = viewModelScope.launch {
        depot.marquerPris(dose, heure?.let { LocalDateTime.of(dose.date, it) } ?: LocalDateTime.now(), stockAuto)
        dire(Message(R.string.prise_enregistree))
    }

    fun sauter(dose: Dose) = viewModelScope.launch {
        depot.marquerSaute(dose, stockAuto)
        dire(Message(R.string.prise_sautee))
    }

    /* -------------------------------------------------------------- TOURNÉE */

    /** Tous les carnets, pour la tournée de qui suit plusieurs personnes. */
    suspend fun carnets() = depot.carnets()

    fun transmissions(profilId: Long) = depot.transmissions(profilId)
    suspend fun transmissionsDepuis(depuis: Long) = depot.transmissionsDepuis(depuis)
    fun noterTransmission(t: com.rachk02.pilulier.donnees.Transmission) = viewModelScope.launch {
        depot.noterTransmission(t); dire(Message(R.string.trn_notee))
    }
    fun supprimerTransmission(id: Long) = viewModelScope.launch { depot.supprimerTransmission(id) }

    fun annuler(dose: Dose) = viewModelScope.launch {
        depot.annuler(dose, stockAuto)
        dire(Message(R.string.prise_annulee))
    }

    fun toutValider(doses: List<Dose>) = viewModelScope.launch {
        val aFaire = doses.filter { it.statut != Statut.PRIS }
        for (d in aFaire) depot.marquerPris(d, stockAuto = stockAuto)
        dire(Message(pluriel = R.plurals.prises_enregistrees, n = aFaire.size))
    }

    /* ----------------------------------------------------------- MEDICAMENTS */

    fun enregistrer(med: Medicament, plans: List<Plan>) = viewModelScope.launch {
        depot.enregistrerMedicament(med, plans)
    }

    fun supprimer(medId: Long) = viewModelScope.launch { depot.supprimerMedicament(medId) }

    /** Garde la copie d'une photo de boîte ; rend son nom, cité ensuite par le médicament. */
    suspend fun garderPhoto(jpeg: ByteArray): String? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { depot.photos?.ecrire(jpeg) }

    fun fichierPhoto(nom: String): java.io.File? = depot.photos?.fichier(nom)

    suspend fun medicamentsSaisis(): List<com.rachk02.pilulier.donnees.Medicament> = depot.medicamentsSaisis()

    fun annoncer(texte: String) = dire(Message(texteLibre = texte))

    /* --------------------------------------------------------------- PROFILS */

    /** Le profil de la visite d'accueil : créé une fois, renommé si l'on revient en arrière. */
    suspend fun creerOuRenommerProfil(id: Long?, nom: String, relation: String): Long =
        if (id == null) depot.creerProfil(nom, relation)
        else id.also { depot.renommerProfil(it, nom, relation) }

    fun creerProfil(nom: String, relation: String) = viewModelScope.launch { depot.creerProfil(nom, relation) }

    suspend fun chargerExemple(profilId: Long?, choix: Set<String>) = depot.chargerExemple(profilId, choix)

    fun terminerAccueil() = viewModelScope.launch { depot.terminerAccueil() }

    fun choisirProfil(id: Long) = viewModelScope.launch { depot.choisirProfil(id) }
    fun enregistrerProfil(p: Profil) = viewModelScope.launch { depot.enregistrerProfil(p) }
    fun supprimerProfil(id: Long) = viewModelScope.launch { oublierLiaisons(id); depot.supprimerProfil(id) }

    /* --------------------------------------------------------------- RÉGLAGES */

    fun regler(cle: String, valeur: String) = viewModelScope.launch { depot.regler(cle, valeur) }

    /** Les exemples vont dans le carnet ouvert ; sans carnet, un profil de démonstration est créé. */
    fun chargerExemples() = viewModelScope.launch {
        depot.chargerExemple(etat.value?.profil?.id, EXEMPLE_MEDICAMENTS.map { it.med.nom }.toSet())
        dire(Message(R.string.reg_exemples_charges))
    }

    fun toutEffacer() = viewModelScope.launch { oublierLiaisons(null); depot.toutEffacer() }

    suspend fun prixDuDossier(): List<Double> = depot.prixDuDossier()

    /** Sans [facteur], seule l'étiquette change ; [dire] reste muet quand il n'y avait aucun prix à convertir. */
    fun changerDevise(code: String, facteur: Double?, direLeResultat: Boolean = true) = viewModelScope.launch {
        val n = depot.changerDevise(code, facteur)
        if (!direLeResultat) return@launch
        dire(if (facteur != null) Message(pluriel = R.plurals.dev_convertis, n = n) else Message(R.string.dev_garde))
    }

    suspend fun exporter(): String = depot.exporter()

    /** Rend nul si tout s'est bien passé, sinon la raison à dire à l'écran. */
    suspend fun restaurer(texte: String): String? = try {
        depot.restaurer(texte); oublierLiaisons(null); dire(Message(R.string.reg_restaure)); null
    } catch (e: SauvegardeIllisible) {
        e.message
    }

    /* ------------------------------------------------------------------ SUIVI */

    fun changerPeriode(n: Int) { periode.value = n }
    fun noterMesure(m: Mesure) = viewModelScope.launch { depot.noterMesure(m); dire(Message(R.string.suivi_releve_note)) }
    fun supprimerMesure(id: Long) = viewModelScope.launch { depot.supprimerMesure(id) }
    fun noterSymptome(s: Symptome) = viewModelScope.launch { depot.noterSymptome(s); dire(Message(R.string.suivi_ressenti_note)) }
    fun supprimerSymptome(id: Long) = viewModelScope.launch { depot.supprimerSymptome(id) }
    fun annoncer(m: Message) = dire(m)
}
