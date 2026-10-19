package com.rachk02.pilulier.impression

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.FicheUrgence
import com.rachk02.pilulier.domaine.LANGUE
import com.rachk02.pilulier.domaine.Rapport
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.matriceQr
import java.io.File

/*
 * Les pages imprimées, dessinées point par point sur une page A4 (urgence.js et buildReport de l'ancien).
 * Pas de WebView : le natif dessine lui-même.
 *
 * L'impression garde le style (règle 10 de l'ancien) : papier kaki, filets, capitales espacées, cases
 * dessinées ; jamais un fond blanc. Ces fonctions écrivent le fichier sans lancer l'imprimante : on peut le
 * regarder, le partager ou l'imprimer ensuite.
 */
private const val LARGEUR = 595f  // A4 en points
private const val HAUTEUR = 842f
private const val MARGE = 40f

private val PAPIER = 0xFFCDC499.toInt()
private val PAPIER_HAUT = 0xFFD4CCA4.toInt()
private val ENCRE = 0xFF1E1C14.toInt()
private val ENCRE3 = 0xFF6D6750.toInt()
private val FILET = 0xFF9A9169.toInt()
private val ACCENT = 0xFF8F3122.toInt()

private val MONO = Typeface.MONOSPACE
private val MONO_GRAS = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

private fun peinture(taille: Float, couleur: Int = ENCRE, gras: Boolean = false, espace: Float = 0f) =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = taille; color = couleur; typeface = if (gras) MONO_GRAS else MONO; letterSpacing = espace
    }

private fun trait(couleur: Int = FILET, epaisseur: Float = 0.8f) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = couleur; strokeWidth = epaisseur }

private fun aplat(couleur: Int) = Paint().apply { style = Paint.Style.FILL; color = couleur }

private fun majuscules(t: String) = t.uppercase(LANGUE)

/** Un texte qui passe à la ligne dans [largeur] ; rend sa hauteur. */
private fun Canvas.bloc(t: String, x: Float, y: Float, largeur: Float, p: TextPaint): Float {
    val l = StaticLayout.Builder.obtain(t, 0, t.length, p, largeur.toInt().coerceAtLeast(1))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.15f).build()
    save(); translate(x, y); l.draw(this); restore()
    return l.height.toFloat()
}

private fun hauteurBloc(t: String, largeur: Float, p: TextPaint): Float =
    StaticLayout.Builder.obtain(t, 0, t.length, p, largeur.toInt().coerceAtLeast(1)).setLineSpacing(0f, 1.15f).build().height.toFloat()

/** Les pages successives d'un document, chacune au papier kaki ; [besoin] tourne la page s'il le faut. */
private class Feuilles(private val doc: PdfDocument) {
    private var numero = 0
    private var page: PdfDocument.Page? = null
    lateinit var c: Canvas
    var y = MARGE

    fun nouvelle() {
        page?.let { doc.finishPage(it) }
        numero++
        page = doc.startPage(PdfDocument.PageInfo.Builder(LARGEUR.toInt(), HAUTEUR.toInt(), numero).create())
        c = page!!.canvas
        c.drawRect(0f, 0f, LARGEUR, HAUTEUR, aplat(PAPIER))
        y = MARGE
    }

    fun besoin(h: Float) { if (y + h > HAUTEUR - MARGE) nouvelle() }

    fun finir() { page?.let { doc.finishPage(it) }; page = null }
}

