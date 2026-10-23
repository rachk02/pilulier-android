package com.rachk02.pilulier.rappels

import android.app.KeyguardManager
import android.content.Context

/*
 * La discrétion sur l'écran verrouillé, au choix de l'utilisateur, désactivée par défaut : le rappel
 * sonne et s'affiche toujours, mais sans le nom des médicaments ni la photo des boîtes tant que le
 * téléphone est verrouillé. Gardée dans les préférences : la notification la lit au moment de sonner.
 */
object Discretion {
    private const val PREFS = "discretion"
    private const val ACTIVE = "active"

    fun active(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ACTIVE, false)

    fun regler(c: Context, oui: Boolean) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ACTIVE, oui).apply()

    /** À masquer maintenant : l'option est choisie et le téléphone est verrouillé. */
    fun masquer(c: Context) = active(c) && c.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
}
