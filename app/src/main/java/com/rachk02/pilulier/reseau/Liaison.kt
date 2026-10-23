package com.rachk02.pilulier.reseau

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/*
 * Le suivi à distance, côté chiffrement (sync.js de l'ancien Pilulier, revu). Le téléphone de la personne
 * suivie publie un compte rendu chiffré ; celui du proche le relit. Le relais ne garde qu'un bloc
 * illisible sous un identifiant opaque.
 *
 * Le code de liaison (20 caractères, 100 bits) ne passe jamais par le relais : il va d'un écran à l'autre,
 * par le QR code ou tapé à la main. De lui, étiré par PBKDF2, on tire deux sous-clés indépendantes :
 * l'identifiant du bloc et la clé AES-256-GCM. L'ancien Pilulier tirait l'identifiant d'un simple
 * condensat du code : qui voyait l'identifiant pouvait essayer les codes à toute vitesse sans passer par
 * l'étirement. Ici, l'identifiant ne se calcule qu'après l'étirement.
 *
 * Le bloc porte l'identifiant dans ses données authentifiées (un bloc ne se déplace pas d'une boîte à
 * l'autre), et le compte rendu porte son heure : le proche refuse un compte rendu plus ancien que le
 * dernier lu, si bien que le relais peut retenir ou effacer, mais ni lire, ni fabriquer, ni rejouer.
 */
object Liaison {
    const val MARQUE = "PILULIER2"
    const val VERSION = 2
    /* Ni O ni 0, ni I ni 1 : un code se recopie sans se tromper. 32 signes, 5 bits chacun. */
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val LONGUEUR = 20
    private const val TOURS = 200_000
    private val SEL = "pilulier-suivi-v2".toByteArray()
    private val json = Json { prettyPrint = false }

    fun nouveauCode(aleatoire: SecureRandom = SecureRandom()): String {
        val b = ByteArray(LONGUEUR).also { aleatoire.nextBytes(it) }
        return b.joinToString("") { ALPHABET[(it.toInt() and 0xFF) % 32].toString() }
    }

    fun normaliser(c: String) = c.uppercase().filter { it in ALPHABET }
    fun valide(c: String) = normaliser(c).length == LONGUEUR
    /** « ABCD-EFGH-JKLM-NPQR-STUV » : lisible, et dicté par groupes. */
    fun joli(c: String) = normaliser(c).chunked(4).joinToString("-")

    /* --------------------------------------------------- LE LIEN D'APPAIRAGE */

    data class Lien(val code: String, val relais: String)

    /** Ce que porte le QR code : la marque, le code et l'adresse du relais. Pas une adresse web : rien ne
        doit finir dans l'historique d'un navigateur. */
    fun lien(code: String, relais: String) = "$MARQUE|${normaliser(code)}|$relais"

    fun lireLien(texte: String, permis: (String) -> Boolean = ::relaisPermis): Lien? {
        val p = texte.trim().split('|')
        if (p.size != 3 || p[0] != MARQUE || !valide(p[1])) return null
        val relais = p[2].trim()
        if (!permis(relais)) return null
        return Lien(normaliser(p[1]), relais)
    }

    /* La documentation promet une seule adresse : un QR code qui en nommerait une autre est refusé. La
       version d'essai accepte en plus le relais lancé sur l'ordinateur, joint par « adb reverse ». */
    fun relaisPermis(relais: String) = relais == SuiviDistance.RELAIS ||
        (com.rachk02.pilulier.BuildConfig.DEBUG && relais.startsWith("http://127.0.0.1:"))

    /* ------------------------------------------------------------ LES CLÉS */

    class Cles(val id: String, internal val aes: ByteArray)

    fun cles(code: String): Cles {
        val spec = PBEKeySpec(normaliser(code).toCharArray(), SEL, TOURS, 256)
        val maitre = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
        fun sousCle(usage: String) = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(maitre, "HmacSHA256")); doFinal(usage.toByteArray()) }
        val id = sousCle("pilulier-suivi|id").take(16).joinToString("") { "%02x".format(it) }
        return Cles(id, sousCle("pilulier-suivi|cle"))
    }

    private fun donneesAuthentifiees(id: String) = "pilulier-suivi|$VERSION|$id".toByteArray()

    /* -------------------------------------------------------- LE BLOC CHIFFRÉ */

    fun sceller(clair: String, cles: Cles, aleatoire: SecureRandom = SecureRandom()): String {
        val iv = ByteArray(12).also { aleatoire.nextBytes(it) }
        val ct = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(cles.aes, "AES"), GCMParameterSpec(128, iv))
            updateAAD(donneesAuthentifiees(cles.id))
            doFinal(clair.toByteArray(Charsets.UTF_8))
        }
        val b64 = Base64.getEncoder()
        return json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(),
            buildJsonObject { put("v", VERSION); put("iv", b64.encodeToString(iv)); put("ct", b64.encodeToString(ct)) })
    }

    class Illisible(message: String) : Exception(message)

    fun ouvrir(bloc: String, cles: Cles): String {
        val (iv, ct) = try {
            val o = json.parseToJsonElement(bloc).jsonObject
            if (o["v"]?.jsonPrimitive?.int != VERSION) throw Illisible("Ce compte rendu vient d’une autre version du Pilulier.")
            val d = Base64.getDecoder()
            d.decode(o["iv"]!!.jsonPrimitive.content) to d.decode(o["ct"]!!.jsonPrimitive.content)
        } catch (e: Illisible) { throw e } catch (e: Exception) { throw Illisible("Le compte rendu reçu est abîmé.") }
        if (iv.size != 12) throw Illisible("Le compte rendu reçu est abîmé.")
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(cles.aes, "AES"), GCMParameterSpec(128, iv))
                updateAAD(donneesAuthentifiees(cles.id))
                doFinal(ct).toString(Charsets.UTF_8)
            }
        } catch (e: Exception) {
            throw Illisible("Ce compte rendu ne s’ouvre pas avec ce code de liaison.")
        }
    }
}