/** Les quatre cases de statut (icons.js : markTaken, markMissed, markSkipped, markDue). */
private fun Canvas.marque(s: Statut, x: Float, y: Float, cote: Float = 9f) {
    val r = RectF(x, y, x + cote, y + cote)
    when (s) {
        Statut.PRIS -> {
            drawRect(r, trait(ENCRE, 1.1f))
            val p = Path().apply { moveTo(x + cote * 0.2f, y + cote * 0.55f); lineTo(x + cote * 0.42f, y + cote * 0.78f); lineTo(x + cote * 0.82f, y + cote * 0.25f) }
            drawPath(p, trait(ENCRE, 1.3f).apply { strokeCap = Paint.Cap.ROUND })
        }
        Statut.EN_RETARD -> {
            drawRect(r, trait(ENCRE, 1.4f))
            drawLine(r.left, r.top, r.right, r.bottom, trait(ENCRE, 1.2f)); drawLine(r.right, r.top, r.left, r.bottom, trait(ENCRE, 1.2f))
        }
        Statut.SAUTE -> {
            save(); clipRect(r)
            var k = -cote
            while (k < cote) { drawLine(x + k, y + cote, x + k + cote, y, trait(ENCRE, 0.7f)); k += 2.5f }
            restore(); drawRect(r, trait(ENCRE, 1f))
        }
        else -> drawRect(r, trait(ENCRE3, 0.8f))
    }
}

/** La marque du Pilulier, depuis le même dessin vectoriel que l'icône. */
private fun Canvas.marquePilulier(ctx: Context, x: Float, y: Float, cote: Float) {
    ContextCompat.getDrawable(ctx, R.drawable.ic_marque)?.apply {
        setBounds(x.toInt(), y.toInt(), (x + cote).toInt(), (y + cote).toInt()); draw(this@marquePilulier)
    }
}

/** Le QR de la fiche, carré par carré, au trait d'encre sur le papier. */
private fun Canvas.qr(texte: String, x: Float, y: Float, cote: Float): Boolean {
    val m = matriceQr(texte) ?: return false
    val k = cote / m.width
    drawRect(x, y, x + cote, y + cote, aplat(PAPIER_HAUT))
    val e = aplat(ENCRE)
    for (i in 0 until m.width) for (j in 0 until m.height) if (m.get(i, j)) drawRect(x + i * k, y + j * k, x + (i + 1) * k, y + (j + 1) * k, e)
    drawRect(x, y, x + cote, y + cote, trait(FILET))
    return true
}

private fun fichier(ctx: Context, nom: String): File =
    File(ctx.cacheDir, "impressions").apply { mkdirs() }.let { File(it, nom) }

/* ------------------------------------------------------------ LA FICHE */

/**
 * La fiche d'urgence, à découper et à plier. Un exemplaire par défaut ; le second, celui du frigo, se
 * demande : une fiche imprimée en double sans l'avoir voulu, c'est du papier perdu et une seconde feuille
 * qui traîne avec des données médicales dessus.
 */
