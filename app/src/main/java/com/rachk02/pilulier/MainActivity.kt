package com.rachk02.pilulier

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rachk02.pilulier.donnees.ChoixTheme
import com.rachk02.pilulier.ui.PilulierApp
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.theme.PilulierTheme
import com.rachk02.pilulier.verrou.EcranVerrou

class MainActivity : ComponentActivity() {
    private val vm: PilulierViewModel by viewModels {
        viewModelFactory { initializer {
            PilulierViewModel((application as PilulierApplication).depot) { id ->
                runCatching { com.rachk02.pilulier.reseau.SuiviDistance.oublier(application, id) }
            }
        } }
    }

    private val verrou get() = (application as PilulierApplication).verrou

    override fun onStart() {
        super.onStart(); verrou.revient()
        /* Seulement si l'utilisateur l'a choisi, et une fois par semaine au plus. */
        lifecycleScope.launch { runCatching { com.rachk02.pilulier.reseau.MiseAJour.siLeMoment(this@MainActivity) } }
        lifecycleScope.launch { runCatching { com.rachk02.pilulier.reseau.SuiviDistance.publierTout(this@MainActivity) } }
    }

    override fun onStop() { super.onStop(); if (!isChangingConfigurations) verrou.quitte() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val r by vm.reglages.collectAsStateWithLifecycle()
            val systeme = isSystemInDarkTheme()
            val sombre = when (r?.theme) {
                ChoixTheme.CLAIR -> false
                ChoixTheme.SOMBRE -> true
                else -> systeme
            }
            /* Les icônes de la barre d'état suivent le thème choisi, pas celui du téléphone : sans quoi un
               thème clair forcé sur un téléphone en mode sombre laisse des icônes claires sur le kaki. */
            DisposableEffect(sombre) {
                val style = if (sombre) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            PilulierTheme(darkTheme = sombre, contraste = r?.contraste ?: false, echelleTexte = r?.taille?.echelle ?: 1f) {
                PilulierApp(vm)
                /* Le verrou se pose par-dessus : ce qui était ouvert reste intact derrière lui. */
                if (verrou.verrouille) EcranVerrou(verrou) { vm.toutEffacer() }
            }
        }
    }
}
