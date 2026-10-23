package com.rachk02.pilulier.ui.suivi

import com.rachk02.pilulier.domaine.de
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Depassement
import com.rachk02.pilulier.domaine.REPERES_ADULTE
import com.rachk02.pilulier.domaine.Seuil
import com.rachk02.pilulier.domaine.Sens
import com.rachk02.pilulier.domaine.TypeMesure
import com.rachk02.pilulier.domaine.cleSeuil
import com.rachk02.pilulier.domaine.depassements
import com.rachk02.pilulier.domaine.depuisAffichage
import com.rachk02.pilulier.domaine.formatMesure
import com.rachk02.pilulier.domaine.nombreAffiche
import com.rachk02.pilulier.domaine.uniteAffichee
import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Choix
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche

/* Les constantes de l'onglet Suivi : le relevé, ses seuils d'alerte, et la phrase qui dit un dépassement. */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeuilleConstantes(titre: String, fermer: () -> Unit, contenu: @Composable () -> Unit) {
    Feuille(titre, rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { contenu() }
    }
}

/** « Saturation sous le seuil fixé (94 %) », « Tension, la basse au-dessus du seuil fixé (90 mmHg) ». */
@Composable
fun phraseDepassement(type: TypeMesure, d: Depassement, mmol: Boolean): String {
    val nom = stringResource(type.libelle) + if (d.secondaire) stringResource(R.string.cst_la_basse) else ""
    val borne = "${nombreAffiche(type, d.borne, mmol)} ${uniteAffichee(type, mmol)}"
    return stringResource(if (d.sens == Sens.TROP_BAS) R.string.cst_sous_seuil else R.string.cst_au_dessus_seuil, nom, borne)
}

private fun lire(t: String): Double? = t.trim().replace(" ", "").replace(',', '.').toDoubleOrNull()

/* ------------------------------------------------------------- RELEVÉ */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeuilleReleve(profil: Profil, seuils: Map<TypeMesure, Seuil>, mmol: Boolean, vm: PilulierViewModel, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var type by remember { mutableStateOf(TypeMesure.TENSION) }
    val valeurs = remember { mutableStateListOf("", "", "") }
    var note by remember { mutableStateOf("") }
    var erreur by remember { mutableStateOf<String?>(null) }
    /* Après l'enregistrement d'une valeur hors des seuils : on le dit, au lieu de fermer sans un mot. */
    var hors by remember { mutableStateOf<Pair<Mesure, List<Depassement>>?>(null) }

    FeuilleConstantes(stringResource(R.string.suivi_nouveau_releve), fermer) {
        val h = hors
        if (h != null) {
            val (m, ds) = h
            Text(formatMesure(m, mmol), style = MaterialTheme.typography.headlineSmall)
            Bandeau(stringResource(R.string.cst_hors_seuil_titre),
                ds.map { phraseDepassement(m.type, it, mmol) }.joinToString("\n") + "\n" + stringResource(R.string.cst_hors_seuil_conseil),
                grave = true)
            if (profil.medecinTelephone.isNotBlank()) {
                BoutonSecondaire(stringResource(R.string.suivi_appeler, profil.medecinNom.ifBlank { stringResource(R.string.suivi_le_medecin) }), {
                    if (!Envois.appeler(contexte, profil.medecinTelephone)) vm.annoncer(Message(R.string.suivi_rien_ouvert))
                }, Modifier.fillMaxWidth(), icone = R.drawable.ic_telephone, danger = true)
            }
            BoutonPrincipal(stringResource(R.string.fermer), fermer, Modifier.fillMaxWidth())
            return@FeuilleConstantes
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TypeMesure.entries.forEach { t ->
                Choix(type == t, stringResource(t.libelle)) { type = t; erreur = null; valeurs.indices.forEach { valeurs[it] = "" } }
            }
        }
        if (type == TypeMesure.DOULEUR) {
            /* Une échelle de 0 à 10, d'une tape : plus sûr qu'un chiffre tapé au clavier. */
            MicroLibelle(stringResource(R.string.cst_douleur_echelle))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..10).forEach { n -> Choix(valeurs[0] == n.toString(), n.toString()) { valeurs[0] = n.toString(); erreur = null } }
            }
        } else {
            val champs = if (type == TypeMesure.TENSION)
                listOf(R.string.suivi_systolique_champ, R.string.suivi_diastolique, R.string.suivi_pouls) else listOf(R.string.suivi_valeur)
            champs.forEachIndexed { i, c ->
                OutlinedTextField(valeurs[i], { valeurs[i] = it; erreur = null }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(c)) }, singleLine = true, isError = erreur != null && i == 0,
                    suffix = { Text(if (i == 2) "bpm" else uniteAffichee(type, mmol)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
        }
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.suivi_note)) },
            placeholder = { Text(stringResource(if (type == TypeMesure.SATURATION) R.string.cst_note_oxygene else R.string.suivi_note_aide)) })
        erreur?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        BoutonPrincipal(stringResource(R.string.enregistrer), {
            val v = valeurs.map(::lire)
            val v1 = v[0]?.let { depuisAffichage(type, it, mmol) }
            if (v1 == null) { erreur = contexte.getString(R.string.suivi_premiere_valeur); return@BoutonPrincipal }
            if (v1 !in type.plausible || (type == TypeMesure.TENSION && v[1] != null && v[1]!! !in 20.0..200.0)) {
                erreur = contexte.getString(R.string.cst_pas_plausible); return@BoutonPrincipal
            }
            val m = Mesure(profilId = profil.id, type = type, v1 = v1,
                v2 = if (type == TypeMesure.TENSION) v[1] else null, v3 = if (type == TypeMesure.TENSION) v[2] else null,
                note = note.trim())
            vm.noterMesure(m)
            val ds = depassements(m, seuils[type])
            if (ds.isEmpty()) fermer() else hors = m to ds
        }, Modifier.fillMaxWidth())
        val s = seuils[type]
        Text(if (s == null) stringResource(R.string.cst_sans_seuil) else stringResource(R.string.cst_seuil_actuel, texteSeuil(type, s, mmol)),
            style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere)
    }
}

