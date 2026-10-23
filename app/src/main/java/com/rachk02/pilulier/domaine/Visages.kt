package com.rachk02.pilulier.domaine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Les visages des profils (avatars.js et draw.js de l'ancien) : un portrait griffonné, tiré trait par trait
 * d'une graine. La même graine redonne toujours le même visage, et le même qu'avant : le générateur
 * (mulberry32), le hachage (FNV-1a), les catalogues et l'ordre des tirages sont repris à l'identique.
 * Changer l'ordre d'un seul tirage changerait tous les visages déjà choisis.
 *
 * Le dessin est rendu en traits (des polylignes) dans un carré de 100 sur 100 ; l'écran les trace à
 * l'encre du thème. L'ancien posait une petite pastille de couleur dans l'angle : elle n'est pas reprise.
 */

/** Un trait : une polyligne, fermée ou non, son épaisseur et son opacité (unités du carré de 100). */
class Trait(val points: List<Pair<Double, Double>>, val ferme: Boolean, val epaisseur: Double, val opacite: Double)

/** L'arrondi de l'ancien (draw.js, n) : au centième, comme `Math.round(v * 100) / 100`. */
fun centieme(v: Double): Double = Math.floor(v * 100 + 0.5) / 100

/** Le générateur de l'ancien, à l'identique (mulberry32). */
class Des(graine: Int) {
    private var a = graine
    fun r(): Double {
        a += 0x6D2B79F5
        var t = (a xor (a ushr 15)) * (1 or a)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
    }
    fun f(a: Double = 0.0, b: Double = 1.0) = a + r() * (b - a)
    fun i(a: Int, b: Int) = floor(a + r() * (b - a + 1)).toInt()
    fun <T> pick(l: List<T>): T = l[floor(r() * l.size).toInt()]
    fun <T> weigh(paires: List<Pair<T, Int>>): T {
        val total = paires.sumOf { it.second }
        var x = r() * total
        for ((v, w) in paires) { x -= w; if (x <= 0) return v }
        return paires.last().first
    }
    fun chance(p: Double) = r() < p
}

/** Le hachage de l'ancien (FNV-1a sur les unités de chaque caractère, comme `charCodeAt(0)`). */
fun hashGraine(texte: String): Int {
    var h = 2166136261L.toInt()
    var i = 0
    while (i < texte.length) {
        val cp = texte.codePointAt(i)
        h = (h xor texte[i].code) * 16777619
        i += Character.charCount(cp)
    }
    return h
}

private typealias P = Pair<Double, Double>

private class Plume(val d: Des) {
    val traits = mutableListOf<Trait>()

    fun shaky(pts: List<P>, amp: Double) = pts.map { (x, y) -> centieme(x + d.f(-amp, amp)) to centieme(y + d.f(-amp, amp)) }

    /** Le trait crayonné : deux passes légèrement décalées, comme un repassage. */
    fun sketch(pts: List<P>, w: Double = 2.0, close: Boolean = false, amp: Double = 0.7, passes: Int = 2, op: Double = 1.0) {
        for (p in 0 until passes) {
            traits += Trait(shaky(pts, amp), close, centieme(w - p * 0.35), if (p > 0) op * 0.5 else op)
        }
    }

    fun blob(cx: Double, cy: Double, rx: Double, ry: Double, steps: Int = 26, warp: Double = 0.09, w: Double = 2.2, amp: Double = 0.6) {
        val a1 = d.f(0.0, 6.28); val a2 = d.f(0.0, 6.28)
        val k1 = d.f(-warp, warp); val k2 = d.f(-warp, warp)
        val pts = (0..steps).map { i ->
            val t = i.toDouble() / steps * PI * 2
            val rr = 1 + k1 * sin(t * 2 + a1) + k2 * sin(t * 3 + a2)
            (cx + cos(t) * rx * rr) to (cy + sin(t) * ry * rr)
        }
        sketch(pts, w = w, amp = amp)
    }

    /** Arc crayonné, en radians. */
    fun arc(cx: Double, cy: Double, r: Double, from: Double, to: Double, w: Double = 1.8, ry: Double? = null,
            amp: Double = 0.45, passes: Int = 2, steps: Int = 12) {
        val pts = (0..steps).map { i ->
            val t = from + (to - from) * (i.toDouble() / steps)
            (cx + cos(t) * r) to (cy + sin(t) * (ry ?: r))
        }
        sketch(pts, w = w, amp = amp, passes = passes)
    }

    fun hatch(x: Double, y: Double, w: Double, h: Double, step: Double = 3.2, lw: Double = 1.0, op: Double = 0.7,
              slant: Double = 0.55, jitter: Double = 1.0) {
        var i = -h
        while (i < w) {
            val a = x + i + d.f(-jitter, jitter)
            val b = x + i + h * slant + d.f(-jitter, jitter)
            sketch(listOf(a to y, b to y + h), w = lw, amp = 0.35, passes = 1, op = op)
            i += step
        }
    }
}

private class Tete(val cx: Double, val cy: Double, val rx: Double, val ry: Double)

private val TETES = listOf("ronde", "ovale", "poire", "carree", "longue")
private val YEUX = listOf("points", "ronds", "grands", "fermes", "plisses", "ovales")
private val NEZ = listOf("trait", "crochet", "bouton", "large", "triangle")

private fun Plume.oeil(cle: String, x: Double, y: Double, s: Double) = when (cle) {
    "points" -> sketch(listOf(x to y - 1, x to y + 1), w = 3.2, amp = .3, passes = 1)
    "ronds" -> { blob(x, y, 2.6 * s, 2.6 * s, steps = 12, w = 1.6, amp = .35, warp = .1)
        sketch(listOf(x to y, x + .4 to y), w = 2.4, amp = .2, passes = 1) }
    "grands" -> { blob(x, y, 3.6 * s, 3.9 * s, steps = 14, w = 1.7, amp = .35, warp = .08)
        blob(x + d.f(-.8, .8), y + .6, 1.5, 1.5, steps = 8, w = 2.6, amp = .2) }
    "fermes" -> arc(x, y, 3.2 * s, PI, PI * 2, w = 1.7, ry = 2.2 * s)
    "plisses" -> sketch(listOf(x - 3.2 * s to y + 1, x to y - 1, x + 3.2 * s to y + 1), w = 1.8)
    else -> { blob(x, y, 2.2 * s, 3.4 * s, steps = 12, w = 1.6, amp = .3, warp = .06)
        sketch(listOf(x to y + .4, x + .3 to y + .4), w = 2.6, amp = .2, passes = 1) }
}

private fun Plume.sourcil(cle: String, x: Double, y: Double, s: Double, dir: Int) {
    when (cle) {
        "droits" -> sketch(listOf(x - 4 * s to y, x + 4 * s to y + d.f(-.6, .6)), w = 1.8)
        "leves" -> arc(x, y + 2, 4.2 * s, PI, PI * 2, w = 1.8, ry = 2.4)
        "fronces" -> sketch(listOf(x - 4 * s to y - 1.4 * dir, x + 4 * s to y + 1.4 * dir), w = 1.9)
        "broussailleux" -> {
            sketch(listOf(x - 4.4 * s to y + .5, x to y - .7, x + 4.4 * s to y + .3), w = 3.4, amp = .4)
            repeat(4) {
                val px = x + d.f(-4 * s, 4 * s)
                val bx = px + d.f(-1.2, 1.2); val by = y - d.f(2.0, 3.4)
                sketch(listOf(px to y - .6, bx to by), w = 1.1, passes = 1, op = .8)
            }
        }
        else -> Unit
    }
}

private fun Plume.nez(cle: String, x: Double, y: Double) = when (cle) {
    "trait" -> sketch(listOf(x - .6 to y - 4, x - 1.4 to y + 2, x + 1.8 to y + 2.4), w = 1.7)
    "crochet" -> sketch(listOf(x to y - 5, x + 2.4 to y + 1, x - 1.6 to y + 2.6), w = 1.8)
    "bouton" -> blob(x, y + 1, 2.2, 1.8, steps = 10, w = 1.6, amp = .3)
    "large" -> { arc(x, y - 1, 3.4, 0.15, PI - 0.15, w = 1.8, ry = 3.0)
        sketch(listOf(x - 3.2 to y + 1.4, x + 3.2 to y + 1.4), w = 1.4, passes = 1) }
    else -> sketch(listOf(x to y - 4.5, x - 2.6 to y + 2.2, x + 2.6 to y + 2.2), w = 1.6, close = true)
}

private fun Plume.bouche(cle: String, x: Double, y: Double) = when (cle) {
    "sourire" -> arc(x, y - 2, 6.5, .35, PI - .35, w = 1.9, ry = 5.0)
    "grandSourire" -> { arc(x, y - 3, 8.0, .3, PI - .3, w = 2.0, ry = 6.5)
        sketch(listOf(x - 7 to y - .4, x + 7 to y - .4), w = 1.4, passes = 1) }
    "droite" -> sketch(listOf(x - 5.5 to y, x + 5.5 to y + d.f(-.8, .8)), w = 1.9)
    "ondulee" -> sketch(listOf(x - 6 to y, x - 2 to y - 1.6, x + 2 to y + 1.4, x + 6 to y - .6), w = 1.8)
    "ouverte" -> blob(x, y + .5, 3.6, 3.0, steps = 12, w = 1.8, amp = .4, warp = .1)
    "moue" -> arc(x, y + 5, 6.0, PI + .35, PI * 2 - .35, w = 1.9, ry = 4.6)
    else -> sketch(listOf(x - 2.4 to y, x + 2.4 to y + .4), w = 2.2)
}

private fun Plume.cheveux(cle: String, h: Tete) {
    when (cle) {
        "couronne" -> {
            arc(h.cx, h.cy - h.ry * .18, h.rx * 1.02, PI + .25, PI + 1.05, w = 2.2, ry = h.ry * .95)
            arc(h.cx, h.cy - h.ry * .18, h.rx * 1.02, PI * 2 - 1.05, PI * 2 - .25, w = 2.2, ry = h.ry * .95)
        }
        "ras" -> {
            val n = d.i(16, 22)
            for (i in 0..n) {
                val t = PI + i.toDouble() / n * PI
                val x = h.cx + cos(t) * h.rx * .93; val y = h.cy + sin(t) * h.ry * .93
                sketch(listOf(x to y, x + cos(t) * 2.2 to y + sin(t) * 2.8), w = 1.2, passes = 1, op = .85)
                if (d.chance(.5)) {
                    val rr = d.f(.55, .8)
                    val ax = h.cx + cos(t) * h.rx * rr; val ay = h.cy + sin(t) * h.ry * rr
                    sketch(listOf(ax to ay, ax to ay - 1.6), w = 1.0, passes = 1, op = .55)
                }
            }
        }
        "brosse" -> {
            val n = d.i(9, 14)
            for (i in 0..n) {
                val t = PI + i.toDouble() / n * PI
                val x = h.cx + cos(t) * h.rx * .92; val y = h.cy + sin(t) * h.ry * .95
                val l = d.f(4.0, 8.0)
                sketch(listOf(x to y, x + cos(t) * l * .5 to y + sin(t) * l), w = 1.7, passes = 1)
            }
        }
        "frange" -> {
            arc(h.cx, h.cy - h.ry * .30, h.rx * .98, PI + .1, PI * 2 - .1, w = 2.3, ry = h.ry * .78)
            sketch(listOf(h.cx - h.rx * .9 to h.cy - h.ry * .28, h.cx - h.rx * .2 to h.cy - h.ry * .52,
                h.cx + h.rx * .5 to h.cy - h.ry * .30), w = 2.0)
        }
        "raie" -> {
            arc(h.cx, h.cy - h.ry * .32, h.rx * .98, PI, PI * 2, w = 2.3, ry = h.ry * .8)
            sketch(listOf(h.cx - h.rx * .55 to h.cy - h.ry * .92, h.cx + h.rx * .1 to h.cy - h.ry * .55,
                h.cx + h.rx * .85 to h.cy - h.ry * .35), w = 1.9)
        }
        "boucles" -> {
            val n = d.i(7, 10)
            for (i in 0..n) {
                val t = PI + i.toDouble() / n * PI
                val r = d.f(4.5, 7.0)
                blob(h.cx + cos(t) * h.rx * .92, h.cy + sin(t) * h.ry * .92, r, r * .9, steps = 9, w = 1.7, amp = .5, warp = .16)
            }
        }
        "longs" -> {
            arc(h.cx, h.cy - h.ry * .3, h.rx, PI, PI * 2, w = 2.3, ry = h.ry * .8)
            sketch(listOf(h.cx - h.rx * 1.02 to h.cy - h.ry * .35, h.cx - h.rx * 1.12 to h.cy + h.ry * .75), w = 2.0)
            sketch(listOf(h.cx + h.rx * 1.02 to h.cy - h.ry * .35, h.cx + h.rx * 1.12 to h.cy + h.ry * .75), w = 2.0)
        }
        "chignon" -> {
            arc(h.cx, h.cy - h.ry * .3, h.rx, PI, PI * 2, w = 2.3, ry = h.ry * .8)
            val x = h.cx + d.f(-3.0, 3.0); val rx = d.f(6.0, 8.0); val ry = d.f(5.5, 7.0)
            blob(x, h.cy - h.ry - 6, rx, ry, steps = 12, w = 2.0, warp = .12)
        }
        "epi" -> {
            arc(h.cx, h.cy - h.ry * .28, h.rx * .95, PI + .15, PI * 2 - .15, w = 2.2, ry = h.ry * .8)
            sketch(listOf(h.cx + h.rx * .3 to h.cy - h.ry * .95, h.cx + h.rx * .75 to h.cy - h.ry * 1.35,
                h.cx + h.rx * .95 to h.cy - h.ry * .85), w = 1.9)
        }
        else -> Unit
    }
}

private fun Plume.barbe(cle: String, h: Tete) {
    when (cle) {
        "bouc" -> blob(h.cx, h.cy + h.ry * .62, 4.5, 5.5, steps = 11, w = 1.7, amp = .5, warp = .15)
        "moustache" -> arc(h.cx, h.cy + h.ry * .16, 7.0, PI + .3, PI * 2 - .3, w = 2.4, ry = 3.4)
        "pleine" -> {
            arc(h.cx, h.cy + h.ry * .05, h.rx * .95, .12, PI - .12, w = 2.2, ry = h.ry * .92)
            hatch(h.cx - h.rx * .8, h.cy + h.ry * .30, h.rx * 1.6, h.ry * .55, step = 2.8, lw = 1.0, op = .6, slant = .2)
        }
        "barbe3j" -> hatch(h.cx - h.rx * .62, h.cy + h.ry * .30, h.rx * 1.25, h.ry * .40, step = 2.6, lw = .85, op = .40,
            slant = .08, jitter = .6)
        else -> Unit
    }
}

private fun Plume.lunettes(cle: String, lx: Double, rx: Double, y: Double) {
    when (cle) {
        "rondes" -> {
            blob(lx, y, 6.0, 5.6, steps = 14, w = 1.8, amp = .3, warp = .05)
            blob(rx, y, 6.0, 5.6, steps = 14, w = 1.8, amp = .3, warp = .05)
            sketch(listOf(lx + 6 to y, rx - 6 to y), w = 1.5, passes = 1)
        }
        "carrees" -> {
            sketch(listOf(lx - 6 to y - 4.6, lx + 6 to y - 4.6, lx + 6 to y + 4.6, lx - 6 to y + 4.6), w = 1.8, close = true)
            sketch(listOf(rx - 6 to y - 4.6, rx + 6 to y - 4.6, rx + 6 to y + 4.6, rx - 6 to y + 4.6), w = 1.8, close = true)
            sketch(listOf(lx + 6 to y, rx - 6 to y), w = 1.5, passes = 1)
        }
        "demi" -> {
            sketch(listOf(lx - 6 to y - 3, lx + 6 to y - 3), w = 1.8)
            sketch(listOf(rx - 6 to y - 3, rx + 6 to y - 3), w = 1.8)
            arc(lx, y - 3, 6.0, 0.0, PI, w = 1.5, ry = 4.2)
            arc(rx, y - 3, 6.0, 0.0, PI, w = 1.5, ry = 4.2)
            sketch(listOf(lx + 6 to y - 3, rx - 6 to y - 3), w = 1.4, passes = 1)
        }
        else -> Unit
    }
}

private fun Plume.accessoire(cle: String, h: Tete) {
    when (cle) {
        "taches" -> {
            /* Comme l'ancien : la borne est retirée à chaque tour de boucle. */
            var i = 0
            while (i < d.i(4, 8)) {
                val x = h.cx + d.f(-h.rx * .8, h.rx * .8)
                val y = h.cy + d.f(-2.0, h.ry * .45)
                sketch(listOf(x to y, x + .5 to y), w = 1.4, passes = 1, op = .7)
                i++
            }
        }
        "rides" -> {
            arc(h.cx, h.cy - h.ry * .48, h.rx * .5, .25, PI - .25, w = 1.2, ry = 2.0, passes = 1)
            arc(h.cx, h.cy - h.ry * .34, h.rx * .42, .25, PI - .25, w = 1.2, ry = 2.0, passes = 1)
        }
        "boucleOreille" -> blob(h.cx - h.rx - 1, h.cy + 5, 1.8, 1.8, steps = 8, w = 1.6)
        "bonnet" -> {
            arc(h.cx, h.cy - h.ry * .34, h.rx * 1.06, PI, PI * 2, w = 2.4, ry = h.ry * .82)
            sketch(listOf(h.cx - h.rx * 1.04 to h.cy - h.ry * .30, h.cx + h.rx * 1.04 to h.cy - h.ry * .30), w = 2.6)
            for (i in 0 until 5) {
                val x = h.cx + (i - 2) * h.rx * .38
                val hh = h.ry * (.52 - abs(i - 2) * .10)
                sketch(listOf(x to h.cy - h.ry * .34 - hh, x to h.cy - h.ry * .34), w = 1.1, passes = 1, op = .55)
            }
        }
        "foulard" -> {
            arc(h.cx, h.cy - h.ry * .22, h.rx * 1.05, PI, PI * 2, w = 2.4, ry = h.ry * .92)
            sketch(listOf(h.cx - h.rx * 1.02 to h.cy - h.ry * .18, h.cx - h.rx * 1.25 to h.cy + h.ry * .32,
                h.cx - h.rx * .78 to h.cy + h.ry * .12), w = 2.0)
        }
        else -> Unit
    }
}

/**
 * Le visage d'une graine. [sexe] « M » ou « F », [age] en années : ils infléchissent les tirages, comme
 * dans l'ancien (cheveux, barbe, lunettes, rides).
 */
fun visage(graine: Int, sexe: String? = null, age: Int? = null): List<Trait> {
    val d = Des(graine)
    val p = Plume(d)
    val homme = sexe == "M"; val femme = sexe == "F"
    val vieux = (age ?: 0) >= 58
    val jeune = (age ?: 99) <= 16

    /* La tête. */
    val forme = d.pick(TETES)
    val (rx, ry, warp) = when (forme) {
        "ronde" -> Triple(d.f(27.0, 30.0), d.f(28.0, 31.0), .05)
        "ovale" -> Triple(d.f(24.0, 27.0), d.f(30.0, 34.0), .05)
        "poire" -> Triple(d.f(25.0, 28.0), d.f(29.0, 32.0), .12)
        "carree" -> Triple(d.f(28.0, 31.0), d.f(27.0, 30.0), .13)
        else -> Triple(d.f(22.0, 25.0), d.f(32.0, 35.0), .06)
    }
    val cx = 50 + d.f(-1.0, 1.0)
    val cy = 53 + d.f(-1.5, 1.5)
    val h = Tete(cx, cy, rx, ry)
    p.blob(h.cx, h.cy, h.rx, h.ry, warp = warp, w = 2.4, amp = .55)

    /* Les oreilles. */
    val oreille = h.cy + d.f(-1.0, 3.0)
    p.arc(h.cx - h.rx, oreille, 4.0, PI * .55, PI * 1.45, w = 1.8, ry = 5.0)
    p.arc(h.cx + h.rx, oreille, 4.0, PI * 1.55, PI * 2.45, w = 1.8, ry = 5.0)

    /* Les cheveux. */
    val cheveux = d.weigh(when {
        vieux && homme -> listOf("couronne" to 4, "chauve" to 3, "ras" to 3, "brosse" to 2, "raie" to 2)
        homme -> listOf("brosse" to 3, "ras" to 3, "raie" to 3, "epi" to 2, "frange" to 2, "boucles" to 2, "chauve" to 1)
        femme -> listOf("longs" to 4, "chignon" to 3, "boucles" to 3, "frange" to 3, "raie" to 2)
        else -> listOf("brosse" to 2, "ras" to 2, "raie" to 2, "frange" to 2, "boucles" to 2, "longs" to 2,
            "chignon" to 1, "epi" to 1, "couronne" to 1, "chauve" to 1)
    })
    p.cheveux(cheveux, h)

    /* Les yeux : le second n'est jamais tout à fait la copie du premier. */
    val oeilY = h.cy - h.ry * .12
    val oeilDx = h.rx * .42
    val oeil = d.pick(YEUX)
    val es = d.f(.85, 1.15)
    p.oeil(oeil, h.cx - oeilDx, oeilY, es)
    val second = if (d.chance(.22)) d.pick(YEUX) else oeil
    p.oeil(second, h.cx + oeilDx, oeilY + d.f(-.8, .8), es)

    /* Les sourcils. */
    val sourcils = d.weigh(if (vieux) listOf("broussailleux" to 4, "droits" to 2, "fronces" to 2, "leves" to 1)
        else listOf("droits" to 3, "leves" to 3, "fronces" to 2, "broussailleux" to 1, "aucun" to 1))
    val sourcilY = oeilY - h.ry * .22
    p.sourcil(sourcils, h.cx - oeilDx, sourcilY, es, 1)
    p.sourcil(sourcils, h.cx + oeilDx, sourcilY + d.f(-.7, .7), es, -1)

    /* Le nez et la bouche. */
    val nez = d.pick(NEZ)
    p.nez(nez, h.cx + d.f(-1.0, 1.0), h.cy + h.ry * .12)
    val bouche = d.weigh(if (jeune) listOf("grandSourire" to 4, "sourire" to 4, "ouverte" to 2, "petite" to 1)
        else listOf("sourire" to 4, "droite" to 3, "ondulee" to 2, "grandSourire" to 2, "petite" to 2, "moue" to 1, "ouverte" to 1))
    p.bouche(bouche, h.cx + d.f(-1.0, 1.0), h.cy + h.ry * .48)

    /* La pilosité. */
    val barbe = d.weigh(when {
        homme && vieux -> listOf("aucune" to 3, "moustache" to 3, "pleine" to 3, "barbe3j" to 2, "bouc" to 1)
        homme -> listOf("aucune" to 5, "barbe3j" to 2, "bouc" to 2, "moustache" to 1, "pleine" to 1)
        femme -> listOf("aucune" to 1)
        else -> listOf("aucune" to 6, "barbe3j" to 1, "moustache" to 1, "bouc" to 1)
    })
    p.barbe(barbe, h)

    /* Les lunettes. */
    val lunettes = d.weigh(if (vieux) listOf("rondes" to 3, "carrees" to 3, "demi" to 2, "aucune" to 3)
        else listOf("aucune" to 6, "rondes" to 2, "carrees" to 2))
    p.lunettes(lunettes, h.cx - oeilDx, h.cx + oeilDx, oeilY)

    /* Un accessoire : ce qui donne le sentiment que chaque tête est quelqu'un. */
    val extra = d.weigh(listOf("aucun" to 8, "taches" to 3, "rides" to (if (vieux) 4 else 0),
        "boucleOreille" to (if (femme) 2 else 1), "bonnet" to 1, "foulard" to (if (femme) 2 else 0)))
    p.accessoire(extra, h)

    /* Le cou et les épaules : le portrait est posé, pas flottant. */
    p.sketch(listOf(h.cx - 6 to h.cy + h.ry * .95, h.cx - 7 to 92.0), w = 2.0)
    p.sketch(listOf(h.cx + 6 to h.cy + h.ry * .95, h.cx + 7 to 92.0), w = 2.0)
    p.sketch(listOf(10.0 to 100.0, 16.0 to 93.0, h.cx - 7 to 91.0, h.cx + 7 to 91.0, 84.0 to 93.0, 90.0 to 100.0), w = 2.2, amp = .8)
    return p.traits
}

/** « JD », « MA », « ? » : les initiales d'un nom (avatars.js, initials). */
fun initiales(nom: String): String {
    val parts = nom.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "?"
    if (parts.size == 1) return parts[0].take(2).uppercase()
    return (parts.first().take(1) + parts.last().take(1)).uppercase()
}

/** La graine d'un profil : celle qu'on a choisie, sinon une graine tirée du nom (avatars.js, seedOf). */
fun graineDe(type: String, valeur: String, nom: String): Int =
    if (type == "doodle" && valeur.toLongOrNull() != null) (valeur.toLong() and 0xFFFFFFFFL).toInt()
    else hashGraine(valeur + "|" + nom.ifEmpty { "x" })

/** Une série de graines à proposer : la planche de contact (avatars.js, seedBatch). */
fun serieDeGraines(n: Int = 12, depart: Int): List<Int> = List(n) { i -> depart + i * 2654435761L.toInt() }
