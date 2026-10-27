package com.rachk02.pilulier

import android.app.Application
import com.rachk02.pilulier.domaine.Repertoire
import com.rachk02.pilulier.donnees.BaseDePilulier
import com.rachk02.pilulier.donnees.Depot
import com.rachk02.pilulier.donnees.Photos
import com.rachk02.pilulier.rappels.Rappels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/*
 * Le dépôt garde bdpm.tsv.gz ; à l'emballage, Android décompresse les .gz d'assets et les range sous le
 * nom sans .gz (l'APK les recompresse à sa façon). D'où ce nom-ci.
 */
private const val REPERTOIRE = "bdpm.tsv"
private const val FICHES = "bdpm_fiches.tsv"

class PilulierApplication : Application() {
    val depot: Depot by lazy { Depot(BaseDePilulier.ouvrir(this), Photos(java.io.File(filesDir, "boites"))) }

    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Le verrou par code et biométrie, à part de la base. */
    val verrou: com.rachk02.pilulier.verrou.Verrou by lazy { com.rachk02.pilulier.verrou.Verrou(this) }

    /*
     * Le répertoire des médicaments, lu à la première ouverture d'une fiche et non au lancement : le
     * démarrage est déjà lent sur un téléphone modeste. Nul si le fichier embarqué est illisible ; la
     * saisie reste alors possible, sans suggestions de la base.
     */
    val repertoire: Deferred<Repertoire?> by lazy {
        portee.async(Dispatchers.Default) {
            val debut = System.currentTimeMillis()
            runCatching {
                assets.open(REPERTOIRE).bufferedReader(Charsets.UTF_8).useLines { Repertoire.lire(it) }
            }.onSuccess { android.util.Log.i("Pilulier", "répertoire lu en ${System.currentTimeMillis() - debut} ms") }.onFailure { android.util.Log.e("Pilulier", "répertoire illisible", it) }.getOrNull()
        }
    }

    /** Les fiches de la base (laboratoire, délivrance, ruptures...), lues à la première fiche montrée. */
    val fiches: Deferred<com.rachk02.pilulier.domaine.Fiches?> by lazy {
        portee.async(Dispatchers.Default) {
            val debut = System.currentTimeMillis()
            runCatching {
                assets.open(FICHES).bufferedReader(Charsets.UTF_8).useLines { com.rachk02.pilulier.domaine.Fiches.lire(it) }
            }.onSuccess { android.util.Log.i("Pilulier", "fiches lues en ${System.currentTimeMillis() - debut} ms") }
                .onFailure { android.util.Log.e("Pilulier", "fiches illisibles", it) }.getOrNull()
        }
    }

    /*
     * Toute écriture qui touche un horaire réarme les rappels : prise validée, médicament ajouté ou retiré,
     * profil changé, sauvegarde restaurée. On s'accroche à la base elle-même plutôt qu'à chaque écran :
     * c'est un endroit, pas quinze, donc aucun chemin d'écriture ne peut être oublié.
     */
    /** La date de mise à jour du répertoire, lue dans son en-tête seul, sans charger la base. */
    suspend fun majRepertoire(): String? = kotlinx.coroutines.withContext(Dispatchers.IO) {
        runCatching {
            assets.open(REPERTOIRE).bufferedReader(Charsets.UTF_8).useLines { l ->
                Repertoire.lire(l.takeWhile { it.startsWith("#") }).miseAJour
            }
        }.getOrNull()
    }

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        Rappels.creerCanal(this)
        /* Les fichiers temporaires (exports, PDF, dernière photo) ne restent pas : plus d'un jour, on les efface. */
        portee.launch {
            val limite = System.currentTimeMillis() - 24 * 3_600_000L
            listOf("export", "impressions", "prise").map { java.io.File(cacheDir, it) }
                .flatMap { it.listFiles()?.toList().orEmpty() }.filter { it.isFile && it.lastModified() < limite }
                .forEach { it.delete() }
        }
        portee.launch { depot.changements().debounce(800).collect {
            /* Un échec ne doit pas arrêter l'écoute ; il est écrit au journal du système pour être vu. */
            runCatching { Rappels.armer(this@PilulierApplication) }
                .onSuccess { android.util.Log.i("Pilulier", "rappels armés : $it") }
                .onFailure { android.util.Log.e("Pilulier", "armement impossible", it) }
        } }
        /* Le suivi à distance : chaque changement qu'un proche doit voir part, chiffré, quelques secondes
           après. Sans liaison, rien ne part : publierTout ne fait rien. */
        portee.launch { depot.changementsDuSuivi().debounce(5_000).collect {
            runCatching { com.rachk02.pilulier.reseau.SuiviDistance.publierTout(this@PilulierApplication) }
        } }
    }
}
