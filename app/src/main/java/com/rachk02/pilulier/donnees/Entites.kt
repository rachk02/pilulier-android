package com.rachk02.pilulier.donnees

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rachk02.pilulier.domaine.Forme
import com.rachk02.pilulier.domaine.Horaire
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.StatutEnregistre
import com.rachk02.pilulier.domaine.TypeMesure
import com.rachk02.pilulier.domaine.TypePlan
import java.time.LocalDate

/*
 * Les tables reprennent celles de l'ancien Pilulier (schema.js). Seules les colonnes dont un écran a
 * besoin aujourd'hui sont là ; les autres (photos, GTIN, mesures, symptômes) viendront avec leur écran,
 * par une migration, plutôt que d'exister vides.
 */

@Entity(tableName = "profils")
data class Profil(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val relation: String = "",
    val notes: String = "",
    val medecinNom: String = "",
    val medecinTelephone: String = "",
    val pharmacieNom: String = "",
    val pharmacieTelephone: String = "",
    val archive: Boolean = false,
    val creeLe: Long = System.currentTimeMillis(),
    /* v3 : ce que demande la fiche d'urgence. Valeurs par défaut en base pour la migration. */
    val naissance: LocalDate? = null,
    /** « M », « F » ou vide. */
    @ColumnInfo(defaultValue = "") val sexe: String = "",
    @ColumnInfo(defaultValue = "") val groupeSanguin: String = "",
    val poidsKg: Double? = null,
    @ColumnInfo(defaultValue = "") val allergies: String = "",
    /**
     * « Aucune allergie connue », affirmé par l'utilisateur. Un champ vide ne le dit pas : sur une fiche
     * lue par les secours, l'ancien imprimait « Aucune connue » pour un champ simplement laissé vide.
     */
    @ColumnInfo(defaultValue = "0") val aucuneAllergie: Boolean = false,
    @ColumnInfo(defaultValue = "") val pathologies: String = "",
    @ColumnInfo(defaultValue = "") val urgenceNom: String = "",
    @ColumnInfo(defaultValue = "") val urgenceTelephone: String = "",
    /* v6 : le portrait (avatars.js). « doodle » : un visage dessiné, la graine dans [avatarValeur] ;
       « initials » ; « photo » : le nom du fichier dans filesDir/boites ; vide : un visage tiré du nom. */
    @ColumnInfo(defaultValue = "") val avatarType: String = "",
    @ColumnInfo(defaultValue = "") val avatarValeur: String = "",
)

