package com.rachk02.pilulier.reseau

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PaquetsTest {
    @Test fun `l'index publie se lit, un nom de fichier inattendu est ecarte`() {
        val l = Paquets.lireIndex("""{"version":1,"paquets":[
            {"code":"CA","nom":"Canada","fichier":"ca.tsv.gz","octets":12,"sha256":"ab","maj":"27/10/2026","medicaments":3,"source":"S","licence":"L"},
            {"code":"XX","nom":"Piège","fichier":"../../x.gz","octets":1,"sha256":"","maj":"","medicaments":0,"source":"","licence":""}]}""")
        assertEquals(listOf("CA"), l.map { it.code })
        assertEquals(12L, l[0].octets)
        assertTrue(Paquets.lireIndex("pas du json").isEmpty())
    }

    /* L'index réellement publié avec le site. */
    @Test fun `l'index du site annonce des paquets presents`() {
        val dossier = listOf("site/statique/bases", "../site/statique/bases").map(::File).first { it.isDirectory }
        val l = Paquets.lireIndex(File(dossier, "index.json").readText())
        assertTrue(l.size >= 2)
        for (o in l) assertEquals(o.octets, File(dossier, o.fichier).length())
        /* La Belgique porte les mentions du contrat SAM ; les autres pays n'en ont pas. */
        val be = l.first { it.code == "BE" }
        assertEquals("afmps cbip inami spf_economie", be.mentions["logos"])
        assertTrue(be.mentions.getValue("version").startsWith("SAMv2 "))
        assertTrue(be.mentions.containsKey("avertissement"))
        assertTrue(l.first { it.code == "CA" }.mentions.isEmpty())
    }
}
