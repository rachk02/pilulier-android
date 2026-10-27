package com.rachk02.pilulier.domaine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/* Spécialités inventées, au format du fichier préparé : aucune ne vient de la base réelle. */
private val FICTIF = """
#source	Base fictive	https://exemple.invalid
#maj	CIS_bdpm.txt	29/09/2026
#maj	CIS_CIP_bdpm.txt	21/10/2026
S	10000001	ESSAIRINE 75 mg, comprimé pelliculé	comprimé pelliculé	orale	ESSAIRINE${'\u001F'}75 mg
S	10000002	ESSAIRINE BIOFICTIF 150 mg, gélule	gélule	orale	ESSAIRINE${'\u001F'}150 mg
S	10000003	FICTIDOL 500 mg/30 mg, comprimé	comprimé	orale	PARAFICTOL${'\u001F'}500 mg${'\u001E'}CODÉFICTINE${'\u001F'}30 mg
S	10000004	SIROFICT 2 mg/ml sirop	sirop	orale	FICTAMINE${'\u001F'}2 mg
P	10000001	3400999999012	plaquette(s) PVC aluminium de 30 comprimé(s)
P	10000002	3400999999029	28 plaquettes prédécoupées unitaires aluminium de 1 gélule
P	10000004	3400999999036	1 flacon(s) en verre brun de 150 ml avec cuillère-mesure
""".trimIndent()

class RepertoireTest {
    private val r = Repertoire.lire(FICTIF.lineSequence())

    @Test fun `lecture des lignes et des dates`() {
        assertEquals(4, r.specialites.size)
        assertEquals("29/09/2026", r.miseAJour)
        val f = r.specialites.first { it.cis == "10000003" }
        assertEquals(listOf(Substance("PARAFICTOL", "500 mg"), Substance("CODÉFICTINE", "30 mg")), f.substances)
    }

    @Test fun `nom, dosage, substance et forme lus dans la denomination`() {
        val e = r.specialites[0]
        assertEquals("Essairine", e.nom)
        assertEquals("75 mg", e.dosage)
        assertEquals("Essairine", e.dci)
        assertEquals(Forme.COMPRIME, e.forme)
        val f = r.specialites[2]
        assertEquals("Fictidol", f.nom)
        assertEquals("500 mg/30 mg", f.dosage)
        assertEquals("Parafictol + Codéfictine", f.dci)
        /* Sans virgule, la forme est retirée de la fin. */
        val s = r.specialites[3]
        assertEquals("Sirofict", s.nom)
        assertEquals("2 mg/ml", s.dosage)
        assertEquals(Forme.SIROP, s.forme)
    }

    @Test fun `recherche par debut de nom, par substance, et faute de frappe`() {
        assertEquals(setOf("10000001", "10000002"), r.chercher("essai").map { it.cis }.toSet())
        assertEquals(listOf("10000002"), r.chercher("essairine biof").map { it.cis })
        assertEquals(listOf("10000003"), r.chercher("parafic").map { it.cis })
        assertEquals("10000003", r.chercher("fictodol").firstOrNull()?.cis)
        assertTrue(r.chercher("e").isEmpty())
    }

    @Test fun `ce qui se vend passe avant ce qui ne se vend plus, l'homeopathie en dernier`() {
        val t = '\t'
        val r = Repertoire.lire(sequenceOf(
            "S${t}20000001${t}FICTIRA 5 CH, granules${t}granules${t}orale${t}FICTIRA POUR PRÉPARATIONS HOMÉOPATHIQUES${'\u001F'}5 CH${t}Commercialisée${t}Autorisation active${t}Enreg homéo (Proc. Nat.)",
            "S${t}20000002${t}FICTIRA 10 mg, comprimé${t}comprimé${t}orale${t}FICTIRA${'\u001F'}10 mg${t}Non commercialisée${t}Autorisation active${t}Procédure nationale",
            "S${t}20000003${t}FICTIRA 20 mg, comprimé${t}comprimé${t}orale${t}FICTIRA${'\u001F'}20 mg${t}Commercialisée${t}Autorisation active${t}Procédure nationale",
        ))
        assertEquals(listOf("20000003", "20000002", "20000001"), r.chercher("fictira").map { it.cis })
        assertTrue(r.specialite("20000001")!!.homeopathie)
        assertTrue(!r.specialite("20000002")!!.commercialisee)
        /* Un fichier d'avant ces colonnes : tout est présumé vendu. */
        assertTrue(this.r.specialites.all { it.commercialisee && !it.homeopathie })
    }