@Entity(
    tableName = "medicaments",
    foreignKeys = [ForeignKey(
        entity = Profil::class, parentColumns = ["id"], childColumns = ["profilId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("profilId")],
)
data class Medicament(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profilId: Long,
    val nom: String,
    val dci: String = "",
    val forme: Forme = Forme.COMPRIME,
    val dosage: String = "",
    /* Gardée pour relire les sauvegardes, jamais affichée : l'utilisateur a retiré les barres de
       couleur à gauche des médicaments (2026-10-20) et ne veut les voir nulle part. */
    val couleur: Long = COULEURS_MEDICAMENT.first(),
    val consignes: String = "",
    val repas: Repas = Repas.PEU_IMPORTE,
    val notes: String = "",
    val prescripteur: String = "",
    val refOrdonnance: String = "",
    /** Bornes incluses ; nulles = sans limite. */
    val debut: LocalDate? = null,
    val fin: LocalDate? = null,
    /** Nul = stock non suivi : rien n'est décompté, aucune alerte. */
    val stock: Double? = null,
    val seuilAlerte: Double? = 7.0,
    val qteBoite: Double? = 30.0,
    val prixBoite: Double? = null,
    val archive: Boolean = false,
    val creeLe: Long = System.currentTimeMillis(),
    /* v4 : ce que dit la boîte. La péremption et le lot sont ceux de la boîte en cours ; le code produit
       (GTIN) sert à reconnaître la boîte suivante du même médicament. */
    val peremption: LocalDate? = null,
    @ColumnInfo(defaultValue = "") val lot: String = "",
    @ColumnInfo(defaultValue = "") val gtin: String = "",
    /** Noms de fichier dans filesDir/boites, vides sans photo. */
    @ColumnInfo(defaultValue = "") val photo: String = "",
    @ColumnInfo(defaultValue = "") val photoDos: String = "",
)

@Entity(
    tableName = "plans",
    foreignKeys = [ForeignKey(
        entity = Medicament::class, parentColumns = ["id"], childColumns = ["medId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("medId"), Index("profilId")],
)
data class Plan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medId: Long,
    val profilId: Long,
    val type: TypePlan = TypePlan.QUOTIDIEN,
    val horaires: List<Horaire> = emptyList(),
    /** Jours de prise pour [TypePlan.CERTAINS_JOURS] : 0 = dimanche, comme l'ancien Pilulier. */
    val joursSemaine: Set<Int> = emptySet(),
    val intervalleJours: Int = 1,
    val cycleOn: Int = 0,
    val cycleOff: Int = 0,
    /** Jour zéro des plans à intervalle et à cycle. */
    val ancre: LocalDate? = null,
    val actif: Boolean = true,
)

/*
 * Une prise est retrouvée par (médicament, créneau), pas par plan : modifier un traitement remplace
 * ses plans, et l'historique ne doit pas disparaître avec eux. D'où l'absence de clé étrangère vers
 * les plans, et l'index unique sur le couple.
 */
@Entity(
    tableName = "prises",
    foreignKeys = [ForeignKey(
        entity = Medicament::class, parentColumns = ["id"], childColumns = ["medId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index(value = ["medId", "creneau"], unique = true), Index("profilId")],
)
data class Prise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profilId: Long,
    val medId: Long,
    val planId: Long,
    /** « 2026-08-25T08:00 » : l'identifiant d'une prise prévue. */
    val creneau: String,
    val prevuA: Long,
    val statut: StatutEnregistre,
    val priseA: Long? = null,
    val dose: Double,
    val note: String = "",
    val majLe: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "mouvements_stock",
    foreignKeys = [ForeignKey(
        entity = Medicament::class, parentColumns = ["id"], childColumns = ["medId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("medId")],
)
data class MouvementStock(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medId: Long,
    val profilId: Long,
    val delta: Double,
    /** prise | annulation | reappro | correction */
    val raison: String,
    val note: String = "",
    val creeLe: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reglages")
data class Reglage(
    @PrimaryKey val cle: String,
    val valeur: String,
)

/* Couleurs de repérage : sourdes, lisibles en filet sur le papier kaki (schema.js, MED_COLORS). */
val COULEURS_MEDICAMENT: List<Long> = listOf(
    0xFF1E1C14, 0xFF8F3122, 0xFF3D6630, 0xFF8A6218, 0xFF2F5068,
    0xFF5D4A7A, 0xFF7A4A2E, 0xFF4A6B6F, 0xFF6D6750, 0xFF7D3B52,
)

/* Une constante relevée (suivi.js) : tension (v1 haute, v2 basse, v3 pouls), glycémie, poids, température. */
@Entity(
    tableName = "mesures",
    foreignKeys = [ForeignKey(
        entity = Profil::class, parentColumns = ["id"], childColumns = ["profilId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("profilId")],
)
data class Mesure(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profilId: Long,
    val type: TypeMesure,
    val v1: Double,
    val v2: Double? = null,
    val v3: Double? = null,
    val note: String = "",
    val le: Long = System.currentTimeMillis(),
)

/*
 * Une transmission : ce qu'un aidant ou un soignant laisse au suivant pour une personne (« a mal dormi,
 * tension reprise à 16 h »). Le nom de qui l'écrit est saisi à la main : un téléphone partagé ne sait
 * pas qui le tient.
 */
@Entity(
    tableName = "transmissions",
    foreignKeys = [ForeignKey(
        entity = Profil::class, parentColumns = ["id"], childColumns = ["profilId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("profilId")],
)
data class Transmission(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profilId: Long,
    val texte: String,
    val auteur: String = "",
    /** À lire en premier : une chose à ne pas manquer au passage suivant. */
    val important: Boolean = false,
    val le: Long = System.currentTimeMillis(),
)

/* Un ressenti noté d'une tape (safety.js, SYMPTOMS) : la clé, l'intensité de 1 à 3. */
@Entity(
    tableName = "symptomes",
    foreignKeys = [ForeignKey(
        entity = Profil::class, parentColumns = ["id"], childColumns = ["profilId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("profilId")],
)
data class Symptome(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profilId: Long,
    val cle: String,
    val intensite: Int = 2,
    val note: String = "",
    val le: Long = System.currentTimeMillis(),
)
