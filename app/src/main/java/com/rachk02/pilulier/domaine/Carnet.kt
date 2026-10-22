package com.rachk02.pilulier.domaine

import java.text.Normalizer
import java.time.LocalTime

/*
 * Le carnet de correspondances (drugbook.js de l'ancien), embarqué : il tient en quelques kilo-octets et
 * fonctionne sans réseau. Il n'existe pas d'annuaire mondial, gratuit et ouvert des médicaments ; les
 * bases publiques sont nationales et ne connaissent pas ce qu'on trouve en pharmacie ici.
 *
 * Il reconnaît une substance ou un nom commercial courant et propose une forme, un dosage et un schéma
 * habituel. Ce sont des usages courants, jamais une prescription : rien n'est appliqué sans un geste,
 * et l'écran dit toujours « à confirmer avec l'ordonnance ». Les noms relevés sur des boîtes réelles de
 * l'ancien carnet ne sont pas repris ici.
 */

/** Un schéma proposé ; sans horaire, c'est « si besoin ». */
data class Schema(val libelle: String, val horaires: List<Horaire> = emptyList())

data class EntreeCarnet(
    val dci: String,
    val noms: List<String>,
    val forme: Forme,
    val dosages: List<String>,
    val repas: Repas,
    val schemas: List<Schema>,
    val note: String? = null,
)

private fun h(t: String, dose: Double) = Horaire(LocalTime.parse(t), dose)