    @Test fun `le code-barres d'une boite donne la presentation`() {
        /* Data Matrix : « 0 » + CIP13 ; ancien EAN-13 : le CIP13 seul. */
        assertEquals("10000001", r.parCode("03400999999012")?.first?.cis)
        assertEquals("10000001", r.parCode("3400999999012")?.first?.cis)
        assertNull(r.parCode("09990000000012"))
        assertNull(r.parCode(null))
    }

    @Test fun `quantite par boite, seulement quand le libelle est clair`() {
        assertEquals(30.0, quantiteDe("plaquette(s) PVC aluminium de 30 comprimé(s)", Forme.COMPRIME)!!, 0.0)
        assertEquals(28.0, quantiteDe("28 plaquettes prédécoupées unitaires aluminium de 1 gélule", Forme.GELULE)!!, 0.0)
        assertEquals(30.0, quantiteDe("30 ampoule(s) en verre brun de 2 ml", Forme.INJECTION)!!, 0.0)
        assertEquals(150.0, quantiteDe("1 flacon(s) en verre brun de 150 ml avec cuillère-mesure", Forme.SIROP)!!, 0.0)
        assertEquals(2.5, quantiteDe("1 flacon de 2,5 ml", Forme.SIROP)!!, 0.0)
        assertNull(quantiteDe("plaquette(s) de 10 comprimé(s) et de 20 comprimé(s)", Forme.COMPRIME))
        assertNull(quantiteDe("1 tube de 30 g", Forme.CREME))
    }

    @Test fun `formes de la base`() {
        assertEquals(Forme.GOUTTES, formeDe("solution buvable en gouttes"))
        assertEquals(Forme.SACHET, formeDe("poudre pour solution buvable en sachet"))
        assertEquals(Forme.INJECTION, formeDe("poudre et solvant pour solution injectable"))
        assertEquals(Forme.GOUTTES, formeDe("collyre en solution"))
        assertEquals(Forme.INHALATEUR, formeDe("poudre pour inhalation"))
        assertNull(formeDe("gaz médicinal"))
    }

