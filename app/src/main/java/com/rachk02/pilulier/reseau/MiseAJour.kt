package com.rachk02.pilulier.reseau

import android.content.Context
import android.os.Build
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/*
 * Savoir si une version plus récente est publiée. Une seule requête, vers un fichier public du site, le
 * même pour tous : rien du carnet, aucun identifiant. Le serveur voit ce que voit tout site, l'adresse IP
 * et l'heure. Télécharger et installer restent un geste de l'utilisateur, sur la page du site : la
 * signature de l'APK, qu'Android vérifie à l'installation, garantit qu'elle vient du même auteur.
 *
 * La recherche se fait sur demande. L'automatique (une fois par semaine au plus, à l'ouverture) n'est
 * active que si l'utilisateur l'a choisie.
 */
object MiseAJour {
    const val SITE = "https://pilulier-inky.vercel.app/"
    const val ADRESSE = SITE + "version.json"
    private const val SEMAINE_MS = 7 * 24 * 3_600_000L
    private const val PREFS = "mise-a-jour"

    data class Annonce(val code: Long, val version: String, val page: String)

    sealed interface Resultat {
        data class Disponible(val annonce: Annonce) : Resultat
        data object AJour : Resultat
        data class Echec(val raison: String) : Resultat
    }

    /** Lit le fichier publié ; nul s'il n'est pas celui attendu. La page n'est acceptée que sur le site. */
    fun lire(texte: String): Annonce? = runCatching {
        val o = Json.parseToJsonElement(texte).jsonObject
        val page = o["page"]?.jsonPrimitive?.content ?: "installer.html"
        if (!Regex("^[a-z0-9-]+\\.html$").matches(page)) return null
        Annonce(o["versionCode"]!!.jsonPrimitive.int.toLong(), o["version"]!!.jsonPrimitive.content, SITE + page)
    }.getOrNull()

    /** On compare le numéro de version, jamais son nom : « 1.10 » vient après « 1.9 ». */
    fun comparer(annonce: Annonce?, codeInstalle: Long): Resultat = when {
        annonce == null -> Resultat.Echec("Le fichier de version est illisible.")
        annonce.code > codeInstalle -> Resultat.Disponible(annonce)
        else -> Resultat.AJour
    }

    fun codeInstalle(c: Context): Long {
        val i = c.packageManager.getPackageInfo(c.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else @Suppress("DEPRECATION") i.versionCode.toLong()
    }

    suspend fun verifier(c: Context, adresse: String = ADRESSE): Resultat {
        val r = try { Reseau.appeler(adresse) } catch (e: Exception) {
            android.util.Log.w("Pilulier", "mise à jour : ${e.javaClass.simpleName} ${e.message}")
            return Resultat.Echec("Le site ne répond pas. Vérifier la connexion du téléphone.")
        }
        if (r.code != 200) return Resultat.Echec("Le site a répondu ${r.code}.")
        val resultat = comparer(lire(r.corps), codeInstalle(c))
        prefs(c).edit().putLong(DERNIERE, System.currentTimeMillis()).apply()
        annonce(c, (resultat as? Resultat.Disponible)?.annonce)
        return resultat
    }

    /* ----------------------------------------------- RÉGLAGE ET DERNIÈRE ANNONCE */

    private const val AUTO = "auto"
    private const val DERNIERE = "derniere"
    private const val CODE = "code"; private const val VERSION = "version"; private const val PAGE = "page"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun auto(c: Context) = prefs(c).getBoolean(AUTO, false)
    fun reglerAuto(c: Context, oui: Boolean) = prefs(c).edit().putBoolean(AUTO, oui).apply()

    /** La version annoncée et pas encore installée, s'il y en a une. */
    fun annonce(c: Context): Annonce? {
        val p = prefs(c)
        val code = p.getLong(CODE, 0)
        if (code <= codeInstalle(c)) return null
        return Annonce(code, p.getString(VERSION, "").orEmpty(), p.getString(PAGE, SITE + "installer.html").orEmpty())
    }

    private fun annonce(c: Context, a: Annonce?) {
        val e = prefs(c).edit()
        if (a == null) e.remove(CODE).remove(VERSION).remove(PAGE) else e.putLong(CODE, a.code).putString(VERSION, a.version).putString(PAGE, a.page)
        e.apply()
    }

    /** À l'ouverture : seulement si l'utilisateur l'a choisi, et pas plus d'une fois par semaine. */
    suspend fun siLeMoment(c: Context) {
        if (!auto(c)) return
        if (System.currentTimeMillis() - prefs(c).getLong(DERNIERE, 0) < SEMAINE_MS) return
        verifier(c)
    }
}
