package com.rachk02.pilulier.reseau

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/*
 * Les médicaments d'autres pays que la France : un paquet par pays, préparé par outils/preparer_pays.py et
 * publié sur le site, téléchargé seulement quand l'utilisateur le demande (Réglages, Base des médicaments).
 * La requête ne porte rien du carnet : le site voit ce que voit tout site, l'adresse IP et l'heure. Le
 * fichier reçu n'est gardé que si son empreinte SHA-256 est celle annoncée par l'index du site.
 */
object Paquets {
    const val INDEX = MiseAJour.SITE + "bases/index.json"
    private const val MAX_INDEX = 1_048_576

    data class Offre(
        val code: String, val nom: String, val fichier: String, val octets: Long, val sha256: String,
        val maj: String, val medicaments: Int, val source: String, val licence: String,
        /** Ce que la licence demande d'afficher : « version », « avertissement », « logos » (noms séparés d'espaces). */
        val mentions: Map<String, String> = emptyMap(),
    )

    /** Ce que dit l'en-tête d'un paquet installé. */
    data class Installe(
        val code: String, val nom: String, val maj: String, val source: String, val licence: String, val fichier: File,
        val mentions: Map<String, String> = emptyMap(),
    )

    fun dossier(c: Context) = File(c.filesDir, "bases")

    /** Lit l'index publié ; une entrée au nom de fichier inattendu est écartée. */
    fun lireIndex(texte: String): List<Offre> = runCatching {
        Json.parseToJsonElement(texte).jsonObject["paquets"]!!.jsonArray.mapNotNull { e ->
            val o = e.jsonObject
            fun t(k: String) = o[k]?.jsonPrimitive?.content.orEmpty()
            val fichier = t("fichier")
            if (!Regex("^[a-z]{2}\\.tsv\\.gz$").matches(fichier)) return@mapNotNull null
            Offre(t("code"), t("nom"), fichier, o["octets"]?.jsonPrimitive?.long ?: 0, t("sha256"), t("maj"),
                o["medicaments"]?.jsonPrimitive?.int ?: 0, t("source"), t("licence"),
                buildMap {
                    t("version").takeIf { it.isNotEmpty() }?.let { put("version", it) }
                    t("avertissement").takeIf { it.isNotEmpty() }?.let { put("avertissement", it) }
                    (o["logos"] as? JsonArray)?.joinToString(" ") { it.jsonPrimitive.content }?.takeIf { it.isNotEmpty() }
                        ?.let { put("logos", it) }
                })
        }
    }.getOrDefault(emptyList())

    sealed interface Resultat<out T> {
        data class Ok<T>(val valeur: T) : Resultat<T>
        data class Echec(val raison: String) : Resultat<Nothing>
    }

    suspend fun offres(): Resultat<List<Offre>> {
        val r = try { Reseau.appeler(INDEX) } catch (e: Exception) {
            return Resultat.Echec("Le site ne répond pas. Vérifier la connexion du téléphone.")
        }
        if (r.code != 200 || r.corps.length >= MAX_INDEX) return Resultat.Echec("Le site a répondu ${r.code}.")
        val l = lireIndex(r.corps)
        return if (l.isEmpty()) Resultat.Echec("La liste des pays est illisible.") else Resultat.Ok(l)
    }

    suspend fun installer(c: Context, o: Offre): Resultat<Unit> {
        val octets = try { Reseau.telecharger(MiseAJour.SITE + "bases/" + o.fichier, o.octets + 1) } catch (e: Exception) {
            return Resultat.Echec("Le site ne répond pas. Vérifier la connexion du téléphone.")
        } ?: return Resultat.Echec("Le fichier n'a pas pu être téléchargé.")
        val empreinte = MessageDigest.getInstance("SHA-256").digest(octets).joinToString("") { "%02x".format(it) }
        if (octets.size.toLong() != o.octets || !empreinte.equals(o.sha256, ignoreCase = true))
            return Resultat.Echec("Le fichier reçu n'est pas celui annoncé ; rien n'a été installé.")
        withContext(Dispatchers.IO) {
            val d = dossier(c).apply { mkdirs() }
            val tmp = File(d, o.fichier + ".tmp")
            tmp.writeBytes(octets)
            if (!tmp.renameTo(File(d, o.fichier))) { File(d, o.fichier).delete(); tmp.renameTo(File(d, o.fichier)) }
        }
        return Resultat.Ok(Unit)
    }

    fun retirer(c: Context, code: String) {
        File(dossier(c), code.lowercase() + ".tsv.gz").delete()
    }

    fun fichiers(c: Context): List<File> =
        dossier(c).listFiles { f -> f.name.matches(Regex("^[a-z]{2}\\.tsv\\.gz$")) }?.sortedBy { it.name }.orEmpty()

    /** Les paquets installés, d'après leur en-tête ; un fichier illisible est ignoré. */
    fun installes(c: Context): List<Installe> = fichiers(c).mapNotNull { f ->
        runCatching {
            val entete = GZIPInputStream(f.inputStream()).bufferedReader(Charsets.UTF_8).useLines { l ->
                l.takeWhile { it.startsWith("#") }.map { it.split('\t') }.toList()
            }
            fun champ(tag: String, i: Int) = entete.firstOrNull { it[0] == tag }?.getOrNull(i).orEmpty()
            Installe(champ("#pays", 1), champ("#pays", 2), champ("#majpays", 2), champ("#source", 1), champ("#licence", 1), f,
                entete.filter { it[0] == "#mention" && it.size >= 3 }.associate { it[1] to it[2] })
        }.getOrNull()
    }
}
