package com.rachk02.pilulier.donnees

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [Profil::class, Medicament::class, Plan::class, Prise::class,
        MouvementStock::class, Reglage::class, Mesure::class, Symptome::class, Transmission::class],
    version = 6,
    exportSchema = true,
    /* v2 : constantes et ressenti, pour l'onglet Suivi. v3 : les champs de la fiche d'urgence.
       v4 : péremption, lot, code produit et photos de la boîte. v5 : les transmissions entre aidants.
       v6 : le portrait des profils. */
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6)],
)
@TypeConverters(Convertisseurs::class)
abstract class BaseDePilulier : RoomDatabase() {
    abstract fun profils(): ProfilDao
    abstract fun medicaments(): MedicamentDao
    abstract fun plans(): PlanDao
    abstract fun prises(): PriseDao
    abstract fun stock(): StockDao
    abstract fun reglages(): ReglageDao
    abstract fun mesures(): MesureDao
    abstract fun symptomes(): SymptomeDao
    abstract fun transmissions(): TransmissionDao
    abstract fun copie(): CopieDao

    companion object {
        fun ouvrir(context: Context): BaseDePilulier =
            Room.databaseBuilder(context, BaseDePilulier::class.java, "pilulier.db").build()
    }
}
