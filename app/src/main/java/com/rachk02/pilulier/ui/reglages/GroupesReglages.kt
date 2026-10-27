package com.rachk02.pilulier.ui.reglages

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.normaliser
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut

/*
 * Les réglages rangés comme ceux d'un téléphone : une liste de groupes, chacun ouvrant sa page, et une
 * recherche au-dessus. La recherche porte sur le nom de chaque ligne et sur quelques mots qu'on tape
 * naturellement (« mot de passe », « alarme ») ; elle mène au groupe qui la contient.
 */
enum class Groupe(@StringRes val titre: Int, @StringRes val resume: Int, @DrawableRes val icone: Int) {
    AFFICHAGE(R.string.grp_affichage, R.string.grp_affichage_detail, R.drawable.ic_lune),
    RAPPELS(R.string.grp_rappels, R.string.grp_rappels_detail, R.drawable.ic_cloche),
    SECURITE(R.string.grp_securite, R.string.grp_securite_detail, R.drawable.ic_cadenas),
    PERSONNES(R.string.grp_personnes, R.string.grp_personnes_detail, R.drawable.ic_personnes),
    TRAITEMENT(R.string.grp_traitement, R.string.grp_traitement_detail, R.drawable.ic_boite),
    URGENCE(R.string.grp_urgence, R.string.grp_urgence_detail, R.drawable.ic_bouclier),
    DONNEES(R.string.grp_donnees, R.string.grp_donnees_detail, R.drawable.ic_telecharger),
    A_PROPOS(R.string.grp_a_propos, R.string.grp_a_propos_detail, R.drawable.ic_info),
}

/** Une ligne cherchable : son nom tel qu'il s'affiche, des mots de plus, et son groupe. */
private data class Entree(@StringRes val libelle: Int, val groupe: Groupe, val mots: String = "")

private val INDEX = listOf(
    Entree(R.string.reg_theme, Groupe.AFFICHAGE, "clair sombre nuit couleur"),
    Entree(R.string.reg_taille, Groupe.AFFICHAGE, "police grand texte lire"),
    Entree(R.string.reg_contraste, Groupe.AFFICHAGE, "voir lisible"),
    Entree(R.string.reg_simple_ecran, Groupe.AFFICHAGE, "mode simple personne agee"),
    Entree(R.string.reg_simple_sortie, Groupe.AFFICHAGE, "mode simple quitter"),
    Entree(R.string.reg_fenetre, Groupe.RAPPELS, "retard oubli delai"),
    Entree(R.string.son_titre, Groupe.RAPPELS, "sonnerie son alarme volume"),
    Entree(R.string.sys_notifications, Groupe.RAPPELS, "autorisation"),
    Entree(R.string.sys_exacte, Groupe.RAPPELS, "alarme autorisation heure"),
    Entree(R.string.sys_plein_ecran, Groupe.RAPPELS, "ecran verrouille autorisation"),
    Entree(R.string.sys_tester, Groupe.RAPPELS, "essai alarme sonnerie"),
    Entree(R.string.voix_annoncer, Groupe.RAPPELS, "voix parler haute"),
    Entree(R.string.voix_debit, Groupe.RAPPELS, "voix vitesse lent"),
    Entree(R.string.vrr_activer, Groupe.SECURITE, "code mot de passe verrou protection"),
    Entree(R.string.vrr_discretion, Groupe.SECURITE, "ecran verrouille notification cacher masquer"),
    Entree(R.string.vrr_changer, Groupe.SECURITE, "code mot de passe"),
    Entree(R.string.vrr_biometrie, Groupe.SECURITE, "empreinte doigt visage biometrie"),
    Entree(R.string.reg_profils, Groupe.PERSONNES, "personne carnet profil"),
    Entree(R.string.reg_ajouter_profil, Groupe.PERSONNES, "personne carnet nouveau"),
    Entree(R.string.reg_proche, Groupe.PERSONNES, "whatsapp famille bulletin numero"),
    Entree(R.string.sd_section, Groupe.PERSONNES, "distance partager liaison qr code famille"),
    Entree(R.string.sd_suivre, Groupe.PERSONNES, "distance proche famille qr code"),
    Entree(R.string.reg_stock, Groupe.TRAITEMENT, "boite comprime decompte"),
    Entree(R.string.reg_devise, Groupe.TRAITEMENT, "prix argent monnaie fcfa euro"),
    Entree(R.string.reg_glycemie, Groupe.TRAITEMENT, "sucre diabete unite mmol"),
    Entree(R.string.urg_titre, Groupe.URGENCE, "secours qr carte allergie"),
    Entree(R.string.reg_consignes, Groupe.URGENCE, "conseils"),
    Entree(R.string.reg_sauvegarder, Groupe.DONNEES, "sauvegarde fichier mot de passe chiffrer"),
    Entree(R.string.reg_restaurer, Groupe.DONNEES, "sauvegarde fichier recuperer importer ancien"),
    Entree(R.string.reg_agenda, Groupe.DONNEES, "calendrier ics"),
    Entree(R.string.reg_exemples, Groupe.DONNEES, "demonstration essai"),
    Entree(R.string.reg_effacer, Groupe.DONNEES, "supprimer remettre zero"),
    Entree(R.string.reg_confidentialite, Groupe.A_PROPOS, "donnees vie privee internet serveur"),
    Entree(R.string.reg_repertoire, Groupe.A_PROPOS, "base medicaments bdpm pays etranger belgique canada espagne etats-unis sources licence"),
    Entree(R.string.reg_version, Groupe.A_PROPOS, "numero"),
    Entree(R.string.maj_chercher, Groupe.A_PROPOS, "mise a jour nouvelle version telecharger"),
)

