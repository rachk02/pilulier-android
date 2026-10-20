package com.rachk02.pilulier

import android.app.Application
import com.rachk02.pilulier.donnees.BaseDePilulier
import com.rachk02.pilulier.donnees.Depot
import com.rachk02.pilulier.donnees.Photos
import com.rachk02.pilulier.rappels.Rappels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

class PilulierApplication : Application() {
    val depot: Depot by lazy { Depot(BaseDePilulier.ouvrir(this), Photos(java.io.File(filesDir, "boites"))) }

    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /*
     * Toute écriture qui touche un horaire réarme les rappels : prise validée, médicament ajouté ou retiré,
     * profil changé, sauvegarde restaurée. On s'accroche à la base elle-même plutôt qu'à chaque écran :
     * c'est un endroit, pas quinze, donc aucun chemin d'écriture ne peut être oublié.
     */
    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        Rappels.creerCanal(this)
        portee.launch { depot.changements().debounce(800).collect {
            /* Un échec ne doit pas arrêter l'écoute ; il est écrit au journal du système pour être vu. */
            runCatching { Rappels.armer(this@PilulierApplication) }
                .onSuccess { android.util.Log.i("Pilulier", "rappels armés : $it") }
                .onFailure { android.util.Log.e("Pilulier", "armement impossible", it) }
        } }
    }
}
