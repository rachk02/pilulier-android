package com.rachk02.pilulier.donnees

import androidx.room.TypeConverter
import com.rachk02.pilulier.domaine.Forme
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.Horaire
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.StatutEnregistre
import com.rachk02.pilulier.domaine.TypeMesure
import com.rachk02.pilulier.domaine.TypePlan
import java.time.LocalDate
import java.time.LocalTime

/*
 * Les horaires s'écrivent « 08:00=1;20:00=0.5 » : lisible dans un dump SQL, et décodable sans
 * bibliothèque JSON, donc testable sur la JVM.
 */
object Convertisseurs {
    @TypeConverter @JvmStatic
    fun dateVersTexte(d: LocalDate?): String? = d?.toString()

    @TypeConverter @JvmStatic
    fun texteVersDate(s: String?): LocalDate? = s?.takeIf { it.isNotBlank() }?.let(LocalDate::parse)

    @TypeConverter @JvmStatic
    fun horairesVersTexte(h: List<Horaire>): String =
        h.joinToString(";") { "${it.texte}=${it.dose}" }

    @TypeConverter @JvmStatic
    fun texteVersHoraires(s: String): List<Horaire> = s.split(';').mapNotNull { morceau ->
        val (heure, dose) = morceau.split('=').let { it.getOrNull(0) to it.getOrNull(1) }
        val h = heure?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        Horaire(LocalTime.parse(h, HH_MM), doseLue(dose))
    }

    @TypeConverter @JvmStatic
    fun joursVersTexte(j: Set<Int>): String = j.sorted().joinToString(",")

    @TypeConverter @JvmStatic
    fun texteVersJours(s: String): Set<Int> =
        s.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()

    @TypeConverter @JvmStatic fun formeVersTexte(f: Forme): String = f.name
    @TypeConverter @JvmStatic fun texteVersForme(s: String): Forme =
        Forme.entries.firstOrNull { it.name == s } ?: Forme.COMPRIME

    @TypeConverter @JvmStatic fun repasVersTexte(r: Repas): String = r.name
    @TypeConverter @JvmStatic fun texteVersRepas(s: String): Repas =
        Repas.entries.firstOrNull { it.name == s } ?: Repas.PEU_IMPORTE

    @TypeConverter @JvmStatic fun typeVersTexte(t: TypePlan): String = t.name
    @TypeConverter @JvmStatic fun texteVersType(s: String): TypePlan =
        TypePlan.entries.firstOrNull { it.name == s } ?: TypePlan.QUOTIDIEN

    @TypeConverter @JvmStatic fun mesureVersTexte(t: TypeMesure): String = t.name
    @TypeConverter @JvmStatic fun texteVersMesure(s: String): TypeMesure =
        TypeMesure.entries.firstOrNull { it.name == s } ?: TypeMesure.TENSION

    @TypeConverter @JvmStatic fun statutVersTexte(s: StatutEnregistre): String = s.name
    @TypeConverter @JvmStatic fun texteVersStatut(s: String): StatutEnregistre =
        StatutEnregistre.valueOf(s)
}

/** Comme `Number(slot.dose) || 1` de l'ancien : une dose absente, nulle ou illisible vaut 1. */
fun doseLue(s: String?): Double {
    val v = s?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: return 1.0
    return if (v.isNaN() || v == 0.0) 1.0 else v
}