    /* Les autres pays embarqués, lus avec la France en une seule base : codes-barres, pays, et temps de lecture. */
    @Test fun `les autres pays se lisent avec la France`() {
        fun lignes(chemin: String) = listOf(chemin, "../$chemin").map(::File).first { it.isFile }
            .let { GZIPInputStream(it.inputStream()).bufferedReader(Charsets.UTF_8).readLines() }
        val france = lignes("app/src/main/assets/bdpm.tsv.gz")
        val us = lignes("app/src/main/assets/pays/us.tsv.gz")
        val ca = lignes("app/src/main/assets/pays/ca.tsv.gz")
        val es = lignes("app/src/main/assets/pays/es.tsv.gz")
        val be = lignes("app/src/main/assets/pays/be.tsv.gz")
        val ch = lignes("app/src/main/assets/pays/ch.tsv.gz")
        val debut = System.nanoTime()
        val r = Repertoire.lire((france + ca + us + es + be + ch).asSequence())
        val lecture = (System.nanoTime() - debut) / 1_000_000
        assertEquals("29/09/2026", r.miseAJour)
        val p = r.specialites.first { it.pays == "US" }.let { r.presentations(it).first() }
        /* Un lecteur d'UPC-A rend 12 chiffres, un lecteur EAN 13 : les deux retrouvent la boîte. */
        assertEquals(p.cis, r.parCode(p.cip13.removePrefix("0"))?.first?.cis)
        assertEquals(p.cis, r.parCode(p.cip13)?.first?.cis)
        assertEquals("FR d'abord", null, r.chercher("doliprane").first().pays)
        assertTrue(r.chercher("lipitor", 30).any { it.pays == "US" })
        assertTrue(r.chercher("tylenol", 30).any { it.pays == "CA" })
        assertTrue(r.chercher("nolotil").any { it.pays == "ES" })
        /* Une boîte espagnole : 847000 + code national + clé. */
        val e = r.specialites.first { it.pays == "ES" && r.presentations(it).isNotEmpty() }.let { r.presentations(it).first() }
        assertTrue(e.cip13.startsWith("847000"))
        assertEquals(e.cis, r.parCode("0" + e.cip13)?.first?.cis)
        /* Belgique : le GTIN-14 de la boîte, et les mentions exigées par le contrat SAM. */
        assertTrue(r.chercher("dafalgan", 60).any { it.pays == "BE" })
        /* Une boîte enregistrée plusieurs fois n'est proposée qu'une fois ; « 1g » trouve « 1 g ». */
        val forte = r.chercher("dafalgan forte")
        assertEquals(forte.size, forte.map { it.pays to it.denomination.lowercase() }.distinct().size)
        assertTrue(r.chercher("dafalgan forte 1g").any { it.pays == "BE" })
        val b = r.specialites.first { it.pays == "BE" && r.presentations(it).any { p -> p.cip13.length == 13 } }
            .let { s -> r.presentations(s).first { it.cip13.length == 13 } }
        assertEquals(b.cis, r.parCode("0" + b.cip13)?.first?.cis)
        val mentions = r.pays.getValue("BE")
        assertEquals("afmps cbip inami spf_economie", mentions["logos"])
        assertTrue(mentions.getValue("version").startsWith("SAMv2 "))
        assertTrue(mentions.getValue("source").startsWith("SAMv2"))
        assertNotNull(mentions["maj"]); assertNotNull(mentions["avertissement"])
        assertNull(r.pays.getValue("CA")["logos"])
        /* Suisse : 7680 + numéro Swissmedic + code de la boîte + clé, et la substance sous son nom latin. */
        val c = r.chercher("dafalgan", 60).first { it.pays == "CH" && r.presentations(it).isNotEmpty() }
        val boite = r.presentations(c).first()
        assertTrue(boite.cip13.startsWith("7680") && boite.cip13.length == 13)
        assertEquals(c.cis, r.parCode(boite.cip13)?.first?.cis)
        assertTrue(r.chercher("paracetamolum", 60).any { it.pays == "CH" })
        /* Le parfum entre parenthèses ne fait pas partie du dosage. */
        assertEquals("500 mg", dosageDe("Dafalgan Direct 500 mg (Grapefruit), Granulat", "granulés"))
        assertTrue(r.pays.values.all { it["licence"].orEmpty().isNotBlank() })
        val t0 = System.nanoTime()
        repeat(10) { r.chercher("parac"); r.chercher("amoxiciline") }
        println("France, Canada, États-Unis, Espagne, Belgique, Suisse : ${r.specialites.size} médicaments, lus en $lecture ms, recherche ≈ ${(System.nanoTime() - t0) / 20 / 1_000_000} ms")
    }

    /* Le fichier réellement embarqué : sa structure, et le temps d'une recherche. */
    @Test fun `le fichier embarque se lit et se cherche vite`() {
        val f = listOf("src/main/assets/bdpm.tsv.gz", "app/src/main/assets/bdpm.tsv.gz").map(::File).first { it.isFile }
        val debut = System.nanoTime()
        val vrai = GZIPInputStream(f.inputStream()).bufferedReader(Charsets.UTF_8).useLines { Repertoire.lire(it.toList().asSequence()) }
        val lecture = (System.nanoTime() - debut) / 1_000_000
        assertTrue(vrai.specialites.size > 10_000)
        assertNotNull(vrai.miseAJour)
        assertTrue(vrai.specialites.none { it.denomination.contains('Ã') })
        /* Le code-barres d'une boîte française (« 0 » + CIP13) retrouve sa spécialité, pour chaque présentation. */
        val presentations = vrai.specialites.flatMap { vrai.presentations(it) }
        assertTrue(presentations.size > 10_000)
        for (p in presentations) {
            val (sp, _) = vrai.parCode("0" + p.cip13) ?: error("code introuvable : ${p.cip13}")
            assertEquals(p.cis, sp.cis)
        }
        val lisibles = vrai.specialites.count { it.nom.isNotBlank() && it.forme != null }
        assertTrue("noms et formes lus : $lisibles", lisibles > vrai.specialites.size * 9 / 10)
        val t0 = System.nanoTime()
        repeat(20) { vrai.chercher("parac"); vrai.chercher("amoxiciline") }
        val recherche = (System.nanoTime() - t0) / 40 / 1_000_000
        println("répertoire : ${vrai.specialites.size} spécialités, lu en $lecture ms, recherche ≈ $recherche ms")
    }
}
