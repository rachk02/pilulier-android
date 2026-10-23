package com.rachk02.pilulier.donnees

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/*
 * La sauvegarde chiffrée. Le fichier garde la tête d'une sauvegarde (app, format) pour être reconnu,
 * mais son contenu ne se lit qu'avec le mot de passe : AES-256-GCM, la clé tirée du mot de passe par
 * PBKDF2-HMAC-SHA256. GCM authentifie : un mauvais mot de passe et un fichier modifié sont refusés de la
 * même façon, et rien n'est restauré. Le mot de passe n'est écrit nulle part : perdu, la sauvegarde
 * l'est aussi, il n'y a pas de clé de secours.
 */
object Chiffrement {
    const val FORMAT = 3
    /** Les tours de PBKDF2-HMAC-SHA256 que l'OWASP recommande (2023). */
    const val TOURS = 600_000
    const val LONGUEUR_MIN = 8

    /* Un fichier forgé pourrait demander un milliard de tours et figer le téléphone : on borne. */
    private val TOURS_ACCEPTES = 100_000..5_000_000
    private const val ALGORITHME = "AES-256-GCM"
    private const val DERIVATION = "PBKDF2-HMAC-SHA256"
    private val json = Json { prettyPrint = true }

    fun motDePasseValide(m: CharSequence) = m.length >= LONGUEUR_MIN

    /** Le fichier est-il une sauvegarde chiffrée du Pilulier ? */
    fun estChiffree(texte: String): Boolean = runCatching {
        val r = json.parseToJsonElement(texte).jsonObject
        r["app"]?.jsonPrimitive?.content == "pilulier" && r["format"]?.jsonPrimitive?.int == FORMAT
    }.getOrDefault(false)

    fun chiffrer(
        clair: String, motDePasse: CharArray, tours: Int = TOURS,
        aleatoire: SecureRandom = SecureRandom(), maintenant: Instant = Instant.now(),
    ): String {
        val sel = ByteArray(16).also { aleatoire.nextBytes(it) }
        val iv = ByteArray(12).also { aleatoire.nextBytes(it) }
        val chiffre = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, cle(motDePasse, sel, tours), GCMParameterSpec(128, iv))
            updateAAD(entete(tours, sel, iv))
            doFinal(clair.toByteArray(Charsets.UTF_8))
        }
        val b64 = Base64.getEncoder()
        return json.encodeToString(JsonObject.serializer(), buildJsonObject {
            put("app", "pilulier")
            put("format", FORMAT)
            put("exporteeLe", maintenant.toString())
            putJsonObject("chiffrement") {
                put("algorithme", ALGORITHME)
                put("derivation", DERIVATION)
                put("tours", tours)
                put("sel", b64.encodeToString(sel))
                put("iv", b64.encodeToString(iv))
            }
            put("donnees", b64.encodeToString(chiffre))
        })
    }

    /** Le texte clair de la sauvegarde ; [SauvegardeIllisible] si le mot de passe est faux ou le fichier abîmé. */
    fun dechiffrer(texte: String, motDePasse: CharArray): String {
        val illisible = SauvegardeIllisible("Mot de passe incorrect, ou fichier abîmé.")
        val (tours, sel, iv, donnees) = try {
            val r = json.parseToJsonElement(texte).jsonObject
            val c = r["chiffrement"]!!.jsonObject
            if (c["algorithme"]?.jsonPrimitive?.content != ALGORITHME || c["derivation"]?.jsonPrimitive?.content != DERIVATION)
                throw SauvegardeIllisible("Cette sauvegarde est chiffrée d’une façon que cette version ne connaît pas.")
            val b64 = Base64.getDecoder()
            Quatre(c["tours"]!!.jsonPrimitive.int, b64.decode(c["sel"]!!.jsonPrimitive.content),
                b64.decode(c["iv"]!!.jsonPrimitive.content), b64.decode(r["donnees"]!!.jsonPrimitive.content))
        } catch (e: SauvegardeIllisible) {
            throw e
        } catch (e: Exception) {
            throw SauvegardeIllisible("La sauvegarde est incomplète ou abîmée.")
        }
        if (tours !in TOURS_ACCEPTES || sel.size != 16 || iv.size != 12) throw SauvegardeIllisible("La sauvegarde est incomplète ou abîmée.")
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, cle(motDePasse, sel, tours), GCMParameterSpec(128, iv))
                updateAAD(entete(tours, sel, iv))
                doFinal(donnees).toString(Charsets.UTF_8)
            }
        } catch (e: Exception) {
            /* Une étiquette GCM fausse : le mot de passe ou le contenu ne sont pas les bons. */
            throw illisible
        }
    }

    private data class Quatre(val tours: Int, val sel: ByteArray, val iv: ByteArray, val donnees: ByteArray)

    /* Les réglages du chiffrement sont liés au contenu : en changer un dans le fichier le rend illisible. */
    private fun entete(tours: Int, sel: ByteArray, iv: ByteArray): ByteArray {
        val b64 = Base64.getEncoder()
        return "pilulier|$FORMAT|$ALGORITHME|$DERIVATION|$tours|${b64.encodeToString(sel)}|${b64.encodeToString(iv)}".toByteArray()
    }

    private fun cle(motDePasse: CharArray, sel: ByteArray, tours: Int): SecretKeySpec {
        val spec = PBEKeySpec(motDePasse, sel, tours, 256)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally { spec.clearPassword() }
    }
}