/** Le champ de recherche, en tête de la liste des groupes. */
@Composable
fun ChampRecherche(texte: String, changer: (String) -> Unit) {
    OutlinedTextField(texte, changer, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(stringResource(R.string.grp_rechercher)) },
        leadingIcon = { androidx.compose.material3.Icon(painterResource(R.drawable.ic_loupe), null) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search))
}

/** La liste des groupes. */
@Composable
fun ListeGroupes(ouvrir: (Groupe) -> Unit) {
    Column(Modifier.fillMaxWidth().cadre()) {
        Groupe.entries.forEachIndexed { i, g ->
            if (i > 0) Filet()
            LigneReglage(stringResource(g.titre), stringResource(g.resume), g.icone, { ouvrir(g) })
        }
    }
}

/** Les lignes qui répondent à la recherche, chacune menant à son groupe. */
@Composable
fun ResultatsRecherche(texte: String, ouvrir: (Groupe) -> Unit) {
    val q = normaliser(texte).trim()
    val trouvees = INDEX.map { it to stringResource(it.libelle) }.filter { (e, libelle) ->
        val dans = normaliser("$libelle ${e.mots} ${stringResourceSansComposition(e.groupe)}")
        q.split(' ').filter { it.isNotEmpty() }.all { it in dans }
    }
    if (trouvees.isEmpty()) {
        Text(stringResource(R.string.grp_aucun), style = MaterialTheme.typography.bodyMedium, color = LocalCouleursStatut.current.repere)
        return
    }
    Column(Modifier.fillMaxWidth().cadre()) {
        trouvees.forEachIndexed { i, (e, libelle) ->
            if (i > 0) Filet()
            LigneReglage(libelle, stringResource(e.groupe.titre), e.groupe.icone, { ouvrir(e.groupe) })
        }
    }
}

/* Le nom du groupe compte dans la recherche (« rappels » trouve toutes les lignes des rappels). */
private fun stringResourceSansComposition(g: Groupe) = g.name.lowercase().replace('_', ' ')

/** L'en-tête d'un groupe ouvert : revenir à la liste. */
@Composable
fun EnteteGroupe(g: Groupe, revenir: () -> Unit) {
    Column {
        BoutonDiscret(stringResource(R.string.grp_tous), revenir)
        Text(stringResource(g.titre), style = MaterialTheme.typography.headlineSmall)
    }
}