fun fichePdf(ctx: Context, f: FicheUrgence, exemplaires: Int = 1): File {
    val doc = PdfDocument()
    val fs = Feuilles(doc); fs.nouvelle()
    val c = fs.c
    val titre = peinture(11f, gras = true, espace = 0.16f)
    c.drawText(majuscules("Fiche d'urgence"), MARGE, fs.y + 11f, titre)
    c.drawText(if (exemplaires > 1) "Découper et plier · un pour le portefeuille, un pour le frigo"
        else "Découper et plier · à glisser dans le portefeuille", MARGE + 140f, fs.y + 11f, peinture(8f, ENCRE3))
    fs.y += 20f
    c.drawLine(MARGE, fs.y, LARGEUR - MARGE, fs.y, trait(ENCRE, 1.2f))
    fs.y += 14f

    repeat(exemplaires.coerceIn(1, 2)) {
        val haut = fs.y
        val xCarte = MARGE + 12f
        val lCarte = 340f
        val xQr = xCarte + lCarte + 18f
        var y = haut + 26f
        val corps = peinture(9f)
        val libelle = peinture(7f, ENCRE3, gras = true, espace = 0.14f)

        /* La carte, d'abord mesurée pour poser son cadre, puis dessinée. */
        fun lignes(dessiner: Boolean): Float {
            var yy = y
            fun texte(t: String, p: TextPaint, dx: Float = 0f, l: Float = lCarte - 24f) =
                if (dessiner) c.bloc(t, xCarte + 12f + dx, yy, l, p) else hauteurBloc(t, l, p)
            if (dessiner) {
                c.drawText(majuscules("Fiche d'urgence"), xCarte + 12f, yy + 8f, peinture(8f, gras = true, espace = 0.16f))
                val pd = peinture(8f); c.drawText(f.date, xCarte + lCarte - 12f - pd.measureText(f.date), yy + 8f, pd)
            }
            yy += 14f
            if (dessiner) c.drawLine(xCarte + 12f, yy, xCarte + lCarte - 12f, yy, trait()); yy += 8f
            yy += texte(f.nom, peinture(16f, gras = true))
            if (f.identite.isNotBlank()) yy += texte(f.identite, peinture(8f, ENCRE3))
            yy += 6f
            fun rangee(lf: com.rachk02.pilulier.domaine.LigneFiche) {
                if (dessiner) c.drawText(majuscules(lf.libelle), xCarte + 12f, yy + 8f, libelle)
                yy += texte(lf.valeur, peinture(9f, if (lf.forte) ACCENT else ENCRE, gras = lf.forte), 78f, lCarte - 102f) + 5f
                if (dessiner) c.drawLine(xCarte + 12f, yy, xCarte + lCarte - 12f, yy, trait(FILET, 0.5f)); yy += 6f
            }
            f.avant.forEach(::rangee)
            if (dessiner) c.drawText(majuscules("Traitement en cours"), xCarte + 12f, yy + 8f, libelle)
            yy += 14f
            if (f.traitement.isEmpty()) yy += texte("Aucun.", corps)
            for (t in f.traitement) {
                if (dessiner) c.drawText(t.nom, xCarte + 12f, yy + 9f, peinture(9f, gras = true))
                yy += 12f
                yy += texte(t.horaires, peinture(7.5f, ENCRE3)) + 4f
            }
            if (dessiner) c.drawLine(xCarte + 12f, yy, xCarte + lCarte - 12f, yy, trait(FILET, 0.5f)); yy += 6f
            f.apres.forEach(::rangee)
            return yy + 6f
        }
        val bas = lignes(false)
        c.drawRect(xCarte, haut + 14f, xCarte + lCarte, bas, aplat(PAPIER_HAUT))
        c.drawRect(xCarte, haut + 14f, xCarte + lCarte, bas, trait(ENCRE, 1.5f))
        lignes(true)

        /* Le QR, à côté : un secouriste le lit avec l'appareil photo de n'importe quel téléphone. */
        val cote = 118f
        if (c.qr(f.texteQr, xQr, haut + 22f, cote)) {
            c.bloc("Scanner avec l’appareil photo", xQr, haut + 28f + cote, cote, peinture(7f, ENCRE3))
        } else {
            c.bloc("Fiche trop longue pour un QR code.", xQr, haut + 22f, cote, peinture(8f, ENCRE3))
        }
        /* Le pointillé de découpe autour de l'exemplaire. */
        val coupe = trait(ENCRE3, 0.6f).apply { pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f) }
        c.drawRect(MARGE, haut, LARGEUR - MARGE, bas + 14f, coupe)
        fs.y = bas + 30f
    }
    fs.finir()
    return ecrire(doc, fichier(ctx, "fiche-urgence.pdf"))
}

/* ---------------------------------------------------------- LE RAPPORT */

