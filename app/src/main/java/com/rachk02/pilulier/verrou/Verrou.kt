package com.rachk02.pilulier.verrou

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rachk02.pilulier.domaine.GRACE_MS
import com.rachk02.pilulier.domaine.attenteApres
import com.rachk02.pilulier.domaine.codeValide
import com.rachk02.pilulier.domaine.empreinteCode
import com.rachk02.pilulier.domaine.memeEmpreinte
import com.rachk02.pilulier.domaine.nouveauSel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Le verrou de l'application. Il vit à part de la base : une sauvegarde exportée ou restaurée
 * n'emporte ni n'impose de code, et un téléphone restauré ne se retrouve pas bloqué par le code d'un
 * autre. Le fichier de préférences est privé à l'application et exclu des sauvegardes Android.
 *
 * L'écran de rappel n'est pas verrouillé : il ne montre que le créneau, et une prise ne doit jamais
 * être manquée faute de code.
 */
class Verrou(context: Context) {
    private val prefs = context.getSharedPreferences("verrou", Context.MODE_PRIVATE)

    val actif: Boolean get() = prefs.contains(EMPREINTE)
    val biometrie: Boolean get() = actif && prefs.getBoolean(BIOMETRIE, false)

    /** Ce que l'écran observe : vrai tant que le code n'a pas été donné. */
    var verrouille by mutableStateOf(actif)
        private set

    private var quitteA = 0L

    fun quitte() { quitteA = SystemClock.elapsedRealtime() }

    /** Au retour dans l'application : verrouiller si l'absence a dépassé le temps de grâce. */
    fun revient() {
        if (actif && quitteA > 0 && SystemClock.elapsedRealtime() - quitteA >= GRACE_MS) verrouille = true
    }

    sealed interface Reponse {
        data object Juste : Reponse
        data class Faux(val avantAttente: Int) : Reponse
        data class Attendre(val ms: Long) : Reponse
    }

    /** Le temps qui reste à attendre avant un nouvel essai, 0 s'il n'y en a pas. */
    fun attente(): Long = (prefs.getLong(BLOQUE_JUSQUA, 0) - System.currentTimeMillis()).coerceAtLeast(0)

    suspend fun essayer(code: String): Reponse = withContext(Dispatchers.Default) {
        attente().takeIf { it > 0 }?.let { return@withContext Reponse.Attendre(it) }
        val sel = lire(SEL) ?: return@withContext Reponse.Juste
        val attendue = lire(EMPREINTE) ?: return@withContext Reponse.Juste
        if (memeEmpreinte(empreinteCode(code, sel), attendue)) {
            prefs.edit().putInt(ECHECS, 0).putLong(BLOQUE_JUSQUA, 0).apply()
            verrouille = false
            Reponse.Juste
        } else {
            val echecs = prefs.getInt(ECHECS, 0) + 1
            val pause = attenteApres(echecs)
            prefs.edit().putInt(ECHECS, echecs).putLong(BLOQUE_JUSQUA, if (pause > 0) System.currentTimeMillis() + pause else 0).apply()
            if (pause > 0) Reponse.Attendre(pause) else Reponse.Faux(com.rachk02.pilulier.domaine.ESSAIS_LIBRES - echecs)
        }
    }

    /** Pose (ou change) le code ; l'application reste ouverte. */
    suspend fun definir(code: String) = withContext(Dispatchers.Default) {
        require(codeValide(code))
        val sel = nouveauSel()
        prefs.edit().putString(SEL, b64(sel)).putString(EMPREINTE, b64(empreinteCode(code, sel)))
            .putInt(ECHECS, 0).putLong(BLOQUE_JUSQUA, 0).apply()
        verrouille = false
    }

    fun retirer() {
        prefs.edit().clear().apply()
        verrouille = false
    }

    fun regler(biometrie: Boolean) = prefs.edit().putBoolean(BIOMETRIE, biometrie).apply()

    /** Ouvert par l'empreinte ou le visage. */
    fun ouvertParBiometrie() {
        prefs.edit().putInt(ECHECS, 0).putLong(BLOQUE_JUSQUA, 0).apply()
        verrouille = false
    }

    private fun lire(cle: String) = prefs.getString(cle, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
    private fun b64(o: ByteArray) = Base64.encodeToString(o, Base64.NO_WRAP)

    companion object {
        private const val SEL = "sel"
        private const val EMPREINTE = "empreinte"
        private const val ECHECS = "echecs"
        private const val BLOQUE_JUSQUA = "bloque_jusqua"
        private const val BIOMETRIE = "biometrie"

        /** L'empreinte ou le visage sont-ils utilisables ici (capteur présent, au moins un doigt ou un visage enregistré) ? */
        fun biometrieDisponible(c: Context): Boolean = when {
            Build.VERSION.SDK_INT >= 30 -> c.getSystemService(BiometricManager::class.java)
                ?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
            Build.VERSION.SDK_INT == 29 -> @Suppress("DEPRECATION")
                (c.getSystemService(BiometricManager::class.java)?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS)
            Build.VERSION.SDK_INT == 28 -> c.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
            else -> false
        }

        /**
         * La fenêtre du système (empreinte ou visage). [reussi] n'est appelé qu'en cas de succès ; un
         * échec ou une annulation laisse simplement le clavier du code.
         */
        fun demanderBiometrie(a: Activity, titre: String, sousTitre: String, autre: String, reussi: () -> Unit) {
            if (Build.VERSION.SDK_INT < 28) return
            val b = BiometricPrompt.Builder(a).setTitle(titre).setSubtitle(sousTitre)
                .setNegativeButton(autre, a.mainExecutor) { _, _ -> }
            if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            if (Build.VERSION.SDK_INT >= 29) b.setConfirmationRequired(false)
            runCatching {
                b.build().authenticate(CancellationSignal(), a.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = reussi()
                })
            }
        }
    }
}
