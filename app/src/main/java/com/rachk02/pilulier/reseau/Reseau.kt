package com.rachk02.pilulier.reseau

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/*
 * Le seul chemin vers le réseau. Une requête ne porte que ce qu'il faut : pas de cookie, pas de cache,
 * et un agent neutre. L'agent par défaut d'Android nomme le modèle du téléphone et sa version du
 * système : c'est un en-tête propre à l'utilisateur, la documentation promet qu'il n'en part aucun.
 */
object Reseau {
    const val AGENT = "Pilulier"
    private const val DELAI_MS = 10_000
    private const val MAX_OCTETS = 1_048_576

    class Reponse(val code: Int, val corps: String)

    /**
     * Un fichier du site, en octets, [maxOctets] au plus ; nul si la réponse n'est pas 200 ou dépasse.
     * [IOException] si le serveur ne répond pas.
     */
    suspend fun telecharger(adresse: String, maxOctets: Long): ByteArray? = withContext(Dispatchers.IO) {
        val c = URL(adresse).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = DELAI_MS; c.readTimeout = 30_000
            c.useCaches = false
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", AGENT)
            if (c.responseCode != 200) return@withContext null
            c.inputStream.use { f ->
                val sortie = java.io.ByteArrayOutputStream()
                val tampon = ByteArray(65536)
                while (true) {
                    val n = f.read(tampon)
                    if (n < 0) break
                    sortie.write(tampon, 0, n)
                    if (sortie.size() > maxOctets) return@withContext null
                }
                sortie.toByteArray()
            }
        } finally {
            c.disconnect()
        }
    }

    /** Une requête HTTPS ; [IOException] si le serveur ne répond pas. */
    suspend fun appeler(adresse: String, methode: String = "GET", corps: String? = null): Reponse = withContext(Dispatchers.IO) {
        val c = URL(adresse).openConnection() as HttpURLConnection
        try {
            c.requestMethod = methode
            c.connectTimeout = DELAI_MS; c.readTimeout = DELAI_MS
            c.useCaches = false
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", AGENT)
            c.setRequestProperty("Accept", "application/json")
            if (corps != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(corps.toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            val flux = if (code < 400) c.inputStream else c.errorStream
            /* Une réponse démesurée n'est pas celle d'un fichier de version ni d'un relais : on coupe. */
            val texte = flux?.use { f ->
                val sortie = java.io.ByteArrayOutputStream()
                val tampon = ByteArray(8192)
                while (sortie.size() < MAX_OCTETS) {
                    val n = f.read(tampon, 0, minOf(tampon.size, MAX_OCTETS - sortie.size()))
                    if (n < 0) break
                    sortie.write(tampon, 0, n)
                }
                sortie.toString("UTF-8")
            }.orEmpty()
            Reponse(code, texte)
        } finally {
            c.disconnect()
        }
    }
}