fun rapportPdf(ctx: Context, r: Rapport): File {
    val doc = PdfDocument()
    val fs = Feuilles(doc); fs.nouvelle()
    val l = LARGEUR - 2 * MARGE
    val libelle = peinture(7f, ENCRE3, gras = true, espace = 0.14f)

    /* La plaque signalétique : la marque, puis le patient, la naissance, l'édition, la période. */
    run {
        val c = fs.c
        val h = 60f
        c.drawRect(MARGE, fs.y, MARGE + l, fs.y + h, trait(ENCRE, 1.5f))
        c.marquePilulier(ctx, MARGE + 8f, fs.y + 14f, 32f)
        c.drawText("PILULIER", MARGE + 48f, fs.y + 24f, peinture(10f, gras = true, espace = 0.16f))
        c.bloc("Suivi des prises de médicaments", MARGE + 48f, fs.y + 30f, 110f, peinture(6.5f, ENCRE3))
        val cellules = listOf("Patient" to r.patient, "Né(e) le" to r.naissance, "Édité le" to r.editeLe, "Période" to r.periode)
        val x0 = MARGE + 170f; val lc = (l - 170f) / 4
        cellules.forEachIndexed { i, (k, v) ->
            val x = x0 + i * lc
            c.drawLine(x, fs.y, x, fs.y + h, trait(FILET, 0.6f))
            c.drawText(majuscules(k), x + 8f, fs.y + 18f, libelle)
            c.bloc(v, x + 8f, fs.y + 24f, lc - 14f, peinture(9.5f, gras = true))
        }
        fs.y += h + 22f
        c.drawText("Suivi du traitement", MARGE, fs.y + 18f, peinture(20f, gras = true))
        fs.y += 28f
        r.sousTitres.forEach { fs.y += c.bloc(it, MARGE, fs.y, l, peinture(9f, ENCRE3)) + 2f }
        fs.y += 10f
    }

    fun section(t: String) {
        fs.besoin(40f)
        fs.c.drawText(majuscules(t), MARGE, fs.y + 8f, libelle)
        fs.y += 13f
        fs.c.drawLine(MARGE, fs.y, MARGE + l, fs.y, trait(FILET, 0.6f))
        fs.y += 10f
    }

    /* L'observance, en grand : c'est le chiffre qu'on regarde. */
    section("Observance sur 30 jours")
    run {
        fs.besoin(110f)
        val c = fs.c
        val o = r.observance
        val h = 96f
        c.drawRect(MARGE, fs.y, MARGE + l, fs.y + h, trait(ENCRE, 1.5f))
        c.drawText(o.taux?.let { "$it%" } ?: "-", MARGE + 14f, fs.y + 36f, peinture(28f, gras = true))
        c.drawText(majuscules("${o.prises} / ${o.total} prises validées"), MARGE + 110f, fs.y + 34f, libelle)
        val lc = (l - 28f) / 4
        listOf(o.prises to "validées", o.oubliees to "oubliées", o.sautees to "sautées", r.serie to "jours d'affilée")
            .forEachIndexed { i, (n, mot) ->
                val x = MARGE + 14f + i * lc
                c.drawRect(x, fs.y + 46f, x + lc, fs.y + h - 10f, trait(FILET, 0.6f))
                c.drawText(n.toString(), x + 8f, fs.y + 66f, peinture(14f, gras = true))
                c.drawText(majuscules(mot), x + 8f, fs.y + 80f, peinture(6.5f, ENCRE3, espace = 0.1f))
            }
        fs.y += h + 18f
    }

    /* Le traitement, en tableau de relevé. */
    section("Traitement en cours")
    run {
        val colonnes = listOf("Médicament" to 0.2f, "Dosage" to 0.13f, "Horaires" to 0.22f, "Consigne" to 0.3f, "Depuis" to 0.15f)
        fun x(i: Int) = MARGE + colonnes.take(i).sumOf { it.second.toDouble() }.toFloat() * l
        fun entete() {
            colonnes.forEachIndexed { i, (k, _) -> fs.c.drawText(majuscules(k), x(i) + 4f, fs.y + 9f, libelle) }
            fs.y += 14f; fs.c.drawLine(MARGE, fs.y, MARGE + l, fs.y, trait(ENCRE, 1f)); fs.y += 4f
        }
        fs.besoin(30f); entete()
        for (t in r.traitement) {
            val cellules = listOf(t.nom, t.dosage, t.horaires, t.consigne, t.depuis)
            val p = { i: Int -> peinture(8.5f, gras = i == 0) }
            val h = cellules.mapIndexed { i, v -> hauteurBloc(v, colonnes[i].second * l - 8f, p(i)) }.max() + 8f
            if (fs.y + h > HAUTEUR - MARGE) { fs.nouvelle(); entete() }
            cellules.forEachIndexed { i, v -> fs.c.bloc(v, x(i) + 4f, fs.y + 3f, colonnes[i].second * l - 8f, p(i)) }
            fs.y += h; fs.c.drawLine(MARGE, fs.y, MARGE + l, fs.y, trait(FILET, 0.5f)); fs.y += 2f
        }
        fs.y += 16f
    }

    /* Les sept derniers jours, prise par prise, avec les cases dessinées. */
    section("Les sept derniers jours")
    run {
        fs.besoin(90f)
        val c = fs.c
        val lc = l / 7
        var hMax = 0f
        r.jours.forEachIndexed { i, j ->
            val x = MARGE + i * lc
            c.drawText(majuscules(j.libelle), x + 6f, fs.y + 10f, libelle)
            j.statuts.forEachIndexed { k, s -> c.marque(s, x + 6f + (k % 5) * 12f, fs.y + 18f + (k / 5) * 12f) }
            hMax = maxOf(hMax, 30f + ((j.statuts.size + 4) / 5) * 12f)
            c.drawRect(x, fs.y, x + lc - 4f, fs.y + hMax, trait(FILET, 0.5f))
        }
        if (r.jours.isEmpty()) hMax = fs.c.bloc("Aucune prise prévue sur la semaine.", MARGE, fs.y, l, peinture(8.5f, ENCRE3))
        fs.y += hMax + 10f
        var x = MARGE
        listOf(Statut.PRIS to "pris", Statut.EN_RETARD to "oublié", Statut.SAUTE to "sauté", Statut.A_VENIR to "à venir").forEach { (s, mot) ->
            c.marque(s, x, fs.y); c.drawText(mot, x + 13f, fs.y + 8f, peinture(8f)); x += 80f
        }
        fs.y += 26f
    }

    /* Les constantes, si l'aidant en a relevé. */
    if (r.mesures.isNotEmpty()) {
        section("Constantes relevées (60 jours)")
        val colonnes = listOf("Date" to 0.18f, "Mesure" to 0.27f, "Valeur" to 0.25f, "Note" to 0.3f)
        fun x(i: Int) = MARGE + colonnes.take(i).sumOf { it.second.toDouble() }.toFloat() * l
        fun entete() {
            colonnes.forEachIndexed { i, (k, _) -> fs.c.drawText(majuscules(k), x(i) + 4f, fs.y + 9f, libelle) }
            fs.y += 14f; fs.c.drawLine(MARGE, fs.y, MARGE + l, fs.y, trait(ENCRE, 1f)); fs.y += 4f
        }
        fs.besoin(30f); entete()
        for (m in r.mesures) {
            if (fs.y + 16f > HAUTEUR - MARGE) { fs.nouvelle(); entete() }
            listOf(m.date, m.mesure, m.valeur, m.note).forEachIndexed { i, v ->
                fs.c.drawText(v, x(i) + 4f, fs.y + 10f, peinture(8.5f, gras = i == 2))
            }
            fs.y += 15f; fs.c.drawLine(MARGE, fs.y, MARGE + l, fs.y, trait(FILET, 0.4f)); fs.y += 1f
        }
        fs.y += 14f
    }

    fs.besoin(40f)
    fs.c.drawLine(MARGE, fs.y, MARGE + l, fs.y, trait(FILET, 0.6f)); fs.y += 8f
    fs.c.bloc(r.pied, MARGE, fs.y, l, peinture(7.5f, ENCRE3))
    fs.finir()
    return ecrire(doc, fichier(ctx, "rapport-medecin.pdf"))
}

private fun ecrire(doc: PdfDocument, f: File): File {
    f.outputStream().use { doc.writeTo(it) }
    doc.close()
    return f
}