val CARNET: List<EntreeCarnet> = listOf(
    EntreeCarnet("Acide acétylsalicylique", listOf("aspirine cardio", "aspegic", "kardegic", "cardioaspirine", "aspirin"), Forme.COMPRIME, listOf("75 mg", "100 mg", "160 mg"), Repas.PENDANT, listOf(Schema("1 cp par jour, à midi", listOf(h("12:00", 1.0))), Schema("1 cp par jour, le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Clopidogrel", listOf("plavix", "clopidogrel", "clopilet"), Forme.COMPRIME, listOf("75 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp par jour", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Furosémide", listOf("lasilix", "lasix", "furosemide"), Forme.COMPRIME, listOf("20 mg", "40 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))), Schema("1 cp matin et midi", listOf(h("08:00", 1.0), h("12:00", 1.0))))),
    EntreeCarnet("Captopril", listOf("captopril", "lopril"), Forme.COMPRIME, listOf("25 mg", "50 mg"), Repas.A_JEUN, listOf(Schema("½ cp matin et soir", listOf(h("08:00", 0.5), h("20:00", 0.5))), Schema("1 cp × 2 par jour", listOf(h("08:00", 1.0), h("20:00", 1.0))))),
    EntreeCarnet("Énalapril", listOf("renitec", "enalapril"), Forme.COMPRIME, listOf("5 mg", "20 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Ramipril", listOf("triatec", "ramipril"), Forme.COMPRIME, listOf("2,5 mg", "5 mg", "10 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Nébivolol", listOf("temerit", "nebilet", "nebivolol"), Forme.COMPRIME, listOf("5 mg"), Repas.PEU_IMPORTE, listOf(Schema("½ cp par jour", listOf(h("08:00", 0.5))), Schema("1 cp par jour", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Bisoprolol", listOf("cardensiel", "detensiel", "concor", "bisoprolol"), Forme.COMPRIME, listOf("2,5 mg", "5 mg", "10 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Aténolol", listOf("tenormine", "atenolol"), Forme.COMPRIME, listOf("50 mg", "100 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Amlodipine", listOf("amlor", "amlodipine", "norvasc"), Forme.COMPRIME, listOf("5 mg", "10 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Losartan", listOf("cozaar", "losartan"), Forme.COMPRIME, listOf("50 mg", "100 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Spironolactone", listOf("aldactone", "spironolactone"), Forme.COMPRIME, listOf("25 mg", "50 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Atorvastatine", listOf("tahor", "atorvastatine", "lipitor"), Forme.COMPRIME, listOf("10 mg", "20 mg", "40 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le soir", listOf(h("20:00", 1.0))))),
    EntreeCarnet("Simvastatine", listOf("zocor", "simvastatine"), Forme.COMPRIME, listOf("20 mg", "40 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le soir", listOf(h("20:00", 1.0))))),
    EntreeCarnet("Digoxine", listOf("digoxine", "hemigoxine"), Forme.COMPRIME, listOf("0,125 mg", "0,25 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Warfarine", listOf("coumadine", "warfarine"), Forme.COMPRIME, listOf("2 mg", "5 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le soir", listOf(h("18:00", 1.0))))),
    EntreeCarnet("Dapagliflozine", listOf("forxiga", "dapagliflozine"), Forme.COMPRIME, listOf("5 mg", "10 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp le matin", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Metformine", listOf("glucophage", "stagid", "metformine"), Forme.COMPRIME, listOf("500 mg", "850 mg", "1000 mg"), Repas.PENDANT, listOf(Schema("1 cp × 2 aux repas", listOf(h("08:00", 1.0), h("20:00", 1.0))), Schema("1 cp × 3 aux repas", listOf(h("08:00", 1.0), h("13:00", 1.0), h("20:00", 1.0))))),
    EntreeCarnet("Gliclazide", listOf("diamicron", "gliclazide"), Forme.COMPRIME, listOf("30 mg", "60 mg", "80 mg"), Repas.AVANT, listOf(Schema("1 cp au petit-déjeuner", listOf(h("07:30", 1.0))))),
    EntreeCarnet("Glibenclamide", listOf("daonil", "glibenclamide"), Forme.COMPRIME, listOf("2,5 mg", "5 mg"), Repas.AVANT, listOf(Schema("1 cp avant le repas", listOf(h("07:30", 1.0))))),
    EntreeCarnet("Insuline", listOf("lantus", "humalog", "novorapid", "levemir", "insuline"), Forme.INJECTION, listOf("100 UI/ml"), Repas.PEU_IMPORTE, listOf(Schema("1 injection le soir", listOf(h("21:00", 1.0))), Schema("1 injection avant chaque repas", listOf(h("07:30", 1.0), h("12:30", 1.0), h("19:30", 1.0))))),
    EntreeCarnet("Artéméther + Luméfantrine", listOf("coartem", "artemether lumefantrine", "lumartem", "riamet"), Forme.COMPRIME, listOf("20/120 mg"), Repas.PENDANT, listOf(Schema("4 cp × 2 par jour, 3 jours", listOf(h("08:00", 4.0), h("20:00", 4.0)))), "Cure de 3 jours à mener jusqu’au bout. À prendre avec un aliment gras."),
    EntreeCarnet("Artésunate + Amodiaquine", listOf("asaq", "artesunate amodiaquine", "coarsucam"), Forme.COMPRIME, listOf("100/270 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 prise par jour, 3 jours", listOf(h("20:00", 1.0))))),
    EntreeCarnet("Quinine", listOf("quinimax", "quinine"), Forme.COMPRIME, listOf("500 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp × 3 par jour", listOf(h("08:00", 1.0), h("16:00", 1.0), h("00:00", 1.0))))),
    EntreeCarnet("Amoxicilline", listOf("clamoxyl", "amoxil", "amoxicilline"), Forme.GELULE, listOf("500 mg", "1 g"), Repas.PEU_IMPORTE, listOf(Schema("1 × 3 par jour", listOf(h("08:00", 1.0), h("14:00", 1.0), h("20:00", 1.0))), Schema("1 × 2 par jour", listOf(h("08:00", 1.0), h("20:00", 1.0)))), "Aller au bout de la boîte même si les symptômes disparaissent."),
    EntreeCarnet("Amoxicilline + Acide clavulanique", listOf("augmentin"), Forme.COMPRIME, listOf("500/62,5 mg", "1 g/125 mg"), Repas.PENDANT, listOf(Schema("1 × 3 aux repas", listOf(h("08:00", 1.0), h("14:00", 1.0), h("20:00", 1.0))))),
    EntreeCarnet("Ciprofloxacine", listOf("ciflox", "ciprofloxacine"), Forme.COMPRIME, listOf("500 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp × 2 par jour", listOf(h("08:00", 1.0), h("20:00", 1.0))))),
    EntreeCarnet("Métronidazole", listOf("flagyl", "metronidazole"), Forme.COMPRIME, listOf("250 mg", "500 mg"), Repas.PENDANT, listOf(Schema("1 cp × 3 par jour", listOf(h("08:00", 1.0), h("14:00", 1.0), h("20:00", 1.0))))),
    EntreeCarnet("Azithromycine", listOf("zithromax", "azithromycine"), Forme.COMPRIME, listOf("250 mg", "500 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 cp par jour, 3 jours", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Cotrimoxazole", listOf("bactrim", "cotrimoxazole"), Forme.COMPRIME, listOf("400/80 mg", "800/160 mg"), Repas.PENDANT, listOf(Schema("1 cp × 2 par jour", listOf(h("08:00", 1.0), h("20:00", 1.0))))),
    EntreeCarnet("Doxycycline", listOf("vibramycine", "doxycycline"), Forme.GELULE, listOf("100 mg"), Repas.PENDANT, listOf(Schema("1 gélule par jour", listOf(h("20:00", 1.0)))), "Ne pas s’allonger dans l’heure qui suit. Éviter le soleil."),
    EntreeCarnet("Paracétamol", listOf("doliprane", "efferalgan", "dafalgan", "panadol", "paracetamol"), Forme.COMPRIME, listOf("500 mg", "1 g"), Repas.PEU_IMPORTE, listOf(Schema("1 cp × 3 par jour", listOf(h("08:00", 1.0), h("14:00", 1.0), h("20:00", 1.0))), Schema("si besoin")), "Jamais plus de 3 g par jour chez l’adulte, ni deux prises à moins de 6 h."),
    EntreeCarnet("Ibuprofène", listOf("advil", "nurofen", "ibuprofene"), Forme.COMPRIME, listOf("200 mg", "400 mg"), Repas.PENDANT, listOf(Schema("1 cp × 3 aux repas", listOf(h("08:00", 1.0), h("14:00", 1.0), h("20:00", 1.0))), Schema("si besoin")), "Déconseillé en cas de traitement anticoagulant ou de problème rénal."),
    EntreeCarnet("Tramadol", listOf("topalgic", "contramal", "tramadol"), Forme.GELULE, listOf("50 mg", "100 mg"), Repas.PEU_IMPORTE, listOf(Schema("1 × 2 par jour", listOf(h("08:00", 1.0), h("20:00", 1.0))))),
    EntreeCarnet("Oméprazole", listOf("mopral", "omeprazole"), Forme.GELULE, listOf("20 mg"), Repas.AVANT, listOf(Schema("1 gélule avant le petit-déjeuner", listOf(h("07:30", 1.0))))),
    EntreeCarnet("Ésoméprazole", listOf("inexium", "esomeprazole"), Forme.GELULE, listOf("20 mg", "40 mg"), Repas.AVANT, listOf(Schema("1 gélule avant le petit-déjeuner", listOf(h("07:30", 1.0))))),
    EntreeCarnet("Lévothyroxine", listOf("levothyrox", "euthyrox", "levothyroxine"), Forme.COMPRIME, listOf("25 µg", "50 µg", "75 µg", "100 µg"), Repas.A_JEUN, listOf(Schema("1 cp à jeun", listOf(h("06:30", 1.0))))),
    EntreeCarnet("Prednisolone", listOf("solupred", "prednisolone", "cortancyl"), Forme.COMPRIME, listOf("5 mg", "20 mg"), Repas.PENDANT, listOf(Schema("1 prise le matin au repas", listOf(h("08:00", 1.0))))),
    EntreeCarnet("Salbutamol", listOf("ventoline", "salbutamol"), Forme.INHALATEUR, listOf("100 µg"), Repas.PEU_IMPORTE, listOf(Schema("si besoin"), Schema("2 bouffées × 3 par jour", listOf(h("08:00", 2.0), h("14:00", 2.0), h("20:00", 2.0))))),
    EntreeCarnet("Fer + Acide folique", listOf("tardyferon", "fefol", "fer folique"), Forme.COMPRIME, listOf("80 mg"), Repas.AVANT, listOf(Schema("1 cp par jour", listOf(h("08:00", 1.0)))), "À distance du thé et du calcium, qui empêchent l’absorption."),
)

data class Trouvaille(val entree: EntreeCarnet, val score: Int, val nom: String)

/*
 * Minuscules, sans accents, tout ce qui n'est ni lettre ni chiffre réduit à une espace. Un simple
 * parcours de caractères : le répertoire en normalise des dizaines de milliers à son chargement, et des
 * expressions régulières y coûtaient plus de dix secondes sur un téléphone modeste.
 */
private val PLIS: CharArray by lazy {
    CharArray(0x180) { i ->
        val c = Normalizer.normalize(i.toChar().toString(), Normalizer.Form.NFD).first().lowercaseChar()
        if (c in 'a'..'z' || c in '0'..'9') c else ' '
    }
}

internal fun normaliser(s: String): String {
    val plis = PLIS
    val b = StringBuilder(s.length)
    var blanc = true
    fun mettre(c: Char) {
        if (c == ' ') { if (!blanc) { b.append(' '); blanc = true } } else { b.append(c); blanc = false }
    }
    for (c in s) when {
        c == 'œ' || c == 'Œ' -> { mettre('o'); mettre('e') }
        c == 'æ' || c == 'Æ' -> { mettre('a'); mettre('e') }
        c.code < 0x180 -> mettre(plis[c.code])
        else -> mettre(' ')
    }
    if (b.isNotEmpty() && b[b.length - 1] == ' ') b.setLength(b.length - 1)
    return b.toString()
}

/** Distance de Levenshtein bornée : elle rattrape une faute de frappe. */
internal fun proche(a: String, b: String, max: Int): Boolean {
    if (kotlin.math.abs(a.length - b.length) > max) return false
    val ligne = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        var avant = ligne[0]; ligne[0] = i
        for (j in 1..b.length) {
            val garde = ligne[j]
            ligne[j] = minOf(ligne[j] + 1, ligne[j - 1] + 1, avant + if (a[i - 1] == b[j - 1]) 0 else 1)
            avant = garde
        }
    }
    return ligne[b.length] <= max
}

/** Cherche d'après ce qui est écrit sur la boîte ; du plus sûr au moins sûr (drugbook.js, lookup). */
fun chercherAuCarnet(texte: String, limite: Int = 4): List<Trouvaille> {
    val q = normaliser(texte)
    if (q.length < 3) return emptyList()
    val mots = q.split(' ').filter { it.length >= 3 }
    return CARNET.mapNotNull { e ->
        (listOf(e.dci) + e.noms).map { brut ->
            val n = normaliser(brut)
            val parties = n.split(' ')
            val score = when {
                n == q -> 100
                q.startsWith(n) || n.startsWith(q) -> 88
                q.contains(n) || n.contains(q) -> 74
                mots.any { w -> parties.any { it == w } } -> 66
                mots.any { w -> parties.any { proche(it, w, if (w.length > 6) 2 else 1) } } -> 52
                else -> 0
            }
            Trouvaille(e, score, brut)
        }.maxBy { it.score }.takeIf { it.score > 0 }
    }.sortedByDescending { it.score }.take(limite)
}
