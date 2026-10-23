package com.rachk02.pilulier.domaine

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/*
 * Le code de verrouillage : six chiffres, comme un téléphone. On n'en garde jamais que l'empreinte,
 * salée et étirée (PBKDF2) : six chiffres ne font qu'un million de possibilités, l'étirement rend
 * chaque essai coûteux pour qui aurait copié le fichier. Au téléphone, c'est l'attente imposée après
 * les erreurs qui protège.
 */

const val LONGUEUR_CODE = 6
private const val TOURS = 60_000

fun codeValide(code: String) = code.length == LONGUEUR_CODE && code.all { it in '0'..'9' }

fun nouveauSel(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

fun empreinteCode(code: String, sel: ByteArray, tours: Int = TOURS): ByteArray {
    val spec = PBEKeySpec(code.toCharArray(), sel, tours, 256)
    return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
}

/** Comparaison en temps constant : la durée ne dit pas combien de chiffres étaient justes. */
fun memeEmpreinte(a: ByteArray, b: ByteArray) = MessageDigest.isEqual(a, b)

/** Les essais libres avant la première attente. */
const val ESSAIS_LIBRES = 5

/**
 * L'attente imposée après [echecs] erreurs de suite, en millisecondes : rien pendant les cinq premières,
 * puis 30 s, 1 min, 5 min, et 15 min au-delà.
 */
fun attenteApres(echecs: Int): Long = when {
    echecs < ESSAIS_LIBRES -> 0
    echecs == ESSAIS_LIBRES -> 30_000
    echecs == ESSAIS_LIBRES + 1 -> 60_000
    echecs == ESSAIS_LIBRES + 2 -> 5 * 60_000
    else -> 15 * 60_000
}

/** Après combien de temps hors de l'application elle se reverrouille : le temps d'un appel ou d'une photo. */
const val GRACE_MS = 30_000L

/*
 * Le temps de grâce quand c'est l'application elle-même qui a ouvert un écran du système et qu'on y
 * revient : choisir où enregistrer une sauvegarde, photographier une boîte, imprimer, accorder une
 * autorisation. Ces écrans prennent souvent plus de trente secondes, et redemander le code au retour
 * n'apprend rien : le téléphone n'a pas changé de main entre-temps.
 */
const val GRACE_ACCOMPAGNEE_MS = 5 * 60_000L
