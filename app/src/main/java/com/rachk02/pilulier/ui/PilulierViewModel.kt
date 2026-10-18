package com.rachk02.pilulier.ui

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rachk02.pilulier.R
import com.rachk02.pilulier.donnees.Depot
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
data class Message(@StringRes val texte: Int = 0, @PluralsRes val pluriel: Int = 0, val n: Int = 0)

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
) {
    val estAujourdhui: Boolean get() = date == maintenant.toLocalDate()
    val stocksBas: List<Medicament> get() = traitement.filter { it.stockBas }.map { it.med }
}

private data class Donnees(
    val reglages: Reglages,
    val profils: List<Profil>,
    val profil: Profil?,
    val meds: List<Medicament> = emptyList(),
    val plans: List<Plan> = emptyList(),
    val prises: List<Prise> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class PilulierViewModel(private val depot: Depot) : ViewModel() {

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
            else combine(depot.medicaments(p.id), depot.plans(p.id), depot.prises(p.id)) { m, pl, pr ->
                Donnees(r, ps, p, m.sortedWith(parNom), pl, pr)
            }
        }

    val etat: StateFlow<EtatApp?> = combine(donnees, horloge, jourChoisi) { d, maintenant, jour ->
        calculer(d, maintenant, jour ?: maintenant.toLocalDate())
    }.flowOn(Dispatchers.Default) /* la série remonte jusqu'à un an : hors du fil de l'écran */
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun calculer(d: Donnees, maintenant: LocalDateTime, date: LocalDate): EtatApp {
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
    fun basculer(dose: Dose) = viewModelScope.launch {
        if (dose.statut == Statut.PRIS) depot.annuler(dose, stockAuto)
        else depot.marquerPris(dose, stockAuto = stockAuto)
    }

    fun marquerPris(dose: Dose, heure: LocalTime? = null) = viewModelScope.launch {
        depot.marquerPris(dose, heure?.let { LocalDateTime.of(dose.date, it) } ?: LocalDateTime.now(), stockAuto)
        dire(Message(R.string.prise_enregistree))
    }

    fun sauter(dose: Dose) = viewModelScope.launch {
        depot.marquerSaute(dose, stockAuto)
        dire(Message(R.string.prise_sautee))
    }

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

    /* --------------------------------------------------------------- PROFILS */

    /** Le profil de la visite d'accueil : créé une fois, renommé si l'on revient en arrière. */
    suspend fun creerOuRenommerProfil(id: Long?, nom: String, relation: String): Long =
        if (id == null) depot.creerProfil(nom, relation)
        else id.also { depot.renommerProfil(it, nom, relation) }

    fun creerProfil(nom: String, relation: String) = viewModelScope.launch { depot.creerProfil(nom, relation) }

    suspend fun chargerExemple(profilId: Long?, choix: Set<String>) = depot.chargerExemple(profilId, choix)

    fun terminerAccueil() = viewModelScope.launch { depot.terminerAccueil() }
}
