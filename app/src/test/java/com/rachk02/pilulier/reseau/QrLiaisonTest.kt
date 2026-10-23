package com.rachk02.pilulier.reseau

import com.rachk02.pilulier.domaine.chercherTexte
import com.rachk02.pilulier.domaine.matriceQr
import org.junit.Assert.assertEquals
import org.junit.Test

/* Le QR code que montre le téléphone partagé, relu par le lecteur du téléphone qui suit. */
class QrLiaisonTest {
    @Test fun `le qr code affiche se relit en liaison`() {
        val texte = Liaison.lien("Q3UX-KA9Y-SXWF-NAMW-9DBA", "https://pilulier-inky.vercel.app/api/suivi")
        val m = matriceQr(texte)!!
        val k = 8
        val l = m.width * k; val h = m.height * k
        val pixels = IntArray(l * h) { i -> if (m.get((i % l) / k, (i / l) / k)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val lu = chercherTexte(pixels, l, h) { Liaison.lireLien(it) != null }
        assertEquals("Q3UXKA9YSXWFNAMW9DBA", Liaison.lireLien(lu!!)!!.code)
    }
}
