package com.rachk02.pilulier.donnees

import java.io.File
import java.util.UUID

/*
 * Les photos de boîtes, en fichiers JPEG dans un dossier privé de l'application : la base n'en garde
 * que le nom. Rien ne sort de ce dossier, sauf dans une sauvegarde que l'utilisateur demande.
 */
class Photos(private val dossier: File) {

    fun fichier(nom: String): File? = nom.takeIf { nomValide(it) }?.let { File(dossier, it) }?.takeIf { it.isFile }

    /** Écrit une nouvelle photo et rend son nom ; un nom neuf à chaque fois, l'ancienne reste tant qu'on la cite. */
    fun ecrire(octets: ByteArray, nom: String = "${UUID.randomUUID()}.jpg"): String {
        require(nomValide(nom))
        dossier.mkdirs()
        File(dossier, nom).writeBytes(octets)
        return nom
    }

    fun lire(nom: String): ByteArray? = fichier(nom)?.readBytes()

    /** Efface les photos qu'aucun médicament ne cite plus : remplacées, ou parties avec leur médicament. */
    fun menage(citees: Collection<String>) {
        val garder = citees.toSet()
        dossier.listFiles()?.filter { it.isFile && it.name !in garder }?.forEach { it.delete() }
    }

    companion object {
        /* Un nom vient de la base ou d'une sauvegarde : jamais de chemin, pour ne rien écrire hors du dossier. */
        fun nomValide(n: String) = n.isNotBlank() && n.none { it == '/' || it == '\\' } && n != "." && n != ".."
    }
}
