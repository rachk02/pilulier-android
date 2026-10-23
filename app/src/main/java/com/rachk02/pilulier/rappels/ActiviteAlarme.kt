package com.rachk02.pilulier.rappels

import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Creneau
import com.rachk02.pilulier.domaine.Dose
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.boitePerimee
import com.rachk02.pilulier.domaine.dureeRestante
import com.rachk02.pilulier.domaine.phraseRappel
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.espaceLeger
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.PilulierTheme
import com.rachk02.pilulier.ui.theme.Planche
import com.rachk02.pilulier.ui.traitement.imageDe
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/*
 * L'écran de rappel (alarm.js, buildOverlay ; capture 18) : en négatif, l'heure en grand, une ligne par
 * médicament. C'est une activité à part, et non l'application : affichée par-dessus l'écran verrouillé,
 * elle ne montre que le créneau, jamais le reste du carnet.
 */
class ActiviteAlarme : ComponentActivity() {

    /*
     * Quand l'écran s'ouvre, il prend la sonnerie à son compte : la notification se tait, l'écran sonne
     * avec la sonnerie de réveil et s'interrompt le temps de l'annonce, sans quoi la voix serait couverte.
     * Quitté sans réponse (bouton d'accueil, écran éteint), il rend la main à la notification, qui
     * reprend : un rappel ne doit pas se taire parce qu'on l'a perdu de vue.
     */
    private var sonnerie: android.media.MediaPlayer? = null
    private var voix: Voix? = null
    private val fil = Handler(Looper.getMainLooper())
    private var repondu = false
    private var creneauAffiche: Creneau? = null
    private var fenetre = 90L

    private fun sonner() {
        if (repondu) return
        /* La sonnerie choisie, en boucle, au volume des alarmes ; si elle ne s'ouvre pas, celle du téléphone. */
        val r = sonnerie ?: (Sonneries.lecteur(this, Sonneries.choisie(this), boucle = true)
            ?: Sonneries.lecteur(this, Sonnerie.TELEPHONE, boucle = true))
        sonnerie = r
        if (r?.isPlaying == false) r.start()
    }

    /* En pause plutôt qu'arrêtée : la voix l'interrompt, puis elle reprend. */
    private fun silence() { sonnerie?.takeIf { it.isPlaying }?.pause() }

    /*
     * L'annonce passe après une seconde de sonnerie : on entend d'abord qu'il se passe quelque chose. La
     * sonnerie ne s'arrête qu'au premier mot, pas avant : le moteur met parfois quelques secondes à
     * répondre, et ce silence-là ferait croire que le rappel s'est tu.
     */
    private fun annoncer(texte: String, debit: Float) {
        fil.postDelayed({ if (!repondu) voix?.dire(texte, debit) }, 1400)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        /* Par-dessus l'écran verrouillé, écran allumé : il n'y a rien à déverrouiller quand l'heure arrive. */
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val profil = intent.getLongExtra(Rappels.EXTRA_PROFIL, 0)
        val date = runCatching { LocalDate.parse(intent.getStringExtra(Rappels.EXTRA_DATE)) }.getOrNull()
        val heure = runCatching { LocalTime.parse(intent.getStringExtra(Rappels.EXTRA_HEURE)) }.getOrNull()
        if (date == null || heure == null) { finish(); return }
        val cle = Rappels.cle(profil, date, heure)
        val depot = Rappels.depot(this)
        voix = Voix(this, avant = { fil.post { silence() } }, apres = { fil.post { sonner() } })

        setContent {
            var creneau by remember { mutableStateOf<Creneau?>(null) }
            var masque by remember { mutableStateOf(Discretion.masquer(this@ActiviteAlarme)) }
            var plusieurs by remember { mutableStateOf(false) }
            var echelle by remember { mutableStateOf(1f) }
            var parle by remember { mutableStateOf(false) }
            var debit by remember { mutableStateOf(0.9f) }
            var version by remember { mutableIntStateOf(0) }
            val portee = rememberCoroutineScope()
            LaunchedEffect(version) {
                val carnets = depot.carnets()
                val r = depot.reglagesActuels()
                plusieurs = carnets.profils.size > 1
                echelle = r.taille.echelle
                parle = r.voix
                debit = r.debitVoix
                fenetre = carnets.fenetreMinutes
                val premier = creneau == null
                creneau = carnets.creneau(profil, date, heure, LocalDateTime.now())
                creneauAffiche = creneau
                /* Tout a été pris entre-temps : il n'y a plus rien à rappeler. */
                if (creneau == null) { repondu = true; silence(); Rappels.taire(this@ActiviteAlarme, cle); finish() }
                else if (premier) {
                    Rappels.taire(this@ActiviteAlarme, cle)
                    sonner()
                    /* En discrétion, la voix ne dit pas les noms tant que le téléphone est verrouillé. */
                    if (parle && !masque) annoncer(phraseRappel(creneau!!, plusieurs), debit)
                    /* La sonnerie s'arrête avec la fenêtre de rappel, quand la prise passe en retard. */
                    fil.postDelayed({ silence() }, dureeRestante(creneau!!, LocalDateTime.now(), fenetre))
                }
            }
            fun fermer() { repondu = true; silence(); voix?.taire(); Rappels.taire(this@ActiviteAlarme, cle); finish() }

            PilulierTheme(darkTheme = true, echelleTexte = echelle) {
                creneau?.let { cr ->
                    EcranAlarme(
                        cr, plusieurs, masque,
                        voir = { demanderDeverrouillage { masque = false } },
                        photo = { nom -> depot.photos?.fichier(nom) },
                        prendre = { d -> portee.launch {
                            depot.marquerPris(d, LocalDateTime.now(), depot.reglagesActuels().stockAuto); version++
                        } },
                        toutPrendre = { lifecycleScope.launch {
                            val stock = depot.reglagesActuels().stockAuto
                            cr.doses.forEach { depot.marquerPris(it, LocalDateTime.now(), stock) }
                            fermer()
                        } },
                        reporter = { Rappels.reporter(this@ActiviteAlarme, profil, date, heure); fermer() },
                        fermer = ::fermer,
                        repeter = if (parle && voix?.etat != Voix.Etat.ABSENTE) ({ annoncer(phraseRappel(cr, plusieurs), debit) }) else null,
                    )
                }
            }
        }
    }

