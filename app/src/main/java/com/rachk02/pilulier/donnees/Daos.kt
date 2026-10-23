package com.rachk02.pilulier.donnees

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfilDao {
    @Query("SELECT * FROM profils WHERE archive = 0 ORDER BY creeLe")
    fun observer(): Flow<List<Profil>>

    @Query("SELECT COUNT(*) FROM profils")
    suspend fun nombre(): Int

    @Query("SELECT * FROM profils WHERE id = :id")
    suspend fun parId(id: Long): Profil?

    @Insert suspend fun inserer(p: Profil): Long
    @Update suspend fun maj(p: Profil)
    @Delete suspend fun supprimer(p: Profil)
}

@Dao
interface MedicamentDao {
    @Query("SELECT * FROM medicaments WHERE profilId = :profilId")
    fun observer(profilId: Long): Flow<List<Medicament>>

    @Query("SELECT * FROM medicaments WHERE id = :id")
    suspend fun parId(id: Long): Medicament?

    @Insert suspend fun inserer(m: Medicament): Long
    @Update suspend fun maj(m: Medicament)
    @Query("DELETE FROM medicaments WHERE id = :id") suspend fun supprimer(id: Long)

    @Query("UPDATE medicaments SET stock = :stock WHERE id = :id")
    suspend fun majStock(id: Long, stock: Double)

    /** Les prix de tous les profils : une devise se règle pour toute l'application. */
    /** Tous les médicaments saisis, tous profils, du plus récent au plus ancien : les suggestions de la saisie. */
    @Query("SELECT * FROM medicaments ORDER BY creeLe DESC")
    suspend fun tous(): List<Medicament>

    @Query("SELECT * FROM medicaments WHERE prixBoite > 0")
    suspend fun avecPrix(): List<Medicament>

    @Query("UPDATE medicaments SET prixBoite = :prix WHERE id = :id")
    suspend fun majPrix(id: Long, prix: Double)

    /** Les photos encore citées, pour ne jamais effacer un fichier qui sert. */
    @Query("SELECT photo FROM medicaments WHERE photo != '' UNION SELECT photoDos FROM medicaments WHERE photoDos != '' " +
        "UNION SELECT avatarValeur FROM profils WHERE avatarType = 'photo' AND avatarValeur != ''")
    suspend fun photos(): List<String>
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans WHERE profilId = :profilId")
    fun observer(profilId: Long): Flow<List<Plan>>

    @Query("SELECT * FROM plans WHERE medId = :medId")
    suspend fun duMedicament(medId: Long): List<Plan>

    @Insert suspend fun inserer(p: List<Plan>)
    @Query("DELETE FROM plans WHERE medId = :medId") suspend fun supprimerDuMedicament(medId: Long)
}

@Dao
interface PriseDao {
    @Query("SELECT * FROM prises WHERE profilId = :profilId")
    fun observer(profilId: Long): Flow<List<Prise>>

    @Query("SELECT * FROM prises WHERE medId = :medId AND creneau = :creneau")
    suspend fun trouver(medId: Long, creneau: String): Prise?

    @Upsert suspend fun ecrire(p: Prise)
    @Query("DELETE FROM prises WHERE id = :id") suspend fun supprimer(id: Long)
}

@Dao
interface StockDao {
    @Insert suspend fun inserer(m: MouvementStock)

    /** Ce qu'une prise a vraiment retiré du stock : l'annuler ne rend que cela. */
    @Query("SELECT * FROM mouvements_stock WHERE medId = :medId AND note = :creneau AND raison = 'prise' ORDER BY id DESC LIMIT 1")
    suspend fun dernierePrise(medId: Long, creneau: String): MouvementStock?
}

@Dao
interface ReglageDao {
    @Query("SELECT * FROM reglages")
    fun observer(): Flow<List<Reglage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun ecrire(r: Reglage)
}

@Dao
interface MesureDao {
    @Query("SELECT * FROM mesures WHERE profilId = :profilId ORDER BY le DESC")
    fun observer(profilId: Long): Flow<List<Mesure>>

    @Insert suspend fun inserer(m: Mesure): Long
    @Query("DELETE FROM mesures WHERE id = :id") suspend fun supprimer(id: Long)
}

@Dao
interface SymptomeDao {
    @Query("SELECT * FROM symptomes WHERE profilId = :profilId ORDER BY le DESC")
    fun observer(profilId: Long): Flow<List<Symptome>>

    @Insert suspend fun inserer(s: Symptome): Long
    @Query("DELETE FROM symptomes WHERE id = :id") suspend fun supprimer(id: Long)
}

@Dao
interface TransmissionDao {
    @Query("SELECT * FROM transmissions WHERE profilId = :profilId ORDER BY le DESC")
    fun observer(profilId: Long): Flow<List<Transmission>>

    /** Les dernières de chaque personne, pour la tournée. */
    @Query("SELECT * FROM transmissions WHERE le >= :depuis ORDER BY le DESC")
    suspend fun depuis(depuis: Long): List<Transmission>

    @Insert suspend fun inserer(t: Transmission): Long
    @Query("DELETE FROM transmissions WHERE id = :id") suspend fun supprimer(id: Long)
}

/* La sauvegarde et la restauration lisent et écrivent tout le carnet, table par table. */
@Dao
interface CopieDao {
    @Query("SELECT * FROM profils") suspend fun profils(): List<Profil>
    @Query("SELECT * FROM medicaments") suspend fun medicaments(): List<Medicament>
    @Query("SELECT * FROM plans") suspend fun plans(): List<Plan>
    @Query("SELECT * FROM prises") suspend fun prises(): List<Prise>
    @Query("SELECT * FROM mouvements_stock") suspend fun mouvements(): List<MouvementStock>
    @Query("SELECT * FROM reglages") suspend fun reglages(): List<Reglage>
    @Query("SELECT * FROM mesures") suspend fun mesures(): List<Mesure>
    @Query("SELECT * FROM symptomes") suspend fun symptomes(): List<Symptome>
    @Query("SELECT * FROM transmissions") suspend fun transmissions(): List<Transmission>

    @Insert suspend fun profils(l: List<Profil>)
    @Insert suspend fun medicaments(l: List<Medicament>)
    @Insert suspend fun plans(l: List<Plan>)
    @Insert suspend fun prises(l: List<Prise>)
    @Insert suspend fun mouvements(l: List<MouvementStock>)
    @Insert suspend fun reglages(l: List<Reglage>)
    @Insert suspend fun mesures(l: List<Mesure>)
    @Insert suspend fun symptomes(l: List<Symptome>)
    @Insert suspend fun transmissions(l: List<Transmission>)
}
