package com.rachk02.pilulier.donnees

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [Profil::class, Medicament::class, Plan::class, Prise::class,
        MouvementStock::class, Reglage::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Convertisseurs::class)
abstract class BaseDePilulier : RoomDatabase() {
    abstract fun profils(): ProfilDao
    abstract fun medicaments(): MedicamentDao
    abstract fun plans(): PlanDao
    abstract fun prises(): PriseDao
    abstract fun stock(): StockDao
    abstract fun reglages(): ReglageDao

    companion object {
        fun ouvrir(context: Context): BaseDePilulier =
            Room.databaseBuilder(context, BaseDePilulier::class.java, "pilulier.db").build()
    }
}