    /** Demande le déverrouillage du téléphone (code, empreinte), puis montre le détail du rappel. */
    private fun demanderDeverrouillage(apres: () -> Unit) {
        val km = getSystemService(android.app.KeyguardManager::class.java) ?: return
        km.requestDismissKeyguard(this, object : android.app.KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = apres()
        })
    }

    override fun onStop() {
        super.onStop()
        if (repondu || isChangingConfigurations) return
        silence(); voix?.taire()
        creneauAffiche?.let { Rappels.notifier(this, it, fenetre) }
        repondu = true
        finish()
    }

    override fun onDestroy() {
        fil.removeCallbacksAndMessages(null)
        sonnerie?.release(); sonnerie = null
        voix?.fermer()
        super.onDestroy()
    }
}

@Composable
private fun EcranAlarme(
    cr: Creneau, plusieurs: Boolean, masque: Boolean, voir: () -> Unit, photo: (String) -> File?, prendre: (Dose) -> Unit, toutPrendre: () -> Unit, reporter: () -> Unit, fermer: () -> Unit,
    repeter: (() -> Unit)?,
) {
    val c = MaterialTheme.colorScheme
    val repere = LocalCouleursStatut.current.repere
    Column(
        Modifier.fillMaxSize().background(c.background).safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Planche.marge, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(76.dp).border(Planche.filetAppuye, c.onSurface), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_cloche), null, tint = c.onSurface, modifier = Modifier.size(40.dp))
        }
        Text(cr.heure.format(HH_MM), color = c.onSurface,
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 84.sp, lineHeight = 92.sp))
        MicroLibelle(
            if (plusieurs && !masque) stringResource(R.string.rappel_c_est_l_heure_de, cr.profil.nom) else stringResource(R.string.repere_maintenant),
            couleur = repere,
        )
        if (masque) {
            /* Le détail attend le déverrouillage : valider sans voir quoi serait une erreur. */
            Text(stringResource(R.string.rappel_discret_detail, cr.doses.size), style = MaterialTheme.typography.titleMedium,
                color = c.onSurface, textAlign = TextAlign.Center)
            BoutonPrincipal(stringResource(R.string.rappel_voir), voir, Modifier.fillMaxWidth().heightIn(min = 64.dp),
                icone = R.drawable.ic_cadenas)
        } else {
            Column(Modifier.fillMaxWidth().cadre(fond = c.background)) {
                cr.doses.forEachIndexed { i, d ->
                    if (i > 0) Filet()
                    LigneAlarme(d, d.med.photo.takeIf { it.isNotBlank() }?.let(photo)) { prendre(d) }
                }
            }
            BoutonPrincipal(stringResource(R.string.rappel_tout_pris_n, cr.doses.size), toutPrendre,
                Modifier.fillMaxWidth().heightIn(min = 64.dp), icone = R.drawable.ic_valider)
        }
        BoutonSecondaire(stringResource(R.string.rappel_me_rappeler, Rappels.REPORT_MINUTES.toInt()), reporter,
            Modifier.fillMaxWidth(), icone = R.drawable.ic_report)
        if (repeter != null && !masque) BoutonSecondaire(stringResource(R.string.voix_repeter), repeter, Modifier.fillMaxWidth(),
            icone = R.drawable.ic_haut_parleur)
        BoutonDiscret(stringResource(R.string.fermer), fermer)
        Text(stringResource(R.string.rappel_une_partie), style = MaterialTheme.typography.bodySmall, color = repere,
            textAlign = TextAlign.Center)
    }
}

/*
 * Une ligne par médicament : l'appuyer ne valide que celui-là. La photo de la boîte vaut mieux qu'un
 * pictogramme : il y a six boîtes sur la table et il faut prendre la bonne.
 */
@Composable
private fun LigneAlarme(d: Dose, photo: File?, prendre: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val repere = LocalCouleursStatut.current.repere
    var fait by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp)
            .clickable(enabled = !fait, role = Role.Button) { fait = true; prendre() }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val image = imageDe(photo)
        if (image != null) Image(image, null, Modifier.size(64.dp).border(Planche.filet, c.outline).clipToBounds(),
            contentScale = ContentScale.Crop, alpha = if (fait) 0.4f else 1f)
        else Icon(painterResource(d.med.forme.icone), null, tint = if (fait) repere else c.onSurface, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text("${d.med.nom} ${d.med.dosage}".trim(), style = MaterialTheme.typography.titleMedium,
                textDecoration = if (fait) TextDecoration.LineThrough else null, color = if (fait) repere else c.onSurface)
            val reste = listOfNotNull("${formatDose(d.quantite)} ${stringResource(d.med.forme.unite)}",
                if (d.med.repas != Repas.PEU_IMPORTE) stringResource(d.med.repas.libelle) else null)
            Text(reste.joinToString(" · ").capitales(), style = MaterialTheme.typography.bodySmall.espaceLeger(), color = repere)
            if (d.boitePerimee) Text(stringResource(R.string.perimee_court).capitales(),
                style = MaterialTheme.typography.labelLarge.espaceLeger(), color = c.error)
        }
    }
}
