package com.rachk02.pilulier.domaine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.zip.GZIPInputStream

/* Fiches inventées, au format du fichier préparé : aucune ne vient de la base réelle. */
private val FICTIF = """
#source	Base fictive	https://exemple.invalid
#maj	CIS_GENER_bdpm.txt	29/09/2026
T	10000001	LABO FICTIF	Oui	12/03/2010
T	10000002	AUTRE LABO	Non	01/01/2020
X	3400999999012	Présentation active	Déclaration de commercialisation	65%	2,18
G	10000001	7	0
G	10000002	7	1
GL	7	ESSAIRINE 75 mg - ESSAIRINE FICTIVE 75 mg, comprimé
C	10000001	liste I
C	10000001	prescription hospitalière
D	10000001		1	Rupture de stock	01/10/2026	20/10/2026		https://exemple.invalid/rupture
I	10000001	0	2026-01-01	2026-12-31
I	10000001	1	2020-01-01	2021-01-01
IL	0	Information en cours	https://exemple.invalid/a
IL	1	Information finie	https://exemple.invalid/b
M	10000001	N02BE01	05/10/2026
H	10000001	20200401	Important	https://exemple.invalid/has
""".trimIndent()

class FichesTest {
    private val f = Fiches.lire(FICTIF.lineSequence())
    private val jour = LocalDate.of(2026, 10, 27)

    @Test fun `fiche complete d'une specialite`() {
        val fiche = f.de("10000001", jour)
        assertEquals("LABO FICTIF", fiche.titulaires)
        assertTrue(fiche.surveillanceRenforcee)
        assertEquals("0", fiche.type)
        assertEquals(listOf("10000002" to "1"), fiche.membres)
        assertEquals(listOf("liste I", "prescription hospitalière"), fiche.conditions)
        assertTrue(fiche.disponibilites.single().alerte)
        assertEquals("N02BE01", fiche.atc)
        assertTrue(fiche.interetMajeur)
        assertEquals("Important", fiche.smr?.valeur)
        assertEquals("65%", f.boite("3400999999012")?.taux)
    }

    @Test fun `une information de securite finie n'est plus montree`() {
        assertEquals(listOf("Information en cours"), f.de("10000001", jour).infos.map { it.texte })
        assertTrue(f.de("10000001", LocalDate.of(2027, 1, 2)).infos.isEmpty())
    }

    @Test fun `une specialite sans rien de plus a une fiche vide`() {
        val fiche = f.de("10000002", jour)
        assertFalse(fiche.surveillanceRenforcee)
        assertNull(fiche.atc)
        assertTrue(fiche.infos.isEmpty() && fiche.conditions.isEmpty())
    }

    @Test fun `dates de la base`() {
        assertEquals("01/04/2020", dateDeLaBase("20200401"))
        assertEquals("16/11/2021", dateDeLaBase("2021-11-16"))
        assertEquals("05/10/2026", dateDeLaBase("05/10/2026"))
    }

    /* Le vrai fichier embarqué : il se lit, et chaque spécialité a son laboratoire. */
    @Test fun `le fichier embarque se lit`() {
        val fichier = listOf("src/main/assets/bdpm_fiches.tsv.gz", "app/src/main/assets/bdpm_fiches.tsv.gz").map(::File).first { it.exists() }
        val lues = GZIPInputStream(fichier.inputStream()).bufferedReader(Charsets.UTF_8).useLines { Fiches.lire(it) }
        assertTrue(lues.majs.keys.containsAll(listOf("CIS_GENER_bdpm.txt", "CIS_CIP_Dispo_Spec.txt", "CIS_InfoImportantes.txt")))
    }
}
