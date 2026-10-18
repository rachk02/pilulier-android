package com.rachk02.pilulier.donnees

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [Profil::class, Medicament::class, Plan::class, Prise::class,
        MouvementStock::class, Reglage::class, Mesure::class, Symptome::class],
    version = 2,
    exportSchema = true,
    /* v2 : constantes et ressenti, pour l'onglet Suivi. */
    autoMigrations = [AutoMigration(from = 1, to = 2)],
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
    abstract fun copie(): CopieDao

    companion object {
        fun ouvrir(context: Context): BaseDePilulier =
            Room.databaseBuilder(context, BaseDePilulier::class.java, "pilulier.db").build()
    }
}