/** « 90 à 140 / 60 à 90 mmHg », « au moins 94 % », « au plus 3/10 ». */
@Composable
fun texteSeuil(type: TypeMesure, s: Seuil, mmol: Boolean): String {
    val u = uniteAffichee(type, mmol)
    @Composable
    fun borne(bas: Double?, haut: Double?): String? = when {
        bas != null && haut != null -> stringResource(R.string.cst_de_a, nombreAffiche(type, bas, mmol), nombreAffiche(type, haut, mmol))
        bas != null -> stringResource(R.string.cst_au_moins, nombreAffiche(type, bas, mmol))
        haut != null -> stringResource(R.string.cst_au_plus, nombreAffiche(type, haut, mmol))
        else -> null
    }
    return listOfNotNull(borne(s.bas, s.haut), if (type == TypeMesure.TENSION) borne(s.bas2, s.haut2) else null)
        .joinToString(" / ") + " $u"
}

/* ------------------------------------------------------------- SEUILS */
/*
 * Les seuils d'alerte d'une personne. Vides au départ : l'application ne juge rien seule. Les repères
 * usuels de l'adulte se reprennent d'une tape, et restent à adapter avec le médecin.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeuilleSeuils(profil: Profil, seuils: Map<TypeMesure, Seuil>, mmol: Boolean, vm: PilulierViewModel, fermer: () -> Unit) {
    val types = TypeMesure.entries.filter { it != TypeMesure.POIDS && it != TypeMesure.TAILLE }
    /* Les champs, dans l'unité d'affichage : 4 par constante (bas, haut, et pour la tension la basse). */
    val champs = remember {
        mutableStateMapOf<String, String>().apply {
            types.forEach { t ->
                val s = seuils[t]
                fun f(v: Double?) = v?.let { nombreAffiche(t, it, mmol) }.orEmpty()
                put("${t.name}.0", f(s?.bas)); put("${t.name}.1", f(s?.haut))
                put("${t.name}.2", f(s?.bas2)); put("${t.name}.3", f(s?.haut2))
            }
        }
    }
    FeuilleConstantes(stringResource(R.string.cst_seuils_titre, de(profil.nom)), fermer) {
        Text(stringResource(R.string.cst_seuils_aide), style = MaterialTheme.typography.bodyMedium)
        types.forEachIndexed { i, t ->
            if (i > 0) Filet()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                /* L'unité à part : le micro-libellé passe en capitales, et « mmHg » n'est pas « MMHG ». */
                Column(Modifier.weight(1f).padding(top = 8.dp)) {
                    MicroLibelle(stringResource(t.libelle))
                    Text(uniteAffichee(t, mmol), style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere)
                }
                REPERES_ADULTE[t]?.let { r ->
                    BoutonSecondaire(stringResource(R.string.cst_reperes), {
                        fun f(v: Double?) = v?.let { nombreAffiche(t, it, mmol) }.orEmpty()
                        champs["${t.name}.0"] = f(r.bas); champs["${t.name}.1"] = f(r.haut)
                        champs["${t.name}.2"] = f(r.bas2); champs["${t.name}.3"] = f(r.haut2)
                    })
                }
            }
            val lignes = if (t == TypeMesure.TENSION) listOf(0 to R.string.cst_haute, 2 to R.string.cst_basse_tension) else listOf(0 to null)
            lignes.forEach { (k, titre) ->
                titre?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (t != TypeMesure.DOULEUR) OutlinedTextField(champs["${t.name}.$k"].orEmpty(), { champs["${t.name}.$k"] = it },
                        Modifier.weight(1f), label = { Text(stringResource(R.string.cst_alerte_sous)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    if (t != TypeMesure.SATURATION) OutlinedTextField(champs["${t.name}.${k + 1}"].orEmpty(), { champs["${t.name}.${k + 1}"] = it },
                        Modifier.weight(1f), label = { Text(stringResource(R.string.cst_alerte_au_dessus)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            }
        }
        Bandeau(stringResource(R.string.cst_reperes_titre), stringResource(R.string.cst_reperes_detail), icone = R.drawable.ic_info)
        BoutonPrincipal(stringResource(R.string.enregistrer), {
            types.forEach { t ->
                fun v(k: Int) = lire(champs["${t.name}.$k"].orEmpty())?.let { depuisAffichage(t, it, mmol) }
                val s = Seuil(v(0), v(1), if (t == TypeMesure.TENSION) v(2) else null, if (t == TypeMesure.TENSION) v(3) else null)
                vm.regler(cleSeuil(profil.id, t), if (s.vide) "" else s.encoder())
            }
            vm.annoncer(Message(R.string.cst_seuils_enregistres))
            fermer()
        }, Modifier.fillMaxWidth())
    }
}
